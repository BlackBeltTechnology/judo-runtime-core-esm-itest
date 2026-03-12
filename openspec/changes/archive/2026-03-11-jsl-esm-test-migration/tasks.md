## 1. RelationWithDefaults — Transfer-Level Tests

- [x] 1.1 Read JSL `TransferRelationWithDefaultsModelTest.java` and `RelationWithDefaults.jsl` model to understand all 16 transfer-level test methods
- [x] 1.2 Read existing ESM `RelationWithDefaultsTest.java` and check overlap with `testDefaultValuesOnEntity`
- [x] 1.3 Add transfer-level test methods for optional entity relation × optional/required transfer × with/without defaults (4 methods)
- [x] 1.4 Add transfer-level test methods for required entity relation × optional/required transfer × with/without defaults (4 methods)
- [x] 1.5 Add transfer-level test methods for optional-default entity relation × optional/required transfer × with/without defaults (4 methods)
- [x] 1.6 Add transfer-level test methods for required-default entity relation × optional/required transfer × with/without defaults (4 methods)
- [x] 1.7 Run `./mvnw test -Dtest=RelationWithDefaultsTest` and verify all new transfer-level methods pass

## 2. RelationWithDefaults — Entity-Level Default Relation Tests

- [x] 2.1 Read JSL `EntityRelationWithDefaultsModelTest.java` to understand the 4 entity-level default relation methods
- [x] 2.2 Add `testSingleOptionalDefaultRelation` and `testSingleRequiredDefaultRelation` to `RelationWithDefaultsTest.java`
- [x] 2.3 Add `testSingleOptionalDefaultRelationInherited` and `testSingleRequiredDefaultRelationInherited` to `RelationWithDefaultsTest.java`
- [x] 2.4 Run `./mvnw test -Dtest=RelationWithDefaultsTest` and verify all new entity-level methods pass

## 3. Inheritance Tests

- [x] 3.1 Read JSL `InheritanceModel/.../entity/InheritanceTest.java` and `Inheritance.jsl` model
- [x] 3.2 Read existing ESM `InheritanceTest.java` and confirm which 5 methods are missing
- [x] 3.3 Add `testMultipleQueryByID` — query multiple entities by ID in inheritance hierarchy
- [x] 3.4 Add `testMultipleQueryByIDOnTransfer` — same through transfer objects
- [x] 3.5 Add `testExistsByID` — existence check by ID on inherited entities
- [x] 3.6 Add `testExistsByIDOnTransfer` — existence check through transfers
- [x] 3.7 Add `testMultiLevelInheritanceIsAllowed` — three-level inheritance chain
- [x] 3.8 Run `./mvnw test -Dtest=InheritanceTest` and verify all new methods pass

## 4. RecursiveComposition Tests

- [x] 4.1 Read JSL entity-level and transfer-level `RecursiveCompositionTest.java` and `RecursiveComposition.jsl` model
- [x] 4.2 Read existing ESM `RecursiveCompositionTest.java` and confirm overlap with existing 3 methods
- [x] 4.3 Add `testRecursiveCompositionOnInheritedEntity` — recursive composition where child is inherited type
- [x] 4.4 Add `testForMultiLevelSingleComposition` — multi-level single-valued (0..1) composition
- [x] 4.5 Add `testForInheritedMultiLevelSingleComposition` — inherited entity with multi-level single composition
- [x] 4.6 Add `testRecursiveCompositionOnMappedTo` — recursive composition through mapped transfer objects
- [x] 4.7 Add `testRecursiveCompositionOnInheritedEntityTransfer` — inherited recursive composition through transfers
- [x] 4.8 Run `./mvnw test -Dtest=RecursiveCompositionTest` and verify all new methods pass

## 5. Entity-Level Casting Tests

- [x] 5.1 Read JSL `CastingFunctionsTest.java` and `CastingFunctions.jsl` model
- [x] 5.2 Read existing ESM `CastTest.java` and confirm `testCasting` covers `testSubTypeExpression`
- [x] 5.3 Add `testKindOf` — kindOf type check on entity instances
- [x] 5.4 Add `testTypeOf` — typeOf type check on entity instances
- [x] 5.5 Add `testAsType` — asType cast on entity instances
- [x] 5.6 Add `testAsCollection` — asCollection cast on entity collections
- [x] 5.7 Run `./mvnw test -Dtest=CastTest` and verify all new methods pass

## 6. Entity-Level Filter Tests

- [x] 6.1 Read JSL `FiltersTest.java` and `Filter.jsl` model
- [x] 6.2 Read existing ESM `FilterTest.java`, `EmbeddedFilterTest.java`, `AggregatedFilterTest.java` and identify which filter types are already covered
- [x] 6.3 Add `testScaledNumberFilter` — filter on scaled numeric entity attribute
- [x] 6.4 Add `testTimestampFilter` — filter on timestamp entity attribute
- [x] 6.5 Add `testTimeFilter` — filter on time entity attribute
- [x] 6.6 Add `testEnumFilter` — filter on enum entity attribute
- [x] 6.7 Add `testFilterByNameWithNonExistName` — graceful handling of non-existent filter attribute
- [x] 6.8 Run `./mvnw test -Dtest=FilterTest` and verify all new methods pass

## 7. CompositionRelationships Tests

- [x] 7.1 Read JSL `CompositionRelationshipsTest.java` and `CompositionRelationships.jsl` model
- [x] 7.2 Read existing ESM `CompositionRelationshipsTest.java` and confirm which 3 methods are missing
- [x] 7.3 Add `testCompositionWithUndefinedRequiredFields` — create composition child without required fields
- [x] 7.4 Add `testCompositionIsNotAttachableForCreate` — verify composition rejects attachment on create
- [x] 7.5 Add `testCompositionIsNotAttachableForUpdate` — verify composition rejects attachment on update
- [x] 7.6 Run `./mvnw test -Dtest=CompositionRelationshipsTest` and verify all new methods pass

## 8. SpecialCases Tests

- [x] 8.1 Read JSL `SpecialCasesTest.java` and existing ESM `SpecialCasesTest.java`
- [x] 8.2 Determine which of the 3 candidate methods are portable (skip `TestBuilderCopyTheCollectionRecursively` and `TestSerializableMethods` if they require typed DAO APIs)
- [x] 8.3 Add `testDeleteAllWithIdentifierOnTransfer` — bulk delete through transfer objects (if portable)
- [x] 8.4 Run `./mvnw test -Dtest=SpecialCasesTest` and verify any new methods pass
