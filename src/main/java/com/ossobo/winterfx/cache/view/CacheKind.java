// CacheKind.java v1.0 - 2026-10-22
package com.ossobo.winterfx.cache.view;

/**
 * 🏷️ CacheKind v1.0 — Tipo de cache de views.
 *
 * <ul>
 *   <li>{@code PERMANENT} — views {@code @RegisterView(singleton = true)}.
 *       Carregadas uma vez, reutilizadas para sempre.</li>
 *   <li>{@code TEMPORARY} — views {@code @RegisterView(singleton = false)}.
 *       Carregadas por "sessão de uso", evictadas no fecho da janela.</li>
 * </ul>
 */
public enum CacheKind {
    PERMANENT,
    TEMPORARY;

    public String label() {
        return this == PERMANENT ? "permanente" : "temporário";
    }
}