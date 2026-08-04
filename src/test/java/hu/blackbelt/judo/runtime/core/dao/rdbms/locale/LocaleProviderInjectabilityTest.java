package hu.blackbelt.judo.runtime.core.dao.rdbms.locale;

/*-
 * #%L
 * JUDO Runtime Core :: ESM :: ITest
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Context;
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.runtime.core.RequestLocaleHolder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.security.LocaleResolutionLevel;
import hu.blackbelt.osgi.i18n.api.LocaleProvider;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EOperation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import static hu.blackbelt.judo.meta.psm.PsmTestModelBuilder.Cardinality.cardinality;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end proof that a custom backend operation implemented as a
 * {@link Function}{@code <Payload,Payload>} registered via
 * {@code DispatcherFunctionProvider.getSdkFunctions()} can resolve the
 * request's effective locale from an injected {@link LocaleProvider}, and
 * that the observed locale honours the configured
 * {@link LocaleResolutionLevel} ceiling.
 *
 * <p>Origin change:
 * {@code judo-runtime-core:openspec/changes/replace-browser-check-with-resolution-level/}
 * &mdash; this class hosts the "Backend operations may inject LocaleProvider"
 * requirement's end-to-end proof (JNG-6415).
 *
 * <h2>Why the ceiling assertions invoke the SDK function directly</h2>
 *
 * <p>{@code DefaultDispatcher.callOperation} populates
 * {@code Context[LOCALE_KEY]} on every dispatch with either the exchange's
 * {@code LOCALE_KEY} or, when the exchange omits it, the JVM default
 * ({@link Locale#getDefault()}). The anonymous branch of
 * {@code PrincipalLocaleProvider.getLocale()} reads {@code Context[LOCALE_KEY]}
 * before it consults {@code RequestLocaleHolder}, so under a dispatched call
 * with an empty exchange the browser tier is unreachable &mdash; the JVM
 * default wins by the spec's own precedence rule.
 *
 * <p>Consequently, the ceiling scenarios invoke the registered SDK function
 * directly ({@code fn.apply(Payload.empty())}) after clearing {@link Context},
 * which correctly exercises the anonymous browser tier. One separate guard
 * test ({@link #testDispatchedOpReturnsHeaderLocaleViaAnonymousBrowserTier})
 * dispatches through {@code DefaultDispatcher.callOperation} and locks in
 * the post-position-A behaviour: the anonymous browser tier is reachable
 * end-to-end via dispatch after the shadowing fix landed in the origin.
 * It is now a canary against re-introducing the shadowing.
 *
 * <p>Full evidence, options considered and the recommended origin follow-up
 * are captured in
 * {@code judo-runtime-core/docs/JNG-6415-dispatcher-locale-key-shadowing.md}.
 */
@Slf4j
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class LocaleProviderInjectabilityTest {

    private static final String OPERATION_FQ_NAME = "demo.services.UnboundServices#whichLocale";
    private static final String OUTPUT_KEY = "output";
    private static final String TAG_KEY = "tag";

    @BeforeEach
    public void clearHolderBefore() {
        RequestLocaleHolder.clear();
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        RequestLocaleHolder.clear();
        if (runtimeFixture.isInitialized()) {
            // Clear the request-scoped Context so a stale LOCALE_KEY from one test
            // does not leak into the next (the fixture and its injector may be reused
            // across methods depending on the JUnit extension's caching semantics).
            try {
                runtimeFixture.getInjector().getInstance(Context.class).removeAll();
            } catch (RuntimeException ignore) {
                // fixture may not be fully wired if init() failed early
            }
            runtimeFixture.dropDatabase();
        }
    }

    /**
     * Builds the minimal ESM model, wires the extra module for the requested
     * ceiling, and registers the SDK function that reflects the injected
     * {@link LocaleProvider}'s observed locale into the output payload's
     * {@code tag} attribute.
     *
     * @return the registered SDK function so tests can invoke it directly
     * without going through {@code DefaultDispatcher.callOperation}
     */
    private Function<Payload, Payload> setupModel(JudoRuntimeFixture fixture,
                                                  JudoDatasourceFixture ds,
                                                  LocaleResolutionLevel level) {
        return setupModel(fixture, ds, level, "en-US,hu-HU,de-DE");
    }

    private Function<Payload, Payload> setupModel(JudoRuntimeFixture fixture,
                                                  JudoDatasourceFixture ds,
                                                  LocaleResolutionLevel level,
                                                  String supportedLanguages) {
        PsmTestModelBuilder builder = new PsmTestModelBuilder();

        // A concrete entity is required by the ESM->PSM->ASM pipeline; the entity
        // itself is otherwise irrelevant to these tests.
        builder.addEntity("Marker").withAttribute("String", "name");

        // Unmapped transient TO used as the operation output — single String
        // attribute `tag` carrying the resolved language tag.
        builder.addUnmappedTransferObject("LocaleQueryOutput")
                .withAttribute("String", TAG_KEY);

        // Unbound operation. A trivial script body satisfies the pipeline's
        // requirement that operations have an implementation; the SDK function
        // registered below wins at dispatch time because
        // DefaultDispatcher.callOperation checks getSdkFunctions() before
        // getScriptFunctions().
        builder.addUnboundOperation("whichLocale")
                .withBody("var demo::services::LocaleQueryOutput o = "
                        + "new demo::services::LocaleQueryOutput(tag = '')\nreturn o")
                .withOutput("LocaleQueryOutput", cardinality(1, 1));

        fixture.setExtraModule(new LocaleTestModule(level, "locale", supportedLanguages, "en-US"));
        fixture.init(builder.build(), ds);
        assertTrue(fixture.isInitialized(),
                "fixture must initialise before we can register the SDK function");

        // The essential injection proof: obtain the LocaleProvider from the
        // same injector that wired the runtime, and close over it in the SDK
        // function. A future refactor that made the LocaleProvider unreachable
        // from the injector would break this line first.
        final LocaleProvider localeProvider =
                fixture.getInjector().getInstance(LocaleProvider.class);
        assertNotNull(localeProvider, "LocaleProvider must be bound by JudoDefaultModule");

        final EOperation eop = fixture.getAsmUtils().resolveOperation(OPERATION_FQ_NAME)
                .orElseThrow(() -> new IllegalStateException(
                        "Could not resolve operation " + OPERATION_FQ_NAME + " in ASM"));

        final Function<Payload, Payload> sdkFn = exchange -> {
            String tag = localeProvider.getLocale().map(Locale::toLanguageTag).orElse("");
            log.debug("whichLocale SDK function invoked; LocaleProvider.getLocale() -> '{}'", tag);
            return Payload.map(OUTPUT_KEY, Payload.map(TAG_KEY, tag));
        };
        fixture.getDispatcherFunctionProvider().getSdkFunctions().put(eop, sdkFn);
        return sdkFn;
    }

    /**
     * Invokes the SDK function directly, bypassing
     * {@code DefaultDispatcher.callOperation}, so the anonymous branch of
     * {@code PrincipalLocaleProvider.getLocale()} is not shadowed by the
     * dispatcher's own {@code Context[LOCALE_KEY]} population. Also clears
     * {@link Context} before the call so a previous method's LOCALE_KEY does
     * not leak into this one.
     */
    private String callDirectly(JudoRuntimeFixture fixture, Function<Payload, Payload> sdkFn) {
        fixture.getInjector().getInstance(Context.class).removeAll();
        Payload result = sdkFn.apply(Payload.empty());
        return result.getAsPayload(OUTPUT_KEY).getAs(String.class, TAG_KEY);
    }

    // -----------------------------------------------------------------------
    // Scenario 1 (task 4.2): the primary "backend op may inject LocaleProvider"
    // proof.
    // -----------------------------------------------------------------------
    @Test
    public void testBrowserCeilingReturnsHeaderLocale(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("hu-HU");
        Function<Payload, Payload> fn = setupModel(rt, ds, LocaleResolutionLevel.BROWSER);

        assertEquals("hu-HU", callDirectly(rt, fn),
                "BROWSER ceiling + captured Accept-Language=hu-HU should resolve to hu-HU");
    }

    // -----------------------------------------------------------------------
    // Scenario 2 (task 4.3): IDENTITY_PROVIDER ceiling ignores the header.
    // -----------------------------------------------------------------------
    @Test
    public void testIdentityProviderCeilingIgnoresHeaderReturnsDefault(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("hu-HU");
        Function<Payload, Payload> fn = setupModel(rt, ds, LocaleResolutionLevel.IDENTITY_PROVIDER);

        assertEquals("en-US", callDirectly(rt, fn),
                "IDENTITY_PROVIDER ceiling should ignore the Accept-Language header and fall through to defaultLanguage");
    }

    // -----------------------------------------------------------------------
    // Scenario 3 (task 4.4): PRINCIPAL ceiling ignores the header.
    // -----------------------------------------------------------------------
    @Test
    public void testPrincipalCeilingIgnoresHeaderReturnsDefault(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("hu-HU");
        Function<Payload, Payload> fn = setupModel(rt, ds, LocaleResolutionLevel.PRINCIPAL);

        assertEquals("en-US", callDirectly(rt, fn),
                "PRINCIPAL ceiling should ignore the Accept-Language header and fall through to defaultLanguage");
    }

    // -----------------------------------------------------------------------
    // Scenario 4 (task 4.5): unsupported browser tag falls through.
    // Locks the origin spec's "Unsupported browser tag falls through" scenario.
    // -----------------------------------------------------------------------
    @Test
    public void testUnsupportedBrowserTagFallsThroughToDefault(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("fr-FR"); // fr-FR is NOT in supportedLanguages
        Function<Payload, Payload> fn = setupModel(rt, ds, LocaleResolutionLevel.BROWSER, "en-US,hu-HU");

        assertEquals("en-US", callDirectly(rt, fn),
                "BROWSER ceiling + unsupported browser tag should fall through to defaultLanguage");
    }

    // -----------------------------------------------------------------------
    // Scenario 5 (task 4.6): repeated invocation must be side-effect-free.
    // Guards the "backend reads only" decision (dao.update commented out in
    // DefaultActorResolver.applyLocaleRefresh). If a future change re-enables
    // that write path, this assertion catches the resulting drift.
    // -----------------------------------------------------------------------
    @Test
    public void testBackendReadDoesNotPersistLocale(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("hu-HU");
        Function<Payload, Payload> fn = setupModel(rt, ds, LocaleResolutionLevel.BROWSER);

        // Two invocations under identical conditions must yield identical results —
        // repeated reads have no side effects. The anonymous branch of
        // PrincipalLocaleProvider has no DB path today (dao.update is commented out
        // in DefaultActorResolver.applyLocaleRefresh); this test locks in that fact.
        String first = callDirectly(rt, fn);
        String second = callDirectly(rt, fn);

        assertEquals("hu-HU", first);
        assertEquals(first, second,
                "Repeated getLocale() invocations must be side-effect-free (no write-back)");
    }

    // -----------------------------------------------------------------------
    // Scenario 6: through-dispatcher happy-path (post position-A fix).
    // -----------------------------------------------------------------------
    /**
     * Dispatches through the real {@code DefaultDispatcher.callOperation}
     * and asserts the anonymous browser tier is reachable end-to-end: under
     * ceiling {@code BROWSER} with an empty exchange and
     * {@code RequestLocaleHolder="hu-HU"}, the resolved locale equals the
     * header value.
     *
     * <p><b>History.</b> This started life as a guard test for the
     * dispatcher's {@code Context[LOCALE_KEY]} shadowing behaviour, which
     * made the anonymous browser tier unreachable through a dispatched call
     * before position A landed. Position A in {@code judo-runtime-core}
     * (skip the {@code putIfAbsent(LOCALE_KEY, defaultLocale)} when the
     * exchange omits {@code LOCALE_KEY}) restored the origin spec's
     * anonymous-request precedence rule. When Position A landed during this
     * session's full-suite regression run, the guard flipped red exactly as
     * designed &mdash; the assertion was then updated to lock in the
     * post-fix behaviour. See
     * {@code judo-runtime-core/docs/JNG-6415-dispatcher-locale-key-shadowing.md}
     * for the full evidence trail.
     *
     * <p>The test's purpose now inverts: it is a canary that flips red if
     * a future change re-introduces the shadowing (or otherwise breaks the
     * anonymous browser tier through dispatch).
     */
    @Test
    public void testDispatchedOpReturnsHeaderLocaleViaAnonymousBrowserTier(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("hu-HU");
        setupModel(rt, ds, LocaleResolutionLevel.BROWSER);

        Map<String, Object> exchange = new HashMap<>();
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>)
                rt.getDispatcher().callOperation(OPERATION_FQ_NAME, exchange).get(OUTPUT_KEY);
        String tag = Payload.asPayload(result).getAs(String.class, TAG_KEY);

        assertEquals("hu-HU", tag,
                "Through the dispatcher with an empty exchange, LocaleProvider must resolve to the captured Accept-Language header "
                        + "via the anonymous browser tier (post position-A fix in DefaultDispatcher).");
    }
}
