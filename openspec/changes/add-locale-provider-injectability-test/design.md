## Context

`judo-runtime-core-esm-itest` is the only place in the JUDO reactor that assembles a runnable
ESM-model-backed application with `Function<Payload,Payload>` operations dispatched through
`DefaultDispatcher.callOperation`. The `replace-browser-check-with-resolution-level` change in
`judo-runtime-core` adds a normative promise ("Backend operations may inject `LocaleProvider`")
that needs an end-to-end proof. This change hosts that proof.

The fixture already exposes the seams required:
- `JudoRuntimeFixture.setExtraModule(Module)` (`src/main/java/.../JudoRuntimeFixture.java` line
  ~210, applied at line ~360 via `Modules.override(judoDefaultModule).with(extraModule)`) —
  Guice rebinding.
- `runtimeFixture.getDispatcherFunctionProvider().getSdkFunctions()` — the `Map<String,
  Function<Payload,Payload>>` `DefaultDispatcher` consults when resolving custom operation
  impls (mirroring the script-function pattern at fixture line ~454).

No production code in this repo needs to change.

## Goals / Non-Goals

**Goals:**
- Prove that `@Inject LocaleProvider` inside a custom `Function<Payload,Payload>` operation
  returns the same `Optional<Locale>` `PrincipalLocaleProvider.getLocale()` would return
  directly.
- Prove that the `LocaleResolutionLevel` ceiling propagates through the injected provider.
- Guard the "backend reads only" decision by asserting no DB write-back happens across
  repeated invocations.

**Non-Goals:**
- Testing the tier walk itself (`PRINCIPAL` → `IDENTITY_PROVIDER` → `BROWSER`) — that lives in
  `PrincipalLocaleProviderTest` in the origin repo.
- Testing `LocaleResolutionLevel.parse` / `includes` semantics — origin's
  `LocaleResolutionLevelTest`.
- Exercising the JAX-RS interceptor path (`AcceptLanguageCaptureInterceptor`) — the itest has
  no CXF server; the thread-local `RequestLocaleHolder` is set directly.
- App-level demonstrator operation (origin task 0.4) — deferred, lives in the generated app.

## Decisions

### Decision 1: Register the custom operation via `getSdkFunctions()`.putAll, not a subclass

The fixture's script-function seam (line ~454) already uses `putAll` on
`DispatcherFunctionProvider`'s map. One entry is the smaller diff than subclassing the provider.
Subclassing (via the extra module) remains a fallback if `putAll` at test-`@BeforeEach` time
races with dispatcher initialization.

### Decision 2: Bind `PrincipalLocaleConfig` in the extra module — one instance per scenario

`PrincipalLocaleConfig` is a Lombok `@Value @Builder` — immutable. Binding a fresh
`toInstance(...)` per scenario overrides the default binding in `JudoDefaultModule` via
`Modules.override(...)`. This is cheaper than tearing down the injector between assertions
inside a single test method — each `@Test` gets its own fixture / injector via the standard
`JudoRuntimeExtension` `@BeforeEach` cycle.

### Decision 3: Drive `RequestLocaleHolder` directly, not through a fake interceptor

The itest has no HTTP layer. `RequestLocaleHolder.set(...)` / `clear()` in `@BeforeEach` /
`@AfterEach` accurately simulates the interceptor's contract (thread-local raw
`Accept-Language`) without importing `judo-runtime-core-jaxrs-cxf` into the itest classpath.

### Decision 4: Use an unbound operation, not a bound one

An unbound operation on a transient TO removes actor / instance-id ceremony. The provider's
anonymous branch (`Context[ACTOR_KEY]` empty) is exactly what we want to exercise for cases
where the resolved locale comes from the header path. For scenarios where the header should be
ignored (`IDENTITY_PROVIDER` / `PRINCIPAL` ceilings with no authenticated principal), the
provider falls through to `defaultLanguage=en-US` — matching the assertions.

Exception: `PrincipalLocaleAttributeCustomizationTest` (class 4) *does* need an actor row.
See Decision 7 below.

### Decision 6: Split into four small test classes, not one big class

Each test class targets a distinct SDK surface / branch:
- Class 1 (`LocaleProviderInjectability`) — the core provider seam + ceiling.
- Class 2 (`I18nServiceInjectability`) — the higher-level message-resolution seam.
- Class 3 (`LocaleKeyPrecedence`) — the `Context[LOCALE_KEY]` precedence rule.
- Class 4 (`PrincipalLocaleAttributeCustomization`) — the `principalLocaleAttribute` config.

Rationale: each class builds a slightly different ESM model, and separating them keeps
failure diagnosis clean (one red class → one broken seam). Shared setup (the
`LocaleTestModule` helper) is extracted to avoid copy-paste.

### Decision 7: `I18nService` test binds a stub `I18nService` if no portable key exists

The runtime's default `I18nServiceImpl` reads its catalog from the assembled application's
resource bundles — an ESM-model-only fixture may not have a portable message key that
resolves in multiple locales. If probing shows no such key, `I18nServiceInjectabilityTest`
binds a stub `I18nService` in the extra module that returns the current
`LocaleProvider.getLocale()` tag for any key. This still proves the *contract* the origin
spec cares about: `I18nService` and `LocaleProvider` share the same effective locale end-to-end
inside a live dispatched operation — without depending on catalog contents that live outside
this repo.

### Decision 8: `LocaleKeyPrecedenceTest` sets `LOCALE_KEY` inside the operation impl, not between two calls

`DefaultDispatcher.callOperation` calls `context.removeAll()` for exposed operations and
repopulates only `LOCALE_KEY`/`ACTOR_KEY` from the exchange. Two separate dispatches
therefore cannot share `Context` state. The test's operation impl sets `LOCALE_KEY` on the
injected `Context` and then reads the injected `LocaleProvider.getLocale()` in the same
invocation — which proves the same precedence rule (app-set `LOCALE_KEY` wins) that
`PrincipalLocaleProviderTest#anonymousApplicationSetLocaleKeyWins` locks at the unit
level, but through the real dispatcher.

### Decision 9: `PrincipalLocaleAttributeCustomizationTest` uses an ESM-modelled actor entity

Unlike the other three classes, this one models an *actor* entity with a customized
locale-attribute name (e.g. `preferredLanguage`). The test seeds one actor row via the DAO,
populates `Context[ACTOR_KEY]` with that row's payload, and dispatches `whichLocale`. This is
the only path that exercises the `principalLocaleAttribute` config's read path end-to-end
against a real DB row — origin unit tests set `ACTOR_KEY` from a hand-built map.

### Decision 11: Ceiling assertions invoke the SDK function directly, not through `DefaultDispatcher.callOperation`

Discovered while writing class 1: `DefaultDispatcher.callOperation` populates
`Context[LOCALE_KEY]` on every dispatch with either the exchange-provided
`Locale` or, when the exchange has none, the JVM default (`Locale.getDefault()`
— resolved at fixture construction). The anonymous branch of
`PrincipalLocaleProvider.getLocale()` reads `Context[LOCALE_KEY]` before it
consults `RequestLocaleHolder`, so under a dispatched call the browser tier
is unreachable when the exchange is empty — the JVM default wins by the
spec's own precedence rule.

This is not fixable inside this itest change (production code stays
untouched). See
`/home/balazs/judo-ng/runtime/judo-runtime-core/docs/JNG-6415-dispatcher-locale-key-shadowing.md`
for the full evidence trail, options considered, and the recommended origin
follow-up (position A: skip the `putIfAbsent(LOCALE_KEY, defaultLocale)` when
the exchange omits it).

Adopted approach for class 1:

- Register the custom `Function<Payload,Payload>` via
  `getDispatcherFunctionProvider().getSdkFunctions().put(eop, fn)` — this
  provably exercises the SDK-function seam.
- Assert the ceiling scenarios by invoking the registered function **directly**
  (`fn.apply(Payload.empty())`) with `Context.removeAll()` between assertions.
  Proves the injection contract and ceiling propagation without depending on
  the dispatcher's `LOCALE_KEY` behaviour.
- Keep **one** dispatched-op guard test that goes through
  `DefaultDispatcher.callOperation` and asserts what the dispatcher
  actually returns today (JVM default), with a javadoc reference to the
  shadowing doc. Purpose: this guard flips either when origin fixes the
  shadowing (regression cross-check) or if the SDK-function wiring itself
  ever regresses.

The same pivot applies to classes 2 and 4 (I18nService injectability,
principal-locale-attribute customisation) — they invoke the injected
services directly rather than through the dispatcher. Class 3
(`LocaleKeyPrecedence`) is unaffected because it explicitly tests the
precedence of `Context[LOCALE_KEY]` and can pre-populate the exchange
accordingly, matching the spec's rule.

### Decision 10: Coverage-completion scenarios folded into existing classes

A coverage audit against the origin spec identified three scenarios that the itest can
prove end-to-end but the origin unit tests cannot (or only partially). Rather than adding
a fifth class, they are folded into existing classes to share ESM-model setup cost:

- **Unsupported browser tag fall-through** (`Fixed precedence order` scenario) — added
  as `testUnsupportedBrowserTagFallsThroughToDefault` in class 1. Same ESM model, same
  helper, `BROWSER` ceiling + holder `fr-FR` + `supportedLanguages=en-US,hu-HU` →
  `en-US`. ~15 LOC.
- **Feature gate scoped to authenticated paths** (`Feature gate on principalLocaleAttribute`
  anonymous scenario) — added as `testPrincipalLocaleAttributeUnsetDoesNotGateAnonymous`
  in class 4. `principalLocaleAttribute=null` + `BROWSER` + no ACTOR_KEY + holder `hu-HU`
  → `hu-HU`. Proves the gate does not leak into the anonymous branch.
- **Read-side integrity for non-mapped attribute** — added as
  `testMappedEntityUnrelatedAttributeIgnored` in class 4. Uses an ESM entity `User`
  with only `email` (no locale attribute), `principalLocaleAttribute="preferredLanguage"`,
  seeded row via DAO. Asserts (a) no exception, (b) `getLocale()` returns default
  `en-US`, (c) actor payload's `email` unchanged, (d) a fresh `dao.getByIdentifier(...)`
  returns an equal payload (no side-effect write-back).

  **Note on the dropped WARN-emission assertion.** The original 4d.7 draft included a
  logback list-appender check that a WARN was emitted for a non-mapped attribute. The
  WARN comes from `DefaultActorResolver.refreshActorLocale`, reachable only through an
  authenticated Keycloak/OIDC actor-login flow. This itest layer does not assemble
  such a flow — there is no way to fire the WARN without a full auth harness (~1 full
  extra day of work, far outside the plan's budget). The WARN assertion belongs in the
  origin repo's unit tests for `DefaultActorResolver` (see the origin change's
  `principal-locale-resolution/spec.md`, requirement "Non-mapped or transient
  `principalLocaleAttribute` skips the write without forcing a default"). The
  read-side integrity half of the intent is preserved here in tasks 4d.5 and 4d.7.

These three additions close the itest-reachable gaps identified by the audit; remaining
uncovered scenarios (claim-tier positive path, CXF-interceptor set/clear, Keycloak
injection point, Spring binding, enum-shape unit invariants) belong to layers this repo
does not assemble and stay in the origin repo's unit-test scope.

### Decision 5: Persistence-guard scenario reads the DB row directly

The commented `dao.update` in `DefaultActorResolver.applyLocaleRefresh` is the only path that
could ever write the resolved locale back. Asserting the row is unchanged across two
invocations (or, per the handoff's alternative, asserting the returned locale is stable while
`dao.update` is disabled and documenting the guard) locks the current contract. If a future
change re-enables the write-back path, this scenario is the canary.

## Risks / Trade-offs

- **[SdkFunctions timing]** If `DefaultDispatcher` caches its `SdkFunctions` reference before
  `@BeforeEach` populates it, the operation dispatch fails. Mitigation: populate the map
  inside the extra module's `configure()` via a provider that runs at injection time (mirror
  the script-function timing, which works).
- **[Version-bump churn]** The `judo-runtime-core-version` in `pom.xml` is CI-qualified. Local
  dev needs a plain `1.0.6-SNAPSHOT` override. Bookkeeping in tasks §0.3 and §6.3.
- **[Actor row read]** The persistence-guard scenario needs a stable way to read the actor
  row across invocations. If the unbound operation setup doesn't produce a persisted actor,
  fall back to the handoff's alternative and document it in javadoc.

## Migration Plan

Purely additive. No existing test changes. On merge the origin change's tasks §0.2 / §0.3 tick
and link this PR; the origin `1.0.6-SNAPSHOT` release then unblocks bumping the pinned
`judo-runtime-core-version` back to a CI-qualified string.

## Open Questions

- Q1: Should the persistence-guard scenario be a separate `@Test` or a two-invocation section
  inside `testBrowserCeilingReturnsHeaderLocale`? Leaning separate — clearer failure diagnosis
  when the future `dao.update` re-enable trips it.
- Q2: Does the anonymous unbound operation dispatch populate `Context[ACTOR_KEY]` at all in the
  fixture? If yes, the "no authenticated principal" premise for scenarios 2 and 3 needs to
  clear the key before dispatch. Verify in task 4.2 while wiring the first scenario.
- Q3: Does the fixture bind `I18nService` at all under the default `JudoDefaultModule`, or
  only when a Keycloak / CXF layer is added? If the default binding is missing,
  `I18nServiceInjectabilityTest` must add a `bind(I18nService.class).to(...)` in the extra
  module against the origin's `I18nServiceImpl`. Verify in task 4b.2.
- Q4: Can an SDK `Function<Payload,Payload>` receive constructor injection of `Context` /
  `LocaleProvider` / `I18nService` directly, or must it grab them from
  `runtimeFixture.getInjector().getInstance(...)` at test setup and close over them? The
  handoff assumes constructor injection works; verify against `DispatcherFunctionProvider`
  early. If it doesn't, use the injector-getInstance closure — still proves the
  contract (the provider is Guice-managed and reachable from the same injector as the SDK
  functions).
- Q5: Does `DefaultDispatcher.callOperation` require an exchange with an authenticated
  ACTOR_KEY to route to a bound operation on an actor entity? If yes, class 4 must build the
  exchange payload via the fixture's dispatcher helper; if no simple helper exists, fall
  back to the direct-injector variant documented in task 4d.6.
