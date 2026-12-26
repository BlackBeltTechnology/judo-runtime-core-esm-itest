package hu.blackbelt.judo.runtime.core.dao.rdbms;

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

import com.google.inject.Injector;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Context;
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.dispatcher.api.JudoPrincipal;
import hu.blackbelt.judo.dispatcher.api.VariableResolver;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.accesspoint.ClaimType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dispatcher.VariableResolverManager;
import hu.blackbelt.judo.runtime.core.dispatcher.environment.PrincipalVariableProvider;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newBooleanTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The getter of a DERIVED access filters by an attribute of the current principal, read with
 * {@code getVariable('PRINCIPAL', ...)}. The provider of the PRINCIPAL category loads the principal with a nested query
 * while the query of the access is still being built.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class AccessFilteredByPrincipalVariableTest {

    private static final String MODEL_NAME = "M";
    private static final String ENTITY_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember nameOfBall = storedAttribute("name", stringType);
        final DataMember colorOfBall = storedAttribute("color", stringType);
        final EntityType ball = newEntityTypeBuilder().withName("Ball").withAttributes(nameOfBall, colorOfBall).build();
        useEntityType(ball).withMapping(newMappingBuilder().withTarget(ball).build()).build();
        final TransferObjectType ballTO = newTransferObjectTypeBuilder()
                .withName("BallTO")
                .withMapping(newMappingBuilder().withTarget(ball).build())
                .withAttributes(mappedAttribute(nameOfBall))
                .build();

        final DataMember emailOfUser = storedAttribute("email", stringType);
        useDataMember(emailOfUser).withIdentifier(true).withRequired(true).build();
        final DataMember canSeeYellowOfUser = storedAttribute("canSeeYellow", booleanType);
        final EntityType user = newEntityTypeBuilder().withName("User").withAttributes(emailOfUser, canSeeYellowOfUser).build();
        useEntityType(user).withMapping(newMappingBuilder().withTarget(user).build()).build();
        final DataMember emailOfUserDTO = mappedAttribute(emailOfUser);
        useDataMember(emailOfUserDTO).withRequired(true).build();
        final TransferObjectType userDTO = newTransferObjectTypeBuilder()
                .withName("UserDTO")
                .withMapping(newMappingBuilder().withTarget(user).build())
                .withAttributes(emailOfUserDTO, mappedAttribute(canSeeYellowOfUser))
                .build();

        final ActorType actor = newActorTypeBuilder()
                .withName("BallActor").withAnonymous(false).withKind(ActorKind.HUMAN)
                .withPrincipal(userDTO)
                .withClaims(newClaimBuilder().withClaimType(ClaimType.EMAIL).withAttribute(emailOfUserDTO).build())
                .withAccesses(newAccessBuilder()
                        .withName("balls").withLower(0).withUpper(-1)
                        .withTarget(ballTO).withAccessType(AccessType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!filter(b | b.color == 'YELLOW' and "
                                + MODEL_NAME + "::Boolean!getVariable('PRINCIPAL', 'canSeeYellow'))")
                        .build())
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(stringType, booleanType, ball, ballTO, user, userDTO, actor));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        // The platform registers this provider, the runtime fixture does not
        final Injector injector = runtimeFixture.getInjector();
        ((VariableResolverManager) injector.getInstance(VariableResolver.class)).registerFunction("PRINCIPAL",
                PrincipalVariableProvider.builder()
                        .context(injector.getInstance(Context.class))
                        .asmModel(runtimeFixture.getAsmModel())
                        .dispatcher(runtimeFixture.getDispatcher())
                        .build(), false);

        create(runtimeFixture, "Ball", Payload.map("name", "yellow", "color", "YELLOW"));
        create(runtimeFixture, "Ball", Payload.map("name", "red", "color", "RED"));
        create(runtimeFixture, "User", Payload.map("email", "allowed@example.com", "canSeeYellow", true));
        create(runtimeFixture, "User", Payload.map("email", "denied@example.com", "canSeeYellow", false));
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testAccessIsFilteredByAttributeOfCurrentPrincipal(JudoRuntimeFixture runtimeFixture) {
        assertThat(listBalls(runtimeFixture, "allowed@example.com"), equalTo(Set.of("yellow")));
        assertThat(listBalls(runtimeFixture, "denied@example.com"), equalTo(Set.of()));
        assertThat(listBalls(runtimeFixture, "allowed@example.com"), equalTo(Set.of("yellow")));
    }

    private static DataMember storedAttribute(String name, hu.blackbelt.judo.meta.esm.type.Primitive type) {
        return newDataMemberBuilder().withName(name).withDataType(type).withMemberType(MemberType.STORED).build();
    }

    private static DataMember mappedAttribute(DataMember binding) {
        return newDataMemberBuilder().withName(binding.getName()).withDataType(binding.getDataType())
                .withMemberType(MemberType.MAPPED).withBinding(binding).build();
    }

    private static void create(JudoRuntimeFixture runtimeFixture, String entityName, Payload payload) {
        final EClass type = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_PACKAGE + "." + entityName).orElseThrow();
        runtimeFixture.getDao().create(type, payload, null);
    }

    @SuppressWarnings("unchecked")
    private static Set<String> listBalls(JudoRuntimeFixture runtimeFixture, String email) {
        final String actor = AsmUtils.getClassifierFQName(
                runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".BallActor").orElseThrow());
        final Map<String, Object> exchange = new HashMap<>();
        exchange.put("__exposed", true); // as REST calls do: the context of the previous call is dropped
        exchange.put(Dispatcher.PRINCIPAL_KEY, JudoPrincipal.builder()
                .name(email).client(actor).attributes(Map.of("email", email)).build());
        final Collection<Map<String, Object>> result = (Collection<Map<String, Object>>) runtimeFixture.getDispatcher()
                .callOperation(actor + "#_listBalls", exchange)
                .get("output");
        return result.stream().map(p -> (String) p.get("name")).collect(Collectors.toSet());
    }
}
