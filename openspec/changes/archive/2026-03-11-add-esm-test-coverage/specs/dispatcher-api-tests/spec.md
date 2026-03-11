## ADDED Requirements

### Requirement: Bound operation dispatch
The system SHALL support dispatching bound operations (operations defined on a transfer object type) through the Dispatcher API, executing the operation's script implementation and returning the result.

#### Scenario: Dispatch bound operation with no parameters
- **WHEN** a bound operation with no input parameter is dispatched on an existing instance via `dispatcher.callOperation()`
- **THEN** the operation's script SHALL execute and the result payload SHALL be returned

#### Scenario: Dispatch bound operation with input parameter
- **WHEN** a bound operation with an input transfer object parameter is dispatched
- **THEN** the script SHALL receive the input payload and the result SHALL reflect the operation's logic

### Requirement: Unbound operation dispatch
The system SHALL support dispatching unbound (static) operations that are not bound to a specific instance.

#### Scenario: Dispatch unbound operation
- **WHEN** an unbound operation is dispatched via `dispatcher.callOperation()` without an instance identifier
- **THEN** the operation's script SHALL execute and return the expected result

### Requirement: Operation dispatch error handling
The system SHALL return meaningful errors when dispatching operations that fail or target invalid endpoints.

#### Scenario: Dispatch operation on non-existent instance
- **WHEN** a bound operation is dispatched with an identifier that does not exist in the database
- **THEN** an exception SHALL be thrown indicating the instance was not found

#### Scenario: Dispatch with invalid operation name
- **WHEN** `dispatcher.callOperation()` is called with a fully qualified name that does not match any defined operation
- **THEN** an exception SHALL be thrown indicating the operation is not found

### Requirement: List operation via dispatcher
The system SHALL support listing transfer object instances through the Dispatcher API using the `#_list` convention.

#### Scenario: List all instances via dispatcher
- **WHEN** a list operation is dispatched via `dispatcher.callOperation(fqName + "#_list" + referenceName, exchange)`
- **THEN** all accessible instances of the transfer object SHALL be returned as a collection payload
