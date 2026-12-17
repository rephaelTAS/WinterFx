# Sistema de Cache Centralizado - WinterFx v5.0

**Data:** 11/12/2026

## Visão Geral

O WinterFx agora possui um sistema de cache centralizado que permite armazenar e recuperar dados de forma eficiente, com políticas de expiração e métricas unificadas.

## Arquitetura

### Componentes Principais

```
ModuleCacheRegistry
    │
    └── CentralCache (um por módulo)
            │
            └── CacheStore (ConcurrentHashMap)
```

### Componentes Criados

1. **CentralCache** - O núcleo do cache centralizado
2. **ModuleCacheRegistry** - Gerencia caches por módulo
3. **UnifiedCache** - Bridge para migração gradual
4. **CacheEntry** - Entrada de cache com metadados
5. **CacheMetadata** - Metadados de tempo e políticas
6. **CachePolicy** - Políticas de expiração
7. **CacheStats** - Estatísticas de uso

## Padrões de Chaves

```
Views:
  - view:permanent:{id}     - Views singleton
  - view:temporary:{id}      - Views transientes

Descriptors:
  - descriptor:{id}          - Metadados das views

Routes:
  - route:{HTTP_METHOD}:{path} - Mapeamento de rotas

Images:
  - image:{id}               - Imagens carregadas

Existence:
  - existence:{id}           - Marcações de existência
```

## Uso

### Criar/OBter um Cache

```java
// Criar ou obter cache para um módulo
CentralCache cache = ModuleCacheRegistry.getOrCreate("views");

// Ou usar UnifiedCache para operações específicas
UnifiedCache unified = new UnifiedCache("views");
```

### Operações Básicas

```java
// Armazenar
cache.put("chave", valor);

// Obter com cálculo lazy
T valor = cache.getOrCompute("chave", k -> carregarValor());

// Verificar existência
if (cache.contains("chave")) { ... }

// Remover
cache.evict("chave");
```

### Trabalhar com Views

```java
UnifiedCache cache = new UnifiedCache("views");

// Armazenar view
cache.putView("dashboard", viewNode, true);  // singleton

// Obter view
Parent view = cache.getView("dashboard", Parent.class, true);

// Verificar existência
boolean hasView = cache.exists("dashboard");
```

### Trabalhar com Rotas

```java
UnifiedCache cache = new UnifiedCache("routes");

// Armazenar rota
cache.putRoute("GET", "/api/usuarios", routeObject);

// Obter rota
var route = cache.getRoute("GET", "/api/usuarios", RouteInfo.class);
```

## Políticas de Cache

```java
public enum CachePolicy {
    PERMANENT,  // Nunca expira
    TEMPORARY,  // Pode ser removido manualmente
    TTL,        // Expira após TTL
    WEAK,       // Referência fraca (GC)
    DEFAULT     // Comportamento padrão
}
```

## Métricas

```java
CacheStats stats = cache.getStats();
System.out.println(stats);
// Saída: CacheStats[module=views, entries=10, hits=85, misses=15, hitRate=85.00%]
```

## Estatísticas Globais

```java
List<CacheStats> allStats = ModuleCacheRegistry.getAllStats();
allStats.forEach(System.out::println);
```

## Controle de Expiração

```java
CentralCache cache = new CentralCache("meuModulo");

// Obter ou computar com TTL
T valor = cache.getOrCompute("chave", k -> carregar());

// Forçar limpeza de entradas expiradas
long removidos = cache.evictExpired();
```

## Migração de Código Antigo

### Antes (CacheManager antigo)

```java
ViewCache cache = cacheManager.permanentViews();
ViewCacheEntry entry = cache.getOrNull(viewId);
```

### Depois (Centralizado)

```java
CentralCache cache = cacheManager.views(true);
CentralCacheEntry entry = cache.getOrNull("view:permanent:" + viewId);
```

### Usando UnifiedCache (Mais simples)

```java
UnifiedCache cache = new UnifiedCache("views");
Parent view = cache.getView(viewId, Parent.class, true);
```

## Benefícios

1. **Memória unificada** - Controle total sobre consumo
2. **Métricas globais** - Visibilidade completa do cache
3. **Políticas configuráveis** - TTL, referências fracas, etc.
4. **Expiração automática** - Entradas expiradas são removidas automaticamente
5. **Thread-safe** - Uso de ConcurrentHashMap
6. **Compatibilidade** - Código antigo continua funcionando

## Considerações de Performance

- `getOrCompute` usa `computeIfAbsent` para garantir atomicidade
- Estatísticas usam `AtomicLong` para contagem sem sincronização
- Cache de existência evita consultas repetidas

## Limitações

- Chaves são strings, então cuidado com chaves muito longas
- Não há limitação de tamanho (evict manual ou TTL recomendado)
- Cache forte por padrão (não usa WeakReference)