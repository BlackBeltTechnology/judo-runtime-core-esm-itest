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
import hu.blackbelt.judo.dao.api.ValidationResult;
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
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import hu.blackbelt.judo.runtime.core.validator.Validator;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.DefaultTransactionDefinition;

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
 * outside the getter is rejected, both by create and by validate create.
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
    private static final String ANONYMOUS_ACTOR_NAME = "PublicActor";
    private static final String ACCESS_NAME = "Balls";
    private static final String ALL_ACCESS_NAME = "AllBalls";
    private static final String OWN_ACCESS_NAME = "OwnBalls";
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
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("favourites").withTarget(ballEntity).withLower(0).withUpper(-1)
                        .withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build())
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
                        .build(), newAccessBuilder()
                        .withName("allBalls").withLower(0).withUpper(-1)
                        .withTarget(ballTO).withAccessType(AccessType.ALL)
                        .withCreateable(true)
                        .build(), newAccessBuilder()
                        .withName("ownBalls").withLower(0).withUpper(-1)
                        .withTarget(ballTO).withAccessType(AccessType.DERIVED)
                        .withGetterExpression("self.favourites")
                        .withCreateable(true)
                        .build())
                .withClaims(newClaimBuilder().withClaimType(ClaimType.EMAIL).withAttribute(emailOfUserDTO).build())
                .build();

        // Actor without principal: getter is evaluated without actor instance
        final ActorType anonymousActor = newActorTypeBuilder()
                .withName(ANONYMOUS_ACTOR_NAME)
                .withAnonymous(true).withKind(ActorKind.HUMAN)
                .withAccesses(newAccessBuilder()
                        .withName("balls").withLower(0).withUpper(-1)
                        .withTarget(ballTO).withAccessType(AccessType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!filter(b | b.color == 'YELLOW')")
                        .withCreateable(true)
                        .build())
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(
                stringType, booleanType, ballEntity, ballTO, userEntity, userDTO, actor, anonymousActor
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
        assertNotAcceptedByGetter(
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

    @Test
    public void testValidateCreateChecksGetter(JudoRuntimeFixture runtimeFixture) {
        final int ballsBefore = getAllBalls(runtimeFixture).size();
        final String operation = actorFqName(runtimeFixture, ACTOR_NAME) + "#_validateCreateInstance" + ACCESS_NAME;

        assertNotAcceptedByGetter(() -> callWithInput(runtimeFixture, operation, exchangeWithPrincipal(runtimeFixture),
                Payload.map("name", "green", "color", "GREEN")));
        callWithInput(runtimeFixture, operation, exchangeWithPrincipal(runtimeFixture),
                Payload.map("name", "yellow", "color", "YELLOW"));

        assertThat(getAllBalls(runtimeFixture).size(), equalTo(ballsBefore));
    }

    @Test
    public void testCreateThroughNonDerivedAccessIsNotRestricted(JudoRuntimeFixture runtimeFixture) {
        final int ballsBefore = getAllBalls(runtimeFixture).size();

        callWithInput(runtimeFixture, actorFqName(runtimeFixture, ACTOR_NAME) + "#_createInstance" + ALL_ACCESS_NAME,
                exchangeWithPrincipal(runtimeFixture), Payload.map("name", "green", "color", "GREEN"));

        assertThat(getAllBalls(runtimeFixture).size(), equalTo(ballsBefore + 1));
    }

    @Test
    public void testCreateThroughAccessNavigatingFromPrincipalIsRejected(JudoRuntimeFixture runtimeFixture) {
        final int ballsBefore = getAllBalls(runtimeFixture).size();

        // New ball is not among the favourites of the user, so self.favourites does not return it
        assertNotAcceptedByGetter(() -> callWithInput(runtimeFixture,
                actorFqName(runtimeFixture, ACTOR_NAME) + "#_createInstance" + OWN_ACCESS_NAME,
                exchangeWithPrincipal(runtimeFixture), Payload.map("name", "yellow", "color", "YELLOW")));

        assertThat(getAllBalls(runtimeFixture).size(), equalTo(ballsBefore));
    }

    @Test
    public void testCreateThroughAccessOfAnonymousActorChecksGetter(JudoRuntimeFixture runtimeFixture) {
        final int ballsBefore = getAllBalls(runtimeFixture).size();
        final String operation = actorFqName(runtimeFixture, ANONYMOUS_ACTOR_NAME) + "#_createInstance" + ACCESS_NAME;

        assertNotAcceptedByGetter(() -> callWithInput(runtimeFixture, operation, new HashMap<>(),
                Payload.map("name", "green", "color", "GREEN")));
        assertThat(getAllBalls(runtimeFixture).size(), equalTo(ballsBefore));

        callWithInput(runtimeFixture, operation, new HashMap<>(), Payload.map("name", "yellow", "color", "YELLOW"));
        assertThat(getAllBalls(runtimeFixture).size(), equalTo(ballsBefore + 1));
    }

    @Test
    public void testRejectedCreateRollsBackEnclosingTransaction(JudoRuntimeFixture runtimeFixture) {
        final int ballsBefore = getAllBalls(runtimeFixture).size();
        final PlatformTransactionManager transactionManager = runtimeFixture.getRdbmsDatasourceFixture().getTransactionManager();

        // Caller has its own transaction, swallows the rejection and tries to commit
        final TransactionStatus transaction = transactionManager.getTransaction(new DefaultTransactionDefinition());
        try {
            assertNotAcceptedByGetter(
                    () -> createBallThroughAccess(runtimeFixture, Payload.map("name", "green", "color", "GREEN")));
        } catch (Throwable t) {
            transactionManager.rollback(transaction);
            throw t;
        }
        assertThrows(UnexpectedRollbackException.class, () -> transactionManager.commit(transaction));

        assertThat(getAllBalls(runtimeFixture).size(), equalTo(ballsBefore));
    }

    private static void assertNotAcceptedByGetter(final Executable executable) {
        final ValidationException ex = assertThrows(ValidationException.class, executable);
        assertThat(ex.getValidationResults().stream().map(ValidationResult::getCode).collect(Collectors.toList()),
                equalTo(Collections.singletonList(Validator.ERROR_NOT_ACCEPTED_BY_RANGE)));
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

    private String actorFqName(JudoRuntimeFixture runtimeFixture, String actorName) {
        final EClass actorType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + "." + actorName).orElseThrow();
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
                .client(actorFqName(runtimeFixture, ACTOR_NAME))
                .build();
    }

    @SuppressWarnings("unchecked")
    private Set<String> listBalls(JudoRuntimeFixture runtimeFixture) {
        final Collection<Map<String, Object>> result = (Collection<Map<String, Object>>) runtimeFixture.getDispatcher()
                .callOperation(actorFqName(runtimeFixture, ACTOR_NAME) + "#_list" + ACCESS_NAME, exchangeWithPrincipal(runtimeFixture))
                .get("output");
        return result.stream().map(p -> (String) p.get("name")).collect(Collectors.toSet());
    }

    private Payload createBallThroughAccess(JudoRuntimeFixture runtimeFixture, Payload input) {
        return callWithInput(runtimeFixture, actorFqName(runtimeFixture, ACTOR_NAME) + "#_createInstance" + ACCESS_NAME,
                exchangeWithPrincipal(runtimeFixture), input);
    }

    @SuppressWarnings("unchecked")
    private Payload callWithInput(JudoRuntimeFixture runtimeFixture, String operation, Map<String, Object> exchange, Payload input) {
        exchange.put("input", input);
        final Map<String, Object> output = (Map<String, Object>) runtimeFixture.getDispatcher()
                .callOperation(operation, exchange)
                .get("output");
        return Payload.asPayload(output);
    }
}
