# dao-integration-tests Specification

## Purpose

Validates the JUDO runtime's RDBMS-backed DAO layer through end-to-end integration tests. Each test programmatically constructs an ESM or PSM model, transforms it into a database schema, and exercises `DAO` CRUD operations, queries, filters, relations, inheritance, expressions, scripts, and validation against HSQLDB or PostgreSQL.

## Architecture

All DAO integration tests live under `hu.blackbelt.judo.runtime.core.dao.rdbms` in `src/test/java`. They share a common pattern:

1. Annotated with `@ExtendWith(JudoDatasourceSingletonExtension.class)` and `@ExtendWith(JudoRuntimeExtension.class)`
2. Build models using fluent builders from `judo-meta-esm` (e.g., `newEntityTypeBuilder()`, `newStringTypeBuilder()`) or `judo-meta-psm`
3. Call `runtimeFixture.init(model, datasourceFixture)` to run the full transformation pipeline
4. Obtain `DAO` via `runtimeFixture.getDao()` and perform operations using `Payload.map(...)` for data
5. Assert results using Hamcrest matchers and JUnit 5 assertions
6. Tear down via `runtimeFixture.dropDatabase()` in `@AfterEach`

Key API types used: `DAO<EClass, Serializable>`, `Payload`, `EClass`, `EReference`, `EAttribute`, `InstanceCollector`, `QueryFactory`, `Dispatcher`

## Requirements

### Requirement: Entity CRUD operations

The DAO SHALL support creating, reading, updating, and deleting entity instances through transfer objects.

#### Scenario: Create and retrieve entity

- **GIVEN** an initialized model with an entity type and mapped transfer object
- **WHEN** `dao.create(transferObjectType, Payload.map("field", value))` is called
- **THEN** the returned `Payload` contains a generated identifier and the provided field value, and `dao.getByIdentifier()` returns the same entity

#### Scenario: Update entity attribute

- **GIVEN** a created entity instance
- **WHEN** `dao.update(transferObjectType, payload)` is called with a modified attribute
- **THEN** the attribute is persisted and subsequent reads reflect the new value

#### Scenario: Delete entity

- **GIVEN** a created entity instance
- **WHEN** `dao.delete(transferObjectType, payload)` is called
- **THEN** the entity is removed and `dao.getByIdentifier()` returns empty

### Requirement: Default values

The DAO SHALL populate attributes with default values when not explicitly provided during creation.

#### Scenario: Entity with default string and numeric values

- **GIVEN** an entity type with `DataMember` attributes having `defaultExpression` set
- **WHEN** `dao.create()` is called without specifying those attributes
- **THEN** the returned Payload contains the default values

### Requirement: Containment relations

The DAO SHALL support composite (containment) relations where child entities are lifecycle-managed by their parent.

#### Scenario: Create parent with contained children

- **GIVEN** a model with entity A containing entity B via a containment relation
- **WHEN** a parent is created with nested child payloads
- **THEN** both parent and children are persisted, and deleting the parent cascades to children

### Requirement: One-way and two-way relations

The DAO SHALL support navigation of one-way references and bidirectional (two-way) associations with correct back-reference maintenance.

#### Scenario: Two-way relation navigation

- **GIVEN** entities A and B with a two-way relation
- **WHEN** A is linked to B
- **THEN** navigating from B back to A returns the linked instance

### Requirement: Cardinality enforcement

The DAO SHALL enforce relation cardinalities (0..1, 1..1, 0..*, required) during create and update operations.

#### Scenario: Required single relation violation

- **GIVEN** an entity with a required (1..1) relation
- **WHEN** `dao.create()` is called without providing the required relation
- **THEN** a validation error is raised

### Requirement: Query filtering

The DAO SHALL support filtering query results by attribute values using filter expressions.

#### Scenario: Filter by string equality

- **GIVEN** multiple entity instances with different string attribute values
- **WHEN** a query is executed with a string equality filter
- **THEN** only matching instances are returned

#### Scenario: Filter on derived aggregated expression

- **GIVEN** entities with derived attributes computed from aggregated related data
- **WHEN** a filter is applied on the derived attribute
- **THEN** results are correctly filtered based on the computed values

### Requirement: Pagination and ordering

The DAO SHALL support limiting result sets with offset/limit and ordering by attribute values.

#### Scenario: Paginated query

- **GIVEN** 10 entity instances
- **WHEN** a query is executed with `limit=3` and `offset=2`
- **THEN** exactly 3 results are returned starting from the 3rd instance

#### Scenario: Ordered results

- **GIVEN** multiple entity instances with varying attribute values
- **WHEN** a query is executed with ascending order on an attribute
- **THEN** results are returned in ascending order of that attribute

### Requirement: Inheritance support

The DAO SHALL correctly handle single and multiple entity type inheritance, including polymorphic queries and attribute inheritance.

#### Scenario: Query returns subtypes

- **GIVEN** entity type B extends entity type A
- **WHEN** `dao.getAllOf(A)` is called
- **THEN** instances of both A and B are returned

### Requirement: Optimistic locking

The DAO SHALL support optimistic locking to detect concurrent modifications.

#### Scenario: Concurrent update conflict

- **GIVEN** an entity instance with a version attribute
- **WHEN** two concurrent updates are attempted with the same version
- **THEN** the second update fails with a locking exception

### Requirement: Expression evaluation

The DAO SHALL evaluate derived attributes and navigation expressions defined in the model.

#### Scenario: Derived attribute via navigation expression

- **GIVEN** an entity with a derived attribute defined as a navigation expression across relations
- **WHEN** the entity is queried
- **THEN** the derived attribute value is correctly computed from the related data

### Requirement: Temporal operations

The DAO SHALL correctly store and query temporal types (`LocalDate`, `LocalDateTime`, `LocalTime`, timestamps).

#### Scenario: Date filtering

- **GIVEN** entities with date attributes
- **WHEN** a filter for dates after a specific date is applied
- **THEN** only entities with dates after that date are returned

### Requirement: Script execution

The DAO/Dispatcher SHALL execute bound operation scripts that perform data manipulation and return results.

#### Scenario: Script-based operation

- **GIVEN** a model with a transfer object operation bound to a script
- **WHEN** the operation is invoked via the dispatcher
- **THEN** the script executes, performs DAO operations, and returns the expected payload

### Requirement: Partial updates

The DAO SHALL support updating only specified attributes without overwriting unmodified fields.

#### Scenario: Partial attribute update

- **GIVEN** an entity with attributes `a`, `b`, `c` all set
- **WHEN** `dao.update()` is called with only attribute `a` modified
- **THEN** attributes `b` and `c` retain their original values

### Requirement: Primitive type validation

The DAO SHALL validate primitive type constraints (string max length, numeric precision/scale, required fields) during create and update.

#### Scenario: String exceeds max length

- **GIVEN** a string attribute with `maxLength=10`
- **WHEN** `dao.create()` is called with a 15-character string value
- **THEN** a validation error is raised

### Requirement: Stateful flag tracking

The DAO SHALL track entity state flags to distinguish between new, persisted, and modified entities.

#### Scenario: Stateful entity lifecycle

- **GIVEN** an entity type with stateful flag enabled
- **WHEN** an entity is created, then modified
- **THEN** the state flag reflects the current lifecycle stage

### Requirement: Recursive containment

The DAO SHALL support self-referential containment relations (e.g., tree structures where an entity contains instances of its own type).

#### Scenario: Tree structure CRUD

- **GIVEN** entity X with containment relation `x: X [0..1]` and `xs: X [*]`
- **WHEN** a nested tree of X instances is created
- **THEN** all levels are persisted and navigable, and deleting a parent cascades to all nested children

### Requirement: Set operations

The DAO SHALL support set-theoretic operations (union, intersection, difference) on query results.

#### Scenario: Set difference

- **GIVEN** two query result sets with overlapping entities
- **WHEN** a set difference operation is applied
- **THEN** the result contains only entities in the first set but not the second

### Requirement: Hungarian string comparison

The DAO SHALL support locale-specific string comparison for Hungarian character ordering.

#### Scenario: Hungarian alphabetical order

- **GIVEN** entities with Hungarian string attributes containing characters like cs, gy, ny, sz, zs
- **WHEN** ordered by the string attribute using Hungarian collation
- **THEN** results follow Hungarian alphabetical ordering rules

### Requirement: Parameterized queries

The DAO SHALL support queries with runtime parameters that filter or customize results.

#### Scenario: Parameterized filter query

- **GIVEN** a parameterized query definition accepting a string parameter
- **WHEN** the query is executed with a specific parameter value
- **THEN** results are filtered according to the parameter

### Requirement: Abstract entity instantiation

The system SHALL enforce abstract entity constraints, preventing direct instantiation of abstract entity types while allowing instantiation of concrete subtypes.

#### Scenario: Reject direct instantiation of abstract entity

- **WHEN** a DAO create operation targets an abstract entity type
- **THEN** the system SHALL raise an error

#### Scenario: Allow instantiation of concrete subtype of abstract entity

- **WHEN** a DAO create operation targets a concrete subtype of an abstract entity
- **THEN** the entity SHALL be created successfully with all inherited attributes

### Requirement: Association relationship operations

The system SHALL support CRUD operations on association relationships between entities, including add, remove, and set operations on both single-valued and multi-valued associations.

#### Scenario: Add and remove association references

- **WHEN** an entity's association relation is modified by adding or removing references
- **THEN** the association links SHALL be updated without affecting the referenced entities' lifecycle

#### Scenario: Set single-valued association

- **WHEN** a single-valued association is set to a different target entity
- **THEN** the association SHALL point to the new target

#### Scenario: Add to multi-valued association

- **WHEN** an entity is added to a multi-valued association
- **THEN** the entity SHALL appear in the association collection

#### Scenario: Remove from multi-valued association

- **WHEN** an entity is removed from a multi-valued association
- **THEN** the entity SHALL no longer appear in the collection

#### Scenario: Unset single-valued association

- **WHEN** a single-valued association is set to null
- **THEN** the association SHALL be empty

#### Scenario: Required association enforcement

- **WHEN** a required association is not set during entity creation
- **THEN** the system SHALL reject the operation

#### Scenario: Association with inheritance

- **WHEN** associations involve entities with inheritance hierarchies
- **THEN** the system SHALL correctly handle polymorphic associations

#### Scenario: Bidirectional association operations

- **WHEN** one side of a bidirectional association is modified
- **THEN** the other side SHALL reflect the change

#### Scenario: Association cascade behavior

- **WHEN** an entity with associations is deleted
- **THEN** the associations SHALL be handled according to cascade rules

#### Scenario: Self-referencing association

- **WHEN** an entity has an association to its own type
- **THEN** the self-association SHALL work correctly

### Requirement: Composition relationship operations

The system SHALL support full lifecycle management of composition relationships, where the parent entity owns the child entities.

#### Scenario: Delete parent cascades to composed children

- **WHEN** a parent entity with composed children is deleted
- **THEN** all composed child entities SHALL also be deleted

#### Scenario: Create entity with inline composed children

- **WHEN** an entity is created with composed children provided inline
- **THEN** both parent and children SHALL be persisted with the composition link

#### Scenario: Required composition enforcement

- **WHEN** an entity is created without a required composition relation
- **THEN** the system SHALL reject the operation with a validation error

#### Scenario: Remove required composition

- **WHEN** a required composition relation is removed from an entity
- **THEN** the system SHALL reject the operation

#### Scenario: Composition masks

- **WHEN** a mask is applied that includes/excludes composition attributes
- **THEN** only the specified attributes SHALL be present in the nested result

#### Scenario: Bidirectional composition navigation

- **WHEN** a bidirectional composition is created
- **THEN** both the parent and child SHALL be navigable from each other

#### Scenario: Update composition with removed IDs

- **WHEN** a composition is updated with removed child IDs
- **THEN** the specified children SHALL be deleted from the composition

#### Scenario: Delete parent with collection back-reference

- **WHEN** a parent entity is deleted that has collection back-references
- **THEN** the referenced children SHALL also be deleted

### Requirement: Environment variable and sequence resolution

The system SHALL resolve environment variables and auto-increment sequences in entity attribute expressions.

#### Scenario: Resolve environment variable in derived attribute

- **WHEN** an entity has a derived attribute expression referencing an environment variable
- **THEN** the attribute value SHALL resolve to the current value of that variable

#### Scenario: Auto-increment sequence on entity creation

- **WHEN** an entity with a sequence-backed attribute is created
- **THEN** the attribute SHALL receive the next value from the sequence

### Requirement: Filter with count aggregation

The system SHALL support filtering entity collections using count-based aggregation predicates on relations.

#### Scenario: Filter entities by count of related objects

- **WHEN** a filter predicate uses count aggregation on a relation (e.g., "entities with more than 3 children")
- **THEN** only entities satisfying the count condition SHALL be returned

### Requirement: Navigation expressions on entities

The system SHALL support navigation expressions that traverse entity relations to compute derived attributes.

#### Scenario: Derive attribute value through relation navigation

- **WHEN** an entity has a derived attribute defined as a navigation expression through a relation
- **THEN** the derived value SHALL reflect the navigated target's attribute value

### Requirement: Entity operation definitions

The system SHALL support defining and executing operations (bound actions) on entities with input parameters and return types.

#### Scenario: Execute entity operation with parameters

- **WHEN** an operation defined on an entity is invoked with valid parameters
- **THEN** the operation SHALL execute and return the expected result

### Requirement: Ternary logic with nullable attributes

The system SHALL correctly evaluate three-valued (ternary) logic for expressions involving nullable attributes.

#### Scenario: Boolean expression with null operand

- **WHEN** a boolean expression involves a null attribute value
- **THEN** the result SHALL follow SQL three-valued logic (null AND false = false, null OR true = true, null AND true = null)

### Requirement: Relation with default values

The system SHALL support default values on relation attributes for both entities and transfer objects.

#### Scenario: Create entity with default relation value

- **WHEN** an entity is created without explicitly setting a relation that has a default
- **THEN** the relation SHALL be populated with the default value

### Requirement: Sales domain model integration

The system SHALL correctly handle a complex sales domain model with multiple entity types, relations, and derived attributes.

#### Scenario: End-to-end sales workflow

- **WHEN** orders, products, and customers are created and linked in a sales domain model
- **THEN** derived attributes (totals, aggregations) SHALL compute correctly across the relation graph

#### Scenario: Complex sales queries

- **WHEN** complex queries are run on the sales model (product totals, customer orders, derived summaries)
- **THEN** the system SHALL return correct computed results

### Requirement: Task domain model integration

The system SHALL correctly handle a task domain model with entities, relationships, and domain-specific logic.

#### Scenario: Task CRUD with relationships

- **WHEN** tasks are created with assignees and dependencies
- **THEN** all relationships and derived attributes SHALL be correctly persisted and queryable

### Requirement: Special case handling

The system SHALL correctly handle reserved keywords, special naming conventions, and edge cases in entity and attribute names.

#### Scenario: Entity with reserved keyword name

- **WHEN** an entity or attribute uses a name that is a reserved keyword (e.g., "order", "select")
- **THEN** the system SHALL correctly escape the name in SQL and handle CRUD operations without errors

#### Scenario: Upper case field names

- **WHEN** an entity or attribute uses upper case naming
- **THEN** the system SHALL preserve the casing in operations

#### Scenario: Entity with same query name

- **WHEN** an entity has the same name as a query
- **THEN** both SHALL function correctly without ambiguity

### Requirement: Numeric precision validation on entities

The system SHALL enforce precision and scale constraints on numeric (decimal) entity attributes.

#### Scenario: Accept value within precision limits

- **WHEN** a decimal attribute value is set within the defined precision and scale
- **THEN** the value SHALL be stored without modification

#### Scenario: Reject value exceeding precision

- **WHEN** a decimal attribute value exceeds the defined precision (too many digits)
- **THEN** the system SHALL raise a validation error

#### Scenario: Reject value exceeding scale

- **WHEN** a decimal attribute value exceeds the defined scale (too many decimal places)
- **THEN** the system SHALL raise a validation error or round appropriately

### Requirement: Numeric precision validation on transfers

The system SHALL enforce precision and scale constraints on numeric attributes of mapped transfer objects.

#### Scenario: Transfer precision validation mirrors entity validation

- **WHEN** a decimal attribute on a transfer object exceeds the defined precision or scale
- **THEN** the system SHALL raise a validation error consistent with entity-level behavior

### Requirement: Query customizer functions on entities

The system SHALL support advanced query customizer functions for filtering and sorting entity collections.

#### Scenario: Order by single field ascending

- **WHEN** a query customizer specifies ascending order on a stored attribute
- **THEN** results SHALL be returned in ascending order of that attribute

#### Scenario: Order by single field descending

- **WHEN** a query customizer specifies descending order on a stored attribute
- **THEN** results SHALL be returned in descending order of that attribute

#### Scenario: Order by multiple fields

- **WHEN** a query customizer specifies ordering on multiple attributes
- **THEN** results SHALL be ordered by the first field, then by subsequent fields for ties

#### Scenario: Order by derived attribute

- **WHEN** a query customizer specifies ordering on a derived (computed) attribute
- **THEN** results SHALL be ordered by the computed value

#### Scenario: Order by aggregated-derived attribute

- **WHEN** a query customizer specifies ordering on an aggregated-derived attribute
- **THEN** results SHALL be ordered by the aggregated value

#### Scenario: Apply mask to entity query

- **WHEN** a query customizer includes a mask selecting specific attributes
- **THEN** only the masked attributes SHALL be populated in the result

#### Scenario: Clear, copy, and append filter operations

- **WHEN** filter operations (clear, copy, append) are applied to query customizers
- **THEN** the query SHALL behave according to the modified filter state

### Requirement: Query customizer functions on transfers

The system SHALL support query customizer functions on mapped transfer object collections.

#### Scenario: Transfer ordering (ascending, descending, derived, multi-field)

- **WHEN** a transfer query customizer specifies ordering
- **THEN** transfer results SHALL be ordered according to the specified sort

#### Scenario: Transfer execution order and masks

- **WHEN** multiple query customizer operations are applied in a specific order with masks
- **THEN** operations SHALL execute in the defined order with only masked attributes returned

### Requirement: Recursive composition at entity level

The system SHALL support recursive composition structures where an entity type contains a collection of itself (tree/hierarchy pattern).

#### Scenario: Create recursive tree structure

- **WHEN** entities are created in a recursive parent-child composition
- **THEN** the tree structure SHALL be correctly persisted with all parent-child links

#### Scenario: Navigate recursive composition

- **WHEN** a recursive composition tree is queried
- **THEN** navigation from parent to children and from children to their children SHALL return the correct entities at each level

#### Scenario: Delete node in recursive composition

- **WHEN** a node in a recursive composition tree is deleted
- **THEN** all descendant nodes SHALL be cascade-deleted (composition ownership)

### Requirement: Recursive composition at mapped transfer level

The system SHALL support recursive composition structures exposed through mapped transfer objects.

#### Scenario: Create and navigate recursive tree through transfers

- **WHEN** transfer objects are created in a recursive parent-child composition
- **THEN** the underlying entity tree SHALL be correctly persisted and navigable through transfer relations

#### Scenario: Update node in recursive transfer tree

- **WHEN** a node in a recursive transfer composition tree is updated
- **THEN** the change SHALL be persisted to the underlying entity without affecting the tree structure

### Requirement: Manual transaction commit

The system SHALL support explicit transaction commit, persisting all changes made within the transaction boundary.

#### Scenario: Commit transaction persists entity changes

- **WHEN** entities are created or modified within a manually managed transaction and the transaction is committed
- **THEN** all changes SHALL be visible in subsequent queries

### Requirement: Manual transaction rollback

The system SHALL support explicit transaction rollback, discarding all changes made within the transaction boundary.

#### Scenario: Rollback transaction discards entity changes

- **WHEN** entities are created or modified within a manually managed transaction and the transaction is rolled back
- **THEN** none of the changes SHALL be visible in subsequent queries

### Requirement: Transaction isolation

The system SHALL ensure that uncommitted changes within a transaction are not visible to other transactions.

#### Scenario: Uncommitted changes are isolated

- **WHEN** an entity is created within an uncommitted transaction
- **THEN** queries from outside that transaction SHALL NOT see the uncommitted entity

### Requirement: Mapped transfer primitives CRUD

The system SHALL support creating, reading, updating, and deleting mapped transfer objects with primitive attributes (string, integer, decimal, boolean, date, time, timestamp, enumeration).

#### Scenario: Create and read mapped transfer with all primitive types

- **WHEN** a mapped transfer object is created with values for all supported primitive types
- **THEN** all values SHALL be persisted and retrievable through the transfer DAO

#### Scenario: Update mapped transfer primitive attributes

- **WHEN** a mapped transfer object's primitive attributes are updated
- **THEN** the underlying entity's stored attributes SHALL reflect the new values

#### Scenario: Additional primitive CRUD operations

- **WHEN** additional primitive type edge cases are tested (null handling, boundary values, type conversions)
- **THEN** the system SHALL handle them correctly

### Requirement: Mapped transfer casting functions

The system SHALL support type casting operations on mapped transfer object attributes.

#### Scenario: Cast integer attribute to decimal through transfer

- **WHEN** a transfer object exposes a derived attribute that casts an integer entity attribute to decimal
- **THEN** the transfer attribute SHALL return the correctly cast decimal value

#### Scenario: Additional casting operations

- **WHEN** additional type casting operations are applied (numeric-to-string, date-to-string)
- **THEN** the system SHALL produce correctly cast values

### Requirement: Mapped transfer container operations

The system SHALL support container/aggregation functions on mapped transfer objects, allowing navigation from a contained object to its container.

#### Scenario: Navigate from contained transfer to container

- **WHEN** a transfer object is contained within another transfer object via composition
- **THEN** the contained object SHALL be able to resolve its container

### Requirement: Mapped transfer contains operations

The system SHALL support membership/contains checks on mapped transfer object collections.

#### Scenario: Check collection membership through transfer

- **WHEN** a contains check is performed on a transfer object's collection relation
- **THEN** the result SHALL correctly indicate whether the target element is in the collection

### Requirement: Mapped transfer filters

The system SHALL support filtering mapped transfer object collections using predicates on their attributes.

#### Scenario: Filter transfer objects by string attribute

- **WHEN** a filter predicate is applied to a transfer collection on a string attribute
- **THEN** only transfer objects matching the predicate SHALL be returned

#### Scenario: Filter transfer objects by numeric range

- **WHEN** a filter predicate with numeric comparison is applied to a transfer collection
- **THEN** only transfer objects within the specified range SHALL be returned

#### Scenario: Filter by scaled number, timestamp, time, and enum

- **WHEN** filter predicates are applied to scaled numeric, timestamp, time, or enum attributes
- **THEN** the system SHALL correctly filter by the respective type

#### Scenario: Navigation filter

- **WHEN** a filter navigates through a relation to filter by a related attribute
- **THEN** the system SHALL correctly apply the navigation filter

#### Scenario: Aggregated filter

- **WHEN** a filter uses an aggregation function (count, sum, etc.) as a predicate
- **THEN** the system SHALL correctly filter by the aggregated value

### Requirement: Mapped transfer functions

The system SHALL support built-in functions (string, numeric, date, collection, boolean) on mapped transfer object attributes.

#### Scenario: String functions on transfer attributes

- **WHEN** string functions (toLowerCase, toUpperCase, trim, substring, length) are applied to transfer attributes
- **THEN** the results SHALL match the expected string transformations

#### Scenario: Numeric functions on transfer attributes

- **WHEN** numeric functions (round, floor, ceil, abs) are applied to transfer attributes
- **THEN** the results SHALL match the expected numeric computations

#### Scenario: Collection functions on transfer relations

- **WHEN** collection functions (count, sum, min, max, avg) are applied to transfer relations
- **THEN** the results SHALL match the expected aggregation values

#### Scenario: Boolean and Kleene logic functions

- **WHEN** boolean functions and Kleene logic operations involving null values are applied
- **THEN** the system SHALL follow three-valued logic rules

#### Scenario: Temporal functions (date, time, timestamp)

- **WHEN** temporal functions are applied to date, time, and timestamp attributes
- **THEN** the system SHALL compute correct temporal results

#### Scenario: Enum functions

- **WHEN** enum functions are applied to transfer attributes
- **THEN** the system SHALL return correct enum values

#### Scenario: Instance functions (kindOf, typeOf)

- **WHEN** instance-level functions are invoked on a transfer object
- **THEN** the system SHALL return correct results for the specific instance

#### Scenario: Boolean aggregators (anyTrue, allTrue, anyFalse, allFalse)

- **WHEN** boolean aggregators are applied to a collection of boolean attributes
- **THEN** the system SHALL return correct aggregated boolean results

#### Scenario: Member and first functions

- **WHEN** member check or first-element retrieval is performed on transfer collections
- **THEN** the system SHALL return correct results

### Requirement: Mapped transfer navigation

The system SHALL support navigation expressions on mapped transfer objects, allowing traversal through relation chains.

#### Scenario: Navigate through single-valued transfer relation

- **WHEN** a transfer object has a mapped single-valued relation
- **THEN** navigation through that relation SHALL return the related transfer object

#### Scenario: Navigate through multi-valued transfer relation

- **WHEN** a transfer object has a mapped multi-valued relation
- **THEN** navigation through that relation SHALL return the collection of related transfer objects

#### Scenario: Deep navigation paths

- **WHEN** navigation expressions traverse multiple levels of relations
- **THEN** the system SHALL resolve the full path correctly

### Requirement: Mapped transfer operators

The system SHALL support comparison and logical operators in expressions on mapped transfer objects.

#### Scenario: Comparison operators on transfer attributes

- **WHEN** comparison operators (==, !=, <, >, <=, >=) are used in transfer expressions
- **THEN** the results SHALL match standard comparison semantics

#### Scenario: Logical operators on transfer attributes

- **WHEN** logical operators (and, or, not) are used in transfer expressions
- **THEN** the results SHALL match standard logical semantics

### Requirement: Mapped transfer optimistic lock

The system SHALL support optimistic locking (version-based concurrency control) on mapped transfer objects.

#### Scenario: Concurrent update detection through transfer

- **WHEN** two concurrent updates are attempted on the same transfer object
- **THEN** the second update SHALL fail with a version conflict error

### Requirement: Mapped transfer paging

The system SHALL support pagination (limit, offset) on mapped transfer object collections.

#### Scenario: Page through transfer collection with limit and offset

- **WHEN** a transfer collection query specifies limit and offset
- **THEN** the result SHALL contain only the requested page of transfer objects

### Requirement: Association aggregation relations

The system SHALL support single, required, and multi-valued aggregation relations on association transfers.

#### Scenario: Single, required, and multi-valued aggregation

- **WHEN** aggregation relations of various cardinalities are set on association transfers
- **THEN** the aggregated entities SHALL be accessible and cardinality constraints enforced

#### Scenario: Two-way association aggregation

- **WHEN** bidirectional aggregation relations exist on associations
- **THEN** both sides SHALL be navigable and constraints enforced

#### Scenario: Implicit creation on association aggregation

- **WHEN** an association is created with inline aggregated entity data
- **THEN** the aggregated entity SHALL be created implicitly

### Requirement: Composition aggregation relations

The system SHALL support single, required, and multi-valued aggregation relations on composition transfers.

#### Scenario: Composition aggregation operations

- **WHEN** aggregation relations exist on composition transfers
- **THEN** the aggregated entities SHALL be accessible and lifecycle-managed by the composition

#### Scenario: Composition aggregation collection operations

- **WHEN** entities are added to or removed from a composition aggregation collection
- **THEN** the collection SHALL reflect the changes

### Requirement: Association-to-association transfer mappings

The system SHALL support association-to-association transfer mappings.

#### Scenario: Transfer maps association to association

- **WHEN** a transfer object maps an entity's association relation
- **THEN** the transfer relation SHALL correctly reflect the entity-level association

#### Scenario: Reassigning association singles

- **WHEN** single-valued association relations are reassigned
- **THEN** the relation SHALL point to the new entity

#### Scenario: Two-way association associations

- **WHEN** bidirectional association relations exist with optional, required, and collection sides
- **THEN** both sides SHALL be navigable and constraints enforced

### Requirement: Composition-to-association transfer mappings

The system SHALL support transfer mappings from composition relations to association relations.

#### Scenario: Transfer maps composition to association

- **WHEN** a transfer object maps an entity's composition relation as an association
- **THEN** the transfer relation SHALL correctly expose the composed objects

### Requirement: Transfer constructors

The system SHALL support transfer object constructors that accept relation parameters for initializing related objects during creation.

#### Scenario: Create transfer with nested relation via constructor

- **WHEN** a transfer object is created using a constructor that includes relation parameters
- **THEN** the related objects SHALL be created and linked in a single operation

### Requirement: Transfer validation - derived relations

The system SHALL validate constraints on derived relations of transfer objects.

#### Scenario: Validate derived relation constraint violation

- **WHEN** an operation violates a constraint on a derived transfer relation
- **THEN** the system SHALL raise a validation error

### Requirement: Transfer validation - transient relations

The system SHALL validate constraints on transient relations of transfer objects.

#### Scenario: Validate transient relation constraint

- **WHEN** a transient relation on a transfer object violates its constraint
- **THEN** the system SHALL raise a validation error

### Requirement: Transfer validation - identifiers

The system SHALL validate identifier constraints on transfer objects.

#### Scenario: Validate identifier uniqueness on transfer

- **WHEN** a transfer object is created with a duplicate identifier value
- **THEN** the system SHALL raise a validation error

### Requirement: Relation creation with attachment

The system SHALL support creating relations with attached data on transfer objects.

#### Scenario: Create relation with attachment through transfer

- **WHEN** a transfer relation is created with an attachment payload
- **THEN** the related object SHALL be created with the attached data

### Requirement: Transfer range constraints

The system SHALL enforce range constraints on transfer object relations, limiting which entities can be assigned to a relation.

#### Scenario: Derived range returns valid options

- **WHEN** a derived range is queried on a transfer relation
- **THEN** the system SHALL return only entities matching the range expression

#### Scenario: Self-related range

- **WHEN** a transfer relation has a self-referencing range
- **THEN** the system SHALL return valid options excluding the entity itself

#### Scenario: Transient relation range

- **WHEN** a transient transfer relation has a range constraint
- **THEN** the system SHALL enforce the range during assignment

#### Scenario: Collection vs single range

- **WHEN** range constraints differ between collection and single-valued relations
- **THEN** the system SHALL enforce appropriate range semantics for each

#### Scenario: Assign out-of-range value

- **WHEN** a value outside the range is assigned to a range-constrained relation
- **THEN** the system SHALL reject the operation with a validation error

#### Scenario: Containment-based range

- **WHEN** a transfer relation range is defined by containment
- **THEN** only contained entities SHALL be valid options

#### Scenario: Two-way expression range

- **WHEN** a range is defined by a two-way navigation expression
- **THEN** the range SHALL resolve correctly from both directions

### Requirement: Bulk entity operations

The system SHALL support bulk create, update, and delete operations on entities.

#### Scenario: Bulk create, update, and delete

- **WHEN** multiple entity instances are created, updated, or deleted in bulk operations
- **THEN** all instances SHALL be processed correctly

### Requirement: Enum getBy functions

The system SHALL support getBy operations that filter entities by enum attribute values.

#### Scenario: Get entity by enum value

- **WHEN** a getBy query filters on an enum attribute
- **THEN** the system SHALL return only entities with the matching enum value

### Requirement: Attribute and reference getByName

The system SHALL support getByName lookups for attributes and references.

#### Scenario: Get attribute or reference by name

- **WHEN** an attribute or reference is looked up by name
- **THEN** the system SHALL return the corresponding metadata
