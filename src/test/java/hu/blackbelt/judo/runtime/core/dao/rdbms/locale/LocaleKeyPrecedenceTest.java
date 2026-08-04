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
import hu.blackbelt.judo.runtime.core.dispatcher.DefaultDispatcher;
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

import static hu.blackbelt.judo.meta.psm.PsmTestModelBuilder.Cardinality.cardinality;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end proof of the {@code Context[LOCALE_KEY]} precedence rule from
 * the origin spec ({@code anonymous-request-locale/spec.md}, "App-set
 * {@code LOCALE_KEY} takes precedence over the captured header"):
 *
 * <ol>
 *   <li>{@code Context[LOCALE_KEY]} (resolved {@link Locale}, if present).</li>
 *   <li>{@code RequestLocaleHolder.getAcceptLanguage()} filtered through
 *       {@code matchSupportedLanguage(...)}.</li>
 *   <li>{@code defaultLanguage}.</li>
 * </ol>
 *
 * <p>Unlike the sibling injectability tests, this class <b>does</b> go through
 * {@code DefaultDispatcher.callOperation} &mdash; that is exactly the path a
 * JAX-RS server would use to pass a resolved {@link Locale} to the runtime
 * via the exchange's {@code LOCALE_KEY} entry. The dispatcher then propagates
 * the exchange value into {@code Context[LOCALE_KEY]}, which
 * {@link LocaleProvider#getLocale()} reads first.
 *
 * <p>Task 4c.5 in {@code tasks.md} noted that {@code context.removeAll()}
 * inside {@code callOperation} makes two separate dispatches share nothing
 * &mdash; so the "app set LOCALE_KEY" must arrive via the exchange, not via
 * a first dispatched operation writing to {@link Context}. This test does
 * exactly that.
 */
@Slf4j
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class LocaleKeyPrecedenceTest {

    private static final String OPERATION_FQ_NAME = "demo.services.UnboundServices#readLocale";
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
            try {
                runtimeFixture.getInjector().getInstance(Context.class).removeAll();
            } catch (RuntimeException ignore) {
                // fixture may not be fully wired
            }
            runtimeFixture.dropDatabase();
        }
    }

    private void setupModel(JudoRuntimeFixture fixture, JudoDatasourceFixture ds, LocaleResolutionLevel level) {
        PsmTestModelBuilder builder = new PsmTestModelBuilder();
        builder.addEntity("Marker").withAttribute("String", "name");
        builder.addUnmappedTransferObject("LocaleReadOutput").withAttribute("String", TAG_KEY);
        builder.addUnboundOperation("readLocale")
                .withBody("var demo::services::LocaleReadOutput o = new demo::services::LocaleReadOutput(tag = '')\nreturn o")
                .withOutput("LocaleReadOutput", cardinality(1, 1));

        fixture.setExtraModule(new LocaleTestModule(level));
        fixture.init(builder.build(), ds);
        assertTrue(fixture.isInitialized());

        final LocaleProvider localeProvider = fixture.getInjector().getInstance(LocaleProvider.class);
        final EOperation eop = fixture.getAsmUtils().resolveOperation(OPERATION_FQ_NAME)
                .orElseThrow(() -> new IllegalStateException(
                        "Could not resolve operation " + OPERATION_FQ_NAME + " in ASM"));

        fixture.getDispatcherFunctionProvider().getSdkFunctions().put(eop, exchange -> {
            String tag = localeProvider.getLocale().map(Locale::toLanguageTag).orElse("");
            log.debug("readLocale SDK function invoked; LocaleProvider.getLocale() -> '{}'", tag);
            return Payload.map(OUTPUT_KEY, Payload.map(TAG_KEY, tag));
        });
    }

    @SuppressWarnings("unchecked")
    private String dispatchWithExchange(JudoRuntimeFixture fixture, Map<String, Object> exchange) {
        Map<String, Object> result = fixture.getDispatcher().callOperation(OPERATION_FQ_NAME, exchange);
        return Payload.asPayload((Map<String, Object>) result.get(OUTPUT_KEY)).getAs(String.class, TAG_KEY);
    }

    /**
     * Task 4c.3: an application-set {@code LOCALE_KEY} in the exchange
     * (typical JAX-RS layer contract) wins over the captured
     * {@code Accept-Language} header held in {@link RequestLocaleHolder}.
     */
    @Test
    public void testAppSetLocaleKeyWinsOverBrowserHeader(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("en-US");
        setupModel(rt, ds, LocaleResolutionLevel.BROWSER);

        Map<String, Object> exchange = new HashMap<>();
        exchange.put(DefaultDispatcher.LOCALE_KEY, Locale.forLanguageTag("hu-HU"));

        assertEquals("hu-HU", dispatchWithExchange(rt, exchange),
                "Exchange-set LOCALE_KEY (hu-HU) must win over the captured Accept-Language header (en-US)");
    }

    /**
     * Task 4c.4: without an exchange-set {@code LOCALE_KEY}, the anonymous
     * browser tier resolves the captured {@code Accept-Language} header.
     * Confirms the "with-exchange" test above actually exercises the
     * precedence rule &mdash; not a coincidence.
     *
     * <p><b>History.</b> Before position A landed in
     * {@code judo-runtime-core}, this test asserted the JVM default: the
     * dispatcher's {@code putIfAbsent(LOCALE_KEY, defaultLocale)} shadowed
     * the anonymous browser tier through dispatch. Position A (skip that
     * {@code putIfAbsent} when the exchange omits {@code LOCALE_KEY})
     * restored the origin spec's anonymous-request precedence rule. See
     * {@code judo-runtime-core/docs/JNG-6415-dispatcher-locale-key-shadowing.md}.
     */
    @Test
    public void testWithoutExchangeLocaleKeyReadsHeader(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("en-US");
        setupModel(rt, ds, LocaleResolutionLevel.BROWSER);

        assertEquals("en-US", dispatchWithExchange(rt, new HashMap<>()),
                "Without an exchange-set LOCALE_KEY, the anonymous browser tier must resolve the captured Accept-Language header "
                        + "(post position-A fix in DefaultDispatcher).");
    }
}
