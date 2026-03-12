## ADDED Requirements

### Requirement: Association aggregation relations
The system SHALL support single, required, and multi-valued aggregation relations on association transfers.

#### Scenario: Single aggregation relation
- **WHEN** a single-valued aggregation relation is set on a transfer
- **THEN** the aggregated entity SHALL be accessible through the relation

#### Scenario: Required aggregation relation
- **WHEN** a required aggregation relation is not set
- **THEN** the system SHALL reject the operation with a validation error

#### Scenario: Multi-valued aggregation relation
- **WHEN** multiple entities are aggregated through a collection relation
- **THEN** all aggregated entities SHALL be accessible

### Requirement: Two-way association aggregation
The system SHALL support bidirectional aggregation relations on associations with optional, required, and collection sides.

#### Scenario: Two-way optional aggregation
- **WHEN** a two-way aggregation has an optional side
- **THEN** the optional side MAY be null without validation error

#### Scenario: Two-way required aggregation
- **WHEN** a two-way aggregation has a required side
- **THEN** the required side SHALL be enforced

#### Scenario: Two-way collection aggregation
- **WHEN** a two-way aggregation has a collection side
- **THEN** the collection side SHALL contain all related entities

### Requirement: Association aggregation navigation
The system SHALL support navigation through aggregation relations on associations.

#### Scenario: Navigate aggregation
- **WHEN** an aggregation relation is navigated
- **THEN** the system SHALL return the aggregated entity or collection

### Requirement: Implicit creates on association aggregations
The system SHALL support implicit creation of aggregated entities during association creation.

#### Scenario: Implicit create single
- **WHEN** an association is created with inline aggregated entity data
- **THEN** the aggregated entity SHALL be created implicitly

#### Scenario: Implicit create required
- **WHEN** a required aggregation is created implicitly
- **THEN** the aggregated entity SHALL be persisted

#### Scenario: Implicit create collection
- **WHEN** a collection aggregation is created with inline data
- **THEN** all aggregated entities SHALL be created implicitly

#### Scenario: Implicit create bidirectional
- **WHEN** a bidirectional aggregation is created implicitly
- **THEN** both sides of the relation SHALL be set

### Requirement: Composition aggregation relations
The system SHALL support single, required, and multi-valued aggregation relations on composition transfers.

#### Scenario: Composition single aggregation
- **WHEN** a single-valued aggregation exists on a composition transfer
- **THEN** the aggregated entity SHALL be accessible

#### Scenario: Composition required aggregation
- **WHEN** a required aggregation on a composition is not set
- **THEN** the system SHALL reject the operation

#### Scenario: Composition multi aggregation
- **WHEN** multiple entities are aggregated on a composition transfer
- **THEN** all SHALL be accessible

### Requirement: Composition aggregation with removed IDs
The system SHALL support removed ID handling on composition aggregation create and update.

#### Scenario: Removed IDs on create
- **WHEN** a composition aggregation create includes removed IDs
- **THEN** the specified entities SHALL not be included

#### Scenario: Removed IDs on update
- **WHEN** a composition aggregation update includes removed IDs
- **THEN** the specified entities SHALL be removed from the aggregation

### Requirement: Composition aggregation collection operations
The system SHALL support builder add, collection add, and collection remove on composition aggregations.

#### Scenario: Collection add and remove
- **WHEN** entities are added to or removed from a composition aggregation collection
- **THEN** the collection SHALL reflect the changes
