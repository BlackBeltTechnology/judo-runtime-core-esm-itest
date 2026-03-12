## ADDED Requirements

### Requirement: Eager loading of derived members on associations
The system SHALL support eager loading of derived/calculated attributes when navigating associations.

#### Scenario: Derived attributes loaded eagerly on associated entity
- **WHEN** an entity has an association to another entity with derived attributes
- **THEN** querying the association with eager loading SHALL include derived attribute values

### Requirement: Multi-level masking on associations
The system SHALL support applying masks at multiple levels of association traversal.

#### Scenario: Nested mask on association chain
- **WHEN** a mask is applied across multiple association levels (e.g., parent.child.grandchild)
- **THEN** only the specified attributes at each level SHALL be returned

### Requirement: Set and unset eagerly loaded relations
The system SHALL support setting and unsetting eagerly loaded relations, with the changes reflected immediately.

#### Scenario: Set then unset an eager relation
- **WHEN** an eagerly loaded relation is set and then unset
- **THEN** the relation SHALL be null/empty after unsetting
