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

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Context;
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.dispatcher.api.JudoPrincipal;
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.runtime.core.RequestLocaleHolder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.security.LocaleResolutionLevel;
import hu.blackbelt.osgi.i18n.api.LocaleProvider;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end proof that {@code PrincipalLocaleConfig.principalLocaleAttribute}
 * resolves against an arbitrarily-named actor payload attribute (not just the
 * default {@code "locale"}), exercised through a real DAO round-trip &mdash;
 * origin unit tests hand-build {@code Context[ACTOR_KEY]} from a synthetic
 * map, so the payload-serialisation half of the contract is only observable
 * here.
 *
 * <p>Origin change:
 * {@code judo-runtime-core:openspec/changes/replace-browser-check-with-resolution-level/}.
 *
 * <p>All scenarios probe {@link LocaleProvider#getLocale()} directly from the
 * injector rather than going through {@code DefaultDispatcher.callOperation},
 * for the same reason documented in {@code LocaleProviderInjectabilityTest} and
 * {@code judo-runtime-core/docs/JNG-6415-dispatcher-locale-key-shadowing.md}:
 * the dispatcher unconditionally populates {@code Context[LOCALE_KEY]} on
 * entry, which shadows the read path this class needs to exercise.
 *
 * <p><b>Dropped from the original draft:</b> the WARN-emission assertion for
 * a non-mapped attribute (originally task 4d.7). That WARN comes from
 * {@code DefaultActorResolver.refreshActorLocale}, reachable only through an
 * authenticated Keycloak/OIDC actor-login flow the itest layer does not
 * assemble. It belongs in the origin repo's unit tests for
 * {@code DefaultActorResolver}. See tasks.md &sect;4d for the redistribution
 * of intent into methods {@link #testMissingCustomAttributeFallsThroughToDefault}
 * and {@link #testMappedEntityUnrelatedAttributeIgnored}.
 */
@Slf4j
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class PrincipalLocaleAttributeCustomizationTest {

    // The DAO operates on the default transfer object types that PsmTestModelBuilder
    // auto-generates for each entity, not on the raw entity EClasses. See
    // ReturnedUnmappedTOTest#DTO for the same convention.
    private static final String USER_TO_FQ_NAME = "demo._default_transferobjecttypes.entities.User";
    private static final String MARKER_TO_FQ_NAME = "demo._default_transferobjecttypes.entities.Marker";
    private static final String EMAIL = "email";
    private static final String PREFERRED_LANGUAGE = "preferredLanguage";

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
     * Builds a minimal ESM model containing a {@code User} entity with the
     * two attributes we need across methods 1&ndash;3, and installs the
     * scenario-specific {@link LocaleTestModule}.
     */
    private void setupUserModel(JudoRuntimeFixture fixture,
                                JudoDatasourceFixture ds,
                                LocaleResolutionLevel level,
                                String principalLocaleAttribute) {
        PsmTestModelBuilder builder = new PsmTestModelBuilder();
        builder.addEntity("User")
                .withAttribute("String", EMAIL)
                .withAttribute("String", PREFERRED_LANGUAGE);

        fixture.setExtraModule(new LocaleTestModule(level,
                principalLocaleAttribute, "en-US,hu-HU", "en-US"));
        fixture.init(builder.build(), ds);
        assertTrue(fixture.isInitialized());
    }

    /**
     * Builds an ESM model with a {@code User} entity that has ONLY {@code email}
     * (no locale-related attribute). Method 4's defense-in-depth check needs
     * this shape to prove that a config pointing at a non-existent payload key
     * falls through cleanly.
     */
    private void setupUserWithoutLocaleModel(JudoRuntimeFixture fixture,
                                             JudoDatasourceFixture ds,
                                             LocaleResolutionLevel level,
                                             String principalLocaleAttribute) {
        PsmTestModelBuilder builder = new PsmTestModelBuilder();
        builder.addEntity("User").withAttribute("String", EMAIL);

        fixture.setExtraModule(new LocaleTestModule(level,
                principalLocaleAttribute, "en-US,hu-HU", "en-US"));
        fixture.init(builder.build(), ds);
        assertTrue(fixture.isInitialized());
    }

    private Payload seedAndFetch(JudoRuntimeFixture fixture, EClass eClass, Payload input) {
        DAO dao = fixture.getDao();
        Payload created = dao.create(eClass, input, DAO.QueryCustomizer.builder().build());
        assertNotNull(created, "dao.create() must return the persisted payload");
        Object id = created.get(fixture.getIdProvider().getName());
        assertNotNull(id, "created payload must have an identifier");
        return dao.getByIdentifier(eClass, (java.io.Serializable) id).orElseThrow(
                () -> new IllegalStateException("Seeded row not retrievable by id: " + id));
    }

    private void bindActor(JudoRuntimeFixture fixture, Payload actor) {
        Context ctx = fixture.getInjector().getInstance(Context.class);
        ctx.removeAll();
        ctx.put(Dispatcher.ACTOR_KEY, actor);
    }

    private void bindActorAndPrincipal(JudoRuntimeFixture fixture, Payload actor, JudoPrincipal principal) {
        Context ctx = fixture.getInjector().getInstance(Context.class);
        ctx.removeAll();
        ctx.put(Dispatcher.ACTOR_KEY, actor);
        ctx.put(Dispatcher.PRINCIPAL_KEY, principal);
    }

    private JudoPrincipal principalWithAttribute(String key, Object value) {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put(key, value);
        return JudoPrincipal.builder()
                .name("test-principal")
                .attributes(attrs)
                .client("test-client")
                .build();
    }

    private void clearContext(JudoRuntimeFixture fixture) {
        fixture.getInjector().getInstance(Context.class).removeAll();
    }

    private Optional<Locale> resolveLocale(JudoRuntimeFixture fixture) {
        return fixture.getInjector().getInstance(LocaleProvider.class).getLocale();
    }

    // -----------------------------------------------------------------------
    // Task 4d.4: custom attribute name resolves against a real DB row.
    // -----------------------------------------------------------------------
    @Test
    public void testPrincipalAttributeCustomNameResolves(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        setupUserModel(rt, ds, LocaleResolutionLevel.PRINCIPAL, PREFERRED_LANGUAGE);

        EClass user = rt.getAsmUtils().getClassByFQName(USER_TO_FQ_NAME).orElseThrow();
        Payload actor = seedAndFetch(rt, user, Payload.map(
                EMAIL, "alice@example.com",
                PREFERRED_LANGUAGE, "hu-HU"));

        // Sanity: the DAO returned the value we wrote.
        assertEquals("hu-HU", actor.getAs(String.class, PREFERRED_LANGUAGE),
                "DAO must round-trip the preferredLanguage attribute value");

        bindActor(rt, actor);

        assertEquals(Optional.of(Locale.forLanguageTag("hu-HU")), resolveLocale(rt),
                "PRINCIPAL ceiling + actor payload with preferredLanguage=hu-HU (custom attribute name) "
                        + "must resolve to hu-HU via the actor-payload read path");
    }

    // -----------------------------------------------------------------------
    // Task 4d.5: missing custom attribute value in the payload falls through
    // to defaultLanguage. Also asserts the retrieved payload is not mutated
    // by repeated getLocale() calls (absorbs the read-side integrity check
    // from the dropped 4d.7).
    // -----------------------------------------------------------------------
    @Test
    public void testMissingCustomAttributeFallsThroughToDefault(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        setupUserModel(rt, ds, LocaleResolutionLevel.PRINCIPAL, PREFERRED_LANGUAGE);

        EClass user = rt.getAsmUtils().getClassByFQName(USER_TO_FQ_NAME).orElseThrow();
        // Seed without preferredLanguage — the entity has the attribute (mapped) but the
        // stored value is null. Depending on DAO serialisation the returned payload may
        // either omit the key or return it with a null value; both cases fall through
        // the actor-payload branch of resolvePrincipalLocaleTag().
        Payload actor = seedAndFetch(rt, user, Payload.map(EMAIL, "bob@example.com"));

        String emailBefore = actor.getAs(String.class, EMAIL);
        Object preferredLanguageBefore = actor.get(PREFERRED_LANGUAGE);

        bindActor(rt, actor);

        // First call.
        assertEquals(Optional.of(Locale.forLanguageTag("en-US")), resolveLocale(rt),
                "PRINCIPAL ceiling + actor payload without preferredLanguage must fall through to defaultLanguage");

        // Second call — repeated reads must be side-effect-free (guards against a
        // future accidental "auto-fill" of a missing locale attribute).
        assertEquals(Optional.of(Locale.forLanguageTag("en-US")), resolveLocale(rt),
                "Repeated getLocale() must be side-effect-free");

        // Payload's other attributes were not mutated by the reads.
        assertEquals(emailBefore, actor.getAs(String.class, EMAIL),
                "actor.email must be unchanged after getLocale() reads");
        assertEquals(preferredLanguageBefore, actor.get(PREFERRED_LANGUAGE),
                "actor.preferredLanguage must retain its original (missing/null) state after getLocale() reads");
    }

    // -----------------------------------------------------------------------
    // Task 4d.6: principalLocaleAttribute unset (feature-off for the
    // authenticated path) must NOT gate the anonymous branch. Proves the
    // origin spec's "Feature gate on principalLocaleAttribute scopes to
    // authenticated paths only" requirement, anonymous-request scenario.
    // -----------------------------------------------------------------------
    @Test
    public void testPrincipalLocaleAttributeUnsetDoesNotGateAnonymous(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        // No User entity needed — the anonymous branch does not read the actor payload.
        // A trivial Marker entity satisfies the pipeline's "at least one entity" requirement.
        PsmTestModelBuilder builder = new PsmTestModelBuilder();
        builder.addEntity("Marker").withAttribute("String", "name");

        rt.setExtraModule(new LocaleTestModule(LocaleResolutionLevel.BROWSER,
                null,               // <-- feature-off for authenticated paths
                "en-US,hu-HU",
                "en-US"));
        rt.init(builder.build(), ds);
        assertTrue(rt.isInitialized());
        // Sanity: the entity actually made it into ASM.
        assertNotNull(rt.getAsmUtils().getClassByFQName(MARKER_TO_FQ_NAME).orElse(null));

        // Set the header, ensure no actor is bound. Clearing Context also removes
        // any dispatcher-populated LOCALE_KEY that might leak in from a prior method.
        RequestLocaleHolder.set("hu-HU");
        clearContext(rt);

        assertEquals(Optional.of(Locale.forLanguageTag("hu-HU")), resolveLocale(rt),
                "principalLocaleAttribute=null must NOT gate the anonymous branch: "
                        + "with BROWSER ceiling + captured Accept-Language=hu-HU, the header should still resolve");
    }

    // -----------------------------------------------------------------------
    // Task 4d.7 (defense-in-depth, absorbing the dropped WARN test's
    // read-side intent): an entity that never had a locale attribute at all
    // combined with a config that points to a non-existent payload key must
    // fall through cleanly and NOT mutate the payload.
    // -----------------------------------------------------------------------
    @Test
    public void testMappedEntityUnrelatedAttributeIgnored(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        setupUserWithoutLocaleModel(rt, ds, LocaleResolutionLevel.PRINCIPAL, PREFERRED_LANGUAGE);

        EClass user = rt.getAsmUtils().getClassByFQName(USER_TO_FQ_NAME).orElseThrow();
        Payload actor = seedAndFetch(rt, user, Payload.map(EMAIL, "carol@example.com"));

        // The retrieved payload has no preferredLanguage attribute at all — the entity
        // did not declare one, so the DAO cannot fabricate it.
        Object preferredBefore = actor.get(PREFERRED_LANGUAGE);
        String emailBefore = actor.getAs(String.class, EMAIL);

        bindActor(rt, actor);

        assertEquals(Optional.of(Locale.forLanguageTag("en-US")), resolveLocale(rt),
                "Config points at 'preferredLanguage' but the actor payload has no such key -> fall through to default");

        // Re-fetch from the DAO to prove no side-effect write-back on the row itself.
        Object id = actor.get(rt.getIdProvider().getName());
        Payload afterCall = rt.getDao().getByIdentifier(user, (java.io.Serializable) id).orElseThrow();

        assertEquals(emailBefore, afterCall.getAs(String.class, EMAIL),
                "email in the persisted row must be unchanged after getLocale() reads");
        assertEquals(preferredBefore, afterCall.get(PREFERRED_LANGUAGE),
                "preferredLanguage in the persisted row must be unchanged (still absent) after getLocale() reads");
    }

    // -----------------------------------------------------------------------
    // Task 4d.9 (added post-hoc during PR-prep coverage review): actor
    // payload preferred over principal token attributes. Origin spec
    // `PrincipalLocaleProvider reads directly from Context (no dispatch)`,
    // scenario "Actor payload is preferred over principal attributes".
    // -----------------------------------------------------------------------
    @Test
    public void testActorPayloadPreferredOverPrincipalAttributes(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        setupUserModel(rt, ds, LocaleResolutionLevel.PRINCIPAL, PREFERRED_LANGUAGE);

        EClass user = rt.getAsmUtils().getClassByFQName(USER_TO_FQ_NAME).orElseThrow();
        // Actor payload from DAO round-trip carries hu-HU.
        Payload actor = seedAndFetch(rt, user, Payload.map(
                EMAIL, "dave@example.com",
                PREFERRED_LANGUAGE, "hu-HU"));
        // Principal token attributes carry a DIFFERENT locale (de-DE). This is the
        // typical shape of an OIDC login where the IdP claim and the persisted actor
        // row disagree; the resolver's precedence rule says the actor row wins.
        JudoPrincipal principal = principalWithAttribute(PREFERRED_LANGUAGE, "de-DE");

        bindActorAndPrincipal(rt, actor, principal);

        assertEquals(Optional.of(Locale.forLanguageTag("hu-HU")), resolveLocale(rt),
                "Origin spec: actor payload is preferred over principal token attributes. "
                        + "Actor has preferredLanguage=hu-HU, principal has preferredLanguage=de-DE -> hu-HU wins.");
    }

    // -----------------------------------------------------------------------
    // Task 4d.10 (added post-hoc during PR-prep coverage review): principal
    // token attributes ARE consulted when the actor payload has no usable
    // value for the configured attribute. Counter-proof to method 4d.9:
    // without this, a hypothetically-broken principal-attributes read path
    // would still let 4d.9 pass (actor wins for a different reason).
    // Together they triangulate the actor-vs-principal precedence contract.
    // -----------------------------------------------------------------------
    @Test
    public void testPrincipalAttributesUsedWhenActorPayloadHasNoLocale(JudoRuntimeFixture rt, JudoDatasourceFixture ds) {
        setupUserModel(rt, ds, LocaleResolutionLevel.PRINCIPAL, PREFERRED_LANGUAGE);

        EClass user = rt.getAsmUtils().getClassByFQName(USER_TO_FQ_NAME).orElseThrow();
        // Actor payload has no preferredLanguage value (attribute exists on the
        // entity but was not set at create time).
        Payload actor = seedAndFetch(rt, user, Payload.map(EMAIL, "eve@example.com"));
        // Principal token attributes carry hu-HU. Under the origin spec's
        // precedence rule, this should now be observed because the actor path
        // yielded null.
        JudoPrincipal principal = principalWithAttribute(PREFERRED_LANGUAGE, "hu-HU");

        bindActorAndPrincipal(rt, actor, principal);

        assertEquals(Optional.of(Locale.forLanguageTag("hu-HU")), resolveLocale(rt),
                "When the actor payload has no usable locale value, the principal token attributes must be consulted. "
                        + "Principal.attributes[preferredLanguage]=hu-HU -> hu-HU.");
    }
}
