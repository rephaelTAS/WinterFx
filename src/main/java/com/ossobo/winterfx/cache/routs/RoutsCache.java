// RoutsCache.java v2.0 - 2026-10-22
package com.ossobo.winterfx.cache.routs;

import com.ossobo.winterfx.cache.CacheStats;
import com.ossobo.winterfx.cache.CacheStore;

import java.util.Optional;

/**
 * 🛣️ RoutsCache v2.0 — Cache de resolução prefixo → view associada.
 *
 * <p><b>Chave:</b> prefixo de rota (primeiro segmento antes de {@code /}).
 * Ex: {@code "main/setUsuario"} → chave {@code "main"}.</p>
 *
 * <p><b>Pergunta cacheada:</b> "este prefixo pertence a um controller com
 * {@code @RegisterView}?". O resultado é um {@link RouteViewInfo}.</p>
 *
 * <p><b>Três estados possíveis:</b></p>
 * <ul>
 *   <li>Entrada com {@code hasFxml == true} — o prefixo tem view.</li>
 *   <li>Entrada com {@code hasFxml == false} — o prefixo não tem view.</li>
 *   <li>Sem entrada — ainda não foi resolvido.</li>
 * </ul>
 *
 * <p><b>População:</b> o {@code ApiDispatcher} pré-popula o cache no boot,
 * uma vez por classe com {@code @RequestMapping}. Em runtime, é lookup O(1).</p>
 *
 * <p><b>Não confundir com {@link com.ossobo.winterfx.cache.view.ViewCache}:</b>
 * aquele guarda views <i>carregadas</i>. Este guarda a <i>resolução</i>
 * prefixo→view.</p>
 *
 * @version 2.0 (22/10/2026)
 */
public final class RoutsCache extends CacheStore<RouteViewInfo> {

    public RoutsCache() {
        super("routes");
    }

    // ============================================================
    // ESCRITA
    // ============================================================

    /**
     * Registra que o prefixo tem uma view associada.
     *
     * @param prefix    prefixo de rota (ex: {@code "main"}).
     * @param viewId    ID da view associada (não vazio).
     * @param singleton valor de {@code @RegisterView.singleton()}.
     */
    public void markHasView(String prefix, String viewId, boolean singleton) {
        put(prefix, RouteViewInfo.hasView(viewId, singleton));
    }

    /**
     * Registra que o prefixo não tem view associada.
     *
     * @param prefix prefixo de rota.
     */
    public void markNoView(String prefix) {
        put(prefix, RouteViewInfo.noView());
    }

    // ============================================================
    // LEITURA
    // ============================================================

    /**
     * Consulta o resultado cacheado para o prefixo.
     *
     * @return o {@link RouteViewInfo}, ou {@link Optional#empty()} se o
     *         prefixo ainda não foi resolvido.
     */
    public Optional<RouteViewInfo> resolve(String prefix) {
        return get(prefix);
    }

    /**
     * Retorna o {@code viewId} associado ao prefixo.
     *
     * @return o viewId se o prefixo tem view; {@code null} caso contrário.
     */
    public String getViewId(String prefix) {
        var info = getOrNull(prefix);
        return info != null && info.isHasView() ? info.viewId() : null;
    }

    /**
     * Verifica se o prefixo já foi resolvido.
     */
    public boolean isResolved(String prefix) {
        return contains(prefix);
    }

    /**
     * Verifica se o prefixo tem view associada.
     * Retorna {@code false} também quando o prefixo ainda não foi resolvido.
     */
    public boolean hasView(String prefix) {
        var info = getOrNull(prefix);
        return info != null && info.isHasView();
    }

    /**
     * Verifica se a view associada ao prefixo é singleton.
     * Retorna {@code false} quando o prefixo não tem view ou não está resolvido.
     */
    public boolean isSingleton(String prefix) {
        var info = getOrNull(prefix);
        return info != null && info.isHasView() && info.singleton();
    }

    // ============================================================
    // ESTATÍSTICAS
    // ============================================================

    public CacheStats getStats() {
        return CacheStats.simple(name(), size());
    }
}