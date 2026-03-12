## ADDED Requirements

### Requirement: DAO operations on abstract entities in compositions
The system SHALL support DAO operations on composition children that are abstract entity types, resolving to concrete subtypes.

#### Scenario: Abstract composition child resolves to concrete subtype
- **WHEN** a composition targets an abstract entity type
- **THEN** creating concrete subtype instances through the composition SHALL work correctly

### Requirement: Composition update with removed IDs
The system SHALL support updating a composition collection where some existing child IDs are removed from the payload, causing those children to be deleted.

#### Scenario: Removed IDs in composition update are deleted
- **WHEN** a parent entity with composition children is updated with a subset of child IDs
- **THEN** children whose IDs are not in the update payload SHALL be cascade-deleted

### Requirement: Cascade delete with collection back-references
The system SHALL correctly cascade-delete composition chains where children have collection back-references.

#### Scenario: Delete parent cascades through children with back-references
- **WHEN** a parent with composition children is deleted and those children have back-reference relations
- **THEN** the cascade delete SHALL complete without errors

### Requirement: Delete parent with required inter-composition relations
The system SHALL correctly handle deleting a parent when its composition children have required relations to each other.

#### Scenario: Delete parent when compositions reference each other
- **WHEN** a parent has two composition children with a required relation between them
- **THEN** the delete SHALL cascade correctly without violating required relation constraints

### Requirement: Masking by attribute name string
The system SHALL support applying masks by specifying attribute names as strings.

#### Scenario: Mask composition result by attribute name
- **WHEN** a query specifies a mask using attribute name strings
- **THEN** only the specified attributes SHALL be returned in the result payload
