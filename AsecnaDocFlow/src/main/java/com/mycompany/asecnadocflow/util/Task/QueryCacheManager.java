/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.util.Task;

/**
 *
 * @author Ivan Elric
 */



import com.mycompany.asecnadocflow.util.Task.TaskExecutorManager;
import java.lang.ref.SoftReference;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class QueryCacheManager {

    private static final int MAX_ENTREES = 64;
    private static final long TTL_DEFAUT_MS = 30_000L;

    private record CacheEntry(SoftReference<Object> valeur, long expireAtMs) {
        boolean estValide() {
            return System.currentTimeMillis() <= expireAtMs && valeur.get() != null;
        }
    }

    private static final Map<String, CacheEntry> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> eldest) {
                    return size() > MAX_ENTREES;
                }
            }
    );

    private QueryCacheManager() {}

    public static <T> T getOrLoad(String cle, Supplier<T> loader) {
        return getOrLoad(cle, TTL_DEFAUT_MS, loader);
    }

    @SuppressWarnings("unchecked")
    public static <T> T getOrLoad(String cle, long ttlMs, Supplier<T> loader) {
        CacheEntry existante = CACHE.get(cle);
        if (existante != null && existante.estValide()) {
            Object val = existante.valeur().get();
            if (val != null) {
                return (T) val;
            }
        }

        T calcule = loader.get();
        if (calcule != null) {
            CACHE.put(cle, new CacheEntry(new SoftReference<>(calcule), System.currentTimeMillis() + ttlMs));
        }
        return calcule;
    }

    @SuppressWarnings("unchecked")
    public static <T> CompletableFuture<T> getOrLoadAsync(String cle, long ttlMs, Supplier<T> loader) {
        CacheEntry existante = CACHE.get(cle);
        if (existante != null && existante.estValide()) {
            Object val = existante.valeur().get();
            if (val != null) {
                return CompletableFuture.completedFuture((T) val);
            }
        }
        return TaskExecutorManager.executerAsync(() -> getOrLoad(cle, ttlMs, loader));
    }

    public static void invaliderTout() {
        CACHE.clear();
    }

    public static void invaliderPrefixe(String prefixe) {
        synchronized (CACHE) {
            CACHE.keySet().removeIf(k -> k.startsWith(prefixe));
        }
    }
}
