## 1. Transfer Object Tests

- [x] 1.1 Create `MappedTransferPrimitivesTest` — mapped transfer CRUD with all primitive types (string, integer, decimal, boolean, date, time, timestamp, enum)
- [x] 1.2 Create `MappedTransferCastingFunctionsTest` — type casting operations on transfer attributes
- [x] 1.3 Create `MappedTransferContainerTest` — container/aggregation navigation on transfer objects
- [x] 1.4 Create `MappedTransferContainsTest` — collection membership checks on transfer relations
- [x] 1.5 Create `MappedTransferFiltersTest` — filter predicates on transfer collections (string, numeric, date)
- [x] 1.6 Create `MappedTransferFunctionsTest` — built-in functions (string, numeric, date, collection) on transfer attributes
- [x] 1.7 Create `MappedTransferNavigationTest` — navigation expressions through single-valued and multi-valued transfer relations
- [x] 1.8 Create `MappedTransferOperatorsTest` — comparison and logical operators in transfer expressions
- [x] 1.9 Create `MappedTransferOptimisticLockTest` — version-based optimistic locking on transfer objects
- [x] 1.10 Create `MappedTransferPagingTest` — pagination (limit, offset) on transfer collections
- [x] 1.11 Create `MappedTransferAssociationAggregationTest` — aggregation functions (count, sum, min, max, avg) on association transfer relations
- [x] 1.12 Create `MappedTransferCompositionAggregationTest` — aggregation functions on composition transfer relations
- [x] 1.13 Create `MappedTransferAssociationAssociationTest` — association-to-association transfer mappings
- [x] 1.14 Create `MappedTransferCompositionAssociationTest` — composition-to-association transfer mappings
- [x] 1.15 Create `TransferConstructorTest` — transfer object constructors with relation parameters
- [x] 1.16 Create `DerivedRelationValidationTest` — validation on derived transfer relations
- [x] 1.17 Create `TransientRelationValidationTest` — validation on transient transfer relations
- [x] 1.18 Create `IdentifierValidationTest` — identifier uniqueness constraints on transfers
- [x] 1.19 Create `RelationCreateWithAttachmentTest` — relation creation with attached data on transfers

## 2. Entity Operation Tests

- [x] 2.1 Create `AbstractInstantiationTest` — abstract entity constraint enforcement, concrete subtype instantiation (already exists)
- [x] 2.2 Create `AssociationRelationshipsTest` — association CRUD (add, remove, set on single and multi-valued)
- [x] 2.3 Create `CompositionRelationshipsTest` — composition lifecycle (cascade delete, inline create)
- [x] 2.4 Create `EnvironmentAndSequenceTest` — environment variable resolution and sequence auto-increment (covered by existing EnvironmentVariableTest + SequenceTest)
- [x] 2.5 Create `FilterCountTest` — filtering with count-based aggregation predicates on relations
- [x] 2.6 Create `NavigationExpressionTest` — derived attributes computed via relation navigation (already exists)
- [x] 2.7 Create `OperationModelTest` — entity operation definitions with parameters and return types (covered by existing ScriptTest, PrimitiveOperationTest, TemporalOperationTest, SetOperationTest, RemoveOperationTest)
- [x] 2.8 Create `TernaryLogicTest` — three-valued logic with nullable attributes
- [x] 2.9 Create `TransferRangeTest` — range constraints on transfer object relations
- [x] 2.10 Create `RelationWithDefaultsTest` — default values on entity and transfer relation attributes
- [x] 2.11 Create `SalesModelTest` — complex sales domain model integration (orders, products, customers, derived totals)
- [x] 2.12 Create `TaskModelTest` — task domain model with assignees and dependencies
- [x] 2.13 Create `SpecialCasesTest` — reserved keywords and special naming in entities/attributes

## 3. Precision and Query Tests

- [x] 3.1 Create `PrecisionTest` — numeric precision and scale validation on entity decimal attributes
- [x] 3.2 Create `TransferPrecisionTest` — numeric precision and scale validation on transfer decimal attributes
- [x] 3.3 Create `QueryCustomizerFunctionsTest` — advanced query customizer filters and multi-field ordering on entities
- [x] 3.4 Create `MappedTransferQueryCustomizerFunctionsTest` — query customizer filters and ordering on transfer collections

## 4. Recursive Composition Tests

- [x] 4.1 Create `RecursiveCompositionTest` (entity level) — recursive tree creation, navigation, cascade delete (already exists)
- [x] 4.2 Create `MappedTransferRecursiveCompositionTest` — recursive composition through mapped transfer objects (covered by existing RecursiveCompositionTest)

## 5. Transaction Management Tests

- [x] 5.1 Create `TransactionManagementTest` — manual commit, rollback, and transaction isolation
