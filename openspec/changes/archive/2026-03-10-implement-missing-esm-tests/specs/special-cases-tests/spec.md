## ADDED Requirements

### Requirement: Bulk entity operations
The system SHALL support bulk create, update, and delete operations on entities.

#### Scenario: Bulk create with instances
- **WHEN** multiple entity instances are created in a single bulk operation
- **THEN** all instances SHALL be persisted

#### Scenario: Bulk update with identifiers
- **WHEN** multiple entities are updated by identifier in a bulk operation
- **THEN** all specified entities SHALL be updated

#### Scenario: Bulk delete with UUIDs
- **WHEN** multiple entities are deleted by UUID in a bulk operation
- **THEN** all specified entities SHALL be removed

### Requirement: Safe and upper field names
The system SHALL handle entity/attribute names that are SQL reserved words or require special casing.

#### Scenario: Safe field names (reserved words)
- **WHEN** an entity or attribute uses a SQL reserved word as its name
- **THEN** the system SHALL handle it without SQL errors

#### Scenario: Upper case field names
- **WHEN** an entity or attribute uses upper case naming
- **THEN** the system SHALL preserve the casing in operations

### Requirement: Enum getBy functions
The system SHALL support getBy operations that filter entities by enum attribute values.

#### Scenario: Get entity by enum value
- **WHEN** a getBy query filters on an enum attribute
- **THEN** the system SHALL return only entities with the matching enum value

### Requirement: Attribute and reference getByName
The system SHALL support getByName lookups for attributes and references.

#### Scenario: Get attribute by name
- **WHEN** an attribute is looked up by name
- **THEN** the system SHALL return the attribute metadata

#### Scenario: Get reference by name
- **WHEN** a reference is looked up by name
- **THEN** the system SHALL return the reference metadata

### Requirement: Entity with same query name
The system SHALL handle entities where the entity name matches a query name without conflict.

#### Scenario: Same name entity and query
- **WHEN** an entity has the same name as a query
- **THEN** both SHALL function correctly without ambiguity
