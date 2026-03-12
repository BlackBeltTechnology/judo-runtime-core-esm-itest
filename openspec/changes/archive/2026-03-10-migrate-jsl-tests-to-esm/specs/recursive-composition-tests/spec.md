## ADDED Requirements

### Requirement: Recursive composition at entity level
The system SHALL support recursive composition structures where an entity type contains a collection of itself (tree/hierarchy pattern).

#### Scenario: Create recursive tree structure
- **WHEN** entities are created in a recursive parent-child composition (e.g., Category containing sub-Categories)
- **THEN** the tree structure SHALL be correctly persisted with all parent-child links

#### Scenario: Navigate recursive composition
- **WHEN** a recursive composition tree is queried
- **THEN** navigation from parent to children and from children to their children SHALL return the correct entities at each level

#### Scenario: Delete node in recursive composition
- **WHEN** a node in a recursive composition tree is deleted
- **THEN** all descendant nodes SHALL be cascade-deleted (composition ownership)

### Requirement: Recursive composition at mapped transfer level
The system SHALL support recursive composition structures exposed through mapped transfer objects.

#### Scenario: Create recursive tree through transfer objects
- **WHEN** transfer objects are created in a recursive parent-child composition
- **THEN** the underlying entity tree SHALL be correctly persisted

#### Scenario: Navigate recursive transfer tree
- **WHEN** a recursive composition tree is queried through transfer objects
- **THEN** navigation through the transfer relations SHALL return the correct transfer objects at each level

#### Scenario: Update node in recursive transfer tree
- **WHEN** a node in a recursive transfer composition tree is updated
- **THEN** the change SHALL be persisted to the underlying entity without affecting the tree structure
