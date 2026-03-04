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
