## MODIFIED Requirements

### Requirement: Relation with default values

The system SHALL support default values on relation attributes for both entities and transfer objects, covering all combinations of optional/required entity relations, optional/required transfer relations, and with/without default expressions.

#### Scenario: Create entity with default relation value

- **WHEN** an entity is created without explicitly setting a relation that has a default
- **THEN** the relation SHALL be populated with the default value

#### Scenario: Single optional entity relation with optional transfer relation

- **WHEN** a transfer object maps an optional entity relation as an optional transfer relation (no default)
- **THEN** creating the transfer without setting the relation SHALL leave it empty

#### Scenario: Single optional entity relation with optional default transfer relation

- **WHEN** a transfer object maps an optional entity relation as an optional transfer relation with a default expression
- **THEN** creating the transfer without setting the relation SHALL populate it from the default

#### Scenario: Single required entity relation with required transfer relation

- **WHEN** a transfer object maps a required entity relation as a required transfer relation (no default)
- **THEN** creating the transfer without setting the relation SHALL raise a validation error

#### Scenario: Single optional entity relation with required default transfer relation

- **WHEN** a transfer object maps an optional entity relation as a required transfer relation with a default
- **THEN** creating the transfer without setting the relation SHALL populate it from the default

#### Scenario: Single required entity relation with optional transfer relation

- **WHEN** a transfer object maps a required entity relation as an optional transfer relation
- **THEN** creating the transfer without setting the relation SHALL leave the transfer relation empty while the entity relation is satisfied by its own default or constraint

#### Scenario: Single required entity relation with optional default transfer relation

- **WHEN** a transfer object maps a required entity relation as an optional transfer relation with a default
- **THEN** creating the transfer without setting the relation SHALL populate it from the default

#### Scenario: Single required entity relation with required transfer relation (no default)

- **WHEN** a transfer object maps a required entity relation as a required transfer relation without a default
- **THEN** creating the transfer without setting the relation SHALL raise a validation error

#### Scenario: Single optional entity relation with required default transfer relation (optional entity)

- **WHEN** a transfer object maps an optional entity relation as a required transfer relation with a default
- **THEN** creating the transfer SHALL populate the relation from the default

#### Scenario: Single optional-default entity relation with optional transfer relation

- **WHEN** an entity relation has a default and the transfer maps it as optional (no transfer default)
- **THEN** creating the transfer SHALL populate the entity relation from the entity default, and the transfer relation SHALL reflect it

#### Scenario: Single optional-default entity relation with optional default transfer relation

- **WHEN** an entity relation has a default and the transfer maps it as optional with its own default
- **THEN** creating the transfer SHALL apply the transfer-level default

#### Scenario: Single optional-default entity relation with required transfer relation

- **WHEN** an entity relation has a default and the transfer maps it as required (no transfer default)
- **THEN** creating the transfer SHALL succeed because the entity default satisfies the requirement

#### Scenario: Single optional-default entity relation with required default transfer relation

- **WHEN** an entity relation has a default and the transfer maps it as required with a default
- **THEN** creating the transfer SHALL apply the transfer-level default

#### Scenario: Single required-default entity relation with optional transfer relation

- **WHEN** a required entity relation has a default and the transfer maps it as optional
- **THEN** creating the transfer SHALL populate the entity relation from its default

#### Scenario: Single required-default entity relation with optional default transfer relation

- **WHEN** a required entity relation has a default and the transfer maps it as optional with a transfer default
- **THEN** creating the transfer SHALL apply the transfer-level default

#### Scenario: Single required-default entity relation with required transfer relation

- **WHEN** a required entity relation has a default and the transfer maps it as required (no transfer default)
- **THEN** creating the transfer SHALL succeed because the entity default satisfies the requirement

#### Scenario: Single required-default entity relation with required default transfer relation

- **WHEN** a required entity relation has a default and the transfer maps it as required with a transfer default
- **THEN** creating the transfer SHALL apply the transfer-level default

#### Scenario: Entity with optional-default single relation

- **WHEN** an entity has an optional single-valued relation with a default expression
- **THEN** creating the entity without setting the relation SHALL populate it from the default

#### Scenario: Entity with required-default single relation

- **WHEN** an entity has a required single-valued relation with a default expression
- **THEN** creating the entity without setting the relation SHALL populate it from the default and satisfy the required constraint

#### Scenario: Entity with optional-default single relation on inherited type

- **WHEN** a subtype entity inherits an optional single-valued relation with a default
- **THEN** creating the subtype SHALL populate the inherited relation from the default

#### Scenario: Entity with required-default single relation on inherited type

- **WHEN** a subtype entity inherits a required single-valued relation with a default
- **THEN** creating the subtype SHALL populate the inherited relation from the default

### Requirement: Inheritance support

The DAO SHALL correctly handle single and multiple entity type inheritance, including polymorphic queries, attribute inheritance, ID-based queries, existence checks, and multi-level inheritance chains.

#### Scenario: Query returns subtypes

- **WHEN** entity type B extends entity type A
- **THEN** `dao.getAllOf(A)` SHALL return instances of both A and B

#### Scenario: Query multiple entities by ID in inheritance hierarchy

- **WHEN** multiple entities of different subtypes exist in an inheritance hierarchy
- **THEN** querying by their IDs SHALL return the correct instances with their subtype-specific attributes

#### Scenario: Query multiple entities by ID through transfer objects

- **WHEN** multiple entities of different subtypes are exposed through transfer objects
- **THEN** querying transfer objects by entity IDs SHALL return correctly mapped transfer instances

#### Scenario: Check existence by ID on inherited entities

- **WHEN** entities of different subtypes exist in an inheritance hierarchy
- **THEN** `existsById` SHALL return true for existing IDs and false for non-existing IDs, regardless of which subtype the entity belongs to

#### Scenario: Check existence by ID through transfer objects

- **WHEN** transfer objects map entities in an inheritance hierarchy
- **THEN** existence checks by ID through transfers SHALL correctly detect presence/absence

#### Scenario: Multi-level inheritance chain

- **WHEN** entity C extends B which extends A (three-level hierarchy)
- **THEN** C SHALL inherit attributes from both B and A, and polymorphic queries on A SHALL return instances of A, B, and C

### Requirement: Recursive containment

The DAO SHALL support self-referential containment relations (tree structures), including recursive composition on inherited entity types, multi-level single-valued compositions, and recursive composition through mapped transfer objects.

#### Scenario: Tree structure CRUD

- **WHEN** entities are created in a recursive parent-child composition
- **THEN** all levels SHALL be persisted and navigable, and deleting a parent cascades to all nested children

#### Scenario: Recursive composition on inherited entity type

- **WHEN** a recursive composition relation is defined on a base entity type and the child is an inherited subtype
- **THEN** creating the tree with mixed base and subtype instances SHALL correctly persist and navigate the hierarchy

#### Scenario: Multi-level single-valued composition

- **WHEN** an entity has a single-valued (0..1) recursive composition (not a collection)
- **THEN** creating a chain of entities through single-valued composition SHALL persist all levels and deletion SHALL cascade

#### Scenario: Inherited entity with multi-level single composition

- **WHEN** an inherited entity type has a multi-level single-valued recursive composition
- **THEN** the composition chain SHALL work correctly with inherited attributes at each level

#### Scenario: Recursive composition through mapped transfer objects

- **WHEN** recursive composition is exposed through mapped transfer objects
- **THEN** creating, navigating, and deleting the recursive tree through transfers SHALL behave identically to entity-level operations

#### Scenario: Recursive composition on inherited entity through transfers

- **WHEN** recursive composition on inherited entity types is exposed through transfers
- **THEN** the transfer tree SHALL correctly reflect the entity-level inheritance and composition

### Requirement: Entity-level casting functions

The system SHALL support type casting and type checking operations on entity instances, including kindOf, typeOf, asType, and asCollection.

#### Scenario: kindOf type check on entity instances

- **WHEN** `kindOf` is evaluated on an entity instance against a type in its inheritance hierarchy
- **THEN** the result SHALL be true if the instance is of that type or any subtype, false otherwise

#### Scenario: typeOf type check on entity instances

- **WHEN** `typeOf` is evaluated on an entity instance
- **THEN** the result SHALL be true only if the instance is exactly that type (not a subtype)

#### Scenario: asType cast on entity instances

- **WHEN** `asType` is applied to cast an entity instance to a supertype or subtype
- **THEN** the cast SHALL succeed if the instance is compatible and return the correctly typed representation

#### Scenario: asCollection cast on entity collections

- **WHEN** `asCollection` is applied to cast a collection of entities to a different type in the hierarchy
- **THEN** only instances compatible with the target type SHALL be included in the result

### Requirement: Query filtering

The DAO SHALL support filtering query results by attribute values using filter expressions, including all primitive types, temporal types, enums, and scaled numerics.

#### Scenario: Filter by string equality

- **WHEN** a query is executed with a string equality filter
- **THEN** only matching instances SHALL be returned

#### Scenario: Filter on derived aggregated expression

- **WHEN** a filter is applied on a derived attribute computed from aggregated related data
- **THEN** results SHALL be correctly filtered based on the computed values

#### Scenario: Filter on scaled numeric entity attribute

- **WHEN** a filter predicate is applied to a scaled decimal (fixed-precision) entity attribute
- **THEN** only entities matching the scaled numeric filter SHALL be returned

#### Scenario: Filter on timestamp entity attribute

- **WHEN** a filter predicate is applied to a timestamp entity attribute
- **THEN** only entities with matching timestamps SHALL be returned

#### Scenario: Filter on time entity attribute

- **WHEN** a filter predicate is applied to a time-of-day entity attribute
- **THEN** only entities with matching time values SHALL be returned

#### Scenario: Filter on enum entity attribute

- **WHEN** a filter predicate is applied to an enum entity attribute
- **THEN** only entities with the matching enum value SHALL be returned

#### Scenario: Filter by attribute name that does not exist

- **WHEN** a filter references an attribute name that does not exist on the entity
- **THEN** the system SHALL raise an error or return an empty result (graceful handling)

### Requirement: Composition relationship operations

The system SHALL support full lifecycle management of composition relationships, where the parent entity owns the child entities, including validation of required fields and non-attachability constraints.

#### Scenario: Delete parent cascades to composed children

- **WHEN** a parent entity with composed children is deleted
- **THEN** all composed child entities SHALL also be deleted

#### Scenario: Create entity with inline composed children

- **WHEN** an entity is created with composed children provided inline
- **THEN** both parent and children SHALL be persisted with the composition link

#### Scenario: Required composition enforcement

- **WHEN** an entity is created without a required composition relation
- **THEN** the system SHALL reject the operation with a validation error

#### Scenario: Remove required composition

- **WHEN** a required composition relation is removed from an entity
- **THEN** the system SHALL reject the operation

#### Scenario: Composition masks

- **WHEN** a mask is applied that includes/excludes composition attributes
- **THEN** only the specified attributes SHALL be present in the nested result

#### Scenario: Bidirectional composition navigation

- **WHEN** a bidirectional composition is created
- **THEN** both the parent and child SHALL be navigable from each other

#### Scenario: Update composition with removed IDs

- **WHEN** a composition is updated with removed child IDs
- **THEN** the specified children SHALL be deleted from the composition

#### Scenario: Delete parent with collection back-reference

- **WHEN** a parent entity is deleted that has collection back-references
- **THEN** the referenced children SHALL also be deleted

#### Scenario: Create composition with undefined required fields on child

- **WHEN** a composition child is created without defining its required fields
- **THEN** the system SHALL raise a validation error for the missing required fields

#### Scenario: Composition is not attachable during create

- **WHEN** an attempt is made to attach an existing entity as a composition child during parent creation
- **THEN** the system SHALL reject the operation (compositions require new instances, not attachments)

#### Scenario: Composition is not attachable during update

- **WHEN** an attempt is made to attach an existing entity as a composition child during parent update
- **THEN** the system SHALL reject the operation

### Requirement: Special case handling

The system SHALL correctly handle reserved keywords, special naming conventions, edge cases in entity and attribute names, and bulk operations on transfer objects.

#### Scenario: Entity with reserved keyword name

- **WHEN** an entity or attribute uses a name that is a reserved keyword
- **THEN** the system SHALL correctly escape the name in SQL and handle CRUD operations without errors

#### Scenario: Upper case field names

- **WHEN** an entity or attribute uses upper case naming
- **THEN** the system SHALL preserve the casing in operations

#### Scenario: Entity with same query name

- **WHEN** an entity has the same name as a query
- **THEN** both SHALL function correctly without ambiguity

#### Scenario: Bulk delete with identifier on transfer objects

- **WHEN** multiple transfer object instances are deleted in bulk using their identifiers
- **THEN** all specified instances SHALL be deleted and their underlying entities removed
