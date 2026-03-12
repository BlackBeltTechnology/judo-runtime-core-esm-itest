## ADDED Requirements

### Requirement: Enum declaration and persistence
The system SHALL support EnumerationType with named members and ordinal values, persisting enum values as ordinals in the database and returning them correctly on read.

#### Scenario: Create and read entity with enum attribute
- **WHEN** an entity with an EnumerationType attribute is created with an ordinal value (e.g., 0 for RED)
- **THEN** reading the entity back SHALL return the same ordinal value

#### Scenario: Multiple enum members with distinct ordinals
- **WHEN** an EnumerationType has 3+ members with ordinals 0, 1, 2
- **THEN** each member SHALL be persistable and retrievable by its ordinal

### Requirement: Enum filtering
The system SHALL support filtering entities by enum attribute values using equality and inequality expressions.

#### Scenario: Filter by enum equality
- **WHEN** a search is performed with filter expression `this.color == Model::Color#RED`
- **THEN** only entities with color ordinal 0 (RED) SHALL be returned

#### Scenario: Filter by enum inequality
- **WHEN** a search is performed with filter expression `this.color != Model::Color#RED`
- **THEN** all entities except those with color RED SHALL be returned

### Requirement: Enum ordering
The system SHALL support ordering query results by enum attributes using ordinal ordering.

#### Scenario: Order by enum ascending
- **WHEN** a search is performed with orderBy on an enum attribute in ascending order
- **THEN** results SHALL be ordered by ordinal value (0, 1, 2, ...)

### Requirement: Enum default value
The system SHALL support default values on enum attributes so that entities created without specifying the enum attribute receive the default.

#### Scenario: Entity created with enum default
- **WHEN** an entity type has an enum attribute with a default expression pointing to a specific member
- **THEN** creating an entity without specifying that attribute SHALL result in the default member's ordinal being stored

### Requirement: Enum to string conversion
The system SHALL support the `asString()` function on enum values in derived attribute expressions, converting the ordinal to the member name.

#### Scenario: Derived attribute with enum asString
- **WHEN** a derived attribute uses `self.color!asString()` as its getter expression
- **THEN** reading the derived attribute SHALL return the member name (e.g., "RED", "GREEN", "BLUE")
