// ViewCache.java v1.0 - 2026-10-22
package com.ossobo.winterfx.cache.view;

import com.ossobo.winterfx.cache.CacheStats;
import com.ossobo.winterfx.cache.CacheStore;
import com.ossobo.winterfx.view.lifecycle.ViewStateDestroyer;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;

/**
 * 🖼️ ViewCache v1.0 — Cache de views carregadas (uma instância por viewId).
 *
 * <p><b>Responsabilidade:</b> guardar {@link ViewCacheEntry} e destruir
 * o {@code viewState} ao evictar. Cada instância representa um tipo
 * ({@link CacheKind}): permanente ou temporário.</p>
 *
 * <p>Usa {@link CacheStore} como base — a política de "quando evictar"
 * é do {@code StageManager}, que chama {@code evict} ou {@code evictTemporary}.</p>
 */
public final class ViewCache extends CacheStore<ViewCacheEntry> {

    private static final Logger LOGGER = System.getLogger(ViewCache.class.getName());

    private final ViewStateDestroyer destroyer;
    private final CacheKind kind;

    public ViewCache(CacheKind kind, ViewStateDestroyer destroyer) {
        super("view-" + kind.label());
        this.kind = kind;
        this.destroyer = destroyer;
    }

    /**
     * Remove do cache e destrói o {@code viewState}.
     */
    @Override
    public ViewCacheEntry evict(String viewId) {
        var entry = super.evict(viewId);
        if (entry != null && entry.viewState() != null) {
            try {
                entry.viewState().destroy();
            } catch (Exception e) {
                LOGGER.log(Level.WARNING,
                        "Erro ao destruir viewState: " + viewId, e);
            }
        }
        return entry;
    }

    /**
     * Limpa o cache e destrói todos os {@code viewState}.
     */
    @Override
    public void clear() {
        for (var entry : rawStore().values()) {
            if (entry.viewState() != null) {
                try {
                    entry.viewState().destroy();
                } catch (Exception ignored) {}
            }
        }
        super.clear();
    }

    public CacheKind kind() {
        return kind;
    }

    /**
     * Retorna cópia imutável de todas as entradas (diagnóstico/iteração).
     */
    public java.util.List<ViewCacheEntry> allEntries() {
        return java.util.List.copyOf(rawStore().values());
    }

    public CacheStats getStats() {
        return CacheStats.simple(name(), size());
    }
}