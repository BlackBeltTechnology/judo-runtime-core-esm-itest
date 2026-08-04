## ADDED Requirements

### Requirement: Backend operation receives an injected `LocaleProvider`

The suite SHALL contain an integration test that registers a custom
`Function<Payload,Payload>` operation impl through `JudoRuntimeFixture`'s `extraModule` seam
into `DispatcherFunctionProvider.getSdkFunctions()`, where the impl obtains a `LocaleProvider`
via Guice injection (or the fixture's injector) and returns the resolved language tag as a
`String` field of the operation's output transfer object.

#### Scenario: Operation impl reads locale through injected provider

- **GIVEN** an ESM model with one entity and one unbound operation `whichLocale` whose input
  is `None` and whose output is a transient transfer object with a single `String` attribute
  `tag`
- **AND** the fixture is initialized with an extra Guice module that (a) binds
  `PrincipalLocaleConfig` with `supportedLanguages="en-US,hu-HU,de-DE"` and
  `defaultLanguage="en-US"`, and (b) registers a `Function<Payload,Payload>` for
  `whichLocale` whose body returns `Payload.map("tag",
  localeProvider.getLocale().map(Locale::toLanguageTag).orElse(""))`
- **WHEN** the test dispatches `whichLocale` through the fixture
- **THEN** the returned payload's `tag` field SHALL equal the language tag that
  `PrincipalLocaleProvider.getLocale()` would return under the current
  `PrincipalLocaleConfig` and `RequestLocaleHolder` state

### Requirement: `LocaleResolutionLevel` ceiling propagates through the injected provider

The integration test SHALL assert that changing the configured `LocaleResolutionLevel` on
`PrincipalLocaleConfig` — while holding every other input constant — flips the language tag
returned by the injected `LocaleProvider` inside the operation impl.

#### Scenario: `BROWSER` ceiling surfaces the captured header

- **GIVEN** an anonymous request (no principal / actor bound) with
  `RequestLocaleHolder.getAcceptLanguage() = "hu-HU"`
- **AND** the extra module binds `PrincipalLocaleConfig` with
  `localeResolutionLevel = BROWSER` and `supportedLanguages` including `hu-HU`
- **WHEN** `whichLocale` is dispatched
- **THEN** the returned `tag` SHALL equal `"hu-HU"`

#### Scenario: `IDENTITY_PROVIDER` ceiling ignores the captured header

- **GIVEN** an anonymous request with `RequestLocaleHolder.getAcceptLanguage() = "hu-HU"`
- **AND** the extra module binds `PrincipalLocaleConfig` with
  `localeResolutionLevel = IDENTITY_PROVIDER` and `defaultLanguage = "en-US"`
- **WHEN** `whichLocale` is dispatched
- **THEN** the returned `tag` SHALL equal `"en-US"` (the default; the captured header SHALL
  NOT be consulted because `BROWSER` sits above the ceiling)

#### Scenario: `PRINCIPAL` ceiling ignores the captured header

- **GIVEN** an anonymous request with `RequestLocaleHolder.getAcceptLanguage() = "hu-HU"`
- **AND** the extra module binds `PrincipalLocaleConfig` with
  `localeResolutionLevel = PRINCIPAL` and `defaultLanguage = "en-US"`
- **WHEN** `whichLocale` is dispatched
- **THEN** the returned `tag` SHALL equal `"en-US"` (both `IDENTITY_PROVIDER` and `BROWSER`
  tiers sit above the ceiling)

### Requirement: Locale reads do not write back to the actor row

The integration test SHALL guard the "backend reads only" decision from origin change
`replace-browser-check-with-resolution-level` (see origin `docs/JNG-6415-multi-language-support.md`
§7, Option A): repeatedly invoking an operation that reads the injected `LocaleProvider`
SHALL NOT cause any DB write to the actor row's `locale` column.

The current implementation achieves this by leaving `dao.update` commented out in
`DefaultActorResolver.applyLocaleRefresh`. This test SHALL fail (as intended) if that
`dao.update` is ever re-enabled without a paired spec change.

#### Scenario: Repeated `BROWSER`-tier invocations do not mutate persistent state

- **GIVEN** the `BROWSER`-tier configuration from the first scenario
- **AND** the fixture's initial actor-row `locale` column state (may be null / initial) is
  recorded
- **WHEN** `whichLocale` is dispatched twice with a DB reload between invocations
- **THEN** the actor-row `locale` column SHALL remain equal to the recorded initial state

> Alternative acceptance (per the handoff): if exercising an authenticated actor row is
> impractical in the fixture, the test MAY instead assert that the returned `tag` is stable
> across the two invocations, provided its javadoc explicitly cites the commented `dao.update`
> in `DefaultActorResolver.applyLocaleRefresh` as the regression the assertion guards.

### Requirement: Backend operation receives an injected `I18nService`

The suite SHALL contain an integration test proving that a custom
`Function<Payload,Payload>` operation impl can obtain an `I18nService` from the same Guice
injector that satisfies `LocaleProvider`, and that `I18nService.getMessage(key, args)`
resolves messages against the same effective `Locale` that `LocaleProvider.getLocale()`
returns for the current request.

Where no portable message key exists in the default catalog, the test MAY bind a stub
`I18nService` in the extra module that returns the language tag for any key — the contract
being proven is that the two services share the same effective locale end-to-end through
a live dispatched operation, not the content of any particular catalog.

#### Scenario: `I18nService` message resolution honours the ceiling

- **GIVEN** the fixture is initialized with an extra module that (a) binds
  `PrincipalLocaleConfig` with `localeResolutionLevel = BROWSER` and
  `supportedLanguages` including `hu-HU`, and (b) registers a `Function<Payload,Payload>`
  for an unbound operation `whichMessage` whose body returns
  `Payload.map("text", i18nService.getMessage("greeting", null))`
- **AND** `RequestLocaleHolder.getAcceptLanguage() = "hu-HU"`
- **WHEN** `whichMessage` is dispatched
- **THEN** the returned `text` SHALL reflect the `hu-HU` locale (either the actual
  translated message when the key exists in the catalog, or the tag `"hu-HU"` when a stub
  `I18nService` is bound)

#### Scenario: Ceiling change flips both `LocaleProvider` and `I18nService`

- **GIVEN** the same fixture rebuilt with `localeResolutionLevel = PRINCIPAL` and no
  authenticated principal, holder `"hu-HU"`
- **WHEN** `whichMessage` is dispatched
- **THEN** the returned `text` SHALL reflect the default `en-US` locale, confirming
  `I18nService` observes the ceiling identically to `LocaleProvider`

### Requirement: App-set `Context[LOCALE_KEY]` wins over the captured header end-to-end

The suite SHALL contain an integration test proving that setting
`Context[DefaultDispatcher.LOCALE_KEY]` from inside a live dispatched operation causes a
subsequent read of the injected `LocaleProvider` — within the same dispatched invocation —
to observe the app-set locale in preference to the captured `Accept-Language` header, as
required by the origin `anonymous-request-locale` spec's precedence rule.

Because `DefaultDispatcher.callOperation` calls `Context.removeAll()` between exposed
operation dispatches, the app-set write and the provider read SHALL occur inside a single
operation invocation.

#### Scenario: `LOCALE_KEY` set inside the operation wins over the header

- **GIVEN** an extra module binding `PrincipalLocaleConfig` with
  `localeResolutionLevel = BROWSER`, `supportedLanguages="en-US,hu-HU"`,
  `defaultLanguage="en-US"`
- **AND** `RequestLocaleHolder.getAcceptLanguage() = "en-US"`
- **AND** an unbound operation `readLocale` whose impl first executes
  `context.put(DefaultDispatcher.LOCALE_KEY, Locale.forLanguageTag("hu-HU"))` and then
  returns `Payload.map("tag", localeProvider.getLocale().map(Locale::toLanguageTag).orElse(""))`
- **WHEN** `readLocale` is dispatched
- **THEN** the returned `tag` SHALL equal `"hu-HU"` — the app-set `LOCALE_KEY` wins over the
  captured header

#### Scenario: Header path is used when `LOCALE_KEY` is not set

- **GIVEN** the same config, holder `"en-US"`, and an unbound operation `readLocale` whose
  impl does NOT set `LOCALE_KEY` — only reads the provider
- **WHEN** `readLocale` is dispatched
- **THEN** the returned `tag` SHALL equal `"en-US"` — confirming the previous scenario
  exercised the precedence rule and not a coincidence

### Requirement: `principalLocaleAttribute` resolves against a customized actor attribute name

The suite SHALL contain an integration test that proves
`PrincipalLocaleConfig.principalLocaleAttribute` correctly directs the provider to read the
resolved actor's locale from an ESM-modelled attribute with a non-default name (e.g.
`preferredLanguage` instead of `locale`), against a real DAO-persisted actor row.

#### Scenario: Custom attribute name resolves from live actor row

- **GIVEN** an ESM model whose actor entity carries an attribute named `preferredLanguage`
- **AND** the fixture is initialized with an extra module binding `PrincipalLocaleConfig`
  with `principalLocaleAttribute = "preferredLanguage"`,
  `localeResolutionLevel = PRINCIPAL`, `supportedLanguages="en-US,hu-HU"`,
  `defaultLanguage="en-US"`
- **AND** one actor row is seeded via the DAO with `preferredLanguage = "hu-HU"` and its
  payload is placed into `Context[ACTOR_KEY]` for the dispatched operation
- **WHEN** the injectability operation is dispatched under that actor
- **THEN** the returned `tag` SHALL equal `"hu-HU"`, proving the provider read the resolved
  actor's `preferredLanguage` attribute

#### Scenario: Custom attribute unset falls through to default

- **GIVEN** the same configuration but the actor row's `preferredLanguage` attribute is null
- **WHEN** the injectability operation is dispatched under that actor
- **THEN** the returned `tag` SHALL equal `"en-US"` — the tier walk continues past the
  missing principal attribute and lands on `defaultLanguage`

### Requirement: Test hosts the injectability contract for the origin spec

The integration tests in this capability SHALL be the canonical proof of the origin
`principal-locale-resolution` spec's ADDED requirement
**"Backend operations may inject `LocaleProvider`"** (in
`judo-runtime-core/openspec/changes/replace-browser-check-with-resolution-level/specs/principal-locale-resolution/spec.md`),
and of the origin `anonymous-request-locale` spec's `LOCALE_KEY` precedence rule as
exercised through a live dispatcher (not only unit-tested in
`PrincipalLocaleProviderTest#anonymousApplicationSetLocaleKeyWins`).

Each test class's javadoc SHALL link to the origin spec requirement it proves and to
`docs/JNG-6415-task0-handoff-esm-itest.md`.

#### Scenario: Traceability to the origin requirement

- **WHEN** a reviewer opens any of `LocaleProviderInjectabilityTest`,
  `I18nServiceInjectabilityTest`, `LocaleKeyPrecedenceTest`, or
  `PrincipalLocaleAttributeCustomizationTest`
- **THEN** the class-level javadoc SHALL name the origin spec requirement it proves and
  the handoff document so the contract's provenance is discoverable from the test file
  alone
