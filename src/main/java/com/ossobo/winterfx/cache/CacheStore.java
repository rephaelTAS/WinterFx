// CacheStore.java v1.0 - 2026-10-22
package com.ossobo.winterfx.cache;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 🗄️ CacheStore&lt;T&gt; v1.0 — Base genérica para caches tipados.
 *
 * <p><b>Contrato mínimo:</b> put / get / contains / evict / clear / size.
 * Cada especialista acrescenta a sua política em cima desta base (LRU,
 * cache negativo, viewState destruction, etc.).</p>
 *
 * <p><b>Thread-safety:</b> {@link ConcurrentHashMap}. Políticas de
 * concorrência mais finas são responsabilidade do especialista.</p>
 *
 * @param <T> tipo do valor guardado.
 * @version 1.0 (22/10/2026)
 */
public class CacheStore<T> {

    private static final Logger LOGGER = System.getLogger(CacheStore.class.getName());

    private final Map<String, T> store = new ConcurrentHashMap<>();
    private final String name;

    public CacheStore(String name) {
        this.name = Objects.requireNonNull(name, "name não pode ser null");
    }

    // ============================================================
    // API BÁSICA
    // ============================================================

    public void put(String key, T value) {
        if (key == null || value == null) return;
        store.put(key, value);
        LOGGER.log(Level.TRACE, "[{0}] put: {1}", name, key);
    }

    public Optional<T> get(String key) {
        if (key == null) return Optional.empty();
        return Optional.ofNullable(store.get(key));
    }

    public T getOrNull(String key) {
        if (key == null) return null;
        return store.get(key);
    }

    public boolean contains(String key) {
        return key != null && store.containsKey(key);
    }

    public T evict(String key) {
        if (key == null) return null;
        T removed = store.remove(key);
        if (removed != null) {
            LOGGER.log(Level.TRACE, "[{0}] evict: {1}", name, key);
        }
        return removed;
    }

    /**
     * Computa e guarda atomicamente. Se o loader retornar {@code null},
     * nada é armazenado e a chamada retorna {@code null}.
     */
    public T getOrCompute(String key, Function<String, T> loader) {
        if (key == null || loader == null) return null;
        return store.computeIfAbsent(key, k -> {
            T value = loader.apply(k);
            return value;
        });
    }

    public void clear() {
        int size = store.size();
        store.clear();
        LOGGER.log(Level.TRACE, "[{0}] clear ({1} entradas)", name, size);
    }

    // ============================================================
    // CONSULTA
    // ============================================================

    public int size() {
        return store.size();
    }

    public boolean isEmpty() {
        return store.isEmpty();
    }

    public String name() {
        return name;
    }

    // ============================================================
    // ACESSO PROTEGIDO
    // ============================================================

    /**
     * Expõe o mapa interno para especialistas que precisam de lógica
     * mais fina (LRU, iteração, etc.).
     *
     * <p><b>Não usar fora do pacote</b> {@code com.com.ossobo.winterfx.cache.*}.</p>
     */
    protected Map<String, T> rawStore() {
        return store;
    }
}