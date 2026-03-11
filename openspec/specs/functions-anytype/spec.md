## ADDED Requirements

### Requirement: Any type function at entity level
The system SHALL support the any() function to retrieve an arbitrary instance from a collection or entity type.

#### Scenario: any() returns one instance from entity type
- **WHEN** the any() function is called on an entity type with multiple instances
- **THEN** it SHALL return exactly one instance (non-deterministic which)

#### Scenario: any() returns undefined when no instances exist
- **WHEN** the any() function is called on an entity type with no instances
- **THEN** it SHALL return undefined/null
