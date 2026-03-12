## Why

A thorough cross-reference of the JSL test suite (350 methods) against the ESM test suite (428 methods) revealed ~32 portable JSL entity-level test methods that have no ESM equivalent. These gaps span abstract entity handling, composition edge cases, ordering variants, bulk transfer operations, navigation, string substitution, and domain model tests. Closing these gaps ensures the ESM suite has parity with the JSL suite for all portable scenarios.

## What Changes

- Add ~32 new test methods across existing ESM test classes
- Cover abstract entity querying, relations, and instantiation guards
- Cover composition edge cases: removed IDs, cascade with back-references, inter-composition required relations
- Add missing descending order-by variants for multi-field and aggregated derived ordering
- Add bulk CRUD operations through transfer objects
- Add string substitution, static navigation, ancestor filter count, anyType function tests
- Add SalesModel and TaskModel derived expression tests

## Capabilities

### New Capabilities
- `abstract-entity-tests`: Tests for querying abstract entities, relations on abstract entities, and preventing instantiation of abstract entities (5 methods)
- `composition-edge-cases`: Tests for DAO ops on abstract compositions, removed IDs, cascade delete with back-references, inter-composition required relations, masking by name (5 methods)
- `eager-mask-patterns`: Tests for eager calculated members, multi-level masking, set/unset eager relations (3 methods)
- `orderby-descending-variants`: Missing descending counterparts for multi-aggregated-derived, multi-derived, and multi-derived-primitive ordering (3 methods)
- `bulk-transfer-operations`: Bulk create, update, delete-with-instances, delete-with-UUIDs through transfer objects (4 methods)
- `string-substitution`: String interpolation/substitution on entities and transfers (2 methods)
- `navigation-and-filters`: Static navigation expressions and ancestor filter count (2 methods)
- `functions-anytype`: Tests for the any() type function at entity level (1 method)
- `default-value-validation`: Tests for validation failure on invalid default values (1 method)
- `sales-task-model`: SalesModel error/inheritance/import/navigation tests and TaskModel nested sum derived tests (6 methods)

### Modified Capabilities

## Impact

- Adds test methods to existing test classes: `InheritanceTest`, `CompositionRelationshipsTest`, `AssociationRelationshipsTest`, `QueryCustomizerFunctionsTest`, `SpecialCasesTest`, `FilterTest`, `SalesModelTest`, `TaskModelTest`, and potentially new classes for abstract entity and navigation tests
- No changes to production code or test infrastructure
- Marginal CI build time increase (~7% additional test methods)
