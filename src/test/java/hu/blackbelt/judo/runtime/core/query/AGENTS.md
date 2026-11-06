# AGENTS.md — `judo-runtime-core-esm-itest/src/test/java/hu/blackbelt/judo/runtime/core/query`

Tests of the query factory and of the query model modes of the fixture.

| File | Purpose |
| --- | --- |
| `CarsModel.java` | Package-private ESM model `Car→Person→City→Country`, derived `Car.ownerCity`, transfers `CarInfo` and `Tester.carsInHungary`; helpers `create()`, `type(..)`, `carsInHungary(..)`, `populate(..)`. See change: persisted-query-model. |
| `DynamicFilterAfterRestoreTest.java` | TP-21. Same data and dynamic-filter queries (`DAO.search`, `searchReferencedInstancesOf`) on a `build` and a strict `load` runtime: equal rows, equal boot `nextSourceIndex`, aliases the filters add (`tNN`/`jNN`, read from the DEBUG SQL log of `SelectStatementExecutor`) numbered above it. See change: persisted-query-model. |
| `PersistedQueryModelFixtureTest.java` | Fixture query model mode: `isRestored()` in `build`/`load`, `assertQueryModelEqualsBootBuild()` in both, failure without the saved artifact, `addCustomJoinDefinition` no effect in both modes, `theSuiteRunsInTheSelectedQueryModelMode` (TP-28: the default fixture is restored exactly when the surefire execution runs with `judo.queryModel.mode=load`). See change: persisted-query-model. |
| `QueryFactoryTest.java` | Builds `QueryFactory` over Northwind ASM/measure/expression models; asserts query graph shape. |
| `RecursiveCompositionTest.java` | Recursive composition queries over the saved `recursive-composition-asm.model`. |
