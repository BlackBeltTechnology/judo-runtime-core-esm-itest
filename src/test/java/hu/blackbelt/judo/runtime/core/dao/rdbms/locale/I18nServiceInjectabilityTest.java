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

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.google.inject.util.Modules;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Context;
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.runtime.core.RequestLocaleHolder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.security.LocaleResolutionLevel;
import hu.blackbelt.osgi.i18n.api.I18nService;
import hu.blackbelt.osgi.i18n.api.LocaleProvider;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EOperation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

import static hu.blackbelt.judo.meta.psm.PsmTestModelBuilder.Cardinality.cardinality;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end proof that a backend operation can {@code @Inject} (Guice-obtain)
 * an {@link I18nService} and that its message-resolution surface observes the
 * same effective locale as {@link LocaleProvider}, honouring the configured
 * {@link LocaleResolutionLevel} ceiling.
 *
 * <p>Origin change:
 * {@code judo-runtime-core:openspec/changes/replace-browser-check-with-resolution-level/}.
 * The origin's default {@link I18nService} is not bound by {@code JudoDefaultModule}
 * (verified during recon), so this test binds a small stub that returns the
 * effective language tag as the "message text" &mdash; the point is that the
 * stub uses the same injected {@link LocaleProvider} the runtime does, so a
 * ceiling flip on the config flips the resolved message text.
 *
 * <p>Ceiling assertions invoke the SDK function directly rather than through
 * {@code DefaultDispatcher.callOperation} for the same reason as
 * {@code LocaleProviderInjectabilityTest} &mdash; see the class javadoc there
 * and {@code judo-runtime-core/docs/JNG-6415-dispatcher-locale-key-shadowing.md}.
 */
@Slf4j
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class I18nServiceInjectabilityTest {

    private static final String OPERATION_FQ_NAME = "demo.services.UnboundServices#whichMessage";
    private static final String OUTPUT_KEY = "output";
    private static final String TEXT_KEY = "text";
    private static final String MESSAGE_KEY = "anyKey";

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

    /**
     * Composite extra module: {@link LocaleTestModule} for the config +
     * a stub {@link I18nService} whose {@code getTemplate(String)} returns
     * {@link LocaleProvider#getLocale()}{@code .toLanguageTag()}. This makes
     * the returned message string equal to the effective locale tag, so a
     * test can assert "the message reflects the ceiling" without depending on
     * any external message catalog.
     */
    private Function<Payload, Payload> setupModel(JudoRuntimeFixture fixture,
                                                  JudoDatasourceFixture ds,
                                                  LocaleResolutionLevel level) {
        PsmTestModelBuilder builder = new PsmTestModelBuilder();
        builder.addEntity("Marker").withAttribute("String", "name");
        builder.addUnmappedTransferObject("MessageOutput").withAttribute("String", TEXT_KEY);
        builder.addUnboundOperation("whichMessage")
                .withBody("var demo::services::MessageOutput o = new demo::services::MessageOutput(text = '')\nreturn o")
                .withOutput("MessageOutput", cardinality(1, 1));

        fixture.setExtraModule(Modules.combine(
                new LocaleTestModule(level),
                new StubI18nServiceModule()));
        fixture.init(builder.build(), ds);
        assertTrue(fixture.isInitialized());

        final I18nService i18n = fixture.getInjector().getInstance(I18nService.class);
        final EOperation eop = fixture.getAsmUtils().resolveOperation(OPERATION_FQ_NAME)
                .orElseThrow(() -> new IllegalStateException(
                        "Could not resolve operation " + OPERATION_FQ_NAME + " in ASM"));

        final Function<Payload, Payload> sdkFn = exchange -> {
            String text = i18n.getTemplate(MESSAGE_KEY);
            log.debug("whichMessage SDK function invoked; I18nService.getTemplate('{}') -> '{}'",
                    MESSAGE_KEY, text);
            return Payload.map(OUTPUT_KEY, Payload.map(TEXT_KEY, text));
        };
        fixture.getDispatcherFunctionProvider().getSdkFunctions().put(eop, sdkFn);
        return sdkFn;
    }

    private String callDirectly(JudoRuntimeFixture fixture, Function<Payload, Payload> sdkFn) {
        fixture.getInjector().getInstance(Context.class).removeAll();
        Payload result = sdkFn.apply(Payload.empty());
        return result.getAsPayload(OUTPUT_KEY).getAs(String.class, TEXT_KEY);
    }

    /**
     * Task 4b.4: BROWSER ceiling + holder {@code hu-HU} &rarr; resolved message
     * reflects {@code hu-HU}. Proves {@link I18nService} sees the same
     * effective locale as {@link LocaleProvider}.
     */
    @Test
    public void testI18nServiceHonorsBrowserCeiling(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("hu-HU");
        Function<Payload, Payload> fn = setupModel(rt, ds, LocaleResolutionLevel.BROWSER);

        assertEquals("hu-HU", callDirectly(rt, fn),
                "I18nService.getTemplate() must observe the same locale as LocaleProvider under BROWSER ceiling");
    }

    /**
     * Task 4b.5: PRINCIPAL ceiling + holder {@code hu-HU} &rarr; resolved
     * message falls back to {@code en-US}. Flipping the ceiling flips the
     * message &mdash; the specific message text is irrelevant, only the
     * fact that it tracks the effective locale.
     */
    @Test
    public void testI18nServiceHonorsPrincipalCeiling(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        RequestLocaleHolder.set("hu-HU");
        Function<Payload, Payload> fn = setupModel(rt, ds, LocaleResolutionLevel.PRINCIPAL);

        assertEquals("en-US", callDirectly(rt, fn),
                "I18nService.getTemplate() must fall back to defaultLanguage under PRINCIPAL ceiling");
    }

    // ------------------------------------------------------------------
    // Guice module that binds a stub I18nService whose returned string is
    // driven by the injected LocaleProvider. Uses @Provides + a Supplier so
    // the LocaleProvider is obtained lazily from the same injector that
    // wires the runtime (proving the "same injector" reachability contract).
    // ------------------------------------------------------------------
    static final class StubI18nServiceModule extends AbstractModule {
        @Provides
        @Singleton
        I18nService provideStubI18nService(LocaleProvider localeProvider) {
            return new LocaleTagI18nService(() -> localeProvider.getLocale().orElse(null));
        }
    }

    /**
     * Stub {@link I18nService} whose {@code getTemplate} / {@code format}
     * both return the current locale's language tag (or empty string when no
     * locale is bound). Other methods are unsupported &mdash; the test only
     * needs the message-lookup surface.
     */
    static final class LocaleTagI18nService implements I18nService {

        private final Supplier<Locale> localeSupplier;

        LocaleTagI18nService(Supplier<Locale> localeSupplier) {
            this.localeSupplier = localeSupplier;
        }

        @Override
        public String format(String key, Object... params) {
            return getTemplate(key);
        }

        @Override
        public String getTemplate(String key) {
            Locale l = localeSupplier.get();
            return l == null ? "" : l.toLanguageTag();
        }

        @Override
        public <T> T register(Class<T> clazz) {
            throw new UnsupportedOperationException("stub");
        }

        @Override
        public <T> T register(Class<T> clazz, Supplier<Locale> localeSupplier) {
            throw new UnsupportedOperationException("stub");
        }

        @Override
        public <T> void unregister(Class<T> clazz) {
            throw new UnsupportedOperationException("stub");
        }
    }
}
