## ADDED Requirements

### Requirement: Association association relations
The system SHALL support single, required, and multi-valued association-to-association relations on transfers.

#### Scenario: Single association
- **WHEN** a single-valued association relation is set
- **THEN** the associated entity SHALL be accessible

#### Scenario: Required association
- **WHEN** a required association relation is not set
- **THEN** the system SHALL reject the operation

#### Scenario: Multi-valued association
- **WHEN** multiple entities are associated through a collection relation
- **THEN** all associated entities SHALL be accessible

### Requirement: Reassigning association singles
The system SHALL support reassigning single-valued association relations.

#### Scenario: Reassign optional single
- **WHEN** an optional single association is reassigned to a different entity
- **THEN** the relation SHALL point to the new entity

#### Scenario: Reassign required single
- **WHEN** a required single association is reassigned
- **THEN** the relation SHALL point to the new entity

### Requirement: Two-way association associations
The system SHALL support bidirectional association relations with optional, required, and collection sides.

#### Scenario: Two-way optional association
- **WHEN** a two-way association has an optional side
- **THEN** the optional side MAY be null

#### Scenario: Two-way required association
- **WHEN** a two-way association has a required side
- **THEN** the required side SHALL be enforced

#### Scenario: Two-way collection association
- **WHEN** a two-way association has a collection side
- **THEN** the collection SHALL reflect all related entities

### Requirement: Composition-to-association transfer mappings
The system SHALL support transfer mappings from composition relations to association relations.

#### Scenario: Composition-association single mapping
- **WHEN** a composition relation is mapped to a single association transfer
- **THEN** the transfer SHALL expose the relation as an association

#### Scenario: Composition-association collection mapping
- **WHEN** a composition relation is mapped to a collection association transfer
- **THEN** the transfer SHALL expose the collection correctly

#### Scenario: Composition-association required mapping
- **WHEN** a required composition is mapped to a required association transfer
- **THEN** the requirement SHALL be enforced through the transfer
