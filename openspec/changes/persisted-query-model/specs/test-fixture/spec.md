## ADDED Requirements

### Requirement: Query model mode in the fixture

`JudoRuntimeFixture` SHALL obtain its `QueryFactory` through `QueryModelLoadOrBuild` (the Guice `QueryFactoryProvider`) and SHALL allow the query-model mode (`auto`, `load` or `build`) to be selected per run.

#### Scenario: Build mode behaves as before

- **GIVEN** the fixture runs in mode `build`
- **WHEN** `init()` completes
- **THEN** the `QueryFactory` is built from the live ASM, measure and expression models and no query artifact is opened

### Requirement: Strict load with saved models

In mode `load` the fixture SHALL run with `saveAndReloadModels=true`, so `<name>-query.model` and the model digests exist, and a restore failure SHALL fail the run instead of falling back to a build.

#### Scenario: Suite boots from the persisted query model

- **GIVEN** mode `load` and `saveAndReloadModels=true`
- **WHEN** `init()` reloads the saved models through `JudoModelLoader.loadFromURL`
- **THEN** the `QueryFactory` is restored from `<name>-query.model` and the esm-itest suite passes

#### Scenario: Restore fails

- **GIVEN** mode `load` and a stale or unresolvable query artifact
- **WHEN** `init()` is called
- **THEN** initialization fails and no query model is built

### Requirement: Workflow-built artifact equals boot-time build

The fixture SHALL provide a check that the `QueryModel` written by the workflow equals, by `QueryIndex` equality, a `QueryFactory` built at boot from the saved ASM, measure and expression files.

#### Scenario: Equality after save and reload

- **GIVEN** a fixture that saved its models into `target/test-classes/`
- **WHEN** the check builds a query model from the reloaded files and compares it with the saved artifact
- **THEN** both are equal once aliases, `Target.index` and root order are ignored

### Requirement: Custom join definitions in both modes

`addCustomJoinDefinition` SHALL stay callable in modes `build` and `load` and SHALL behave as today: joins added after construction have no effect on the `QueryFactory` in either mode. `TenderTest` SHALL run in both modes.

#### Scenario: TenderTest in both modes

- **GIVEN** `TenderTest` registers custom joins through `addCustomJoinDefinition` after the fixture is constructed
- **WHEN** the suite runs in mode `build` and in strict mode `load`
- **THEN** the test passes in both modes and the custom joins have no effect in either

#### Scenario: Join registered after construction

- **GIVEN** a restored `QueryFactory` in mode `load`
- **WHEN** `addCustomJoinDefinition` is called after `init()`
- **THEN** the call does not fail and has no effect on the already restored model

### Requirement: Dynamic filters after restore

On a restored `QueryFactory` dynamic filters SHALL work and SHALL produce the same result rows as in mode `build`, with generated SQL aliases numbered above the restored `nextSourceIndex`.

#### Scenario: Filter on a restored factory

- **GIVEN** the fixture in strict `load` and a navigation test with a dynamic filter
- **WHEN** the query runs
- **THEN** the alias numbers exceed the restored `nextSourceIndex` and the rows equal those from `build` mode

### Requirement: Moved expression-package tests

`MappedTransferObjectTypeBindingsCollectorTest` and `RelationTest` SHALL live in the `hu.blackbelt.judo.tatami.asm2query` package and use its imports.

#### Scenario: Tests after the move

- **GIVEN** `judo-runtime-core-expression` is removed
- **WHEN** the esm-itest module is built
- **THEN** both tests compile against `judo-tatami-asm2query` and pass

## MODIFIED Requirements

### Requirement: Runtime initialization from PSM model

The fixture SHALL accept a PSM `Model`, run the `PsmDefaultWorkflow` (PSM→ASM, ASM→RDBMS, ASM→Expression, ASM→Query, ASM→Measure, ASM→Script, RDBMS→Liquibase), create Guice injector with appropriate database module, and compile generated script source code.

#### Scenario: PSM model with valid entity

- **GIVEN** a PSM `Model` with at least one entity type
- **WHEN** `JudoRuntimeFixture.init(psmModel, datasourceFixture)` is called
- **THEN** `isInitialized()` returns `true`, all injected services (`dao`, `dispatcher`, `queryFactory`) are non-null
