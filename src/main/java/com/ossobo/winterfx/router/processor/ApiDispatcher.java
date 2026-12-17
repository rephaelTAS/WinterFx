// ApiDispatcher.java v8.2 - 2026-10-22
// RouteSupport chamado antes de invocar o handler. Registra por prefixo.
package com.ossobo.winterfx.router.processor;

import com.ossobo.winterfx.anotations.*;
import com.ossobo.winterfx.bootstrap.WinterApplication;
import com.ossobo.winterfx.cache.routs.RoutsCache;
import com.ossobo.winterfx.di.DiContainer;
import com.ossobo.winterfx.router.RouteSupport;
import com.ossobo.winterfx.router.model.*;
import com.ossobo.winterfx.view.anotations.RegisterView;
import javafx.application.Platform;

import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * ApiDispatcher v8.2 — Despachante central com 5 namespaces.
 *
 * <p><b>Novo em v8.2:</b> chama {@link RouteSupport#ensureReadyFor(String)}
 * antes de invocar qualquer handler — a view é carregada (sem mostrar) se
 * ainda não estiver pronta.</p>
 *
 * @version 8.2 (22/10/2026)
 */
public class ApiDispatcher {

    private static final System.Logger LOGGER = System.getLogger(ApiDispatcher.class.getName());

    private static final Set<RouteType> DATA_VERBS =
            Set.of(RouteType.GET, RouteType.PUT, RouteType.DELETE);

    private static final List<Map.Entry<Class<? extends Annotation>, RouteType>> MAPPINGS = List.of(
            Map.entry(GetMapping.class,    RouteType.GET),
            Map.entry(PutMapping.class,    RouteType.PUT),
            Map.entry(DeleteMapping.class, RouteType.DELETE),
            Map.entry(ExecMapping.class,   RouteType.EXECUTE),
            Map.entry(UiMapping.class,     RouteType.UI)
    );

    private final Map<String, EnumMap<RouteType, RouteHandler>> routes = new ConcurrentHashMap<>();
    private final Set<RouteHandler> fxThreadHandlers = ConcurrentHashMap.newKeySet();

    private final DiContainer container;
    private final List<ParameterResolver> resolvers;

    private static final Object[] NO_ARGS = {};

    public ApiDispatcher(DiContainer container) {
        this.container = Objects.requireNonNull(container, "container não pode ser null");
        this.resolvers = List.of(
                new RouteVarResolver(),
                new PayloadResolver(),
                new UIResolver(),
                new AllParamsResolver()
        );
        scanControllers();
    }

    // =====================================================================
    // REGISTRO
    // =====================================================================

    private void scanControllers() {
        var routsCache = WinterApplication.getInstance().getCacheManager().routes();

        for (var definition : container.getBeanRegistry().getAllDefinitions()) {
            var clazz = definition.type();
            if (clazz.isAnnotationPresent(RequestMapping.class)) {
                register(container.getBean(clazz), routsCache);
            }
        }

        LOGGER.log(System.Logger.Level.INFO,
                "WinterFX Router iniciado — {0} registro(s): get={1}, put={2}, delete={3}, exec={4}, ui={5}; routsCache={6}",
                entryCount(),
                count(RouteType.GET), count(RouteType.PUT), count(RouteType.DELETE),
                count(RouteType.EXECUTE), count(RouteType.UI),
                routsCache.size());
    }

    private void register(Object bean, RoutsCache routsCache) {
        var clazz = bean.getClass();
        var requestMapping = clazz.getAnnotation(RequestMapping.class);
        var registerView = clazz.getAnnotation(RegisterView.class);
        var prefix = requestMapping.value();

        final String classViewId = (registerView != null) ? registerView.id() : null;

        // ============ RoutsCache: registo UMA vez por classe, pelo prefixo ============
        String canonicalPrefix = trimSlashes(prefix);
        if (!canonicalPrefix.isEmpty()) {
            if (classViewId != null) {
                boolean singleton = resolveSingleton(classViewId);
                routsCache.markHasView(canonicalPrefix, classViewId, singleton);
            } else {
                routsCache.markNoView(canonicalPrefix);
            }
        }

        // ============ Registo de rotas ============
        for (var method : findAnnotatedMethods(clazz)) {
            validateHandlerMethod(clazz, method);
            validateVerbCompatibility(clazz, method);

            var handler = new RouteHandler(bean, method);
            handler.method().setAccessible(true);

            var hasUiParam = Arrays.stream(method.getParameters())
                    .anyMatch(p -> p.isAnnotationPresent(UI.class));

            for (var mapping : MAPPINGS) {
                if (!method.isAnnotationPresent(mapping.getKey())) continue;

                var rawPath = readValue(method.getAnnotation(mapping.getKey()));
                var path = canonicalize(joinPath(prefix, rawPath));
                var type = mapping.getValue();

                if (type == RouteType.UI || hasUiParam) {
                    fxThreadHandlers.add(handler);
                }
                addRoute(path, type, handler, clazz);
            }
        }
    }

    private boolean resolveSingleton(String viewId) {
        try {
            var descriptor = WinterApplication.getInstance()
                    .getStageManager()
                    .getDescriptor(viewId);
            return descriptor.singleton();
        } catch (Exception e) {
            LOGGER.log(System.Logger.Level.DEBUG,
                    "Não foi possível resolver singleton para {0}: {1}",
                    viewId, e.getMessage());
            return true; // default seguro
        }
    }

    private void validateVerbCompatibility(Class<?> clazz, Method method) {
        var dataVerbsFound = new ArrayList<String>();

        if (method.isAnnotationPresent(GetMapping.class))    dataVerbsFound.add("@GetMapping");
        if (method.isAnnotationPresent(PutMapping.class))    dataVerbsFound.add("@PutMapping");
        if (method.isAnnotationPresent(DeleteMapping.class)) dataVerbsFound.add("@DeleteMapping");

        if (dataVerbsFound.size() > 1) {
            throw new IllegalStateException(String.format(
                    "%s.%s: verbos de dados são mutuamente exclusivos. Encontrados: %s. " +
                            "Use @ExecMapping ou @UiMapping para compartilhar a rota.",
                    clazz.getSimpleName(), method.getName(), dataVerbsFound));
        }
    }

    private void addRoute(String path, RouteType type, RouteHandler handler, Class<?> clazz) {
        var verbMap = routes.computeIfAbsent(path, k -> new EnumMap<>(RouteType.class));

        var existing = verbMap.putIfAbsent(type, handler);
        if (existing != null) {
            throw new IllegalStateException(String.format(
                    "Rota duplicada %s %s: %s.%s conflita com %s.%s",
                    type, path,
                    clazz.getSimpleName(), handler.method().getName(),
                    existing.bean().getClass().getSimpleName(),
                    existing.method().getName()));
        }

        var dataVerbsOnPath = verbMap.keySet().stream()
                .filter(DATA_VERBS::contains)
                .sorted()
                .toList();

        if (dataVerbsOnPath.size() > 1) {
            throw new IllegalStateException(String.format(
                    "VIOLAÇÃO DE SEGURANÇA na rota '%s': mistura de verbos de dados %s. " +
                            "GET, PUT e DELETE não podem compartilhar a mesma rota entre si " +
                            "(EXEC e UI são livres).",
                    path, dataVerbsOnPath));
        }
    }

    private void validateHandlerMethod(Class<?> clazz, Method method) {
        if (Modifier.isStatic(method.getModifiers())) {
            throw new IllegalStateException(String.format(
                    "%s.%s: handlers não podem ser static.", clazz.getSimpleName(), method.getName()));
        }
        if (!ResponseData.class.isAssignableFrom(method.getReturnType())) {
            throw new IllegalStateException(String.format(
                    "%s.%s: todo handler deve retornar ResponseData (retorno atual: %s).",
                    clazz.getSimpleName(), method.getName(),
                    method.getReturnType().getSimpleName()));
        }
    }

    private List<Method> findAnnotatedMethods(Class<?> clazz) {
        var found = new ArrayList<Method>();
        var seenSignatures = new HashSet<String>();

        for (Class<?> c = clazz; c != null && c != Object.class; c = c.getSuperclass()) {
            for (var method : c.getDeclaredMethods()) {
                var isRoute = MAPPINGS.stream().anyMatch(m -> method.isAnnotationPresent(m.getKey()));
                if (!isRoute) continue;

                var signature = method.getName() + Arrays.toString(method.getParameterTypes());
                if (seenSignatures.add(signature)) found.add(method);
            }
        }
        return found;
    }

    // =====================================================================
    // DESPACHO
    // =====================================================================

    public ResponseData dispatchGet(String rota, Map<String, Object> params)    { return executeStrict(RouteType.GET, rota, params); }
    public ResponseData dispatchPut(String rota, Map<String, Object> params)    { return executeStrict(RouteType.PUT, rota, params); }
    public ResponseData dispatchDelete(String rota, Map<String, Object> params) { return executeStrict(RouteType.DELETE, rota, params); }
    public ResponseData dispatchExec(String rota, Map<String, Object> params)   { return executeStrict(RouteType.EXECUTE, rota, params); }

    public ResponseData dispatchUi(String rota, Map<String, Object> params) {
        if (!Platform.isFxApplicationThread()) {
            throw new IllegalStateException(String.format(
                    "Rota UI '%s' exige a JavaFX Application Thread. " +
                            "Use Platform.runLater(() -> Rotas.ui(...)) ou ApiDispatcher.onFxThread(() -> ...).",
                    rota));
        }
        return executeStrict(RouteType.UI, rota, params);
    }

    public ResponseData dispatchGet(String rota)    { return dispatchGet(rota, Map.of()); }
    public ResponseData dispatchPut(String rota)    { return dispatchPut(rota, Map.of()); }
    public ResponseData dispatchDelete(String rota) { return dispatchDelete(rota, Map.of()); }
    public ResponseData dispatchExec(String rota)   { return dispatchExec(rota, Map.of()); }
    public ResponseData dispatchUi(String rota)     { return dispatchUi(rota, Map.of()); }

    public ResponseData dispatchGet(String rota, Object... positionalArgs)     { return positional(RouteType.GET, rota, positionalArgs); }
    public ResponseData dispatchPut(String rota, Object... positionalArgs)     { return positional(RouteType.PUT, rota, positionalArgs); }
    public ResponseData dispatchDelete(String rota, Object... positionalArgs)  { return positional(RouteType.DELETE, rota, positionalArgs); }
    public ResponseData dispatchExec(String rota, Object... positionalArgs)    { return positional(RouteType.EXECUTE, rota, positionalArgs); }
    public ResponseData dispatchUi(String rota, Object... positionalArgs)      { return positional(RouteType.UI, rota, positionalArgs); }

    private ResponseData positional(RouteType type, String rota, Object[] args) {
        var handler = lookup(type, rota);
        if (handler == null) return missing(type, rota);

        // ✅ Garante view carregada antes de invocar
        RouteSupport.ensureReadyFor(rota);

        ensureUiThreadRule(handler, type, rota);
        return invoke(handler, args == null ? NO_ARGS : args, type, rota);
    }

    // =====================================================================
    // NÚCLEO
    // =====================================================================

    private ResponseData executeStrict(RouteType type, String rota, Map<String, Object> params) {
        Objects.requireNonNull(rota, "rota não pode ser nula");

        var handler = lookup(type, rota);
        if (handler == null) return missing(type, rota);

        // ✅ Garante view carregada antes de invocar
        RouteSupport.ensureReadyFor(rota);

        ensureUiThreadRule(handler, type, rota);

        var request = new RouteRequest(canonicalize(rota), tolerantCopy(params));
        var resolvedArgs = resolveArgs(handler, request);
        return invoke(handler, resolvedArgs, type, rota);
    }

    private RouteHandler lookup(RouteType type, String rota) {
        var verbMap = routes.get(canonicalize(rota));
        return (verbMap == null) ? null : verbMap.get(type);
    }

    private void ensureUiThreadRule(RouteHandler handler, RouteType type, String rota) {
        if (!fxThreadHandlers.contains(handler)) return;

        if (!Platform.isFxApplicationThread()) {
            throw new IllegalStateException(String.format(
                    "A rota [%s] '%s' manipula componentes visuais e DEVE rodar na " +
                            "JavaFX Application Thread. Use Platform.runLater(...) " +
                            "ou ApiDispatcher.onFxThread(...).",
                    type, rota));
        }
    }

    private ResponseData missing(RouteType type, String rota) {
        return ResponseData.error("Rota inexistente [" + type + "]: " + canonicalize(rota));
    }

    private ResponseData invoke(RouteHandler handler, Object[] args, RouteType type, String rota) {
        try {
            var result = (ResponseData) handler.method().invoke(handler.bean(), args);
            if (result == null) {
                throw new IllegalStateException(String.format(
                        "%s.%s retornou null — todo handler deve devolver " +
                                "ResponseData.success() ou ResponseData.error(...).",
                        handler.bean().getClass().getSimpleName(), handler.method().getName()));
            }
            return result;
        } catch (InvocationTargetException e) {
            var cause = e.getCause();
            if (cause instanceof RuntimeException re) throw re;
            if (cause instanceof Error err) throw err;
            throw new RuntimeException("Falha na rota [" + type + "] '" + rota + "'", cause);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Falha reflexiva em [" + type + "] '" + rota + "'", e);
        }
    }

    private Object[] resolveArgs(RouteHandler handler, RouteRequest request) {
        var method = handler.method();
        var parameters = method.getParameters();
        var args = new Object[parameters.length];

        for (int i = 0; i < parameters.length; i++) {
            var param = parameters[i];
            var resolved = false;

            for (var resolver : resolvers) {
                if (resolver.supports(param)) {
                    args[i] = resolver.resolve(param, request);
                    resolved = true;
                    break;
                }
            }
            if (!resolved) {
                throw new RouteBindingException(String.format(
                        "%s.%s: parâmetro '%s' (%s) sem anotação suportada — " +
                                "use @Payload, @RouteVar ou @UI.",
                        handler.bean().getClass().getSimpleName(), method.getName(),
                        param.getName(), param.getType().getSimpleName()));
            }
        }
        return args;
    }

    // =====================================================================
    // AÇÃO AD-HOC
    // =====================================================================

    public ResponseData dispatchAction(String rota, String actionName) {
        Objects.requireNonNull(actionName);

        var located = locateAnyChannel(rota);
        if (located == null) return ResponseData.error("Rota inexistente: " + canonicalize(rota));

        var channel = located.getKey();
        var handler = located.getValue();

        // ✅ Garante view carregada antes de invocar
        RouteSupport.ensureReadyFor(rota);

        ensureUiThreadRule(handler, channel, rota);

        Method target = null;
        for (Class<?> c = handler.bean().getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try { target = c.getDeclaredMethod(actionName); break; }
            catch (NoSuchMethodException ignored) {}
        }
        if (target == null) {
            return ResponseData.error("Método '" + actionName + "' não encontrado em: " + rota);
        }
        if (!ResponseData.class.isAssignableFrom(target.getReturnType())) {
            throw new IllegalStateException(String.format(
                    "%s.%s (ação ad-hoc) deve retornar ResponseData — retorno atual: %s.",
                    handler.bean().getClass().getSimpleName(), actionName,
                    target.getReturnType().getSimpleName()));
        }
        try {
            if (!target.canAccess(handler.bean())) target.setAccessible(true);
            var result = (ResponseData) target.invoke(handler.bean());
            if (result == null) {
                throw new IllegalStateException(
                        "Ação '" + actionName + "' retornou null — devolva ResponseData.");
            }
            return result;
        } catch (InvocationTargetException e) {
            var cause = e.getCause();
            if (cause instanceof RuntimeException re) throw re;
            if (cause instanceof Error err) throw err;
            throw new RuntimeException("Erro na ação '" + actionName + "'", cause);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Erro reflexivo na ação '" + actionName + "'", e);
        }
    }

    private Map.Entry<RouteType, RouteHandler> locateAnyChannel(String rota) {
        var verbMap = routes.get(canonicalize(rota));
        return (verbMap == null || verbMap.isEmpty())
                ? null : verbMap.entrySet().iterator().next();
    }

    // =====================================================================
    // UTILITÁRIOS
    // =====================================================================

    public static <T> T onFxThread(Supplier<T> action) {
        Objects.requireNonNull(action);
        if (Platform.isFxApplicationThread()) return action.get();
        var future = new CompletableFuture<T>();
        Platform.runLater(() -> {
            try { future.complete(action.get()); }
            catch (Throwable t) { future.completeExceptionally(t); }
        });
        return future.join();
    }

    public void clear() {
        routes.clear();
        fxThreadHandlers.clear();
    }

    public int getRouteCount() { return entryCount(); }

    public int count(RouteType type) {
        return routes.values().stream().mapToInt(vm -> vm.containsKey(type) ? 1 : 0).sum();
    }

    private int entryCount() {
        return routes.values().stream().mapToInt(Map::size).sum();
    }

    public String dumpRoutes() {
        var sb = new StringBuilder("=== WINTERFX ROUTES ===\n");
        routes.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> {
                    var verbs = e.getValue().keySet().stream()
                            .sorted(Enum::compareTo)
                            .map(t -> "[" + t + "]")
                            .reduce((a, b) -> a + b)
                            .orElse("");
                    var anyHandler = e.getValue().values().iterator().next();
                    sb.append(String.format("%-50s %s -> %s#%s%n",
                            e.getKey(), String.format("%-22s", verbs),
                            anyHandler.bean().getClass().getSimpleName(),
                            anyHandler.method().getName()));
                    e.getValue().forEach((t, h) -> {
                        if (h.method() != anyHandler.method()) {
                            sb.append(String.format("%-73s ^ [%s] aponta para %s#%s%n",
                                    "", t, h.bean().getClass().getSimpleName(), h.method().getName()));
                        }
                    });
                });
        return sb.toString();
    }

    // =====================================================================
    // HELPERS DE CAMINHO
    // =====================================================================

    private String readValue(Annotation mapping) {
        try {
            return (String) mapping.annotationType().getMethod("value").invoke(mapping);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Anotação sem 'value()': " + mapping, e);
        }
    }

    private static String joinPath(String prefix, String path) {
        var p = trimSlashes(prefix == null ? "" : prefix);
        var s = trimSlashes(path == null ? "" : path);
        if (p.isEmpty()) return s;
        if (s.isEmpty()) return p;
        return p + "/" + s;
    }

    static String canonicalize(String path) {
        var trimmed = trimSlashes(Objects.requireNonNull(path));
        return trimmed.isEmpty() ? "/" : "/" + trimmed;
    }

    private static String trimSlashes(String value) {
        var r = value;
        while (r.startsWith("/")) r = r.substring(1);
        while (r.endsWith("/"))   r = r.substring(0, r.length() - 1);
        return r;
    }

    private static Map<String, Object> tolerantCopy(Map<String, Object> source) {
        return (source == null || source.isEmpty()) ? Map.of() : new LinkedHashMap<>(source);
    }
}