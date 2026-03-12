## Why

The ESM integration test suite has ~560 test methods but approximately 38 JSL test methods still lack ESM equivalents. Closing these gaps ensures the ESM suite provides equivalent coverage to the JSL suite, preventing regressions in features like relation defaults, inheritance, recursive composition, casting, filtering, and composition edge cases.

## What Changes

- Add ~16 transfer-level relation-with-defaults test methods and ~4 entity-level defaults methods to `RelationWithDefaultsTest.java`
- Add 5 inheritance test methods (queryByID, existsByID, multi-level) to `InheritanceTest.java`
- Add 5 recursive composition test methods (inherited entity, multi-level single, mapped transfer) to `RecursiveCompositionTest.java`
- Add 4 entity-level casting test methods (kindOf, typeOf, asType, asCollection) to `CastTest.java`
- Add ~5 entity-level filter test methods (scaled number, timestamp, time, enum, non-existent name) to `FilterTest.java`
- Add 3 composition relationship edge-case test methods to `CompositionRelationshipsTest.java`
- Add 1-3 special case test methods to `SpecialCasesTest.java`
- Skip ~10 non-portable JSL tests that rely on typed DAO APIs (QueryCustomizer clear/copy/append, builder copy, serializable, model imports)

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `dao-integration-tests`: Adding ~38 new test methods across 7 existing test classes to close coverage gaps with the JSL suite. New scenarios cover: transfer-level relation defaults (all cardinality/default combinations), inheritance ID queries and existence checks, multi-level and inherited recursive compositions, entity-level type casting functions, additional filter types (scaled number, timestamp, time, enum), composition validation edge cases, and transfer-level bulk delete.

## Impact

- **Code:** 7 existing test classes in `src/test/java/.../dao/rdbms/` gain new test methods
- **No new files:** all changes are additions to existing test classes
- **No API changes:** tests use the existing `DAO`, `Payload`, and `runtimeFixture` APIs
- **Build time:** marginal increase (~38 additional test methods, each running the transformation pipeline)
- **Dependencies:** no new dependencies; JSL source is read-only reference material
