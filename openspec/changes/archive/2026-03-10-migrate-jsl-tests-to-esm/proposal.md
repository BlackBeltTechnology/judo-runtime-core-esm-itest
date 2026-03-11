## Why

The `judo-runtime-core-jsl` project is becoming legacy. Its integration test suite covers ~50 test scenarios (entity-level and transfer/DTO-level) that validate the JUDO runtime through JSL model definitions. These tests need to be ported to the ESM-based integration test module (`judo-runtime-core-esm-itest`) which builds models programmatically using ESM builders. This ensures continued test coverage as the JSL layer is deprecated.

## What Changes

- Add new ESM integration test classes that replicate test scenarios currently only covered by the JSL test suite
- Tests will use programmatic ESM model builders (not JSL model files) to define the same logical models
- Key test areas to port (not already covered in ESM):
  - **Transfer object operations**: Mapped transfer CRUD, transfer casting, transfer containers, transfer contains, transfer filters, transfer functions, transfer navigation, transfer operators, transfer optimistic lock, transfer paging, transfer aggregation (association + composition), transfer association mappings, transfer constructors, transfer validation (derived, transient, identifier)
  - **Entity operations**: Abstract entity instantiation patterns, association vs composition relationship tests, environment/sequence tests, filter-count aggregation, navigation expressions, operation model tests, ternary logic, transfer range constraints, relation-with-defaults, sales domain model, task domain model
  - **Transaction management**: Manual commit/rollback control
  - **Precision validation**: Numeric precision and scale on both entity and transfer levels
  - **Query customizer functions**: Advanced query filter/sorter on entities and transfers
  - **Recursive composition**: Recursive/tree structures at both entity and transfer levels
  - **Special cases**: Reserved keywords, Hungarian string collation (partly covered)

## Capabilities

### New Capabilities
- `transfer-object-tests`: Integration tests for mapped transfer object CRUD, casting, containers, contains, filters, functions, navigation, operators, optimistic lock, paging, aggregation, association, constructors, and validation
- `entity-operation-tests`: Integration tests for entity operations, ternary logic, abstract patterns, environment/sequence, filter-count, navigation expressions, relation defaults, and domain model scenarios (sales, task)
- `transaction-management-tests`: Integration tests for manual transaction commit/rollback control
- `precision-and-query-tests`: Integration tests for numeric precision validation and query customizer functions at both entity and transfer levels
- `recursive-composition-tests`: Integration tests for recursive/tree-like composition structures at entity and mapped transfer levels

### Modified Capabilities
<!-- No existing capabilities are being modified — these are all net-new test additions -->

## Impact

- **Code**: ~30-40 new test classes in `src/test/java`, each building ESM models programmatically and validating DAO/transfer operations against RDBMS
- **Test infrastructure**: The existing `JudoRuntimeFixture` and `JudoRuntimeExtension` are reused — no fixture changes expected
- **Build time**: Additional test classes will increase CI build time proportionally
- **Dependencies**: No new dependencies — all tests use existing ESM builder APIs and runtime infrastructure
- **Risk**: Low — purely additive test code, no changes to production or fixture code
