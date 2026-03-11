## Context

The project has ~108 integration test classes covering the JUDO ESM runtime. Tests follow a consistent pattern: build an ESM model programmatically with fluent builders, initialize `JudoRuntimeFixture` (which runs the full ESM→PSM→ASM→RDBMS pipeline), perform DAO/Dispatcher operations, and assert results with Hamcrest. Each test tears down via `runtimeFixture.dropDatabase()`.

The existing `ActorTest` covers basic actor-based access with mapped principals, but doesn't exercise multiple access types, claim validation, or anonymous actors. `RequestConverterTest` tests payload validation but doesn't use the full fixture pipeline. Enums are used in several tests (e.g., `SchoolTest`, `MappedTransferFunctionsTest`) but have no dedicated coverage. Validation exceptions are tested sporadically.

## Goals / Non-Goals

**Goals:**
- Cover ActorType with multiple access types (READ, UPDATE, DELETE, ALL, DERIVED), claim types, anonymous vs. authenticated actors, and actor-based filtering
- Test validation paths: missing required attributes, constraint violations (string length, numeric precision/scale), enum out-of-range, and expected `ValidationException` codes
- Dedicate a test class to enums: declaration, persistence, filtering by enum value, ordering, default enum values, and `asString()`/`fromString()` conversion
- Test dispatcher operations: bound/unbound operation dispatch, operation parameters, error responses for invalid operations

**Non-Goals:**
- Stress testing or performance benchmarking
- Pessimistic locking or concurrency stress scenarios
- Custom type converter tests beyond what already exists
- Modifying any existing test classes or production code

## Decisions

### 1. Follow the established test class pattern

All new tests will use the same structure as existing tests:
- `@ExtendWith(MockitoExtension.class, JudoDatasourceSingletonExtension.class, JudoRuntimeExtension.class)`
- `@Slf4j` for logging
- `@AfterEach` calling `runtimeFixture.dropDatabase()`
- Method-level fixture injection (`JudoRuntimeFixture`, `JudoDatasourceFixture`)

**Rationale:** Consistency with ~108 existing tests. No reason to introduce new patterns.

### 2. One test class per capability area

| Capability | Test Class | Package |
|---|---|---|
| actor-access-control-tests | `ActorAccessControlTest` | `dao/rdbms/` |
| validation-error-tests | `ValidationErrorTest` | `dao/rdbms/` |
| enum-type-tests | `EnumTypeTest` | `dao/rdbms/` |
| dispatcher-api-tests | `DispatcherOperationTest` | `dispatcher/` |

**Rationale:** Matches project convention of one concern per test class. Each class builds its own model tailored to what it tests.

### 3. Each test method builds its own model

Rather than sharing models across test methods via `@BeforeAll`, each `@Test` method will build the minimal ESM model it needs and call `runtimeFixture.init()`. This matches the pattern in `FilterTest`, `RelationsTest`, and most other tests.

**Rationale:** Test isolation — each test is self-contained and can run independently. The transformation pipeline is per-test anyway.

### 4. Use DAO API for data tests, Dispatcher API for access control and dispatch tests

- `EnumTypeTest` and `ValidationErrorTest` will primarily use `runtimeFixture.getDao()` for CRUD operations
- `ActorAccessControlTest` will use `runtimeFixture.getDispatcher()` with `JudoPrincipal` (same pattern as existing `ActorTest`)
- `DispatcherOperationTest` will use `runtimeFixture.getDispatcher()` for operation dispatch

**Rationale:** Matches the API layer each capability exercises.

### 5. Use existing ESM builder APIs — no helper abstractions

All model building will use the existing fluent builder APIs (`newEntityTypeBuilder()`, `newEnumerationTypeBuilder()`, `newActorTypeBuilder()`, etc.) directly in test methods. No shared model-building helpers.

**Rationale:** DRY is less important than clarity in integration tests. Each test method should be readable top-to-bottom without jumping to helpers.

## Risks / Trade-offs

- **Build time increase** → Each new test class runs the full transformation pipeline per test method. With HSQLDB in-memory this adds seconds, not minutes. Acceptable trade-off for coverage.
- **Dispatcher API surface** → The dispatcher's internal API may have limited public surface for testing. If certain operations aren't directly testable, we'll document the gap rather than over-engineering test infrastructure.
- **Validation codes may be framework-internal** → `ValidationResult` codes like `MISSING_REQUIRED_ATTRIBUTE` are defined in the runtime core. Tests will assert on known codes observed in `RequestConverterTest`; if codes differ, we'll adapt.
