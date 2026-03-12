## ADDED Requirements

### Requirement: Required composition relation enforcement
The system SHALL enforce required composition relations during entity creation and update.

#### Scenario: Create entity without required composition
- **WHEN** an entity is created without a required composition relation
- **THEN** the system SHALL reject the operation with a validation error

#### Scenario: Remove required composition
- **WHEN** a required composition relation is removed from an entity
- **THEN** the system SHALL reject the operation

### Requirement: Composition masks
The system SHALL support masks on composition relations to control which nested attributes are returned.

#### Scenario: Apply mask to composition
- **WHEN** a mask is applied that includes/excludes composition attributes
- **THEN** only the specified attributes SHALL be present in the nested result

### Requirement: Bidirectional compositions
The system SHALL support bidirectional composition relationships where both sides can navigate to each other.

#### Scenario: Navigate bidirectional composition
- **WHEN** a bidirectional composition is created
- **THEN** both the parent and child SHALL be navigable from each other

### Requirement: Abstract DAO operations on compositions
The system SHALL support DAO operations on abstract entity types that have composition relations.

#### Scenario: Query abstract entity compositions
- **WHEN** a query targets an abstract entity type with compositions
- **THEN** the system SHALL return results from all concrete subtypes

### Requirement: Composition with removed IDs
The system SHALL handle composition updates where child IDs are marked for removal.

#### Scenario: Update composition with removed IDs
- **WHEN** a composition is updated with removed child IDs
- **THEN** the specified children SHALL be deleted from the composition

### Requirement: Collection back-reference deletion
The system SHALL cascade delete through collection back-references in compositions.

#### Scenario: Delete parent with collection back-reference
- **WHEN** a parent entity is deleted that has collection back-references
- **THEN** the referenced children SHALL also be deleted

### Requirement: Multiple inheritance in compositions
The system SHALL support composition relations on entities that use multiple inheritance.

#### Scenario: Composition on multiply-inherited entity
- **WHEN** an entity inherits from multiple parents with composition relations
- **THEN** all inherited compositions SHALL be functional
