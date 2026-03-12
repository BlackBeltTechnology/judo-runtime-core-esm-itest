## ADDED Requirements

### Requirement: Entity query customizer ordering
The system SHALL support ordering entity query results by ascending/descending on single fields, multiple fields, derived attributes, and aggregated-derived attributes.

#### Scenario: Order by single field ascending
- **WHEN** a query customizer specifies ascending order on a stored attribute
- **THEN** results SHALL be returned in ascending order of that attribute

#### Scenario: Order by single field descending
- **WHEN** a query customizer specifies descending order on a stored attribute
- **THEN** results SHALL be returned in descending order of that attribute

#### Scenario: Order by multiple fields
- **WHEN** a query customizer specifies ordering on multiple attributes
- **THEN** results SHALL be ordered by the first field, then by subsequent fields for ties

#### Scenario: Order by derived attribute
- **WHEN** a query customizer specifies ordering on a derived (computed) attribute
- **THEN** results SHALL be ordered by the computed value

#### Scenario: Order by aggregated-derived attribute
- **WHEN** a query customizer specifies ordering on an aggregated-derived attribute
- **THEN** results SHALL be ordered by the aggregated value

### Requirement: Entity query customizer masks
The system SHALL support attribute masks to limit which fields are returned in query results.

#### Scenario: Apply mask to entity query
- **WHEN** a query customizer includes a mask selecting specific attributes
- **THEN** only the masked attributes SHALL be populated in the result

### Requirement: Entity query customizer filter operations
The system SHALL support filter clear, copy, and append operations on entity queries.

#### Scenario: Clear filter
- **WHEN** a filter is cleared on a query customizer
- **THEN** subsequent queries SHALL return unfiltered results

#### Scenario: Copy filter
- **WHEN** a filter is copied from one customizer to another
- **THEN** the target customizer SHALL apply the same filter predicates

#### Scenario: Append filter
- **WHEN** a filter is appended to an existing customizer
- **THEN** the query SHALL apply both the original and appended filter predicates

### Requirement: Transfer query customizer ordering
The system SHALL support ordering transfer object query results by ascending/descending, derived, multi-field, and multi-derived attributes.

#### Scenario: Transfer order by ascending
- **WHEN** a transfer query customizer specifies ascending order
- **THEN** transfer results SHALL be returned in ascending order

#### Scenario: Transfer order by descending
- **WHEN** a transfer query customizer specifies descending order
- **THEN** transfer results SHALL be returned in descending order

#### Scenario: Transfer order by derived attribute
- **WHEN** a transfer query customizer specifies ordering on a derived attribute
- **THEN** transfer results SHALL be ordered by the derived value

#### Scenario: Transfer order by multiple fields
- **WHEN** a transfer query customizer specifies ordering on multiple fields
- **THEN** transfer results SHALL be ordered by fields in priority order

#### Scenario: Transfer order by multiple derived fields
- **WHEN** a transfer query customizer specifies ordering on multiple derived attributes
- **THEN** transfer results SHALL be ordered by the derived values in priority order

### Requirement: Transfer query customizer execution order and masks
The system SHALL support execution order control and masks on transfer queries.

#### Scenario: Execution order
- **WHEN** multiple query customizer operations are applied in a specific order
- **THEN** operations SHALL execute in the defined order

#### Scenario: Transfer mask
- **WHEN** a mask is applied to a transfer query customizer
- **THEN** only masked attributes SHALL be returned

#### Scenario: Non-existent name handling
- **WHEN** a query customizer references a non-existent attribute name
- **THEN** the system SHALL handle it gracefully without crashing
