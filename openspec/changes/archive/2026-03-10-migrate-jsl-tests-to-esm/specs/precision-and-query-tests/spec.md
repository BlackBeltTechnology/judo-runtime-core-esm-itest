## ADDED Requirements

### Requirement: Numeric precision validation on entities
The system SHALL enforce precision and scale constraints on numeric (decimal) entity attributes.

#### Scenario: Accept value within precision limits
- **WHEN** a decimal attribute value is set within the defined precision and scale
- **THEN** the value SHALL be stored without modification

#### Scenario: Reject value exceeding precision
- **WHEN** a decimal attribute value exceeds the defined precision (too many digits)
- **THEN** the system SHALL raise a validation error

#### Scenario: Reject value exceeding scale
- **WHEN** a decimal attribute value exceeds the defined scale (too many decimal places)
- **THEN** the system SHALL raise a validation error or round appropriately

### Requirement: Numeric precision validation on transfers
The system SHALL enforce precision and scale constraints on numeric attributes of mapped transfer objects.

#### Scenario: Transfer precision validation mirrors entity validation
- **WHEN** a decimal attribute on a transfer object exceeds the defined precision or scale
- **THEN** the system SHALL raise a validation error consistent with entity-level behavior

### Requirement: Query customizer functions on entities
The system SHALL support advanced query customizer functions for filtering and sorting entity collections, including custom comparators and multi-field ordering.

#### Scenario: Custom filter function on entity query
- **WHEN** a query customizer with a custom filter function is applied to an entity collection
- **THEN** only entities matching the custom filter SHALL be returned

#### Scenario: Multi-field ordering on entity query
- **WHEN** a query customizer specifies ordering by multiple fields with mixed ascending/descending
- **THEN** the results SHALL be ordered according to the specified multi-field sort

### Requirement: Query customizer functions on transfers
The system SHALL support query customizer functions on mapped transfer object collections.

#### Scenario: Custom filter on transfer query
- **WHEN** a query customizer with a filter is applied to a transfer object collection
- **THEN** only transfer objects matching the filter SHALL be returned

#### Scenario: Ordering on transfer query
- **WHEN** a query customizer specifies ordering on a transfer object collection
- **THEN** the results SHALL be ordered according to the specified sort
