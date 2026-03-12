## ADDED Requirements

### Requirement: Actor with multiple access types
The system SHALL support ActorType definitions with multiple Access entries using different AccessType values (READ, UPDATE, DELETE, ALL, DERIVED) and correctly restrict DAO operations to the granted permissions.

#### Scenario: Read-only access prevents updates
- **WHEN** an actor has only AccessType.READ on a transfer object
- **THEN** listing and reading instances SHALL succeed, but update and delete operations SHALL throw an exception

#### Scenario: ALL access grants full CRUD
- **WHEN** an actor has AccessType.ALL on a transfer object
- **THEN** create, read, update, and delete operations SHALL all succeed

#### Scenario: DERIVED access applies getter filter
- **WHEN** an actor has AccessType.DERIVED with a getter expression filter
- **THEN** listing SHALL return only instances matching the filter expression

### Requirement: Claim-based actor filtering
The system SHALL support claim types (EMAIL, USERNAME, CUSTOM) on ActorType and use claim values from JudoPrincipal to filter accessible data.

#### Scenario: Email claim filters by principal email
- **WHEN** an actor has a ClaimType.EMAIL claim bound to a user attribute and a principal is created with a specific email
- **THEN** operations dispatched with that principal SHALL only access data matching the principal's email

#### Scenario: Multiple claims narrow access
- **WHEN** an actor has multiple claim types configured
- **THEN** all claim predicates SHALL be applied conjunctively to filter results

### Requirement: Anonymous actor access
The system SHALL support anonymous actors (ActorKind.HUMAN with anonymous=true) that can access data without a principal.

#### Scenario: Anonymous actor lists public data
- **WHEN** an anonymous actor has AccessType.READ on a transfer object
- **THEN** listing operations SHALL succeed without providing a JudoPrincipal

#### Scenario: Anonymous actor cannot access restricted data
- **WHEN** an anonymous actor has no access defined for a transfer object
- **THEN** operations on that transfer object SHALL be denied
