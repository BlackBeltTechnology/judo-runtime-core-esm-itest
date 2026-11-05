# judo-runtime-core-esm-itest/src/test/java/hu/blackbelt/judo/runtime/core/expression

Tests of the runtime `TransferObjectTypeBindingsCollector` over ASM models.

| File | Purpose |
|---|---|
| `MappedTransferObjectTypeBindingsCollectorTest.java` | Tests `getTransferObjectGraph` and `getExposedGraphs` on a PSM fixture. `setUp` builds `AsmModel`/`MeasureModel` with `Psm2AsmWork`/`Psm2MeasureWork` (default Zeta, via `TransformationContext`), not ETL entry points; ETL is an optional `-etl` add-on. See change: split-etl-artifacts. |
| `RelationTest.java` | `@DisplayName("Relation related tests")`; builds an in-code ASM resource set (`EClass` A/B, `AsmUtils`); `testContainment` asserts the `TransferObjectGraph` has 2 containment references. |
