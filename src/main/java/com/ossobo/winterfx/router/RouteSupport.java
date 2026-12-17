// RouteSupport.java v3.0 - 2026-10-22
package com.ossobo.winterfx.router;

import com.ossobo.winterfx.bootstrap.WinterApplication;
import com.ossobo.winterfx.cache.routs.RouteViewInfo;
import com.ossobo.winterfx.view.StageManager;

import javafx.application.Platform;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * 🛠️ RouteSupport v3.0 — Garante que a view de uma rota está carregada
 * antes do handler tocar em componentes {@code @FXML}.
 *
 * <p><b>Responsabilidades:</b></p>
 * <ul>
 *   <li>Extrair o prefixo da rota ({@code "main/setUsuario"} → {@code "main"}).</li>
 *   <li>Resolver o prefixo via {@code RoutsCache}.</li>
 *   <li>Se o prefixo não estiver resolvido, consultar o {@code StageManager}
 *       e registar o resultado no cache.</li>
 *   <li>Carregar a view (sem mostrar) antes do handler correr.</li>
 * </ul>
 *
 * <p><b>Único ponto</b> que conhece o {@code RoutsCache} e o {@code StageManager}.
 * O {@code ApiDispatcher} permanece ignorante.</p>
 *
 * @version 3.0 (22/10/2026)
 */
public final class RouteSupport {

    private static final Logger LOGGER = System.getLogger(RouteSupport.class.getName());

    private RouteSupport() {}

    // ============================================================
    // API PRINCIPAL
    // ============================================================

    /**
     * Garante que a view associada à rota está carregada.
     *
     * <p>Se o prefixo não estiver no {@code RoutsCache}, resolve agora via
     * {@code StageManager.hasView(...)} e regista o resultado.</p>
     *
     * @param rota rota canónica (ex: {@code "main/setUsuario"}).
     */
    public static void ensureReadyFor(String rota) {
        Objects.requireNonNull(rota, "rota não pode ser null");

        String prefix = extractPrefix(rota);
        if (prefix == null) return;

        var info = resolveOrRegister(prefix);
        if (!info.isHasView()) return;

        ensureViewLoaded(info.viewId());
    }

    /**
     * Verifica se a view associada à rota está carregada.
     * Não carrega nem regista nada.
     */
    public static boolean isReadyFor(String rota) {
        if (rota == null) return false;

        String prefix = extractPrefix(rota);
        if (prefix == null) return false;

        var info = WinterApplication.getInstance()
                .getCacheManager()
                .routes()
                .resolve(prefix)
                .orElse(null);

        if (info == null || !info.isHasView()) return true; // sem view → "pronta"

        return WinterApplication.getInstance()
                .getStageManager()
                .getActiveController(info.viewId()) != null;
    }

    /**
     * Carrega a view pelo {@code viewId}, garantindo que corre na FX Thread.
     */
    public static void ensureViewLoaded(String viewId) {
        Objects.requireNonNull(viewId, "viewId não pode ser null");

        StageManager sm = WinterApplication.getInstance().getStageManager();

        if (sm.getActiveController(viewId) != null) return;

        LOGGER.log(Level.DEBUG,
                "Carregando view '{0}' antes da rota/evento", viewId);

        if (!Platform.isFxApplicationThread()) {
            var future = new CompletableFuture<Void>();
            Platform.runLater(() -> {
                try { sm.loadView(viewId); future.complete(null); }
                catch (Throwable t) { future.completeExceptionally(t); }
            });
            future.join();
            return;
        }

        sm.loadView(viewId);
    }

    // ============================================================
    // RESOLUÇÃO E REGISTO
    // ============================================================

    /**
     * Resolve o prefixo: consulta o cache; se não estiver resolvido,
     * pergunta ao {@code StageManager} e regista o resultado.
     */
    private static RouteViewInfo resolveOrRegister(String prefix) {
        var cache = WinterApplication.getInstance().getCacheManager().routes();

        // 1. Cache hit
        var cached = cache.resolve(prefix);
        if (cached.isPresent()) return cached.get();

        // 2. Cache miss → pergunta ao StageManager
        StageManager sm = WinterApplication.getInstance().getStageManager();
        boolean hasView = sm.hasView(prefix);

        RouteViewInfo info;
        if (hasView) {
            boolean singleton = sm.getDescriptor(prefix).singleton();
            info = RouteViewInfo.hasView(prefix, singleton);
            cache.markHasView(prefix, prefix, singleton);
            LOGGER.log(Level.DEBUG,
                    "RoutsCache MISS → registado HAS_VIEW: {0} → {0} (singleton={1})",
                    prefix, singleton);
        } else {
            info = RouteViewInfo.noView();
            cache.markNoView(prefix);
            LOGGER.log(Level.DEBUG,
                    "RoutsCache MISS → registado NO_VIEW: {0}", prefix);
        }

        return info;
    }

    // ============================================================
    // HELPERS
    // ============================================================

    /**
     * Extrai o prefixo da rota: {@code "main/setUsuario"} → {@code "main"}.
     * Retorna {@code null} se a rota estiver vazia.
     */
    private static String extractPrefix(String rota) {
        var canonical = rota.startsWith("/") ? rota.substring(1) : rota;
        if (canonical.isEmpty()) return null;

        int slash = canonical.indexOf('/');
        return slash > 0 ? canonical.substring(0, slash) : canonical;
    }
}