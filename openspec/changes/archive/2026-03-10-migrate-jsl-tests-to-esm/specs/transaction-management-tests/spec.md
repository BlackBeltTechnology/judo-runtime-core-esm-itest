## ADDED Requirements

### Requirement: Manual transaction commit
The system SHALL support explicit transaction commit, persisting all changes made within the transaction boundary.

#### Scenario: Commit transaction persists entity changes
- **WHEN** entities are created or modified within a manually managed transaction and the transaction is committed
- **THEN** all changes SHALL be visible in subsequent queries

### Requirement: Manual transaction rollback
The system SHALL support explicit transaction rollback, discarding all changes made within the transaction boundary.

#### Scenario: Rollback transaction discards entity changes
- **WHEN** entities are created or modified within a manually managed transaction and the transaction is rolled back
- **THEN** none of the changes SHALL be visible in subsequent queries

### Requirement: Transaction isolation
The system SHALL ensure that uncommitted changes within a transaction are not visible to other transactions.

#### Scenario: Uncommitted changes are isolated
- **WHEN** an entity is created within an uncommitted transaction
- **THEN** queries from outside that transaction SHALL NOT see the uncommitted entity
