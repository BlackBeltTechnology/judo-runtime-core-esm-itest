## Why

The sibling `judo-runtime-core` change `replace-browser-check-with-resolution-level` swaps the
boolean `browserCheck` flag on `PrincipalLocaleConfig` for a `LocaleResolutionLevel` enum
(`PRINCIPAL < IDENTITY_PROVIDER < BROWSER`, default `BROWSER`) that gates which tiers the
runtime consults when resolving a user's effective locale. Its spec adds the requirement
**"Backend operations may inject `LocaleProvider`"** — a normative promise that a custom
`Function<Payload,Payload>` operation impl can `@Inject LocaleProvider` and observe
`getLocale()` reflect the configured ceiling.

That contract cannot be proven inside `judo-runtime-core` proper — none of its modules assemble
a runnable ESM-model-backed app with `Function<Payload,Payload>` operations wired through
`DispatcherFunctionProvider.getSdkFunctions()`. `judo-runtime-core-esm-itest` already does
exactly that via `JudoRuntimeFixture`. This change hosts the end-to-end integration test that
locks the promise in.

Handoff document: `/home/balazs/judo-ng/runtime/judo-runtime-core/docs/JNG-6415-task0-handoff-esm-itest.md`.
Origin change: `openspec/changes/replace-browser-check-with-resolution-level/` in
`judo-runtime-core` (branch `feature/JNG-6415_MultiLanguageSupport`).
JIRA: JNG-6415.

## What Changes

- Bump `judo-runtime-core-version` in `pom.xml` to the `1.0.6-SNAPSHOT` (or the corresponding
  CI-qualified build) that ships `LocaleResolutionLevel`, the updated `PrincipalLocaleConfig`,
  and the anonymous-branch `RequestLocaleHolder` read.
- Add `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/locale/LocaleProviderInjectabilityTest.java`
  covering the core injectability + ceiling scenarios:
  1. `BROWSER` ceiling + `RequestLocaleHolder=hu-HU` → operation returns `hu-HU`.
  2. `IDENTITY_PROVIDER` ceiling + `RequestLocaleHolder=hu-HU` → header ignored, returns `en-US`.
  3. `PRINCIPAL` ceiling + `RequestLocaleHolder=hu-HU` → header ignored, returns `en-US`.
  4. `BROWSER` ceiling invoked twice, DB reloaded between → asserts the actor row's `locale`
     column is unchanged, guarding the "backend reads only" decision (`dao.update` currently
     commented out in `DefaultActorResolver.applyLocaleRefresh`).
- Add `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/locale/I18nServiceInjectabilityTest.java`
  proving the same seam works for the higher-level `I18nService` (the surface a real backend
  op would use to resolve messages), and that flipping the ceiling flips the resolved message.
- Add `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/locale/LocaleKeyPrecedenceTest.java`
  proving `Context[DefaultDispatcher.LOCALE_KEY]` set by an earlier operation wins over the
  captured header inside the anonymous branch — end-to-end through real dispatcher, not
  mocked.
- Add `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/locale/PrincipalLocaleAttributeCustomizationTest.java`
  proving `PrincipalLocaleConfig.principalLocaleAttribute` resolves against a differently-named
  actor attribute (e.g. `preferredLanguage`) end-to-end through the ESM-modelled actor entity
  and a live DAO — a path the origin unit tests cannot reach because they lack a real actor
  row.
- Register the custom `whichLocale` operation via `JudoRuntimeFixture.setExtraModule(...)`.
  The extra Guice module (a) rebinds `PrincipalLocaleConfig` for the scenario, and (b) puts a
  `Function<Payload,Payload>` into `DispatcherFunctionProvider.getSdkFunctions()` using an
  injected `LocaleProvider`.
- Manage `RequestLocaleHolder` directly in `@BeforeEach`/`@AfterEach` — the itest has no HTTP
  interceptor.

## Capabilities

### New Capabilities

- `locale-provider-injection-tests`: end-to-end proof that a backend
  `Function<Payload,Payload>` operation impl can `@Inject LocaleProvider` (and
  `I18nService`), that `getLocale()` and `getMessage(...)` honour the configured
  `LocaleResolutionLevel` ceiling, that repeated invocations do not write the resolved
  locale back to the actor row, that an app-set `Context[LOCALE_KEY]` wins over the
  captured header inside the anonymous branch, that `principalLocaleAttribute`
  resolves against a customized actor attribute name, that an unsupported browser tag
  falls through to the default, that an unset `principalLocaleAttribute` does not gate
  the anonymous branch, and that a non-mapped `principalLocaleAttribute` does not force
  a default onto the actor payload.

### Modified Capabilities

None. No production code in this repo changes. The fixture (`test-fixture` spec) is used
as-is via the existing `extraModule` seam.

## Impact

- Four new test classes (~600-800 LOC total, 14 test methods) plus one small shared
  Guice-module helper (a `LocaleTestModule` in a shared test util package, ~40 LOC).
  Class breakdown: 6 methods in class 1, 2 in class 2, 2 in class 3, 4 in class 4.
- One `pom.xml` version-property bump for `judo-runtime-core-version`.
- Zero production code changes (the fixture already exposes `setExtraModule` and
  `getDispatcherFunctionProvider().getSdkFunctions()`).
- Adds ~14 integration test methods to the CI matrix — each spins the full
  ESM→PSM→ASM→RDBMS→Liquibase pipeline, so wall-clock impact is measurable (roughly
  10× a typical unit test). Class-per-scenario keeps failure diagnosis clean.
- Cross-repo: once merged, the origin change's `tasks.md` §0.2 / §0.3 in
  `judo-runtime-core` should be ticked and linked to this repo's PR.
