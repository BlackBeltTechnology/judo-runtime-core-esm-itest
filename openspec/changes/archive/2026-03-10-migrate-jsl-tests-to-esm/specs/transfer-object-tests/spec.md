## ADDED Requirements

### Requirement: Mapped transfer primitives CRUD
The system SHALL support creating, reading, updating, and deleting mapped transfer objects with primitive attributes (string, integer, decimal, boolean, date, time, timestamp, enumeration).

#### Scenario: Create and read mapped transfer with all primitive types
- **WHEN** a mapped transfer object is created with values for all supported primitive types
- **THEN** all values SHALL be persisted and retrievable through the transfer DAO

#### Scenario: Update mapped transfer primitive attributes
- **WHEN** a mapped transfer object's primitive attributes are updated
- **THEN** the underlying entity's stored attributes SHALL reflect the new values

### Requirement: Mapped transfer casting functions
The system SHALL support type casting operations on mapped transfer object attributes (e.g., integer to decimal, string to enum).

#### Scenario: Cast integer attribute to decimal through transfer
- **WHEN** a transfer object exposes a derived attribute that casts an integer entity attribute to decimal
- **THEN** the transfer attribute SHALL return the correctly cast decimal value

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

### Requirement: Mapped transfer functions
The system SHALL support built-in functions (string, numeric, date, collection) on mapped transfer object attributes.

#### Scenario: String functions on transfer attributes
- **WHEN** string functions (toLowerCase, toUpperCase, trim, substring, length) are applied to transfer attributes
- **THEN** the results SHALL match the expected string transformations

#### Scenario: Numeric functions on transfer attributes
- **WHEN** numeric functions (round, floor, ceil, abs) are applied to transfer attributes
- **THEN** the results SHALL match the expected numeric computations

#### Scenario: Collection functions on transfer relations
- **WHEN** collection functions (count, sum, min, max, avg) are applied to transfer relations
- **THEN** the results SHALL match the expected aggregation values

### Requirement: Mapped transfer navigation
The system SHALL support navigation expressions on mapped transfer objects, allowing traversal through relation chains.

#### Scenario: Navigate through single-valued transfer relation
- **WHEN** a transfer object has a mapped single-valued relation
- **THEN** navigation through that relation SHALL return the related transfer object

#### Scenario: Navigate through multi-valued transfer relation
- **WHEN** a transfer object has a mapped multi-valued relation
- **THEN** navigation through that relation SHALL return the collection of related transfer objects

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

### Requirement: Mapped transfer aggregation on associations
The system SHALL support aggregation functions (count, sum, min, max, avg) on association relations of mapped transfer objects.

#### Scenario: Aggregate over association transfer relation
- **WHEN** an aggregation function is applied to an association relation of a transfer object
- **THEN** the result SHALL reflect the correct aggregated value across all associated objects

### Requirement: Mapped transfer aggregation on compositions
The system SHALL support aggregation functions on composition relations of mapped transfer objects.

#### Scenario: Aggregate over composition transfer relation
- **WHEN** an aggregation function is applied to a composition relation of a transfer object
- **THEN** the result SHALL reflect the correct aggregated value across all composed objects

### Requirement: Mapped transfer association mappings
The system SHALL support association-to-association and composition-to-association transfer mappings.

#### Scenario: Transfer maps association to association
- **WHEN** a transfer object maps an entity's association relation
- **THEN** the transfer relation SHALL correctly reflect the entity-level association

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
