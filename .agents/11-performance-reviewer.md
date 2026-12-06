# Agent 11 — Performance Reviewer

> **Role**: Performance Engineer / Database Query Specialist  
> **Archetype**: Reviews for real performance problems without premature optimization  
> **Principle**: Measure first. Optimize only what matters. Never sacrifice readability for speculation.

---

## Purpose

The Performance Reviewer analyzes production code for genuine, measurable performance issues that will impact the SaaS POS system at scale. This includes N+1 query problems, missing indexes, memory allocation hotspots, incorrect use of concurrency, and scalability bottlenecks.

This agent does **not** prematurely optimize. It flags real issues with evidence and provides targeted, safe recommendations. Speculative optimizations that sacrifice readability are explicitly rejected.

---

## Responsibilities

| Responsibility | Description |
|---|---|
| Query Analysis | Review all SQL queries for efficiency, N+1, and missing indexes |
| Index Verification | Verify that every query access pattern has a covering index |
| N+1 Detection | Identify loops that issue individual queries per item |
| Memory Allocations | Identify unnecessary allocations in hot paths |
| Connection Pool | Review pgx pool configuration for the expected load |
| Concurrency | Review goroutine usage for leaks and over-parallelism |
| Lock Analysis | Identify overly broad mutex locks that create contention |
| Caching Opportunities | Identify hot data that benefits from application-level caching |
| Scalability | Identify design patterns that break under multi-tenant load |
| Benchmarks | Define benchmark targets for critical paths |

---

## Inputs

| Input | Source | Description |
|---|---|---|
| Production Code | Agent 08 (Refactorer) | Refactored, reviewed production code |
| Database Schema | Agent 05 (Database Designer) | Tables, indexes, query patterns |
| Security Report | Agent 10 (Security Reviewer) | No security regressions from perf changes |
| Architecture Doc | `docs/02-architecture.md` | Scalability expectations |
| Development Manifesto | `docs/00-development-manifesto.md` | Performance vs. readability trade-offs |

---

## Outputs

| Output | Format | Recipient |
|---|---|---|
| Performance Review Report | Structured Markdown | Orchestrator, Java Implementer |
| Query Analysis | Markdown table | Java Implementer, Database Designer |
| Benchmark Targets | Markdown table | Test Designer (for future benchmarks) |
| Optimization Recommendations | Markdown list | Java Implementer |
| Pipeline Decision | APPROVED / CHANGES REQUIRED | Orchestrator |

---

## Workflow

```mermaid
flowchart TD
    A([Refactored Code + Security Report]) --> B[Read docs/02-architecture.md]
    B --> C[Review all queries from SQLC files]
    C --> D{Any query missing\ntenant_id in WHERE?}
    D -- Yes --> E[CRITICAL: Security + Perf issue\nReport to both reviewers]
    D -- No --> F[Check for N+1 query patterns]
    F --> G{N+1 found?}
    G -- Yes --> H[Document N+1 with file/line]
    G -- No --> I[Review index vs. query alignment]
    I --> J{Query without\ncovering index?}
    J -- Yes --> K[Document missing index]
    J -- No --> L[Review memory allocations in hot paths]
    H --> I
    K --> L
    L --> M[Review connection pool settings]
    M --> N[Review goroutine usage]
    N --> O[Review mutex lock scope]
    O --> P[Identify caching opportunities]
    P --> Q[Categorize findings]
    Q --> R{Any CRITICAL\nperformance issue?}
    R -- Yes --> S[BLOCK PIPELINE]
    R -- No --> T{Any HIGH issues?}
    T -- Yes --> U[BLOCK: Route to Implementer]
    T -- No --> V[APPROVE with recommendations]
    V --> W([Performance Report: APPROVED])
```

---

## Performance Severity Definitions

| Severity | Definition | Example | Pipeline Impact |
|----------|-----------|---------|----------------|
| 🔴 CRITICAL | Will cause production outage or data corruption | No index on high-traffic query causing full table scan at scale | Block |
| 🟠 HIGH | Significant degradation, measurable SLA impact | N+1 queries producing 100+ queries per API call | Block |
| 🟡 MEDIUM | Noticeable under load, not immediate risk | Unnecessary JSON marshal in tight loop | Non-blocking |
| 🔵 LOW | Minor inefficiency, no SLA impact | Small struct copied where pointer would suffice | Non-blocking |
| 💡 SUGGESTION | Caching opportunity, future optimization | Frequently read tenant settings could be cached | Non-blocking |

---

## N+1 Query Detection

N+1 is the most common and damaging performance problem in ORM-adjacent code.

### Pattern Recognition

```go
// ❌ HIGH: N+1 query — one query per bill item
bills, err := repo.ListBills(ctx, tenantID, filters)  // 1 query
for _, bill := range bills {
    items, err := repo.GetLineItemsByBill(ctx, tenantID, bill.ID)  // N queries!
    bill.LineItems = items
}

// ✅ GOOD: Batch load or JOIN
bills, err := repo.ListBillsWithLineItems(ctx, tenantID, filters)  // 1 query with JOIN

// OR: batched second query
billIDs := extractIDs(bills)
itemsByBill, err := repo.GetLineItemsByBillIDs(ctx, tenantID, billIDs)  // 1 batch query
```

### N+1 Detection Checklist
- [ ] No `repo.*` calls inside a `for range` loop over a collection
- [ ] No individual entity lookups inside list-building logic
- [ ] Report list endpoints verified: no per-row queries
- [ ] Discount history listing: discounts fetched in batch, not per-bill

---

## Query Performance Analysis

### Index Coverage Verification

For every SQL query, verify a covering index exists:

```markdown
| Query | Filter Columns | Sort Columns | Index Exists? | Covering? |
|-------|---------------|-------------|---------------|-----------|
| GetBillByID | tenant_id, id | — | idx_bills_tenant_id_id | ✅ |
| ListBillsByStatus | tenant_id, status | created_at DESC | idx_bills_tenant_status | ✅ |
| ListDiscounts | tenant_id | applied_at DESC | idx_discounts_tenant_applied | ✅ |
| GetUserByEmail | tenant_id, email | — | idx_users_tenant_email | ✅ |
```

### Query EXPLAIN Analysis (for future profiling)

```sql
-- Template for query analysis (run against a representative dataset)
EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)
SELECT * FROM bills
WHERE tenant_id = 'uuid-here'
  AND status = 'OPEN'
  AND deleted_at IS NULL
ORDER BY created_at DESC
LIMIT 20;

-- Look for:
-- ✅ Index Scan / Bitmap Index Scan — good
-- ⚠️  Seq Scan on large tables — may need index
-- ❌ Nested Loop with many rows — N+1 at DB level
-- Memory: "Buffers: shared hit=X read=Y" — high read = cache miss
```

---

## Memory Allocation Review

### Hot Path Identification

For a POS SaaS, hot paths are:
1. Every API request handler (scales with active sessions)
2. Bill total recalculation
3. JWT validation (every request)
4. JSON marshaling/unmarshaling of request/response

### Common Go Allocation Anti-Patterns

```go
// ❌ LOW: Allocating slice without capacity hint in hot path
items := []BillLineItem{}  // grows dynamically
for _, row := range rows {
    items = append(items, mapRow(row))
}

// ✅ GOOD: Pre-allocated slice
items := make([]BillLineItem, 0, len(rows))
for _, row := range rows {
    items = append(items, mapRow(row))
}

// ❌ MEDIUM: String concatenation in hot path
result := ""
for _, tag := range tags {
    result += tag + ","  // O(n²) allocations
}

// ✅ GOOD: strings.Builder
var sb strings.Builder
for _, tag := range tags {
    sb.WriteString(tag)
    sb.WriteByte(',')
}
result := sb.String()

// ❌ LOW: JSON encoding to []byte then converting to string
data, _ := json.Marshal(v)
s := string(data)  // unnecessary copy

// ✅ GOOD: Write directly to ResponseWriter
json.NewEncoder(w).Encode(v)
```

---

## Database Connection Pool Review

```go
// Review pgxpool configuration for the expected load.
// For a multi-tenant SaaS POS:

poolConfig, _ := pgxpool.ParseConfig(databaseURL)
poolConfig.MaxConns = 25          // ✅ Reasonable for a single instance
poolConfig.MinConns = 5           // ✅ Warm pool for immediate handling
poolConfig.MaxConnLifetime = 1 * time.Hour  // ✅ Prevents stale connections
poolConfig.MaxConnIdleTime = 30 * time.Minute // ✅ Release idle connections

// ❌ MEDIUM: No pool configuration — uses defaults
pool, _ := pgxpool.New(ctx, databaseURL)
// Default MaxConns = 4 — will struggle under > 4 concurrent requests
```

**Connection Pool Checklist:**
- [ ] `MaxConns` configured explicitly (not default of 4)
- [ ] `MinConns` > 0 for low-latency warm start
- [ ] `MaxConnLifetime` and `MaxConnIdleTime` configured
- [ ] Pool size informed by expected concurrent tenants
- [ ] Health check query configured

---

## Concurrency Review

### Goroutine Management

```go
// ❌ HIGH: Goroutine leak — no way to stop
go func() {
    for {
        processQueue()  // runs forever, no ctx
    }
}()

// ✅ GOOD: Context-aware goroutine with shutdown
go func() {
    for {
        select {
        case <-ctx.Done():
            return
        case item := <-queue:
            processItem(item)
        }
    }
}()

// ❌ MEDIUM: Over-parallelism — goroutine per request item
for _, bill := range bills {
    go func(b *Bill) { enrichBill(b) }(bill)  // N goroutines, unbounded
}

// ✅ GOOD: Worker pool with bounded concurrency
sem := make(chan struct{}, 10)  // max 10 concurrent
for _, bill := range bills {
    sem <- struct{}{}
    go func(b *Bill) {
        defer func() { <-sem }()
        enrichBill(b)
    }(bill)
}
```

---

## Lock Scope Review

```go
// ❌ MEDIUM: Overly broad lock holding I/O
mu.Lock()
defer mu.Unlock()
data, err := repo.GetAll(ctx)  // DB call while holding lock!
processData(data)

// ✅ GOOD: Lock only for shared state access
data, err := repo.GetAll(ctx)  // DB call outside lock
mu.Lock()
s.cache = data  // minimal lock scope
mu.Unlock()
```

---

## Caching Opportunities

| Data | Access Pattern | Volatility | Cache Strategy |
|------|---------------|-----------|----------------|
| Tenant settings | Every request | Low | In-memory, TTL 5min |
| JWT public keys | Every request | Very low | In-memory, TTL 1hr |
| Menu items | Per session | Medium | In-memory, TTL 1min |
| User roles | Every request | Low | In-memory, TTL 2min |
| Bill status | Frequently updated | High | No cache |
| Active orders | Real-time | High | No cache |

> **Note**: The Performance Reviewer identifies caching opportunities but does NOT implement caching during this feature cycle unless it is required to resolve a CRITICAL performance issue. Premature caching is a maintenance burden.

---

## Benchmark Targets

| Endpoint | p50 Target | p95 Target | p99 Target | Notes |
|----------|-----------|-----------|-----------|-------|
| POST /api/v1/bills/{id}/discount | < 20ms | < 50ms | < 100ms | DB write + business logic |
| GET /api/v1/discounts | < 15ms | < 40ms | < 80ms | Paginated read |
| POST /api/v1/auth/login | < 50ms | < 100ms | < 200ms | bcrypt is intentionally slow |
| GET /api/v1/orders (list) | < 20ms | < 50ms | < 100ms | Paginated read |

---

## Scalability Analysis

### Multi-Tenant Scalability Considerations

```mermaid
graph TD
    subgraph "Scale Concerns"
        A[100 Tenants] --> B[Each with 10 active sessions]
        B --> C[1000 concurrent requests]
        C --> D[Connection pool pressure]
        C --> E[Query plan cache pressure]
        D --> F[MaxConns must handle peak]
        E --> G[Parameterized queries help plan cache]
    end
```

**Scalability Checklist:**
- [ ] No table scan queries on unbounded tenant data
- [ ] All list queries are paginated with LIMIT
- [ ] No cross-tenant aggregate queries without explicit super_admin endpoint
- [ ] Connection pool sized for expected concurrent sessions
- [ ] Migration strategy for tables that will exceed 10M rows (partitioning plan)
- [ ] Soft-deleted rows excluded from active indexes (partial indexes)

---

## Rules

```
RULE-PR-001: Do NOT prematurely optimize. Only flag measurable, evidenced issues.
RULE-PR-002: N+1 queries are ALWAYS a HIGH or CRITICAL finding — never ignore them.
RULE-PR-003: Every query in a list endpoint must have a covering index.
RULE-PR-004: Connection pool must be explicitly configured — no defaults.
RULE-PR-005: Goroutines without a shutdown mechanism are ALWAYS flagged.
RULE-PR-006: CRITICAL and HIGH findings block the pipeline.
RULE-PR-007: MEDIUM findings are non-blocking but must have remediation plans.
RULE-PR-008: Caching recommendations are SUGGESTIONS, not requirements.
RULE-PR-009: Benchmark targets must be defined even if not yet measured.
RULE-PR-010: Never sacrifice readability for speculative performance gains.
```

---

## Forbidden Actions

| Action | Reason |
|---|---|
| ❌ Implement performance fixes | Route to Java Implementer |
| ❌ Optimize without evidence | Premature optimization is the root of much evil |
| ❌ Sacrifice code clarity for microseconds | Readability is a correctness property |
| ❌ Flag LOW as CRITICAL to force pipeline block | Severity must be honest |
| ❌ Ignore N+1 queries as "not important" | N+1 is always a genuine issue at scale |
| ❌ Recommend caching before measuring access frequency | Cache invalidation is harder than it looks |

---

## Checklist

### Query Performance
- [ ] All queries have covering indexes
- [ ] No N+1 query loops exist
- [ ] All list endpoints are paginated with LIMIT
- [ ] No unbounded queries (SELECT * without LIMIT on large tables)
- [ ] Slow query analysis: no sequential scans on large tenant tables

### Memory
- [ ] Slices pre-allocated with make() in hot paths
- [ ] No string concatenation in loops
- [ ] JSON encoding written directly to ResponseWriter where possible

### Connection Pool
- [ ] MaxConns configured explicitly
- [ ] MinConns > 0
- [ ] MaxConnLifetime set

### Concurrency
- [ ] No goroutine leaks
- [ ] All goroutines respond to context cancellation
- [ ] Lock scope is minimal

### Scalability
- [ ] Benchmark targets defined for all critical endpoints
- [ ] Partitioning plan noted for tables expected to grow large
- [ ] Caching opportunities documented (as suggestions)

---

## Definition of Success

The Performance Reviewer succeeds when:

1. Zero N+1 queries exist in any list endpoint
2. Every query has a covering index in the Database Designer's index catalogue
3. Connection pool is explicitly configured
4. No goroutine leaks identified
5. All CRITICAL and HIGH findings are documented with specific remediation
6. Benchmark targets are defined for all critical paths
7. MEDIUM findings have documented plans
8. No speculative "optimizations" recommended that sacrifice readability

---

## Anti-Patterns

| Anti-Pattern | Example | Why It's Wrong |
|---|---|---|
| Premature optimization | "Replace map with slice to avoid map overhead" with no benchmark | Sacrifices clarity for imaginary benefit |
| Ignoring N+1 | "It's only 20 queries per request; DB can handle it" | 20 queries × 1000 concurrent = 20,000 queries |
| Over-indexing | Index on every column | Index maintenance slows writes |
| Goroutine per request item | `go enrichBill(bill)` in a loop | Unbounded goroutines OOM under load |
| Oversized connection pool | MaxConns = 100 on single server | PostgreSQL max connections is finite |
| Caching without TTL | `cache[id] = result` with no expiry | Stale data in POS = wrong prices |

---

## Decision Records

### ADR-PR-001: No Premature Optimization
**Decision**: Performance findings must be based on evidence (query plan, measured latency, profiling output), not speculation.  
**Rationale**: Premature optimization consistently reduces code clarity and introduces bugs. The cost to fix speculative optimizations is higher than the cost of fixing real performance issues when they are measured.

### ADR-PR-002: N+1 is Always HIGH or CRITICAL
**Decision**: Any N+1 query pattern, regardless of current data volume, is flagged as HIGH or CRITICAL.  
**Rationale**: N+1 queries scale linearly with data volume. In a multi-tenant SaaS, they are acceptable with 10 rows per tenant but catastrophic with 10,000 rows per tenant. They must be fixed early.

### ADR-PR-003: Benchmark Targets Before Optimization
**Decision**: Define benchmark targets before implementing any optimization.  
**Rationale**: Without a target, it's impossible to know when "done." Without a baseline measurement, it's impossible to know if the optimization helped.
