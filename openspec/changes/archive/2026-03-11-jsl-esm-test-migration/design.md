## Context

The ESM integration test suite has 560 test methods across 106 classes. The JSL suite has 368 methods across 53 classes. After prior migration efforts, ~38 JSL test methods remain without ESM equivalents. These gaps span 7 test classes covering relation defaults, inheritance, recursive composition, casting, filters, composition edge cases, and special cases.

All ESM tests follow the same pattern: build an ESM model programmatically, call `runtimeFixture.init()`, exercise the generic `DAO` API with `Payload.map(...)`, and assert with Hamcrest. The JSL tests use typed DAO APIs (generated per-model), so translation requires mapping typed calls to generic DAO equivalents.

## Goals / Non-Goals

**Goals:**
- Close the 38-method coverage gap between JSL and ESM test suites
- Follow existing ESM test patterns exactly (no new infrastructure)
- Each new test method is self-contained and independently runnable

**Non-Goals:**
- Porting JSL tests that rely on typed DAO APIs with no generic equivalent (~10 methods: QueryCustomizer clear/copy/append, builder copy, serializable, model imports)
- Refactoring existing ESM test classes or infrastructure
- Adding new test infrastructure classes or utilities
- Achieving 1:1 method-name parity with JSL (ESM tests may combine or rename)

## Decisions

### Decision 1: Add methods to existing test classes, don't create new ones

Each gap maps to an existing ESM test class. Adding methods to these classes reuses their model-building patterns and keeps the test suite organized by feature area.

Alternative: Create separate "migrated" test classes. Rejected because it would duplicate model setup and fragment related tests.

### Decision 2: Translate JSL models to ESM fluent builders per-method

Each test method builds its own ESM model using `newEntityTypeBuilder()`, `newTransferObjectTypeBuilder()`, etc. This matches the existing ESM pattern where each test is self-contained.

Alternative: Share model definitions across methods via `@BeforeAll`. Rejected because existing ESM tests use per-method models and this keeps tests independent.

### Decision 3: Use generic DAO API throughout

All operations use `runtimeFixture.getDao()` with `EClass` references and `Payload.map(...)`. No typed DAO wrappers. This is the standard ESM pattern.

### Decision 4: Port in priority order by gap size

Work through gaps largest-first (RelationWithDefaults → Inheritance → RecursiveComposition → Casting → Filters → CompositionRelationships → SpecialCases). This delivers the most coverage improvement earliest.

### Decision 5: Check for overlap before porting each method

Before writing a new test method, verify the scenario isn't already covered by an existing ESM test under a different name. The JSL and ESM suites use different naming conventions.

## Risks / Trade-offs

- **[Build time increase]** ~38 new tests each running the full ESM→RDBMS pipeline adds to CI time → Acceptable; the pipeline already runs 560 tests, marginal increase is ~7%
- **[Model translation errors]** JSL model semantics may not map 1:1 to ESM builder API → Mitigate by running each test immediately after writing it
- **[Partial overlap]** Some JSL tests may partially overlap with existing ESM tests → Mitigate by reading existing ESM test logic before porting, skip if already covered
- **[Non-portable tests miscategorized]** A test marked "non-portable" might actually be portable with a different approach → Accept; can revisit later if coverage analysis identifies gaps
