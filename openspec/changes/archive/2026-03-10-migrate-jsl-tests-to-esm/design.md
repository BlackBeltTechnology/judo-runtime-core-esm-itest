## Context

The ESM integration test suite (`judo-runtime-core-esm-itest`) already contains ~75 test classes that build models programmatically using ESM fluent builders and run them through the full ESM→PSM→ASM→RDBMS pipeline. The JSL test suite (`judo-runtime-core-jsl`) contains ~50 test classes that use pre-compiled JSL models with generated DAO classes. The JSL layer is becoming legacy, so test coverage must be preserved in the ESM module.

Key structural differences between the two approaches:
- **ESM tests**: Build models at runtime with fluent builders, one fixture per test method, `dropDatabase()` in `@AfterEach`, DAO accessed via `runtimeFixture.getDao()`
- **JSL tests**: Use pre-compiled models with `@Inject`-ed typed DAO classes, one fixture per class, data truncated between tests

## Goals / Non-Goals

**Goals:**
- Port all JSL test scenarios that have no ESM equivalent to new ESM test classes
- Follow existing ESM test conventions (builder patterns, fixture lifecycle, assertion style)
- Maintain 1:1 logical correspondence between JSL test scenarios and new ESM tests for traceability

**Non-Goals:**
- Modifying the existing test infrastructure (`JudoRuntimeFixture`, extensions, etc.)
- Adding new runtime features or fixing bugs — purely porting existing test coverage
- Porting JSL-specific tests that test JSL compilation itself (e.g., `JSLTransformationModelLoaderTest`)
- Porting Spring integration tests (`JudoRuntimeCoreSpringApplicationTests`)
- Optimizing test execution speed (each test rebuilds the full pipeline — this is by design)

## Decisions

### 1. Test class naming and package structure

**Decision:** Place all new tests in `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/` following existing conventions. Use descriptive names that match the test scenario, not the JSL class name.

**Rationale:** The ESM test suite uses a flat package structure under `dao/rdbms/` (with `script/` as the only sub-package). Keeping the same structure avoids unnecessary reorganization.

### 2. Model translation approach

**Decision:** Translate each JSL model definition into equivalent ESM builder code. Each test method builds its own model from scratch using `newEntityTypeBuilder()`, `newDataMemberBuilder()`, etc.

**Rationale:** This is how all existing ESM tests work — one model per test method, built inline. It keeps tests self-contained and isolated.

**Alternative considered:** Extracting shared model fragments into helper methods. Rejected for initial migration — keep tests simple and independent first, refactor shared patterns later if warranted.

### 3. Transfer object mapping in ESM

**Decision:** Use `MemberType.MAPPED` with `withBinding()` to create transfer object attributes, and `withMapping(newMappingBuilder().withTarget(entity))` for transfer-to-entity mappings. This replicates what JSL's `transfer` keyword compiles to.

**Rationale:** The ESM builder API directly supports transfer object mapping. Several existing ESM tests (e.g., `TransfersMappedToTheSameEntityTest`) already demonstrate this pattern.

### 4. Migration ordering

**Decision:** Prioritize by capability group in this order:
1. `transfer-object-tests` — largest gap, highest value
2. `entity-operation-tests` — fills remaining entity-level gaps
3. `precision-and-query-tests` — cross-cutting precision/query coverage
4. `recursive-composition-tests` — self-contained capability
5. `transaction-management-tests` — smallest, most isolated

**Rationale:** Transfer object tests represent the biggest gap between JSL and ESM suites. Entity operation tests fill the next largest gap. The remaining groups are smaller and more isolated.

### 5. Handling JSL-specific features

**Decision:** Some JSL tests use features that map differently to ESM (e.g., JSL `query` definitions, JSL `operation` declarations). These will be translated to their ESM equivalents: `NavigationProperty` for derived queries, script-based operations for entity operations.

**Rationale:** The runtime behavior is the same — only the model representation differs.

## Risks / Trade-offs

- **Build time increase** → Each new test class runs the full transformation pipeline. With ~30-40 new classes, CI time will increase noticeably. Mitigation: tests already run in parallel via Surefire forkCount, and HSQLDB is fast for in-memory testing.

- **Model translation fidelity** → Some JSL constructs may not have a straightforward 1:1 ESM builder equivalent. Mitigation: verify each ported test passes against the same database assertions as the JSL original.

- **Maintenance of two test suites during transition** → Until JSL is fully deprecated, both suites will exist. Mitigation: the ESM tests are self-contained and don't depend on the JSL module at all.

- **Test method granularity** → JSL tests sometimes test multiple scenarios in one method (since fixture setup is shared per class). ESM tests pay the full pipeline cost per method, so very large test methods are acceptable to avoid excessive setup overhead. Mitigation: balance between test isolation and build time — group related assertions in one test method when they share the same model.
