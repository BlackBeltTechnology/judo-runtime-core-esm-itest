## ADDED Requirements

### Requirement: Bulk create through transfer objects
The system SHALL support creating multiple instances through transfer object types in bulk.

#### Scenario: Create multiple transfer instances
- **WHEN** multiple create operations are performed through a transfer object type
- **THEN** all instances SHALL be created and retrievable through the transfer type

### Requirement: Bulk update through transfer objects
The system SHALL support updating multiple instances through transfer object types.

#### Scenario: Update multiple transfer instances
- **WHEN** multiple update operations are performed through a transfer object type
- **THEN** all instances SHALL reflect the updated values

### Requirement: Bulk delete with instances through transfer objects
The system SHALL support deleting multiple instances by their payloads through transfer object types.

#### Scenario: Delete multiple transfer instances by payload
- **WHEN** delete operations are performed on multiple transfer object instances
- **THEN** all specified instances SHALL be removed

### Requirement: Bulk delete with UUIDs through transfer objects
The system SHALL support deleting multiple instances by their UUIDs through transfer object types using deleteAll.

#### Scenario: Delete all transfer instances by UUID set
- **WHEN** deleteAll is called with a set of UUIDs on a transfer type
- **THEN** all instances with those UUIDs SHALL be removed
