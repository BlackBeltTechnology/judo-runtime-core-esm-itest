## Why

The esm-itest fixture is the broadest regression net for the runtime's query building. Once the query model is
persisted and restored at boot, the suite must also run through the production decision (`QueryModelLoadOrBuild`) in
strict `load` mode, not only through today's build. This is the esm-itest slice of the master change
`openspec/changes/persisted-query-model` in the judo-ng superproject.

## What Changes

- `JudoRuntimeFixture` obtains `QueryFactory` through the shared `QueryModelLoadOrBuild` decision (via the Guice
  `QueryFactoryProvider`), with a selectable query-model mode.
- Mode `build` keeps today's behaviour. Mode `load` is strict and runs with `saveAndReloadModels=true`, so the
  `-query.model` file and the digests exist; any fallback fails the test run.
- `addCustomJoinDefinition` stays callable in both modes and behaves as today: the joins are added after construction and have no effect in either mode. `TenderTest` runs in both modes.
- A fixture check asserts that the artifact the workflow built equals the boot-time build from the saved files.
- **BREAKING (test sources only):** `MappedTransferObjectTypeBindingsCollectorTest` and `RelationTest` move from
  package `hu.blackbelt.judo.runtime.core.expression` to the `hu.blackbelt.judo.tatami.asm2query` package, with
  updated imports, because `judo-runtime-core-expression` is removed.
- POM: replace the `judo-runtime-core-expression` dependency with `judo-tatami-asm2query`.
- Add a dynamic-filter-after-restore test and a strict-load full-suite run (test-plan #TP-21, #TP-28).

## Capabilities

### New Capabilities
<!-- None. -->

### Modified Capabilities
- `test-fixture`: query-model mode selection, strict `load` through `saveAndReloadModels=true`, workflow-built vs
  boot-built equality check, custom-join behaviour, and the PSM workflow stage list now including ASM→Query.

## Impact

- **Files:** `pom.xml`; `src/main/java/hu/blackbelt/judo/runtime/core/dao/rdbms/fixture/JudoRuntimeFixture.java`;
  `src/test/java/hu/blackbelt/judo/runtime/core/expression/{MappedTransferObjectTypeBindingsCollectorTest,RelationTest}.java`
  (moved); one new dynamic-filter test next to `QueryFactoryTest`; `AGENTS.md` rows.
- **Dependencies:** `judo-tatami-asm2query` (judo-tatami-base) replaces `judo-runtime-core-expression`; the
  `judo-runtime-core*` and `judo-tatami*` version properties are bumped to the releases carrying the change.
- **Rank:** 10. Depends on judo-meta-query (4), judo-tatami-base (7), judo-runtime-core (8) and judo-tatami (9).
- **Rollback:** run the fixture in `build` mode (no artifact is read); revert the POM and the two test moves.
  No production impact: the module ships test infrastructure only.
