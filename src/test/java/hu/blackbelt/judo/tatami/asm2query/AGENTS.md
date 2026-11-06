# judo-runtime-core-esm-itest/src/test/java/hu/blackbelt/judo/tatami/asm2query

Tests of `TransferObjectTypeBindingsCollector` (`judo-tatami-asm2query`) over ASM models. Moved from package `hu.blackbelt.judo.runtime.core.expression` (`judo-runtime-core-expression` is removed). See change: persisted-query-model.

| File | Purpose |
|---|---|
| `MappedTransferObjectTypeBindingsCollectorTest.java` | Tests `getTransferObjectGraph` and `getExposedGraphs` on a PSM fixture. `setUp` builds `AsmModel`/`MeasureModel` with `Psm2AsmWork`/`Psm2MeasureWork` (default Zeta, via `TransformationContext`), not ETL entry points; ETL is an optional `-etl` add-on. See change: split-etl-artifacts. Package-only move: methods and assertions unchanged. See change: persisted-query-model. |
| `RelationTest.java` | `@DisplayName("Relation related tests")`; builds an in-code ASM resource set (`EClass` A/B, `AsmUtils`); `testContainment` asserts the `TransferObjectGraph` has 2 containment references. Package-only move. See change: persisted-query-model. |
