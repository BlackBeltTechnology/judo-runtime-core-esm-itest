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

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.dispatcher.api.JudoPrincipal;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.accesspoint.ClaimType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.Serializable;
import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newBooleanTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An actor has a DERIVED, createable access whose getter acts as the "range" of the access:
 * only YELLOW balls are visible, and only when the {@code canSeeYellow} environment variable is true.
 * There are no yellow balls, so the list (range) is empty for the user. These tests check
 * that the user can create balls through the access that fit the getter, and that creating a ball
 * outside the getter is rejected (currently fails: CreateInstanceCall does not check the getter).
 *
 * Note: {@code canSeeYellow} is read via {@code getVariable('ENVIRONMENT', ...)} because referring to the
 * principal ({@code self.canSeeYellow}) inside the filter lambda currently generates invalid SQL
 * (the principal table is not joined).
 */
@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class ActorAccessCreateWithEmptyRangeTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";
    private static final String ACTOR_NAME = "BallActor";
    private static final String ACCESS_NAME = "Balls";
    private static final String USER_EMAIL = "yellow@example.com";
    private static final String CAN_SEE_YELLOW = "canSeeYellow";

    private Serializable userId;

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        System.setProperty(CAN_SEE_YELLOW, "true");

        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Ball entity
        final DataMember nameOfBall = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withRequired(true)
                .withMemberType(MemberType.STORED).build();
        final DataMember colorOfBall = newDataMemberBuilder()
                .withName("color").withDataType(stringType)
                .withMemberType(MemberType.STORED).build();
        final EntityType ballEntity = newEntityTypeBuilder()
                .withName("Ball")
                .withAttributes(nameOfBall, colorOfBall)
                .build();
        useEntityType(ballEntity).withMapping(newMappingBuilder().withTarget(ballEntity).build()).build();

        final TransferObjectType ballTO = newTransferObjectTypeBuilder()
                .withName("BallTO")
                .withMapping(newMappingBuilder().withTarget(ballEntity).build())
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true)
                                .withMemberType(MemberType.MAPPED).withBinding(nameOfBall).build(),
                        newDataMemberBuilder().withName("color").withDataType(stringType)
                                .withMemberType(MemberType.MAPPED).withBinding(colorOfBall).build())
                .build();

        // User entity with email
        final DataMember emailOfUser = newDataMemberBuilder()
                .withName("email").withDataType(stringType).withIdentifier(true)
                .withMemberType(MemberType.STORED).withRequired(true).build();
        final EntityType userEntity = newEntityTypeBuilder()
                .withName("User")
                .withAttributes(emailOfUser)
                .build();
        useEntityType(userEntity).withMapping(newMappingBuilder().withTarget(userEntity).build()).build();

        final DataMember emailOfUserDTO = newDataMemberBuilder()
                .withName("email").withDataType(stringType).withRequired(true)
                .withMemberType(MemberType.MAPPED).withBinding(emailOfUser).build();
        final TransferObjectType userDTO = newTransferObjectTypeBuilder()
                .withName("UserDTO")
                .withMapping(newMappingBuilder().withTarget(userEntity).build())
                .withAttributes(emailOfUserDTO)
                .build();

        // Actor with DERIVED, createable access: getter acts as the range of the access
        final ActorType actor = newActorTypeBuilder()
                .withName(ACTOR_NAME)
                .withAnonymous(false).withKind(ActorKind.HUMAN)
                .withPrincipal(userDTO)
                .withAccesses(newAccessBuilder()
                        .withName("balls").withLower(0).withUpper(-1)
                        .withTarget(ballTO).withAccessType(AccessType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!filter(b | b.color == 'YELLOW' and "
                                + MODEL_NAME + "::Boolean!getVariable('ENVIRONMENT', '" + CAN_SEE_YELLOW + "'))")
                        .withCreateable(true)
                        .build())
                .withClaims(newClaimBuilder().withClaimType(ClaimType.EMAIL).withAttribute(emailOfUserDTO).build())
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(
                stringType, booleanType, ballEntity, ballTO, userEntity, userDTO, actor
        ));

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        // Only non-yellow balls exist, so the access range is empty for the user
        createEntity(runtimeFixture, "Ball", Payload.map("name", "red", "color", "RED"));
        createEntity(runtimeFixture, "Ball", Payload.map("name", "blue", "color", "BLUE"));
        userId = createEntity(runtimeFixture, "User", Payload.map("email", USER_EMAIL));
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        System.clearProperty(CAN_SEE_YELLOW);
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testAccessListIsEmptyForUserWhoCanSeeYellow(JudoRuntimeFixture runtimeFixture) {
        assertThat(listBalls(runtimeFixture), equalTo(Collections.emptySet()));
    }

    @Test
    public void testCreateOutOfRangeBallThroughAccessIsRejected(JudoRuntimeFixture runtimeFixture) {
        final int ballsBefore = getAllBalls(runtimeFixture).size();

        // GREEN ball does not fit the access getter (range), so create must be rejected
        assertThrows(RuntimeException.class,
                () -> createBallThroughAccess(runtimeFixture, Payload.map("name", "green", "color", "GREEN")));

        assertThat(getAllBalls(runtimeFixture).size(), equalTo(ballsBefore));
        assertThat(listBalls(runtimeFixture), equalTo(Collections.emptySet()));
    }

    @Test
    public void testCreateInRangeBallThroughAccessWhenRangeIsEmpty(JudoRuntimeFixture runtimeFixture) {
        final int ballsBefore = getAllBalls(runtimeFixture).size();

        final Payload created = createBallThroughAccess(runtimeFixture, Payload.map("name", "yellow", "color", "YELLOW"));

        assertThat(getAllBalls(runtimeFixture).size(), equalTo(ballsBefore + 1));
        assertThat(listBalls(runtimeFixture), equalTo(Collections.singleton("yellow")));
        assertNotNull(created.get(runtimeFixture.getIdProvider().getName()), "Created ball has identifier");
    }

    private Serializable createEntity(JudoRuntimeFixture runtimeFixture, String entityName, Payload payload) {
        final EClass type = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + "." + entityName).orElseThrow();
        return runtimeFixture.getDao()
                .create(type, payload, DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build())
                .getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
    }

    private List<Payload> getAllBalls(JudoRuntimeFixture runtimeFixture) {
        final EClass ballType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Ball").orElseThrow();
        return runtimeFixture.getDao().getAllOf(ballType);
    }

    private String actorFqName(JudoRuntimeFixture runtimeFixture) {
        final EClass actorType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + "." + ACTOR_NAME).orElseThrow();
        return AsmUtils.getClassifierFQName(actorType);
    }

    private Map<String, Object> exchangeWithPrincipal(JudoRuntimeFixture runtimeFixture) {
        final Map<String, Object> exchange = new HashMap<>();
        exchange.put(Dispatcher.PRINCIPAL_KEY, getPrincipal(runtimeFixture));
        return exchange;
    }

    private Principal getPrincipal(JudoRuntimeFixture runtimeFixture) {
        final EClass userDTOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".UserDTO").orElseThrow();
        final Payload user = runtimeFixture.getDao().getByIdentifier(userDTOType, userId).orElseThrow();
        return JudoPrincipal.builder()
                .name(user.getAs(String.class, "email"))
                .attributes(user)
                .client(actorFqName(runtimeFixture))
                .build();
    }

    @SuppressWarnings("unchecked")
    private Set<String> listBalls(JudoRuntimeFixture runtimeFixture) {
        final Collection<Map<String, Object>> result = (Collection<Map<String, Object>>) runtimeFixture.getDispatcher()
                .callOperation(actorFqName(runtimeFixture) + "#_list" + ACCESS_NAME, exchangeWithPrincipal(runtimeFixture))
                .get("output");
        return result.stream().map(p -> (String) p.get("name")).collect(Collectors.toSet());
    }

    @SuppressWarnings("unchecked")
    private Payload createBallThroughAccess(JudoRuntimeFixture runtimeFixture, Payload input) {
        final Map<String, Object> exchange = exchangeWithPrincipal(runtimeFixture);
        exchange.put("input", input);
        final Map<String, Object> output = (Map<String, Object>) runtimeFixture.getDispatcher()
                .callOperation(actorFqName(runtimeFixture) + "#_createInstance" + ACCESS_NAME, exchange)
                .get("output");
        return Payload.asPayload(output);
    }
}
