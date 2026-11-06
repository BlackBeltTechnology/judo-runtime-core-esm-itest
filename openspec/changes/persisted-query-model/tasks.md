# Tasks

Module tasks of the master change `persisted-query-model` (judo-ng `openspec/changes/persisted-query-model`), group 8.1.

## 1. judo-runtime-core-esm-itest (rank 10) — suite through the shared decision

- [x] 1.1 POM dependencies: replace `judo-runtime-core-expression` with `judo-tatami-asm2query`, bump the
      `judo-runtime-core*` / `judo-tatami*` versions.
- [x] 1.2 Move `MappedTransferObjectTypeBindingsCollectorTest` and `RelationTest` to the asm2query package and
      imports.
- [x] 1.3 The fixture obtains `QueryFactory` through `QueryModelLoadOrBuild`: build mode as today; strict `load` mode
      with `saveAndReloadModels=true`, so the files and digests exist; `addCustomJoinDefinition` stays callable and behaves as today (no effect in either mode).
- [x] 1.4 A fixture check that the workflow-built artifact equals the boot-time build from the saved files.
- [x] 1.5 `test-fixture` spec delta.
- [x] 1.6 Verify: the esm-itest suite passes in both modes, including `TenderTest` (which runs in both modes).

## 2. Folded tests (test-plan.md)

- [x] 2.1 Add product-itest test: dynamic filter after restore: aliases + rows — copy harness glue from runtime/judo-runtime-core-esm-itest/src/test/java/hu/blackbelt/judo/runtime/core/query/QueryFactoryTest.java; Triple: fixture runtime in strict `load` and in `build` / the existing filter tests (navigation-and-filters) with a dynamic filter / the generated SQL alias numbers are > the restored model's `nextSourceIndex` at boot; result rows equal between modes (test-plan #TP-21)
- [x] 2.2 Add product-itest test: esm-itest suite in strict load — copy harness glue from runtime/judo-runtime-core-esm-itest/src/test/java/hu/blackbelt/judo/runtime/core/query/QueryFactoryTest.java; Triple: fixture with `saveAndReloadModels=true`, mode `load` / full esm-itest suite / suite green, `TenderTest` included (its custom joins are added after construction and have no effect in either mode, as today) (test-plan #TP-28)
