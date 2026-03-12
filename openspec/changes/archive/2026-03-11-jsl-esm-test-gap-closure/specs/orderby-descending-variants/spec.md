## ADDED Requirements

### Requirement: Multi-aggregated derived order by descending
The system SHALL support ordering by multiple aggregated derived attributes in descending order.

#### Scenario: Order by multiple aggregated derived fields descending
- **WHEN** a query specifies descending order on multiple aggregated derived attributes
- **THEN** results SHALL be returned in correct descending order for each field

### Requirement: Multi-derived order by descending
The system SHALL support ordering by multiple derived attributes in descending order.

#### Scenario: Order by multiple derived fields descending
- **WHEN** a query specifies descending order on multiple derived attributes
- **THEN** results SHALL be returned in correct descending order

### Requirement: Multi-derived and primitive order by descending
The system SHALL support ordering by a mix of derived and primitive attributes in descending order.

#### Scenario: Order by mixed derived and primitive fields descending
- **WHEN** a query specifies descending order on both derived and primitive attributes
- **THEN** results SHALL be returned in correct descending order
