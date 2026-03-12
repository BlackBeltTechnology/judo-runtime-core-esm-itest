## ADDED Requirements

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

### Requirement: Composition relationship operations
The system SHALL support full lifecycle management of composition relationships, where the parent entity owns the child entities.

#### Scenario: Delete parent cascades to composed children
- **WHEN** a parent entity with composed children is deleted
- **THEN** all composed child entities SHALL also be deleted

#### Scenario: Create entity with inline composed children
- **WHEN** an entity is created with composed children provided inline
- **THEN** both parent and children SHALL be persisted with the composition link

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

### Requirement: Transfer range constraints
The system SHALL enforce range constraints on transfer object relations, limiting which entities can be assigned to a relation.

#### Scenario: Assign entity within valid range
- **WHEN** an entity within the defined range is assigned to a constrained transfer relation
- **THEN** the assignment SHALL succeed

#### Scenario: Reject entity outside valid range
- **WHEN** an entity outside the defined range is assigned to a constrained transfer relation
- **THEN** the system SHALL raise a validation error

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

### Requirement: Task domain model integration
The system SHALL correctly handle a task domain model with entities, relationships, and domain-specific logic.

#### Scenario: Task CRUD with relationships
- **WHEN** tasks are created with assignees and dependencies
- **THEN** all relationships and derived attributes SHALL be correctly persisted and queryable

### Requirement: Special case handling
The system SHALL correctly handle reserved keywords and special naming conventions in entity and attribute names.

#### Scenario: Entity with reserved keyword name
- **WHEN** an entity or attribute uses a name that is a reserved keyword (e.g., "order", "select")
- **THEN** the system SHALL correctly escape the name in SQL and handle CRUD operations without errors
