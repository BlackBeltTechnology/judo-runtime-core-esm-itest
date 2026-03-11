## Context

The ESM integration test suite has ~430 test methods. After the first migration wave (jsl-esm-test-migration), a thorough cross-reference revealed ~32 additional portable JSL test methods without ESM equivalents. These span 10 capability areas. All ESM tests follow the same pattern: build an ESM model programmatically, call `runtimeFixture.init()`, exercise the generic `DAO` API with `Payload.map(...)`, and assert with Hamcrest/JUnit.

## Goals / Non-Goals

**Goals:**
- Close the remaining ~32 portable JSL→ESM test coverage gaps
- Follow existing ESM test patterns exactly
- Each new test method is self-contained and independently runnable
- Add methods to existing test classes where a matching class exists; create new classes only when needed

**Non-Goals:**
- Porting JSL tests that rely on typed DAO APIs (QueryCustomizer clear/copy/append — 6 methods already excluded)
- Porting Hungarian locale tests (require locale-specific collation — 2 methods excluded)
- Refactoring existing test classes or infrastructure
- Achieving 1:1 method-name parity with JSL

## Decisions

### Decision 1: Add methods to existing test classes where possible
Most gaps map to existing ESM classes (InheritanceTest, CompositionRelationshipsTest, QueryCustomizerFunctionsTest, SpecialCasesTest, SalesModelTest, TaskModelTest). Adding methods reuses model-building patterns.

### Decision 2: Create new test classes only for abstract entity tests
No existing ESM class covers abstract entity handling. Create `AbstractEntityTest.java` for the 5 abstract entity methods.

### Decision 3: Translate JSL models to ESM fluent builders per-method
Each test method builds its own ESM model. This matches the existing ESM pattern and keeps tests independent.

### Decision 4: Use generic DAO API throughout
All operations use `runtimeFixture.getDao()` with `EClass` references and `Payload.map(...)`. No typed DAO wrappers.

### Decision 5: Read JSL source before implementing each method
Before writing each ESM test method, read the corresponding JSL source to understand exact assertions and edge cases.

## Risks / Trade-offs

- **[Build time]** ~32 new tests add ~5-7% to CI time → Acceptable
- **[Model translation]** Complex JSL models (SalesModel, TaskModel) may be harder to translate → Mitigate by reading existing ESM SalesModelTest/TaskModelTest patterns
- **[Partial overlap]** Some methods may partially overlap with existing ESM tests under different names → Check before implementing each
- **[Abstract entity behavior]** Abstract entity error handling may differ between JSL typed API and generic DAO → Test and adjust assertions accordingly
