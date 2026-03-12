## ADDED Requirements

### Requirement: Static navigation expressions
The system SHALL support static navigation expressions that traverse entity relations from a static context.

#### Scenario: Static navigation resolves through entity relations
- **WHEN** a derived attribute uses a static navigation expression (e.g., Model::Entity.relation.attribute)
- **THEN** the navigation SHALL resolve to the correct values

### Requirement: Ancestor filter count
The system SHALL support counting filtered results through ancestor/parent navigation paths.

#### Scenario: Filter count through ancestor navigation
- **WHEN** a count expression uses a filter on entities reached through ancestor navigation
- **THEN** the count SHALL reflect only entities matching the filter
