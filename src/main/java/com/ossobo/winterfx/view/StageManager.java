// StageManager.java v18.0 - 2026-10-22
// Migração para CacheManager centralizado (Fase 1)
package com.ossobo.winterfx.view;

import com.ossobo.winterfx.cache.CacheManager;
import com.ossobo.winterfx.cache.view.ViewCacheEntry;
import com.ossobo.winterfx.di.DiContainer;
import com.ossobo.winterfx.resources.ResourceModule;
import com.ossobo.winterfx.resources.descriptor.ViewDescriptor;
import com.ossobo.winterfx.resources.enums.ViewType;
import com.ossobo.winterfx.view.callback.ViewLoadedListener;
import com.ossobo.winterfx.view.design.StyleManager;
import com.ossobo.winterfx.view.lifecycle.ViewStateDestroyer;
import com.ossobo.winterfx.view.loader.FXMLService;
import com.ossobo.winterfx.view.loader.LoadedView;
import com.ossobo.winterfx.view.loader.RebindButtonsService;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.lang.System.Logger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 🎬 StageManager v18.0 — Orquestrador do módulo view.
 *
 * <p><b>Delegação:</b> todo o cache vive no {@link CacheManager}. O
 * {@code StageManager} só orquestra — não tem mapas de cache locais.</p>
 *
 * <p><b>Caches geridos pelo CacheManager:</b></p>
 * <ul>
 *   <li><b>Permanente</b> — views {@code @RegisterView(singleton = true)}.</li>
 *   <li><b>Temporário</b> — views {@code @RegisterView(singleton = false)}.</li>
 *   <li><b>Descriptors</b> — metadados por viewId.</li>
 *   <li><b>Existence</b> — cache positivo/negativo de {@code ResourceModule.exists}.</li>
 * </ul>
 *
 * <p><b>Ponto único de leitura:</b> {@link #loadView(String)} decide o cache
 * pelo {@link ViewDescriptor#singleton()}.</p>
 *
 * <p><b>Estado próprio do StageManager (não é cache):</b></p>
 * <ul>
 *   <li>{@code openStages} — Stages abertos por chave.</li>
 *   <li>{@code viewLocks} — serialização de carregamento por viewId.</li>
 *   <li>{@code listeners} — observadores de view carregada.</li>
 * </ul>
 *
 * @version 18.0 (22/10/2026)
 */
public class StageManager {

    private static final Logger LOGGER = System.getLogger(StageManager.class.getName());

    // ============================================================
    // DEPENDÊNCIAS
    // ============================================================

    private final ResourceModule resourceModule;
    private final DiContainer diContainer;
    private final StyleManager styleManager;
    private final ViewStateDestroyer viewStateDestroyer;
    private final CacheManager cacheManager;
    private final FXMLService fxmlService;
    private final RebindButtonsService rebindButtonsService;

    // ============================================================
    // ESTADO PRÓPRIO (não é cache)
    // ============================================================

    private final Map<String, Stage> openStages = new ConcurrentHashMap<>();
    private final Map<String, ReentrantLock> viewLocks = new ConcurrentHashMap<>();
    private final List<ViewLoadedListener> listeners = new CopyOnWriteArrayList<>();

    // ============================================================
    // ESTATÍSTICAS
    // ============================================================

    private final AtomicInteger cacheHits = new AtomicInteger(0);
    private final AtomicInteger cacheMisses = new AtomicInteger(0);
    private final AtomicInteger freshLoads = new AtomicInteger(0);
    private final AtomicInteger dynamicStageCounter = new AtomicInteger(0);

    // ============================================================
    // ESTADO
    // ============================================================

    private Stage primaryStage;

    // ============================================================
    // CONSTRUTOR
    // ============================================================

    public StageManager(ResourceModule resourceModule,
                        DiContainer diContainer,
                        StyleManager styleManager,
                        ViewStateDestroyer viewStateDestroyer,
                        CacheManager cacheManager) {
        this.resourceModule = Objects.requireNonNull(resourceModule);
        this.diContainer = Objects.requireNonNull(diContainer);
        this.styleManager = Objects.requireNonNull(styleManager);
        this.viewStateDestroyer = Objects.requireNonNull(viewStateDestroyer);
        this.cacheManager = Objects.requireNonNull(cacheManager);

        this.fxmlService = new FXMLService(diContainer);
        this.rebindButtonsService = new RebindButtonsService();

        LOGGER.log(Logger.Level.INFO, "StageManager v18.0 inicializado (cache delegado ao CacheManager)");
    }

    // ============================================================
    // SETTERS
    // ============================================================

    public void setPrimaryStage(Stage primaryStage) {
        this.primaryStage = primaryStage;
    }

    // ============================================================
    // LISTENER MANAGEMENT
    // ============================================================

    public void addViewLoadedListener(ViewLoadedListener listener) {
        if (listener != null) listeners.add(listener);
    }

    public void removeViewLoadedListener(ViewLoadedListener listener) {
        if (listener != null) listeners.remove(listener);
    }

    private void notifyViewLoaded(String viewId) {
        if (listeners.isEmpty()) return;
        for (var listener : listeners) {
            try {
                listener.onViewLoaded(viewId);
            } catch (Exception e) {
                LOGGER.log(Logger.Level.ERROR,
                        "Erro ao notificar listener de view carregada: " + viewId, e);
            }
        }
    }

    // ============================================================
    // LOAD VIEW — PONTO ÚNICO DE LEITURA
    // ============================================================

    /**
     * Carrega uma view, decidindo o cache pelo {@link ViewDescriptor#singleton()}.
     *
     * @param viewId ID da view
     * @param <T>    Tipo do controller
     * @return {@link LoadedView} pronto a usar
     */
    @SuppressWarnings("unchecked")
    public <T> LoadedView<T> loadView(String viewId) {
        var lock = viewLocks.computeIfAbsent(viewId, k -> new ReentrantLock());
        lock.lock();
        try {
            ViewDescriptor descriptor = getDescriptor(viewId);
            var cache = cacheManager.views(descriptor.singleton());
            String cacheKind = descriptor.singleton() ? "permanente" : "temporário";

            // 1. CACHE HIT
            ViewCacheEntry cachedEntry = cache.getOrNull(viewId);
            if (cachedEntry != null && cachedEntry.isValid()) {
                cacheHits.incrementAndGet();
                LOGGER.log(Logger.Level.DEBUG,
                        "📦 Cache hit ({0}): {1}", cacheKind, viewId);

                rebindButtonsService.bindFromCache(
                        viewId, cachedEntry.namespace(),
                        cachedEntry.root(), cachedEntry.controller());

                return (LoadedView<T>) cachedEntry.toLoadedView();
            }

            // 2. CACHE MISS — carrega tudo
            cacheMisses.incrementAndGet();
            LOGGER.log(Logger.Level.DEBUG,
                    "📖 Cache miss ({0}): {1}", cacheKind, viewId);

            var loadResult = fxmlService.load(descriptor, (Class<T>) Object.class);

            styleManager.apply(loadResult.root(), descriptor);

            rebindButtonsService.bind(
                    loadResult.namespace(), loadResult.root(), loadResult.controller());

            var loadedView = new LoadedView<>(
                    loadResult.root(),
                    (T) loadResult.controller(),
                    viewId,
                    false,
                    loadResult.viewState()
            );

            cache.put(viewId, ViewCacheEntry.of(
                    viewId,
                    loadResult.root(),
                    loadResult.namespace(),
                    loadResult.controller(),
                    loadResult.viewState()));

            notifyViewLoaded(viewId);

            return loadedView;

        } finally {
            lock.unlock();
        }
    }

    /**
     * Força um carregamento fresco, ignorando qualquer cache.
     *
     * <p><b>Uso restrito:</b> só quando há razão concreta para uma instância
     * independente (ex: modal com estado isolado). Para o fluxo normal,
     * use {@link #loadView(String)}.</p>
     *
     * <p>A instância devolvida <b>não</b> entra em cache. Quem chamou é o dono
     * — se quiser descartá-la, é responsabilidade do chamador.</p>
     *
     * @param viewId ID da view
     * @param reason motivo documentado (aparece nos logs)
     */
    @SuppressWarnings("unchecked")
    public <T> LoadedView<T> loadFreshViewExplicit(String viewId, String reason) {
        freshLoads.incrementAndGet();
        LOGGER.log(Logger.Level.WARNING,
                "🆕 Fresh load EXPLÍCITO: {0} — motivo: {1}", viewId, reason);

        ViewDescriptor descriptor = getDescriptor(viewId);
        var loadResult = fxmlService.load(descriptor, (Class<T>) Object.class);

        styleManager.apply(loadResult.root(), descriptor);
        rebindButtonsService.bind(
                loadResult.namespace(), loadResult.root(), loadResult.controller());

        return new LoadedView<>(
                loadResult.root(),
                (T) loadResult.controller(),
                viewId,
                false,
                loadResult.viewState()
        );
    }

    // ============================================================
    // MÉTODOS PARA HANDLERS (@SwapFxml, @NewScene, etc.)
    // ============================================================

    public Parent loadViewAsParent(String viewId) {
        return loadView(viewId).root();
    }

    public ViewDescriptor swapFxml(String viewId) {
        return getDescriptor(viewId);
    }

    // ============================================================
    // STAGE MANAGEMENT
    // ============================================================

    /**
     * Abre uma view numa nova {@link Stage}.
     *
     * <p><b>Tamanho:</b> respeita {@code descriptor.width()/height()} se forem
     * positivos; caso contrário, o FXML manda ({@code sizeToScene()}).</p>
     *
     * <p><b>Cache:</b> se a view é {@code @RegisterView(singleton = false)},
     * o cache temporário é evictado ao fechar o Stage.</p>
     */
    public Stage openInNewStage(String viewId, String title) {
        var descriptor = getDescriptor(viewId);
        var loadedView = loadView(viewId);

        var stage = new Stage();
        stage.setTitle(title != null ? title : descriptor.title());

        if (descriptor.stageStyle() != null) {
            stage.initStyle(descriptor.stageStyle().toJavaFX());
        }

        double w = descriptor.width();
        double h = descriptor.height();

        Scene scene;
        if (w > 0 && h > 0) {
            scene = new Scene(loadedView.root(), w, h);
        } else {
            scene = new Scene(loadedView.root());
        }
        stage.setScene(scene);

        if (w <= 0 || h <= 0) stage.sizeToScene();

        stage.setResizable(descriptor.resizable());
        stage.setAlwaysOnTop(descriptor.alwaysOnTop());

        if (descriptor.minWidth()  > 0) stage.setMinWidth(descriptor.minWidth());
        if (descriptor.minHeight() > 0) stage.setMinHeight(descriptor.minHeight());
        if (descriptor.maxWidth()  > 0) stage.setMaxWidth(descriptor.maxWidth());
        if (descriptor.maxHeight() > 0) stage.setMaxHeight(descriptor.maxHeight());

        if (descriptor.centered()) stage.centerOnScreen();

        var stageKey = descriptor.viewType() == ViewType.DYNAMIC
                ? viewId + "-" + (dynamicStageCounter.incrementAndGet())
                : viewId;

        openStages.put(stageKey, stage);

        final boolean isTemporary = !descriptor.singleton();
        stage.setOnHidden(e -> {
            openStages.remove(stageKey);
            if (isTemporary) {
                evictTemporary(viewId);
            }
        });

        stage.setMaximized(descriptor.maximized());
        stage.show();

        LOGGER.log(Logger.Level.DEBUG,
                "🪟 Nova Stage aberta: {0} (cache: {1})",
                viewId, descriptor.singleton() ? "permanente" : "temporário");
        return stage;
    }

    public Stage getOpenStage(String viewId) {
        return openStages.get(viewId);
    }

    public void closeStage(String viewId) {
        var stage = openStages.remove(viewId);
        if (stage != null) {
            stage.close();
            LOGGER.log(Logger.Level.DEBUG, "Stage fechada: {0}", viewId);
        }
    }

    public void closeAllStages() {
        openStages.values().forEach(Stage::close);
        openStages.clear();
        LOGGER.log(Logger.Level.DEBUG, "Todas as Stages fechadas");
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    // ============================================================
    // CONTROLLERS (delegado ao CacheManager)
    // ============================================================

    @SuppressWarnings("unchecked")
    public <T> T getActiveController(String viewId) {
        return (T) cacheManager.findController(viewId);
    }

    @SuppressWarnings("unchecked")
    public <T> T findActiveControllerByType(Class<T> type) {
        for (var entry : cacheManager.allViewEntries()) {
            if (type.isInstance(entry.controller())) {
                return (T) entry.controller();
            }
        }
        return null;
    }

    public <T> List<T> findAllActiveControllersByType(Class<T> type) {
        List<T> result = new ArrayList<>();
        for (var entry : cacheManager.allViewEntries()) {
            if (type.isInstance(entry.controller())) {
                result.add((T) entry.controller());
            }
        }
        return result;
    }

    // ============================================================
    // DESCRIPTOR (delegado ao CacheManager)
    // ============================================================

    /**
     * Obtém o {@link ViewDescriptor} de uma view.
     * Usa o {@code DescriptorCache} do {@link CacheManager}.
     */
    public ViewDescriptor getDescriptor(String viewId) {
        ViewDescriptor cached = cacheManager.descriptors().getDescriptor(viewId);
        if (cached != null) return cached;

        var descriptor = resourceModule.requireView(viewId);
        cacheManager.descriptors().putDescriptor(viewId, descriptor);
        return descriptor;
    }

    /**
     * Verifica se a view existe no catálogo.
     * Usa o cache de existência do {@link CacheManager} para evitar consultas
     * repetidas ao {@link ResourceModule}.
     */
    public boolean hasView(String viewId) {
        if (viewId == null || viewId.isBlank()) return false;

        // 1. Descriptor em cache → existe
        if (cacheManager.descriptors().hasDescriptor(viewId)) return true;

        // 2. Resultado de existência em cache
        Boolean cached = cacheManager.descriptors().getExistence(viewId);
        if (cached != null) return cached;

        // 3. Pergunta ao ResourceModule
        boolean exists = resourceModule.exists(viewId);

        // 4. Cache
        if (exists) cacheManager.descriptors().markExists(viewId);
        else        cacheManager.descriptors().markMissing(viewId);

        return exists;
    }

    // ============================================================
    // CACHE MANAGEMENT (delegado ao CacheManager)
    // ============================================================

    public boolean isViewCached(String viewId) {
        return cacheManager.findEntry(viewId) != null;
    }

    public int getCacheSize() {
        return cacheManager.permanentViews().size()
                + cacheManager.temporaryViews().size();
    }

    public int getPermanentCacheSize() { return cacheManager.permanentViews().size(); }
    public int getTemporaryCacheSize() { return cacheManager.temporaryViews().size(); }

    public int getCacheHits()   { return cacheHits.get(); }
    public int getCacheMisses() { return cacheMisses.get(); }
    public int getFreshLoads()  { return freshLoads.get(); }

    public double getHitRate() {
        var total = cacheHits.get() + cacheMisses.get();
        return total > 0 ? (cacheHits.get() * 100.0) / total : 0.0;
    }

    /**
     * Remove uma view de AMBOS os caches e destrói o controller.
     */
    public void evictView(String viewId) {
        var entry = cacheManager.evictAndReturn(viewId);
        if (entry != null && entry.controller() != null) {
            diContainer.destroyInstance(entry.controller());
        }
        openStages.remove(viewId);
        viewLocks.remove(viewId);
        LOGGER.log(Logger.Level.DEBUG, "🗑️ View removida: {0}", viewId);
    }

    /**
     * Remove uma view APENAS do cache temporário.
     * Chamado pelo {@link com.ossobo.winterfx.view.floatingwindow.StageForFloatingWindow}
     * ao fechar janelas de views {@code @RegisterView(singleton = false)}.
     */
    public void evictTemporary(String viewId) {
        var entry = cacheManager.temporaryViews().evict(viewId);
        if (entry != null && entry.controller() != null) {
            diContainer.destroyInstance(entry.controller());
        }
        LOGGER.log(Logger.Level.DEBUG, "🗑️ View temporária removida: {0}", viewId);
    }

    /**
     * Limpa tudo.
     */
    public void clearCache() {
        cacheManager.clear();
        openStages.clear();
        viewLocks.clear();
        listeners.clear();
        cacheHits.set(0);
        cacheMisses.set(0);
        freshLoads.set(0);
        LOGGER.log(Logger.Level.DEBUG, "🧹 Cache limpo");
    }

    // ============================================================
    // GETTER (para injeção/diagnóstico)
    // ============================================================

    public CacheManager getCacheManager() {
        return cacheManager;
    }

    // ============================================================
    // DIAGNÓSTICO
    // ============================================================

    public void printStats() {
        LOGGER.log(Logger.Level.INFO, "=== STAGE MANAGER STATS ===");
        cacheManager.printStats();
        LOGGER.log(Logger.Level.INFO, "Stages abertos: {0}", openStages.size());
        LOGGER.log(Logger.Level.INFO, "Cache Hits: {0}", cacheHits.get());
        LOGGER.log(Logger.Level.INFO, "Cache Misses: {0}", cacheMisses.get());
        LOGGER.log(Logger.Level.INFO, "Fresh Loads: {0}", freshLoads.get());
        LOGGER.log(Logger.Level.INFO, "Hit Rate: {0}%", String.format("%.2f", getHitRate()));
        LOGGER.log(Logger.Level.INFO, "========================================");
    }
}