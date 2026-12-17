// RouteViewInfo.java v2.0 - 2026-10-22
package com.ossobo.winterfx.cache.routs;

import java.util.Objects;

/**
 * 📋 RouteViewInfo v2.0 — Resultado da resolução de um prefixo de rota.
 *
 * <p>Record imutável que guarda a resposta a "este prefixo tem view associada?".</p>
 *
 * <p><b>Invariantes:</b></p>
 * <ul>
 *   <li>{@code hasFxml == true}  → {@code viewId} obrigatório e não vazio.</li>
 *   <li>{@code hasFxml == false} → {@code viewId} obrigatoriamente {@code null}
 *       e {@code singleton == false}.</li>
 * </ul>
 *
 * @param viewId    ID da view quando {@code hasFxml == true}; {@code null} caso contrário.
 * @param hasFxml   {@code true} se o prefixo tem view FXML associada.
 * @param singleton valor do {@code @RegisterView.singleton()}; só relevante quando
 *                  {@code hasFxml == true}.
 * @version 2.0 (22/10/2026)
 */
public record RouteViewInfo(
        String viewId,
        boolean hasFxml,
        boolean singleton
) {

    public RouteViewInfo {
        if (hasFxml) {
            if (viewId == null || viewId.isBlank()) {
                throw new IllegalArgumentException("hasFxml=true exige viewId não vazio");
            }
        } else {
            if (viewId != null) {
                throw new IllegalArgumentException("hasFxml=false não admite viewId");
            }
            if (singleton) {
                throw new IllegalArgumentException("hasFxml=false não admite singleton=true");
            }
        }
    }

    // ============================================================
    // FÁBRICAS
    // ============================================================

    public static RouteViewInfo hasView(String viewId, boolean singleton) {
        return new RouteViewInfo(viewId, true, singleton);
    }

    public static RouteViewInfo noView() {
        return new RouteViewInfo(null, false, false);
    }

    // ============================================================
    // CONSULTA
    // ============================================================

    public boolean isHasView() { return hasFxml; }
    public boolean isNoView()  { return !hasFxml; }

    @Override
    public String toString() {
        return hasFxml
                ? "RouteViewInfo[HAS_VIEW, viewId='" + viewId + "', singleton=" + singleton + "]"
                : "RouteViewInfo[NO_VIEW]";
    }
}