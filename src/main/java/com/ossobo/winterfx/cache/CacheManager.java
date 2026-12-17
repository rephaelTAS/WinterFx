// CacheManager.java v4.1 - 2026-10-22
// Mantido com cache existente por compatibilidade
package com.ossobo.winterfx.cache;

import com.ossobo.winterfx.cache.routs.RoutsCache;
import com.ossobo.winterfx.cache.view.CacheKind;
import com.ossobo.winterfx.cache.view.DescriptorCache;
import com.ossobo.winterfx.cache.view.ViewCache;
import com.ossobo.winterfx.cache.view.ViewCacheEntry;
import com.ossobo.winterfx.view.lifecycle.ViewStateDestroyer;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.List;

/**
 * 💾 CacheManager v4.1 — Fachada central de cache do WinterFX.
 *
 * <p><b>Único ponto de acesso</b> que o resto do framework conhece. Delega para especialistas por domínio:</p>
 * <ul>
 *   <li>{@link ViewCache} (permanente e temporário) — views carregadas</li>
 *   <li>{@link DescriptorCache} — metadados + existência de views</li>
 *   <li>{@link RoutsCache} — resolução rota → view associada</li>
 * </ul>
 *
 * <p><b>Princípio:</b> o {@code CacheManager} não decide política — delega no especialista. Cada especialista decide quando e como evictar.</p>
 *
 * <p><b>Fase 1:</b> views, descriptors e rotas. Imagens e recursos entram
 * numa iteração seguinte.</p>
 *
 * @version 4.1 (22/10/2026) — Fase 1 completa (views + descriptors + routes)
 */
public final class CacheManager {

    private static final Logger LOGGER = System.getLogger(CacheManager.class.getName());

    private final ViewCache permanentViews;
    private final ViewCache temporaryViews;
    private final DescriptorCache descriptors;
    private final RoutsCache routes;

    public CacheManager(ViewStateDestroyer destroyer) {
        this.permanentViews = new ViewCache(CacheKind.PERMANENT, destroyer);
        this.temporaryViews = new ViewCache(CacheKind.TEMPORARY, destroyer);
        this.descriptors    = new DescriptorCache();
        this.routes         = new RoutsCache();
    }

    // ============================================================
    // VIEWS
    // ============================================================

    /**
     * Retorna o cache correto para o tipo de view.
     *
     * @param singleton {@code true} → permanente; {@code false} → temporário.
     */
    public ViewCache views(boolean singleton) {
        return singleton ? permanentViews : temporaryViews;
    }

    public ViewCache permanentViews() { return permanentViews; }
    public ViewCache temporaryViews() { return temporaryViews; }

    /**
     * Procura o controller de uma view em ambos os caches.
     *
     * @return o controller, ou {@code null} se a view não estiver carregada.
     */
    public Object findController(String viewId) {
        var entry = permanentViews.getOrNull(viewId);
        if (entry == null) entry = temporaryViews.getOrNull(viewId);
        return entry != null ? entry.controller() : null;
    }

    /**
     * Procura a {@link ViewCacheEntry} em ambos os caches.
     */
    public ViewCacheEntry findEntry(String viewId) {
        var entry = permanentViews.getOrNull(viewId);
        if (entry == null) entry = temporaryViews.getOrNull(viewId);
        return entry;
    }

    /**
     * Retorna todas as {@link ViewCacheEntry} dos dois caches.
     * Usado pelo {@code StageManager} para buscas por tipo de controller.
     */
    public List<ViewCacheEntry> allViewEntries() {
        List<ViewCacheEntry> list = new ArrayList<>();
        list.addAll(permanentViews.allEntries());
        list.addAll(temporaryViews.allEntries());
        return List.copyOf(list);
    }

    // ============================================================
    // DESCRIPTORS
    // ============================================================

    public DescriptorCache descriptors() { return descriptors; }

    // ============================================================
    // ROUTES
    // ============================================================

    public RoutsCache routes() { return routes; }

    // ============================================================
    // OPERAÇÕES GLOBAIS
    // ============================================================

    /**
     * Evicta um viewId de TUDO (views carregadas, descriptor, existência)
     * e devolve a {@link ViewCacheEntry} removida — para que o chamador
     * possa destruir o controller via DI.
     *
     * <p><b>Não toca no {@link RoutsCache}</b> — a resolução rota→view não
     * muda quando uma view é evictada.</p>
     */
    public ViewCacheEntry evictAndReturn(String viewId) {
        var permEntry = permanentViews.evict(viewId);
        var tempEntry = temporaryViews.evict(viewId);
        descriptors.evict(viewId);
        LOGGER.log(Level.DEBUG, "🗑️ Cache evicted: {0}", viewId);
        return permEntry != null ? permEntry : tempEntry;
    }

    /**
     * Evicta só do cache temporário. Chamado no {@code setOnHidden} de
     * views {@code @RegisterView(singleton = false)}.
     */
    public void evictTemporary(String viewId) {
        temporaryViews.evict(viewId);
        LOGGER.log(Level.DEBUG, "🗑️ Cache temporário evicted: {0}", viewId);
    }

    /**
     * Invalida a resolução de uma rota específica.
     * Útil se uma classe for re-registada dinamicamente.
     */
    public void invalidateRoute(String rota) {
        routes.evict(rota);
        LOGGER.log(Level.DEBUG, "🗑️ Rota invalidada: {0}", rota);
    }

    public void clear() {
        permanentViews.clear();
        temporaryViews.clear();
        descriptors.clear();
        routes.clear();
        LOGGER.log(Level.DEBUG, "🧹 Cache limpo");
    }

    public boolean isEmpty() {
        return permanentViews.isEmpty()
                && temporaryViews.isEmpty()
                && descriptors.descriptorCount() == 0
                && routes.isEmpty();
    }

    // ============================================================
    // ESTATÍSTICAS
    // ============================================================

    public List<CacheStats> getAllStats() {
        List<CacheStats> list = new ArrayList<>();
        list.add(permanentViews.getStats());
        list.add(temporaryViews.getStats());
        list.add(CacheStats.simple("descriptors", descriptors.descriptorCount()));
        list.add(CacheStats.simple("existence", descriptors.existenceCount()));
        list.add(routes.getStats());
        return list;
    }

    public void printStats() {
        LOGGER.log(Level.INFO, "=== CACHE MANAGER STATS ===");
        for (var stat : getAllStats()) {
            LOGGER.log(Level.INFO, "  {0}", stat);
        }
        LOGGER.log(Level.INFO, "===========================");
    }
}