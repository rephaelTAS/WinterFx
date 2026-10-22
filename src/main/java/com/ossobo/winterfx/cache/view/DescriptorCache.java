// DescriptorCache.java v1.0 - 2026-10-22
package com.ossobo.winterfx.cache.view;

import com.ossobo.winterfx.cache.CacheStore;
import com.ossobo.winterfx.resources.descriptor.ViewDescriptor;

/**
 * 📋 DescriptorCache v1.0 — Cache de metadados e existência de views.
 *
 * <p><b>Dois domínios independentes:</b></p>
 * <ul>
 *   <li>{@code descriptors} — {@link ViewDescriptor} por viewId.
 *       Carregado uma vez, reutilizado para sempre.</li>
 *   <li>{@code existence} — cache positivo e negativo de
 *       {@code resourceModule.exists(viewId)}. Evita consultas repetidas
 *       ao {@code ResourceModule} para o mesmo id inválido.</li>
 * </ul>
 */
public final class DescriptorCache {

    private final CacheStore<ViewDescriptor> descriptors;
    private final CacheStore<Boolean> existence;

    public DescriptorCache() {
        this.descriptors = new CacheStore<>("descriptors");
        this.existence   = new CacheStore<>("existence");
    }

    // ============================================================
    // DESCRIPTORS
    // ============================================================

    public void putDescriptor(String viewId, ViewDescriptor descriptor) {
        descriptors.put(viewId, descriptor);
    }

    public ViewDescriptor getDescriptor(String viewId) {
        return descriptors.getOrNull(viewId);
    }

    public boolean hasDescriptor(String viewId) {
        return descriptors.contains(viewId);
    }

    public ViewDescriptor evictDescriptor(String viewId) {
        return descriptors.evict(viewId);
    }

    public int descriptorCount() {
        return descriptors.size();
    }

    // ============================================================
    // EXISTÊNCIA
    // ============================================================

    /**
     * Marca um viewId como existente (cache positivo).
     */
    public void markExists(String viewId) {
        existence.put(viewId, Boolean.TRUE);
    }

    /**
     * Marca um viewId como inexistente (cache negativo).
     * Consultas futuras com o mesmo id respondem {@code false} sem
     * tocar no {@code ResourceModule}.
     */
    public void markMissing(String viewId) {
        existence.put(viewId, Boolean.FALSE);
    }

    /**
     * Consulta o resultado já cacheado de "existe?".
     *
     * @return {@link Boolean#TRUE} se existe, {@link Boolean#FALSE} se
     *         não existe, {@code null} se ainda não foi verificado.
     */
    public Boolean getExistence(String viewId) {
        return existence.getOrNull(viewId);
    }

    public void evictExistence(String viewId) {
        existence.evict(viewId);
    }

    public int existenceCount() {
        return existence.size();
    }

    // ============================================================
    // LIMPEZA
    // ============================================================

    public void evict(String viewId) {
        evictDescriptor(viewId);
        evictExistence(viewId);
    }

    public void clear() {
        descriptors.clear();
        existence.clear();
    }
}