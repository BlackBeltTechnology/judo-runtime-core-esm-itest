## Context

The ESM itest module has 33 test files migrated from JSL with 70 test methods total. The JSL counterparts have 247 methods. Each ESM test file builds its model programmatically using ESM fluent builders, initializes the runtime via `JudoRuntimeFixture`, and exercises DAO operations. The JSL tests use `.jsl` model files instead but test the same runtime behavior through an equivalent fixture.

The gap is purely additive — existing ESM tests pass and match JSL behavior. Missing methods need to be ported one-by-one from JSL, translating JSL model definitions into ESM builder calls.

## Goals / Non-Goals

**Goals:**
- Reach method-level parity with JSL test suite across all 23 files with gaps
- Follow existing ESM test patterns (builders, fixture lifecycle, assertion style)
- Each new test method should be self-contained with its own model setup

**Non-Goals:**
- Refactoring existing passing tests
- Adding tests beyond what JSL covers
- Changing test infrastructure or fixture classes
- Testing with PostgreSQL/YugabyteDB (HSQLDB default is sufficient)

## Decisions

**1. Translate models inline, not extract helpers**
Each test method builds its own ESM model. This matches the existing pattern in all 33 files and keeps tests independent. Where a file already has a shared model builder method, new tests will reuse it.

*Alternative: shared model factory classes* — rejected because it adds abstraction without value; tests are clearer when the model is visible in the method.

**2. Port test logic method-by-method from JSL**
Read each JSL test method, understand what it asserts, then write the equivalent ESM test. The ESM builder API differs from JSL syntax but the DAO operations and assertions are identical.

**3. Group implementation by file, ordered by gap size descending**
Start with the largest gaps (QueryCustomizerFunctionsTest -20, CompositionRelationshipsTest -17, TransferRangeTest -16) to maximize coverage gains early. Finish with single-method gaps.

**4. Use PayloadValidator for validation tests, DAO for CRUD tests**
Validation-focused tests use `runtimeFixture.getPayloadValidator()` with context map. CRUD tests use `runtimeFixture.getDao()` directly. This matches the pattern established in PrecisionTest and MappedTransferPrimitivesTest.

## Risks / Trade-offs

- **[Build time increase]** → 177 additional integration tests will significantly increase CI time. Mitigation: tests run in parallel via Surefire forkCount; HSQLDB in-memory is fast.
- **[ESM behavioral differences]** → Some JSL tests may rely on JSL-specific behavior not present in ESM (e.g., entity-required constraints not propagating through optional transfer fields). Mitigation: document differences as they're discovered; skip or adapt tests where ESM semantics differ intentionally.
- **[Model builder API gaps]** → Some JSL model constructs may not have direct ESM builder equivalents. Mitigation: check ESM builder API availability before porting; flag any gaps.
