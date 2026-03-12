## ADDED Requirements

### Requirement: Query abstract entities
The system SHALL allow querying abstract entity types and return instances of all concrete subtypes.

#### Scenario: Query abstract entity returns all subtypes
- **WHEN** an abstract entity type has concrete subtypes with instances
- **THEN** querying the abstract type SHALL return all instances across all subtypes

### Requirement: Relations on abstract entities with inherited entity
The system SHALL support relations defined on abstract entity types, accessible through inherited concrete entities.

#### Scenario: Relation on abstract entity accessed via concrete subtype
- **WHEN** an abstract entity defines a relation and a concrete entity inherits from it
- **THEN** instances of the concrete entity SHALL have the inherited relation navigable

### Requirement: Inherited abstract relations on concrete entity
The system SHALL allow a non-abstract entity to use relations inherited from an abstract parent entity.

#### Scenario: Concrete entity inherits and uses abstract parent relations
- **WHEN** a concrete entity inherits from an abstract entity with relations
- **THEN** creating and navigating those relations on the concrete entity SHALL work correctly

### Requirement: Inheritance from abstract entity
The system SHALL support basic inheritance where a concrete entity extends an abstract entity, inheriting all attributes and relations.

#### Scenario: Concrete entity inherits abstract entity attributes
- **WHEN** a concrete entity extends an abstract entity with stored attributes
- **THEN** instances of the concrete entity SHALL have those attributes readable and writable

### Requirement: Abstract entity instantiation prevention
The system SHALL prevent direct instantiation of abstract entity types.

#### Scenario: Creating instance of abstract entity throws error
- **WHEN** a create operation is attempted on an abstract entity type
- **THEN** the system SHALL throw an exception
