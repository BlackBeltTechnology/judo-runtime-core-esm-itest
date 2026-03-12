## Why

The ESM test suite has strong coverage of core features (CRUD, relations, filtering, inheritance, mapped transfers) but has notable gaps in access control, validation/error handling, enum types, and the dispatcher API. Strengthening these undertested areas reduces the risk of regressions in less-exercised code paths and improves confidence in the full ESM runtime.

## What Changes

- Add dedicated integration tests for **ActorType access control** — claim types, fine-grained read/update/delete permissions, and actor-based filtering beyond the single existing `ActorTest`
- Add integration tests for **validation and error handling** — invalid inputs, constraint violations, required field enforcement, and expected exception paths
- Add a dedicated **enum type test** covering enum declaration, storage, filtering, ordering, default values, and enum-to-string/string-to-enum handling
- Add integration tests for the **dispatcher API** — HTTP request conversion, operation dispatch, and error response handling beyond the single existing `HttpRequestConvertTest`

## Capabilities

### New Capabilities
- `actor-access-control-tests`: Tests for ActorType permissions, claim types, actor-based filtering, and fine-grained access control (read/update/delete)
- `validation-error-tests`: Tests for input validation, constraint violations, required field enforcement, and expected error/exception paths
- `enum-type-tests`: Dedicated tests for enum declaration, persistence, filtering, ordering, defaults, and type conversion
- `dispatcher-api-tests`: Tests for dispatcher API HTTP request conversion, operation dispatch, and error response handling

### Modified Capabilities

None — these are purely additive test capabilities with no changes to existing specs.

## Impact

- **Code:** New test classes added under `src/test/java/` in relevant packages
- **Dependencies:** No new dependencies — all tests use existing fixture infrastructure (`JudoRuntimeFixture`, `JudoRuntimeExtension`)
- **CI:** Additional test execution time (HSQLDB in-memory, so impact is minimal)
- **Risk:** Low — additive only, no changes to existing tests or production code
