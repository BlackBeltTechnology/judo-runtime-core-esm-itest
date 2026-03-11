## 1. Abstract Entity Tests (new class: AbstractEntityTest.java)

- [x] 1.1 Read JSL `AbstractTest.java` and model to understand all 5 methods
- [x] 1.2 Create `AbstractEntityTest.java` with test infrastructure (annotations, setup, teardown)
- [x] 1.3 Add `testAbstractEntityQueryTest` — query abstract entity returns all concrete subtype instances
- [x] 1.4 Add `testAbstractEntityRelationsOnAbstractEntityWithInheritedEntity` — relations defined on abstract entities
- [x] 1.5 Add `testAbstractInheritedEntityRelationsOnANotAbstractEntity` — inherited abstract relations on concrete entities
- [x] 1.6 Add `testInheritanceFromAnAbstractEntity` — concrete entity inherits abstract entity attributes
- [x] 1.7 Add `testAbstractEntityInstanceThrowError` — creating abstract entity instance throws exception
- [x] 1.8 Run `./mvnw test -Dtest=AbstractEntityTest` and verify all methods pass

## 2. Composition Edge Cases (add to CompositionRelationshipsTest.java)

- [x] 2.1 Read JSL `CompositionRelationshipsTest.java` methods: testAbstractDAOOperations, testCompositionWithRemovedIds, testDeleteCompositionChainWithCollectionBackReference, testDeleteParentWithRequiredRelationBetweenCompositions, testMaskedByName
- [x] 2.2 Add `testAbstractDAOOperations` — DAO ops on abstract entities in compositions
- [x] 2.3 Add `testCompositionWithRemovedIds` — composition update with removed IDs causes deletion
- [x] 2.4 Add `testDeleteCompositionChainWithCollectionBackReference` — cascade delete with back-references
- [x] 2.5 Add `testDeleteParentWithRequiredRelationBetweenCompositions` — delete parent when compositions have required inter-relations
- [x] 2.6 ~~Add `testMaskedByName`~~ — SKIPPED: relies on typed DAO enum-based masking (EntityAMask.addByName), not portable to generic DAO
- [x] 2.7 Run tests and verify — 4/4 pass

## 3. Eager/Mask Patterns (add to AssociationRelationshipsTest.java)

- [x] 3.1 Read JSL `AssociationRelationshipsTest.java` methods: testEagerCalculatedMembers, testMultiLevelMask, testSetUnsetEagerRelation
- [x] 3.2 ~~Add `testEagerCalculatedMembers`~~ — SKIPPED: uses derived `D.all().any()` which throws "Not supported yet" in ESM subquery
- [x] 3.3 ~~Add `testMultiLevelMask`~~ — SKIPPED: relies on typed DAO AMask/BMask/CMask.addByName(), not portable to generic DAO
- [x] 3.4 Add `testSetUnsetEagerRelation` — set/unset of single and multi-valued association relations
- [x] 3.5 Run test and verify — 1/1 pass

## 4. Order-By Descending Variants (add to QueryCustomizerFunctionsTest.java)

- [x] 4.1 Read JSL `QueryCustomizerFunctionsTest.java` methods: testMultiAggregatedDerivedOrderByDescending, testMultiDerivedOrderByDescending, testMultiDerivedAndPrimitiveOrderByDescending
- [x] 4.2 Read existing ESM `QueryCustomizerFunctionsTest.java` to understand ascending counterparts
- [x] 4.3 ~~Add `testMultiAggregatedDerivedOrderByDescending`~~ — ALREADY COVERED: existing `testMultiAggregatedDerivedOrderBy` includes descending variant (lines 626-634)
- [x] 4.4 ~~Add `testMultiDerivedOrderByDescending`~~ — ALREADY COVERED: existing `testMultiDerivedOrderBy` includes descending variant (lines 566-574)
- [x] 4.5 ~~Add `testMultiDerivedAndPrimitiveOrderByDescending`~~ — ALREADY COVERED: existing `testMultiMixedPrimitiveAndDerivedOrderBy` includes descending variant (lines 673-681)
- [x] 4.6 No new tests needed — descending variants already exist in ESM

## 5. Bulk Transfer Operations (add to SpecialCasesTest.java)

- [x] 5.1 Read JSL `SpecialCasesTest.java` methods: testCreateAllOnTransfer, testUpdateAllOnTransfer, testDeleteAllWithInstancesOnTransfer, testDeleteAllWithUUIDsOnTransfer
- [x] 5.2 Add `testCreateAllOnTransfer` — bulk create through transfer objects with compositions
- [x] 5.3 Add `testUpdateAllOnTransfer` — bulk update through transfer objects
- [x] 5.4 Add `testDeleteAllWithInstancesOnTransfer` — bulk delete with instances through transfer objects
- [x] 5.5 ~~Add `testDeleteAllWithUUIDsOnTransfer`~~ — ALREADY COVERED: existing `testDeleteAllWithIdentifierOnTransfer` (line 648) covers UUID-based deleteAll through transfer type
- [x] 5.6 Run tests and verify — 3/3 pass

## 6. String Substitution (add to existing test class)

- [x] 6.1 Read JSL `PrimitivesTest.java` methods: testStringSubstitution, testStringSubstitutionOnTransfer
- [x] 6.2 ~~Add `testStringSubstitution`~~ — SKIPPED: tests typed DAO builder `withStringAttr("name %d", 1)` String.format() convenience, not a runtime feature; generic DAO passes pre-formatted strings
- [x] 6.3 ~~Add `testStringSubstitutionOnTransfer`~~ — SKIPPED: same typed DAO builder feature, not portable to generic DAO
- [x] 6.4 No new tests needed — string substitution is a typed DAO builder feature

## 7. Navigation and Filters

- [x] 7.1 Read JSL `NavigationTest.java#testStaticNavigation` and `FilterCountTest.java#testAncestorFilterCount`
- [x] 7.2 Add `testStaticNavigation` to MappedTransferNavigationTest — static `B.all()` and `self.blist.c` derived relations
- [x] 7.3 Add `testAncestorFilterCount` to FilterCountTest — filter on inherited/derived attributes with ancestor inheritance
- [x] 7.4 Run tests and verify — 2/2 pass

## 8. Functions — anyType (add to existing test class)

- [x] 8.1 Read JSL `FunctionsTest.java#testAnyType`
- [x] 8.2 Add `testAnyType` — isDefined/isUndefined/orElse functions (orElse transpiled to ternary as it's JSL sugar)
- [x] 8.3 Run test and verify — 1/1 pass

## 9. Default Value Validation

- [x] 9.1 Read JSL `DefaultValueValidationTest.java#testNotValidDefaultValueValidationTest`
- [x] 9.2 Add `testNotValidDefaultValueValidation` to PrimitiveTypeValidationTest — validates precision/scale/maxLength/regex constraints via PayloadValidator (ESM defaults bypass validator, so test exercises validator directly with equivalent invalid values)
- [x] 9.3 Run test and verify — 1/1 pass

## 10. SalesModel and TaskModel Tests

- [x] 10.1 Read JSL `SalesModelTest.java` methods: testErrorDefaultValue, testErrorInheritance, testImportedEntityType, testNavigationOnStaticCollection
- [x] 10.2 Read JSL `TaskModelTest.java` methods: testSumDerivedInSumDerived, testSumDerivedWithOtherDerived
- [x] 10.3 Read existing ESM `SalesModelTest.java` and `TaskModelTest.java` for patterns
- [x] 10.4 ~~Add `testErrorDefaultValue`~~ — SKIPPED: JSL `error` types are not an ESM concept (JSL-specific)
- [x] 10.5 ~~Add `testErrorInheritance`~~ — SKIPPED: JSL `error` types and inheritance are not an ESM concept
- [x] 10.6 ~~Add `testImportedEntityType`~~ — ALREADY COVERED: `testCrossEntityAssociationInSalesModel` covers the same pattern; JSL "import" is just cross-file reference, not applicable in ESM
- [x] 10.7 Add `testNavigationOnStaticCollection` to SalesModelTest — static `Contract.all()` and chained `.detail` navigation
- [x] 10.8 Add `testSumDerivedInSumDerived` to TaskModelTest — sum of derived sums (works in ESM unlike JSL where it's @Disabled/JNG-4150)
- [x] 10.9 Add `testSumDerivedWithOtherDerived` to TaskModelTest — sum of constant derived values
- [x] 10.10 Run tests and verify — 3/3 pass
