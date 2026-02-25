# test-fixture Specification

## Purpose

Provides the JUnit 5 test infrastructure that initializes the full JUDO runtime (ESM → PSM → ASM → RDBMS → Liquibase → database schema) for each integration test, manages datasource lifecycle across HSQLDB/PostgreSQL/YugabyteDB backends, and injects fixture instances into test methods via custom JUnit 5 extensions.

## Architecture

The test fixture layer consists of seven classes in `hu.blackbelt.judo.runtime.core.dao.rdbms.fixture`:

- **`JudoRuntimeFixture`** — core orchestrator that accepts an ESM or PSM `Model`, runs the Tatami transformation workflow (`PsmDefaultWorkflow`), sets up Guice DI (`JudoDefaultModule` + database module), compiles generated script source code via `Script2JavaGenerator` + `CompilerUtil`, and exposes `DAO`, `Dispatcher`, `QueryFactory`, `PayloadValidator`, and transaction management to tests.
- **`JudoRuntimeExtension`** — JUnit 5 `ParameterResolver` + `BeforeEachCallback` + `AfterEachCallback` that creates per-test `JudoRuntimeFixture` instances keyed by test display name and injects them into test method parameters.
- **`JudoDatasourceFixture`** — manages JDBC `DataSource` and `PlatformTransactionManager` creation for HSQLDB (in-memory) or PostgreSQL/YugabyteDB (TestContainers). Reads `dialect`, `container`, and `tz` system properties.
- **`JudoDatasourceSingletonExtension`** — JUnit 5 `BeforeAllCallback` + `ParameterResolver` that creates a single shared `JudoDatasourceFixture` across all test classes.
- **`JudoDatasourceByClassExtension`** — JUnit 5 `BeforeAllCallback` + `ParameterResolver` providing a per-class datasource.
- **`YugabytedbSQLContainer`** — TestContainers `JdbcDatabaseContainer` subclass for YugabyteDB.
- **`CompositeClassLoader`** — combines multiple classloaders for dynamic script compilation.

### Key relationships

- `JudoRuntimeExtension` creates → `JudoRuntimeFixture`
- `JudoDatasourceSingletonExtension` / `JudoDatasourceByClassExtension` creates → `JudoDatasourceFixture`
- `JudoRuntimeFixture.init()` receives a `JudoDatasourceFixture` and uses it to configure Guice modules and Liquibase execution
- `JudoRuntimeFixture` holds injected services: `DAO`, `Dispatcher`, `QueryFactory`, `IdentifierProvider`, `PayloadValidator`, `Sequence`, `RdbmsResolver`, `DispatcherFunctionProvider`

## Requirements

### Requirement: Runtime initialization from ESM model

The fixture SHALL accept an ESM `Model` built via fluent builders, run ESM→PSM transformation (`Esm2Psm`), then delegate to PSM-based initialization.

#### Scenario: ESM model with entity and transfer object

- **GIVEN** an ESM `Model` containing an `EntityType` and a `TransferObjectType` with mapped attributes
- **WHEN** `JudoRuntimeFixture.init(model, datasourceFixture)` is called
- **THEN** the transformation pipeline completes successfully, a database schema is created, and `getDao()` returns a functional `DAO` instance

### Requirement: Runtime initialization from PSM model

The fixture SHALL accept a PSM `Model`, run the `PsmDefaultWorkflow` (PSM→ASM, ASM→RDBMS, ASM→Expression, ASM→Measure, ASM→Script, RDBMS→Liquibase), create Guice injector with appropriate database module, and compile generated script source code.

#### Scenario: PSM model with valid entity

- **GIVEN** a PSM `Model` with at least one entity type
- **WHEN** `JudoRuntimeFixture.init(psmModel, datasourceFixture)` is called
- **THEN** `isInitialized()` returns `true`, all injected services (`dao`, `dispatcher`, `queryFactory`) are non-null

### Requirement: Model validation support

When `-DvalidateModels=true` is set, the fixture SHALL validate the ESM model using `EsmEpsilonValidator` before proceeding with transformations.

#### Scenario: Invalid ESM model with validation enabled

- **GIVEN** `validateModels` is `true` and an ESM model with structural errors
- **WHEN** `init()` is called
- **THEN** an `IllegalStateException` is thrown with diagnostic details

### Requirement: Database schema teardown

The fixture SHALL provide a `dropDatabase()` method that uses `SimpleLiquibaseExecutor` to drop all database objects, enabling test isolation.

#### Scenario: Teardown after test

- **GIVEN** an initialized fixture with a created database schema
- **WHEN** `dropDatabase()` is called
- **THEN** all tables and objects created by Liquibase are dropped from the datasource

### Requirement: Datasource creation for HSQLDB

`JudoDatasourceFixture` SHALL create an in-memory HSQLDB datasource by default (when `-Ddialect` is not set or is `hsqldb`).

#### Scenario: Default dialect

- **GIVEN** no `-Ddialect` system property is set
- **WHEN** `JudoDatasourceFixture` is constructed
- **THEN** `getDialect()` returns `"hsqldb"` and `getDataSource()` returns a functional HSQLDB `DataSource`

### Requirement: Datasource creation for PostgreSQL via TestContainers

`JudoDatasourceFixture` SHALL start a PostgreSQL Docker container via TestContainers when `-Ddialect=postgresql` is set.

#### Scenario: PostgreSQL dialect

- **GIVEN** `-Ddialect=postgresql` system property is set
- **WHEN** `JudoDatasourceFixture` is constructed and `setupDatabase()` is called
- **THEN** a PostgreSQL TestContainer is running, `getDataSource()` returns a connected datasource, and `getTransactionManager()` returns a `DataSourceTransactionManager`

### Requirement: YugabyteDB container support

`JudoDatasourceFixture` SHALL use `YugabytedbSQLContainer` when `-Dcontainer=yugabytedb` is set alongside `-Ddialect=postgresql`.

#### Scenario: YugabyteDB container

- **GIVEN** `-Ddialect=postgresql` and `-Dcontainer=yugabytedb` system properties are set
- **WHEN** datasource is initialized
- **THEN** a YugabyteDB container is started instead of plain PostgreSQL

### Requirement: Timezone configuration

The fixture SHALL pass the `-Dtz` system property to the database container to align Java and database timezones.

#### Scenario: Timezone-aligned testing

- **GIVEN** `-Dtz=Europe/Budapest` and `-Duser.timezone=Europe/Budapest` are set
- **WHEN** the datasource is initialized
- **THEN** the database container uses `Europe/Budapest` timezone

### Requirement: Transaction support for tests

`JudoRuntimeFixture` SHALL provide `beginTransaction()`, `commitTransaction()`, `rollbackTransaction()`, and `runInTransaction()` methods delegating to Spring's `PlatformTransactionManager`.

#### Scenario: Manual transaction control

- **GIVEN** an initialized fixture
- **WHEN** `beginTransaction()` is called, DAO operations are performed, and `commitTransaction()` is called
- **THEN** the operations are committed atomically to the database

### Requirement: Script compilation and binding

The fixture SHALL generate Java source code from script model bindings using `Script2JavaGenerator`, compile them with `CompilerUtil`, instantiate the compiled classes, inject DAO/Dispatcher/IdentifierProvider into them, and register them with `DispatcherFunctionProvider`.

#### Scenario: Model with bound operation script

- **GIVEN** a model with a transfer object type that has a bound operation with a script implementation
- **WHEN** `init()` completes
- **THEN** the script is compiled, the operation is registered in `dispatcherFunctionProvider.getScriptFunctions()`, and calling the operation via the dispatcher executes the compiled script

### Requirement: JUnit 5 parameter injection

`JudoRuntimeExtension` SHALL implement `ParameterResolver` to inject `JudoRuntimeFixture` into any test method or lifecycle method (`@BeforeEach`, `@AfterEach`) that declares it as a parameter.

#### Scenario: Fixture injection into test method

- **GIVEN** a test class annotated with `@ExtendWith(JudoRuntimeExtension.class)`
- **WHEN** a test method declares a `JudoRuntimeFixture` parameter
- **THEN** a fresh `JudoRuntimeFixture` instance is provided, named after the test class and method
