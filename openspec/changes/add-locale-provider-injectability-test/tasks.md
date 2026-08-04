## 0. Prerequisites

- [ ] 0.1 Install the origin SNAPSHOT locally:
  ```bash
  cd /home/balazs/judo-ng/runtime/judo-runtime-core
  mvn install -DskipTests -pl '!judo-runtime-core-guice-postgresql'
  ```
- [ ] 0.2 Confirm the artifact is resolvable:
  ```bash
  ls ~/.m2/repository/hu/blackbelt/judo/runtime/judo-runtime-core-security/1.0.6-SNAPSHOT/
  ```
- [ ] 0.3 Bump `judo-runtime-core-version` in `pom.xml` (currently pinned to a CI-qualified
  `1.0.6.*_develop` string) to `1.0.6-SNAPSHOT` on this feature branch. Restore the CI-qualified
  value before merging to `develop` (or coordinate the origin release first).
- [ ] 0.4 Verify baseline: `./mvnw clean test -DfailIfNoTests=false -Dtest=EscapedCharactersTest`
  still passes with the version bump — proves the SNAPSHOT is compatible with the existing
  fixture.

## 1. Test scaffolding

- [ ] 1.1 Read the canonical shape:
  `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/script/EscapedCharactersTest.java`
  — copy annotation set (`@ExtendWith(JudoDatasourceSingletonExtension.class)`,
  `@ExtendWith(JudoRuntimeExtension.class)`), teardown (`runtimeFixture.dropDatabase()`).
- [ ] 1.2 Read `JudoRuntimeFixture` lines around 200–460 to confirm the `extraModule` seam and
  `getDispatcherFunctionProvider().getSdkFunctions()` map path.
- [ ] 1.3 Read the origin `PrincipalLocaleConfig` / `PrincipalLocaleProvider` /
  `RequestLocaleHolder` / `LocaleResolutionLevel` sources for import paths and builder shape.
- [ ] 1.4 Create the package directory
  `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/locale/`.
- [ ] 1.5 Extract a shared package-private helper `LocaleTestModule` under the same
  package (constructor takes `LocaleResolutionLevel`; optional `principalLocaleAttribute`
  override; optional `supportedLanguages` override). All four test classes below use it
  to avoid copy-pasting the config binding.

## 2. ESM model

- [ ] 2.1 Build a minimal ESM model in the test: one `EntityType` (any concrete entity — the
  actor path is not exercised here), one **unbound** operation `whichLocale` with input `None`
  and output a transient `TransferObjectType` holding a single `String` attribute `tag`.
- [ ] 2.2 Verify the operation FQ name matches the key used in
  `DispatcherFunctionProvider.getSdkFunctions()` (usually `Model::Type#operationName` — mirror
  the pattern already used by fixture script wiring at line ~454).

## 3. `LocaleTestModule`

- [ ] 3.1 Add an inline (or package-private) `AbstractModule` inside the test class:
  - Constructor params: `LocaleResolutionLevel level`.
  - `bind(PrincipalLocaleConfig.class).toInstance(PrincipalLocaleConfig.builder()
        .principalLocaleAttribute("locale")
        .supportedLanguages("en-US,hu-HU,de-DE")
        .defaultLanguage("en-US")
        .localeResolutionLevel(level)
        .build())`.
- [ ] 3.2 In the same module, register the `whichLocale` impl. Preferred path:
  register a `Provider<Function<Payload,Payload>>` that closes over an
  injected `LocaleProvider`, then in `@BeforeEach` (after fixture `init()`) put it into
  `runtimeFixture.getDispatcherFunctionProvider().getSdkFunctions()` under the operation FQ
  name. Fallback: subclass `DispatcherFunctionProvider` and rebind — only if the direct-put
  path is insufficient.
- [ ] 3.3 Impl body: `return Payload.map("tag",
      localeProvider.getLocale().map(Locale::toLanguageTag).orElse(""));`.

## 4. `LocaleProviderInjectabilityTest` scenarios (class 1 of 4)

- [ ] 4.1 `@BeforeEach` clears `RequestLocaleHolder`. `@AfterEach` calls
  `runtimeFixture.dropDatabase()` and clears the holder again.
- [ ] 4.2 `testBrowserCeilingReturnsHeaderLocale` — set holder `"hu-HU"`, extra module with
  `BROWSER`, dispatch `whichLocale`, assert `tag == "hu-HU"`.
- [ ] 4.3 `testIdentityProviderCeilingIgnoresHeaderReturnsDefault` — set holder `"hu-HU"`, extra
  module with `IDENTITY_PROVIDER`, assert `tag == "en-US"`.
- [ ] 4.4 `testPrincipalCeilingIgnoresHeaderReturnsDefault` — set holder `"hu-HU"`, extra module
  with `PRINCIPAL`, assert `tag == "en-US"`.
- [ ] 4.5 `testUnsupportedBrowserTagFallsThroughToDefault` — `BROWSER` ceiling, holder
  `"fr-FR"`, `supportedLanguages="en-US,hu-HU"`, assert `tag == "en-US"`. Locks the
  "Unsupported browser tag falls through" scenario from the origin Fixed-precedence-order
  requirement at the end-to-end level (previously only covered by origin resolver unit tests).
- [ ] 4.6 `testBackendReadDoesNotPersistLocale` — `BROWSER` ceiling, holder `"hu-HU"`, invoke
  `whichLocale`, capture the actor row's `locale` column (or assert it stays null / initial
  value), invoke again, reassert unchanged. Include a javadoc reference to the origin
  `docs/JNG-6415-multi-language-support.md` §7 Option A and to
  `DefaultActorResolver.applyLocaleRefresh` (commented `dao.update`) explaining the guard.
  If exercising an authenticated actor row is impractical for one integration test, adopt the
  handoff's alternative: assert the resolved locale is correct across the two invocations and
  document in javadoc that `dao.update` is disabled — leaving the future re-enable as the
  regression this scenario would catch.

## 4b. `I18nServiceInjectabilityTest` scenarios (class 2 of 4)

- [ ] 4b.1 Build a minimal ESM model with an unbound operation `whichMessage` whose
  transient output has a single `String` attribute `text`.
- [ ] 4b.2 In the extra module, register a `Function<Payload,Payload>` that has an
  `I18nService` injected (via a small provider that closes over the injector's
  `I18nService`). Impl calls `i18n.getMessage("greeting", null)` (or another builtin key
  guaranteed to exist — fall back to a stub `I18nService` binding if no key resolves
  by default).
- [ ] 4b.3 If the built-in message catalog doesn't have a portable key, bind a test
  `I18nService` in the extra module that returns the language tag for any key. The point
  is that `I18nService.getMessage(...)` sees the same effective locale the injected
  `LocaleProvider` returns — not the specific message content.
- [ ] 4b.4 `testI18nServiceHonorsBrowserCeiling` — holder `"hu-HU"`, `BROWSER` → resolved
  message reflects `hu-HU`.
- [ ] 4b.5 `testI18nServiceHonorsPrincipalCeiling` — holder `"hu-HU"`, `PRINCIPAL` →
  resolved message reflects `en-US`.

## 4c. `LocaleKeyPrecedenceTest` scenarios (class 3 of 4)

- [ ] 4c.1 Build a minimal ESM model with two unbound operations: `setLocale` (sets
  `Context[DefaultDispatcher.LOCALE_KEY]` to `Locale.forLanguageTag("hu-HU")`) and
  `readLocale` (returns the injected `LocaleProvider.getLocale()` tag).
- [ ] 4c.2 Register both `Function<Payload,Payload>` impls via the extra module. The
  `setLocale` impl needs the injector's `Context` — inject `Context` or
  `Provider<Context>` (verify which the runtime binds; fall back to the fixture's
  `runtimeFixture.getInjector().getInstance(Context.class)` if the SDK function
  signature disallows constructor injection).
- [ ] 4c.3 `testAppSetLocaleKeyWinsOverBrowserHeader` — `BROWSER` ceiling, holder `"en-US"`,
  first dispatch `setLocale`, then dispatch `readLocale`, assert `tag == "hu-HU"`.
- [ ] 4c.4 `testWithoutSetLocaleFallsBackToHeader` — `BROWSER` ceiling, holder `"en-US"`,
  dispatch `readLocale` alone, assert `tag == "en-US"`. Confirms the earlier scenario
  actually exercised the precedence rule, not a coincidence.
- [ ] 4c.5 If `DefaultDispatcher.callOperation` calls `context.removeAll()` between
  dispatches (which it does for exposed operations), the two dispatches happen in one
  test method share nothing via `Context` — in that case the test must set
  `LOCALE_KEY` inside a *single* dispatch (e.g. the operation impl of `readLocale` does
  the `LOCALE_KEY` set before reading the provider). Document whichever variant matches
  the runtime's actual behaviour; both prove the precedence rule.

## 4d. `PrincipalLocaleAttributeCustomizationTest` scenarios (class 4 of 4)

> Scope note: this class also hosts the two "feature-gate" scenarios (4d.7, 4d.8) that
> exercise unusual `principalLocaleAttribute` values (unset, and named an attribute that
> does not exist on the actor EClass). They live here because they share the actor-entity
> ESM model with 4d.1–4d.5. If the ESM builder cost proves too heavy for one class, split
> 4d.7/4d.8 into their own `PrincipalLocaleAttributeGateTest` class using the same helper.


- [ ] 4d.1 Build an ESM model with an *actor* entity carrying an attribute named
  `preferredLanguage` (not `locale`). Add one unbound `whichLocale` operation as in
  class 1.
- [ ] 4d.2 In the extra module, bind `PrincipalLocaleConfig.builder()
      .principalLocaleAttribute("preferredLanguage")
      .localeResolutionLevel(PRINCIPAL)
      .supportedLanguages("en-US,hu-HU")
      .defaultLanguage("en-US")
      .build()`.
- [ ] 4d.3 Seed the DB with one actor row where `preferredLanguage="hu-HU"` and bind
  `Context[ACTOR_KEY]` to that row's payload for the operation call (via the fixture's
  dispatcher API or by populating `Context` directly — mirror what an authenticated
  request would do).
- [ ] 4d.4 `testPrincipalAttributeCustomNameResolves` — `PRINCIPAL` ceiling, actor row with
  `preferredLanguage=hu-HU`, assert `whichLocale` returns `"hu-HU"`.
- [ ] 4d.5 `testMissingCustomAttributeFallsThroughToDefault` — `PRINCIPAL` ceiling, actor
  row where `preferredLanguage` is null, assert `whichLocale` returns default `"en-US"`.
- [ ] 4d.6 `testPrincipalLocaleAttributeUnsetDoesNotGateAnonymous` — extra module binds
  `PrincipalLocaleConfig` with `principalLocaleAttribute=null` (feature-off for the
  authenticated path), ceiling `BROWSER`, no `Context[ACTOR_KEY]`, holder `"hu-HU"`,
  `supportedLanguages="en-US,hu-HU"`. Assert `whichLocale` returns `"hu-HU"`. Proves the
  `principalLocaleAttribute` gate is scoped to authenticated paths only — the anonymous
  branch still resolves independently (origin spec: "Feature gate on
  `principalLocaleAttribute` scopes to authenticated paths only", anonymous-request
  scenario).
- [ ] 4d.7 `testMappedEntityUnrelatedAttributeIgnored` — ESM entity `User` with just
  `email` (no `preferredLanguage`). Extra module binds
  `principalLocaleAttribute="preferredLanguage"`, ceiling `PRINCIPAL`. Seed one row via
  the DAO with `email="carol@x"`. Retrieve the payload and put it into `Context[ACTOR_KEY]`.
  Assert (a) `getLocale()` returns default `en-US` (payload has no `preferredLanguage`
  key), (b) the retrieved payload's `email` value is unchanged after the call, (c) a
  fresh `dao.getByIdentifier(...)` returns an equal payload (no side-effect write-back).
  Cross-refs origin spec "Non-mapped or transient `principalLocaleAttribute` skips the
  write without forcing a default" — the *read-side* half. Defense-in-depth for the
  "no forced default" origin requirement.

> **Dropped from earlier draft:** the WARN-emission assertion (originally 4d.7,
> `testNonMappedAttributeDoesNotForceDefault`). Rationale: the WARN comes from
> `DefaultActorResolver.refreshActorLocale`, which is only reachable through an
> authenticated Keycloak / OIDC actor-login flow. This itest layer does not assemble
> such a flow. The WARN emission belongs in the origin repo's unit tests for
> `DefaultActorResolver` (see `judo-runtime-core:openspec/changes/replace-browser-check-with-resolution-level/specs/principal-locale-resolution/spec.md`,
> requirement "Non-mapped or transient `principalLocaleAttribute` skips the write
> without forcing a default"). The read-side integrity half of the intent is preserved
> here in tasks 4d.5 and 4d.7.
- [ ] 4d.8 If wiring `Context[ACTOR_KEY]` for a real dispatched-call proves too heavy
  (no simple fixture surface for "call as this actor"), fall back to asserting the
  provider directly via `runtimeFixture.getInjector().getInstance(LocaleProvider.class)`
  after seeding `Context` on the current thread. Document the choice in the class
  javadoc.

## 5. Verify

- [ ] 5.1 `./mvnw test -Dtest='*locale.*'` — all four test classes green with HSQLDB
  (16 test methods total: 6 in class 1, 2 in class 2, 2 in class 3, 6 in class 4).
- [ ] 5.2 `./mvnw test` at repo root — no other test regressed by the version bump.
- [ ] 4d.9 `testActorPayloadPreferredOverPrincipalAttributes` (added post-hoc during
  PR-prep coverage review, task 6.5 below). Origin spec `PrincipalLocaleProvider reads
  directly from Context (no dispatch)`, scenario "Actor payload is preferred over
  principal attributes". Setup: actor payload with `preferredLanguage=hu-HU` (real DAO
  round-trip), principal with `attributes.preferredLanguage=de-DE`, both put on Context.
  Assert `getLocale() == hu-HU`.
- [ ] 4d.10 `testPrincipalAttributesUsedWhenActorPayloadHasNoLocale` (counter-proof to
  4d.9). Setup: actor payload without preferredLanguage, principal with
  `attributes.preferredLanguage=hu-HU`. Assert `getLocale() == hu-HU`. Proves the
  principal-attributes fallback branch is reachable through the wired provider;
  without it, 4d.9 alone couldn't distinguish "actor wins per precedence" from
  "actor wins because principal path is dead."

- [x] 6.5 Coverage-review gap closure. Late in the change (post class-4 + full-suite
  green) a coverage-matrix review identified one itest-reachable gap not yet covered:
  actor-payload-vs-principal-attributes precedence. Added tasks 4d.9 + 4d.10 above
  (2 methods, ~40 LOC) to triangulate the contract. Test count 14 -> 16.

- [~] 5.3 Optional (Docker required): `./mvnw test -Dtest='LocaleProviderInjectabilityTest,I18nServiceInjectabilityTest,LocaleKeyPrecedenceTest,PrincipalLocaleAttributeCustomizationTest' -Ddialect=postgresql`
  — the persistence-guard and attribute-customization tests in particular are DB-agnostic
  and worth a smoke run on Postgres.

  **Status: attempted on local dev host, blocked on env, deferred to CI.** TestContainers
  errored at `DockerClientProviderStrategy` initialisation with `client version 1.32 is
  too old. Minimum supported API version is 1.40` — a transitive docker-java version
  mismatch with the local Docker daemon. The four test classes never got to run; zero
  test-level information gained. This block is project-wide, not change-scoped: any
  Postgres-mode CI run on this host would hit the same failure. Belongs to a separate
  infra task (upgrade the docker-java client transitive dep, or align the Docker daemon
  version). Leaving CI's own `postgresql-docker-build` profile as the authoritative
  Postgres validation.

## 6. Cross-repo bookkeeping

- [ ] 6.1 Open a PR on `feature/JNG-6415_LocaleProviderInjectability` in this repo.
- [ ] 6.2 In the origin `judo-runtime-core` branch, update
  `openspec/changes/replace-browser-check-with-resolution-level/tasks.md` §0.2 to point at this
  repo's PR (replacing the `judo-runtime-core-guice-hsqldb` host note) and tick §0.3.
- [x] 6.3 After the origin `1.0.6-SNAPSHOT` is released, restore the CI-qualified
  `judo-runtime-core-version` in `pom.xml` before merging this repo's PR to `develop`.
  **Done:** pinned to `1.0.6.20260804_115044_172f2c9a_feature_JNG_6415_MultiLanguageSupport`
  — the origin CI build of commit `172f2c9a` on `feature/JNG-6415_MultiLanguageSupport`
  which includes the Position A fix (`332c8edd`) and the finding-doc status update
  (`cb1f64e8`). All 16 locale tests remain green against this build. Note this is
  still a feature-branch qualified string, not `develop`; when origin merges to
  develop, this repo should be re-bumped to the develop-tagged build before final
  merge here (or accept the feature-branch pin if that's the project convention).
- [x] 6.4 Link the shadowing-finding doc
  (`judo-runtime-core/docs/JNG-6415-dispatcher-locale-key-shadowing.md`) in the PR
  description and in the `LocaleProviderInjectabilityTest` class javadoc. **Status:
  resolved during the same session** — Position A landed in the origin repo mid-way
  through class development. The two guard tests
  (`LocaleProviderInjectabilityTest#testDispatchedOpReturnsHeaderLocaleViaAnonymousBrowserTier`
  and `LocaleKeyPrecedenceTest#testWithoutExchangeLocaleKeyReadsHeader`) originally
  asserted the JVM default; during the full-suite regression run at task 5.2 they
  flipped red exactly as designed, then their assertions were updated to lock in the
  post-fix behaviour. The tests are now canaries against future re-introduction of
  the shadowing rather than tombstones for it. The finding doc has been updated with
  a resolution timeline.
