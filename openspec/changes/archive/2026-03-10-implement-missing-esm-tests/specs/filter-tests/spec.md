## ADDED Requirements

### Requirement: Additional filter type support
The system SHALL support filter predicates on scaled number, timestamp, time, and enum transfer attributes.

#### Scenario: Scaled number filter
- **WHEN** a filter predicate is applied to a scaled numeric attribute
- **THEN** the system SHALL correctly filter by the scaled value

#### Scenario: Timestamp filter
- **WHEN** a filter predicate is applied to a timestamp attribute
- **THEN** the system SHALL correctly filter by timestamp comparison

#### Scenario: Time filter
- **WHEN** a filter predicate is applied to a time attribute
- **THEN** the system SHALL correctly filter by time comparison

#### Scenario: Enum filter
- **WHEN** a filter predicate is applied to an enum attribute
- **THEN** the system SHALL correctly filter by enum value

### Requirement: Advanced filter operations
The system SHALL support filter by non-existent name, navigation filters, and aggregated filters.

#### Scenario: Filter by non-existent name
- **WHEN** a filter references a non-existent attribute name
- **THEN** the system SHALL handle it gracefully

#### Scenario: Navigation filter
- **WHEN** a filter navigates through a relation to filter by a related attribute
- **THEN** the system SHALL correctly apply the navigation filter

#### Scenario: Aggregated filter
- **WHEN** a filter uses an aggregation function (count, sum, etc.) as a predicate
- **THEN** the system SHALL correctly filter by the aggregated value
