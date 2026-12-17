// CacheStats.java v1.0 - 2026-10-22
package com.ossobo.winterfx.cache;

/**
 * 📊 CacheStats v1.0 — Estatísticas comuns de um cache.
 *
 * <p>Substitui os records internos espalhados pelos caches antigos.
 * Cada especialista expõe o seu {@code getStats()} que devolve esta
 * estrutura (ou um record que a estende, se precisar de mais campos).</p>
 */
public record CacheStats(
        String name,
        int size,
        int maxSize,
        long hits,
        long misses,
        long evictions,
        double hitRatio
) {
    public static CacheStats empty(String name) {
        return new CacheStats(name, 0, 0, 0, 0, 0, 0.0);
    }

    public static CacheStats simple(String name, int size) {
        return new CacheStats(name, size, Integer.MAX_VALUE, 0, 0, 0, 0.0);
    }

    @Override
    public String toString() {
        if (maxSize == Integer.MAX_VALUE) {
            return String.format("[%s] size=%d", name, size);
        }
        return String.format(
                "[%s] size=%d/%d hits=%d misses=%d evictions=%d ratio=%.1f%%",
                name, size, maxSize, hits, misses, evictions, hitRatio * 100);
    }
}