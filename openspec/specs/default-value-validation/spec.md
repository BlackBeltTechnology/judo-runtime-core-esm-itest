## ADDED Requirements

### Requirement: Validation failure on invalid default values
The system SHALL validate default value expressions and reject entities with invalid defaults at runtime.

#### Scenario: Invalid default value expression causes validation error
- **WHEN** an entity attribute has a default expression that produces an invalid value (e.g., violates constraints)
- **THEN** the system SHALL throw a validation exception when the default is applied
