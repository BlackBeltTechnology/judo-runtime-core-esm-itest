## 1. Query Customizer Tests (32 missing)

- [x] 1.1 Add 17 new test methods to `QueryCustomizerFunctionsTest` — ordering (asc/desc, multi-field, derived, aggregated-derived), masks, filters, pagination (6 JSL tests for clearFilter/clearMask/clearOrderBy/copy/append are JSL-typed-DAO-specific and not portable to ESM)
- [x] 1.2 Add 9 new test methods to `MappedTransferQueryCustomizerFunctionsTest` — ordering asc/desc, derived ordering, multi-field, multi-derived, mixed, execution order, masks (3 JSL tests for orderByName/non-existent-name are JSL-typed-DAO-specific)

## 2. Composition Relationship Tests (17 missing)

- [x] 2.1 Add 14 new test methods to `CompositionRelationshipsTest` — required/optional enforcement, null-out, delete, traverse, mask, nested update, chain cascade, collection add/remove, replace, derived count, multiple parents, multiple composition types (3 JSL tests use typed builder methods not portable to ESM)

## 3. Transfer Range Tests (16 missing)

- [x] 3.1 Add 17 new test methods to `TransferRangeTest` — derived ranges (single/collection, association/aggregation), self-related ranges (single/collection, association/aggregation), transient ranges (ANY/DERIVED, single/collection), default range, selected flag, containment range, inheritance range, two-way expression range (all require ActorType with Access points for range resolution)

## 4. Special Cases Tests (14 missing)

- [x] 4.1 Add 14 new test methods to `SpecialCasesTest` — bulk create/update/delete (instances, deleteAll with UUIDs), getByIdentifiers batch lookup, safe field names (SQL reserved words), upper case field names, enum filter, attribute/reference resolution by FQN, entity with same query name, primitive expressions (derived), Java keyword entity name, filter on derived attribute

## 5. Aggregation Relation Tests (20 missing)

- [x] 5.1 Add 13 new test methods to `MappedTransferAssociationAggregationTest` — single/required/multi aggregation, navigation, set/unset single, add/remove multi, implicit create (single/multi), count after removal, shared items across containers, derived filter aggregation, empty collection (separate entities per transfer to avoid required-ref conflicts)
- [x] 5.2 Add 7 new test methods to `MappedTransferCompositionAggregationTest` — single/multi composition aggregation, navigation, add/remove from composition collection, update child via updateNavigationInstanceAt, delete parent cascades to children

## 6. Association Relation Tests (13 missing)

- [x] 6.1 Add 10 new test methods to `MappedTransferAssociationAssociationTest` — single/required/multi association set/unset/reassign, required validation (IllegalArgumentException), two-way optional (create+dao ops), two-way required (create+dao ops), two-way collection (add/remove from both sides)
- [x] 6.2 Add 3 new test methods to `MappedTransferCompositionAssociationTest` — single composition (create/delete child), multi composition (create/delete/add), required composition (create/validate missing)

## 7. Function Tests (12 missing)

- [x] 7.1 Add 12 missing test methods to `MappedTransferFunctionsTest` — booleans, Kleene logic, dates, times, timestamps, timestamp-as-string, enums, instance (kindOf/typeOf), collection (count/min/max/sum/avg), boolean aggregators (anyTrue/allTrue/anyFalse/allFalse), member (memberOf), first (heads)

## 8. Filter Tests (7 missing)

- [x] 8.1 Add 7 missing test methods to `MappedTransferFiltersTest` — scaled number, timestamp, time, enum filters; filter by non-existent attribute, navigation filter (via derived attributes), aggregated filter (derived relation with !filter and !count)

## 9. Association Entity Tests (12 missing)

- [x] 9.1 Add 12 missing test methods to `AssociationRelationshipsTest` — required enforcement, reassign single, bidirectional (two-way), delete unsets association, shared target, self-referencing, empty navigation, inheritance, idempotent add, set replaces, remove from empty, multi cardinality

## 10. Remaining Gap Tests (18 missing)

- [x] 10.1 Add 4 missing test methods to `MappedTransferPrimitivesTest` — additional primitive edge cases
- [x] 10.2 Add 4 missing test methods to `SalesModelTest` — complex sales queries with derived totals
- [x] 10.3 Add 3 missing test methods to `MappedTransferNavigationTest` — deep navigation paths
- [x] 10.4 Add 2 missing test methods to `MappedTransferCastingFunctionsTest` — additional casting operations
- [x] 10.5 Add 1 missing test method to `FilterCountTest` — additional filter count predicate
- [x] 10.6 Add 1 missing test method to `MappedTransferContainerTest` — additional container navigation
- [x] 10.7 Add 1 missing test method to `MappedTransferOptimisticLockTest` — additional lock scenario
- [x] 10.8 Add 1 missing test method to `MappedTransferPagingTest` — additional pagination scenario
- [x] 10.9 Add 1 missing test method to `TaskModelTest` — additional task dependency scenario
