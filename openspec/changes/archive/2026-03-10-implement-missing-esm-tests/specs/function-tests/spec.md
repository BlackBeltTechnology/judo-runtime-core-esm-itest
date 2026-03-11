## ADDED Requirements

### Requirement: Boolean and Kleene logic functions
The system SHALL support boolean functions and three-valued (Kleene) logic on transfer attributes.

#### Scenario: Boolean functions
- **WHEN** boolean functions are applied to transfer attributes
- **THEN** the system SHALL return correct boolean results

#### Scenario: Kleene logic
- **WHEN** Kleene logic operations involve null values
- **THEN** the system SHALL follow three-valued logic rules

### Requirement: Temporal functions
The system SHALL support date, time, and timestamp functions on transfer attributes.

#### Scenario: Date functions
- **WHEN** date functions (difference, add, etc.) are applied to transfer date attributes
- **THEN** the system SHALL compute correct date results

#### Scenario: Time functions
- **WHEN** time functions are applied to transfer time attributes
- **THEN** the system SHALL compute correct time results

#### Scenario: Timestamp functions
- **WHEN** timestamp functions are applied to transfer timestamp attributes
- **THEN** the system SHALL compute correct timestamp results

#### Scenario: Timestamp as string
- **WHEN** a timestamp is formatted as a string
- **THEN** the system SHALL produce a correctly formatted string representation

### Requirement: Enum functions
The system SHALL support enum-related functions on transfer attributes.

#### Scenario: Enum functions
- **WHEN** enum functions are applied to transfer attributes
- **THEN** the system SHALL return correct enum values

### Requirement: Instance and collection functions
The system SHALL support instance-level and collection-level functions on transfers.

#### Scenario: Instance functions
- **WHEN** instance-level functions are invoked on a transfer object
- **THEN** the system SHALL return correct results for the specific instance

#### Scenario: Collection functions
- **WHEN** collection functions (count, sum, min, max, avg) are applied to transfer collections
- **THEN** the system SHALL compute correct aggregated results

### Requirement: Boolean aggregator functions
The system SHALL support boolean aggregation (any, all) over collections.

#### Scenario: Boolean aggregators
- **WHEN** boolean aggregators are applied to a collection of boolean attributes
- **THEN** the system SHALL return correct aggregated boolean results

### Requirement: Member and first functions
The system SHALL support member check and first-element retrieval on transfer collections.

#### Scenario: Member function
- **WHEN** a member check is performed on a transfer collection
- **THEN** the system SHALL return whether the element is a member

#### Scenario: First function
- **WHEN** the first element is retrieved from an ordered transfer collection
- **THEN** the system SHALL return the first element
