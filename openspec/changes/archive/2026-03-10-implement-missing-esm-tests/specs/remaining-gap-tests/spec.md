## ADDED Requirements

### Requirement: Additional mapped transfer primitives tests
The system SHALL support additional primitive type operations on mapped transfers including edge cases for string, date, timestamp, and enum types.

#### Scenario: Additional primitive CRUD operations
- **WHEN** additional primitive type edge cases are tested (null handling, boundary values, type conversions)
- **THEN** the system SHALL handle them correctly

### Requirement: Additional sales model tests
The system SHALL support complex sales domain queries including derived totals, multi-entity joins, and aggregated order data.

#### Scenario: Complex sales queries
- **WHEN** complex queries are run on the sales model (product totals, customer orders, derived summaries)
- **THEN** the system SHALL return correct computed results

### Requirement: Additional navigation tests
The system SHALL support additional navigation patterns through single-valued and multi-valued transfer relations.

#### Scenario: Deep navigation paths
- **WHEN** navigation expressions traverse multiple levels of relations
- **THEN** the system SHALL resolve the full path correctly

### Requirement: Additional casting function tests
The system SHALL support additional type casting operations on transfer attributes.

#### Scenario: Additional casting operations
- **WHEN** additional type casting operations are applied (numeric-to-string, date-to-string)
- **THEN** the system SHALL produce correctly cast values

### Requirement: Single-method gap tests
The system SHALL cover the remaining single-method gaps across FilterCountTest, MappedTransferContainerTest, MappedTransferOptimisticLockTest, MappedTransferPagingTest, and TaskModelTest.

#### Scenario: Filter count additional test
- **WHEN** an additional filter count predicate is tested
- **THEN** the system SHALL return correct filtered counts

#### Scenario: Container additional test
- **WHEN** additional container/aggregation navigation is tested
- **THEN** the system SHALL navigate correctly

#### Scenario: Optimistic lock additional test
- **WHEN** an additional optimistic lock scenario is tested
- **THEN** the system SHALL enforce version-based locking

#### Scenario: Paging additional test
- **WHEN** an additional pagination scenario is tested
- **THEN** the system SHALL return correctly paged results

#### Scenario: Task model additional test
- **WHEN** an additional task model scenario is tested
- **THEN** the system SHALL handle task dependencies correctly
