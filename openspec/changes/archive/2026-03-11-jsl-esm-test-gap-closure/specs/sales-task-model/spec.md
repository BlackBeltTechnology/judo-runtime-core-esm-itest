## ADDED Requirements

### Requirement: Error handling for invalid default values in domain model
The system SHALL handle errors gracefully when default value expressions evaluate to invalid results.

#### Scenario: Default value violates constraint
- **WHEN** an entity instance is created and its default value expression produces a value that violates a constraint
- **THEN** the system SHALL throw an appropriate validation exception

### Requirement: Error handling for inheritance in domain model
The system SHALL handle errors related to inheritance chain validation.

#### Scenario: Inheritance chain error
- **WHEN** an invalid operation is attempted on an entity within an inheritance hierarchy
- **THEN** the system SHALL throw an appropriate exception

### Requirement: Imported entity types
The system SHALL support entity types that reference entities from other packages or models within the same model namespace.

#### Scenario: Entity references cross-package entity
- **WHEN** an entity has a relation to an entity defined in a different package
- **THEN** CRUD operations SHALL work correctly across the package boundary

### Requirement: Navigation on static collections
The system SHALL support navigating relations on statically-accessed entity collections.

#### Scenario: Navigate relation on static entity collection
- **WHEN** a derived expression navigates a relation on a static entity collection (Model::Entity.relation)
- **THEN** the navigation SHALL resolve and return correct results

### Requirement: Nested sum derived expressions
The system SHALL support derived attributes that compute sums of other sum-derived attributes.

#### Scenario: Sum of sums derived attribute
- **WHEN** an entity has a derived attribute that sums another derived sum attribute
- **THEN** the value SHALL equal the sum of sums

### Requirement: Sum derived combined with other derived expressions
The system SHALL support derived attributes that combine sum aggregations with other derived expressions.

#### Scenario: Sum derived with other derived
- **WHEN** an entity has a derived attribute combining sum with another derived expression
- **THEN** the computed value SHALL be correct
