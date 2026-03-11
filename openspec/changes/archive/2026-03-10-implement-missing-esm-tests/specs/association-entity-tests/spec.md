## ADDED Requirements

### Requirement: Association CRUD operations
The system SHALL support full CRUD operations on entity association relations including add, remove, set on single and multi-valued associations.

#### Scenario: Add to multi-valued association
- **WHEN** an entity is added to a multi-valued association
- **THEN** the entity SHALL appear in the association collection

#### Scenario: Remove from multi-valued association
- **WHEN** an entity is removed from a multi-valued association
- **THEN** the entity SHALL no longer appear in the collection

#### Scenario: Set single-valued association
- **WHEN** a single-valued association is set to a new entity
- **THEN** the association SHALL point to the new entity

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

#### Scenario: Association cardinality enforcement
- **WHEN** more entities than allowed by cardinality are associated
- **THEN** the system SHALL enforce the cardinality constraint

#### Scenario: Association cascade behavior
- **WHEN** an entity with associations is deleted
- **THEN** the associations SHALL be handled according to cascade rules

#### Scenario: Multiple association relations
- **WHEN** an entity has multiple association relations to different types
- **THEN** all associations SHALL function independently

#### Scenario: Self-referencing association
- **WHEN** an entity has an association to its own type
- **THEN** the self-association SHALL work correctly

#### Scenario: Association with ordering
- **WHEN** a multi-valued association has an ordering defined
- **THEN** associated entities SHALL be returned in the specified order
