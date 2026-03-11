## ADDED Requirements

### Requirement: Missing required attribute validation
The system SHALL reject create and update operations when required attributes are missing and report MISSING_REQUIRED_ATTRIBUTE validation errors.

#### Scenario: Create with missing required string attribute
- **WHEN** a create operation is performed on a transfer object with a required string attribute omitted from the payload
- **THEN** a ValidationException SHALL be thrown with a ValidationResult containing code MISSING_REQUIRED_ATTRIBUTE and level ERROR

#### Scenario: Update with nulled required attribute
- **WHEN** an update operation sets a required attribute to null
- **THEN** a ValidationException SHALL be thrown with a ValidationResult containing code MISSING_REQUIRED_ATTRIBUTE

### Requirement: String length constraint validation
The system SHALL reject values that exceed the maxLength defined on a StringType.

#### Scenario: String exceeding max length on create
- **WHEN** a create operation provides a string value longer than the StringType's maxLength
- **THEN** a ValidationException SHALL be thrown with an appropriate constraint violation code

### Requirement: Numeric precision and scale validation
The system SHALL reject numeric values that exceed the precision or scale defined on a NumericType.

#### Scenario: Decimal exceeding scale
- **WHEN** a create operation provides a decimal value with more fractional digits than the NumericType's scale allows
- **THEN** the value SHALL be either truncated/rounded or rejected with a validation error, consistent with the configured behavior

#### Scenario: Integer exceeding precision
- **WHEN** a create operation provides an integer value with more digits than the NumericType's precision allows
- **THEN** a validation error SHALL be raised

### Requirement: Required relation validation on delete
The system SHALL prevent deletion of entities that are referenced by required relations from other entities.

#### Scenario: Delete entity referenced by required relation
- **WHEN** a delete operation targets an entity that is the target of a required (lower=1) relation from another entity
- **THEN** the operation SHALL throw an exception indicating the constraint violation
