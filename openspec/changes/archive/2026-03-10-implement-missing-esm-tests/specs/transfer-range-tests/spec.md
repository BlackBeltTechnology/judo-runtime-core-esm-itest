## ADDED Requirements

### Requirement: Derived transfer ranges
The system SHALL support range constraints on derived transfer relations.

#### Scenario: Derived range returns valid options
- **WHEN** a derived range is queried on a transfer relation
- **THEN** the system SHALL return only entities matching the range expression

### Requirement: Self-related transfer ranges
The system SHALL support range constraints where the range references the same entity type.

#### Scenario: Self-related range
- **WHEN** a transfer relation has a self-referencing range
- **THEN** the system SHALL return valid options excluding the entity itself

### Requirement: Transient relation ranges
The system SHALL support range constraints on transient transfer relations.

#### Scenario: Transient range
- **WHEN** a transient transfer relation has a range constraint
- **THEN** the system SHALL enforce the range during assignment

### Requirement: Collection vs single transfer ranges
The system SHALL differentiate between collection and single-valued transfer ranges.

#### Scenario: Collection range
- **WHEN** a collection transfer relation has a range
- **THEN** all assigned items SHALL be within the range

#### Scenario: Single range
- **WHEN** a single-valued transfer relation has a range
- **THEN** the assigned item SHALL be within the range

### Requirement: Range validations
The system SHALL validate range constraints on transfer relations during create and update operations.

#### Scenario: Assign out-of-range value
- **WHEN** a value outside the range is assigned to a range-constrained relation
- **THEN** the system SHALL reject the operation with a validation error

### Requirement: Containment ranges
The system SHALL support range constraints based on containment relationships.

#### Scenario: Containment-based range
- **WHEN** a transfer relation range is defined by containment
- **THEN** only contained entities SHALL be valid options

### Requirement: Two-way expression ranges
The system SHALL support range constraints defined by two-way navigation expressions.

#### Scenario: Two-way range expression
- **WHEN** a range is defined by a two-way navigation expression
- **THEN** the range SHALL resolve correctly from both directions
