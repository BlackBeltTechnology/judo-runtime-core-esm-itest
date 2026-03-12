## Why

The JSL integration test suite has 247 test methods across 33 test files, but the ESM migration only ported 70 methods — leaving a **177-method coverage gap**. As the JSL layer becomes legacy, these missing tests represent untested runtime behavior that must be preserved in the ESM module before JSL can be decommissioned.

## What Changes

- Add ~177 missing test methods across 23 existing ESM test files to reach parity with JSL coverage
- No new test files needed — all gaps are in files that already exist with partial coverage
- No changes to production code or test infrastructure — only new `@Test` methods using existing ESM builder patterns and fixture APIs

## Capabilities

### New Capabilities
- `query-customizer-tests`: Ordering (asc/desc, multi-field, derived, aggregated-derived), masks, filter clear/copy/append — 32 missing across QueryCustomizerFunctionsTest and MappedTransferQueryCustomizerFunctionsTest
- `composition-relationship-tests`: Required relation enforcement, masks, bidirectional compositions, abstract DAO ops, removed IDs, collection back-reference deletion, multiple inheritance — 17 missing in CompositionRelationshipsTest
- `transfer-range-tests`: Derived ranges, self-related ranges, transient relation ranges, collection vs single, range validations, containment ranges, two-way expression ranges — 16 missing in TransferRangeTest
- `special-cases-tests`: Bulk create/update/delete (instances, identifiers, UUIDs), safe/upper field names, enum getBy, attribute/reference getByName — 14 missing in SpecialCasesTest
- `aggregation-relation-tests`: Single/required/multi aggregation relations, two-way aggregation, navigation, implicit creates — 20 missing across MappedTransferAssociationAggregationTest and MappedTransferCompositionAggregationTest
- `association-relation-tests`: Single/required/multi associations, reassigning singles, two-way associations, composition-association mappings — 13 missing across MappedTransferAssociationAssociationTest and MappedTransferCompositionAssociationTest
- `function-tests`: Booleans, Kleene logic, dates, times, timestamps, enums, instance, collection, boolean aggregators, member, first — 12 missing in MappedTransferFunctionsTest
- `filter-tests`: Scaled number, timestamp, time, enum filters; navigation filter, aggregated filter — 7 missing in MappedTransferFiltersTest
- `association-entity-tests`: Association CRUD operations — 12 missing in AssociationRelationshipsTest
- `remaining-gap-tests`: Smaller gaps across MappedTransferPrimitivesTest (-4), SalesModelTest (-4), MappedTransferNavigationTest (-3), MappedTransferCastingFunctionsTest (-2), and 6 files with -1 gap each

### Modified Capabilities

## Impact

- **Test files modified:** 23 existing files under `src/test/java/.../dao/rdbms/`
- **No production code changes** — test-only additions
- **No new dependencies** — uses existing ESM builders, JUnit 5 extensions, Hamcrest matchers, DAO API
- **Build time:** will increase proportionally with ~177 additional integration tests (each runs the full ESM→RDBMS transformation pipeline)
