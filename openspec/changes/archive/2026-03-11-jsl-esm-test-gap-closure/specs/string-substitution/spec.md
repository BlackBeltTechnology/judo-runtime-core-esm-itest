## ADDED Requirements

### Requirement: String substitution on entity
The system SHALL support string substitution/interpolation in derived attributes on entity types.

#### Scenario: Derived string attribute uses substitution
- **WHEN** an entity has a derived string attribute that concatenates other attribute values
- **THEN** the derived value SHALL reflect the substituted result

### Requirement: String substitution on transfer
The system SHALL support string substitution/interpolation in derived attributes on transfer object types.

#### Scenario: Transfer derived string uses entity field substitution
- **WHEN** a transfer object has a derived string attribute using entity field values
- **THEN** the derived value SHALL reflect the substituted result
