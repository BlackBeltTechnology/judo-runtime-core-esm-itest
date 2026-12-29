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

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.dispatcher.api.JudoPrincipal;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.accesspoint.ClaimType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.operation.OperationType;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dispatcher.DispatcherFunctionProvider;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.*;
import static hu.blackbelt.judo.meta.esm.operation.util.builder.OperationBuilders.newOperationBuilder;
import static hu.blackbelt.judo.meta.esm.operation.util.builder.OperationBuilders.newParameterBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The getter of a DERIVED access decides what is listed. It is not checked again when a listed element is updated, so an
 * update can move the element out of the list. An application that must not allow this turns off the update of the access
 * and changes the element in a custom operation. The user documentation describes both. See change: JNG-6478.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class UpdateThroughDerivedAccessTest {

    private static final String MODEL_NAME = "M";
    private static final String BALL_TO = MODEL_NAME + ".BallTO";
    private static final String EMAIL = "user@example.com";
    private static final String ENTITY_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameOfBall = storedAttribute("name", stringType);
        final DataMember colorOfBall = storedAttribute("color", stringType);
        final EntityType ball = newEntityTypeBuilder().withName("Ball").withAttributes(nameOfBall, colorOfBall).build();
        useEntityType(ball).withMapping(newMappingBuilder().withTarget(ball).build()).build();
        final TransferObjectType change = newTransferObjectTypeBuilder().withName("Change")
                .withAttributes(newDataMemberBuilder().withName("color").withDataType(stringType).withMemberType(MemberType.TRANSIENT).build()).build();
        final TransferObjectType ballTO = newTransferObjectTypeBuilder()
                .withName("BallTO")
                .withMapping(newMappingBuilder().withTarget(ball).build())
                .withAttributes(mappedAttribute(nameOfBall), mappedAttribute(colorOfBall))
                .withOperations(newOperationBuilder()
                        .withName("paint").withStateful(true).withBinding("").withBody("")
                        .withOperationType(OperationType.INSTANCE)
                        .withCustomImplementation(true)
                        .withInput(newParameterBuilder()
                                .withName("input").withTarget(change).withLower(1).withUpper(1).build())
                        .build())
                .build();

        final DataMember emailOfUser = storedAttribute("email", stringType);
        useDataMember(emailOfUser).withIdentifier(true).withRequired(true).build();
        final EntityType user = newEntityTypeBuilder().withName("User").withAttributes(emailOfUser).build();
        useEntityType(user).withMapping(newMappingBuilder().withTarget(user).build()).build();
        final DataMember emailOfUserDTO = mappedAttribute(emailOfUser);
        useDataMember(emailOfUserDTO).withRequired(true).build();
        final TransferObjectType userDTO = newTransferObjectTypeBuilder()
                .withName("UserDTO")
                .withMapping(newMappingBuilder().withTarget(user).build())
                .withAttributes(emailOfUserDTO)
                .build();

        final ActorType actor = newActorTypeBuilder()
                .withName("BallActor").withAnonymous(false).withKind(ActorKind.HUMAN)
                .withPrincipal(userDTO)
                .withClaims(newClaimBuilder().withClaimType(ClaimType.EMAIL).withAttribute(emailOfUserDTO).build())
                .withAccesses(newAccessBuilder()
                        .withName("balls").withLower(0).withUpper(-1)
                        .withTarget(ballTO).withAccessType(AccessType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!filter(b | b.color == 'YELLOW')")
                        .withCreateable(false).withUpdateable(true).withDeleteable(true)
                        .build(), newAccessBuilder()
                        .withName("readOnlyBalls").withLower(0).withUpper(-1)
                        .withTarget(ballTO).withAccessType(AccessType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!filter(b | b.color == 'YELLOW')")
                        .build())
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(stringType, ball, change, ballTO, user, userDTO, actor));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        create(runtimeFixture, "Ball", Payload.map("name", "ball", "color", "YELLOW"));
        create(runtimeFixture, "User", Payload.map("email", EMAIL));
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void updateCanMoveTheElementOutOfTheList(JudoRuntimeFixture runtimeFixture) {
        final Map<String, Object> ball = list(runtimeFixture, "Balls").iterator().next();

        call(runtimeFixture, "_updateInstanceM_BallTO", ball, Map.of("name", "ball", "color", "RED"));

        assertThat(list(runtimeFixture, "Balls").size(), equalTo(0));
        assertThat(colorInDatabase(runtimeFixture), equalTo("RED"));
    }

    @Test
    public void elementOutOfTheListIsStillAvailableWithItsIdentifier(JudoRuntimeFixture runtimeFixture) {
        final Map<String, Object> ball = list(runtimeFixture, "Balls").iterator().next();
        call(runtimeFixture, "_updateInstanceM_BallTO", ball, Map.of("name", "ball", "color", "RED"));

        assertThat(call(runtimeFixture, "_refreshInstanceM_BallTO", ball, null).getAsPayload("output").get("color"), equalTo("RED"));
        call(runtimeFixture, "_deleteInstanceM_BallTO", ball, null);

        assertThat(runtimeFixture.getDao().getAllOf(ballType(runtimeFixture)).size(), equalTo(0));
    }

    @Test
    public void customOperationCanRejectTheChange(JudoRuntimeFixture runtimeFixture) {
        registerPaint(runtimeFixture);
        final Map<String, Object> ball = list(runtimeFixture, "ReadOnlyBalls").iterator().next();

        final RuntimeException updateError = assertThrows(RuntimeException.class,
                () -> call(runtimeFixture, "_updateInstanceM_BallTO", ball, Map.of("name", "ball", "color", "RED")));
        assertThat(rootCause(updateError), startsWith("AccessDeniedException"));
        final RuntimeException paintError = assertThrows(RuntimeException.class,
                () -> call(runtimeFixture, "paint", ball, Map.of("color", "RED")));
        assertThat(rootCause(paintError), equalTo("IllegalStateException: The ball must stay yellow"));

        assertThat(colorInDatabase(runtimeFixture), equalTo("YELLOW"));
    }

    /** The operation changes the element first, so the test also shows that the rejected change is rolled back. */
    private void registerPaint(JudoRuntimeFixture runtimeFixture) {
        final String id = runtimeFixture.getIdProvider().getName();
        runtimeFixture.getInjector().getInstance(DispatcherFunctionProvider.class).getSdkFunctions().put(
                runtimeFixture.getAsmUtils().resolveOperation(BALL_TO + "#paint").orElseThrow(), exchange -> {
                    runtimeFixture.getDao().update(ballType(runtimeFixture), Payload.map(
                            id, exchange.getAsPayload("__this").get(id),
                            "color", exchange.getAsPayload("input").get("color")), null);
                    if (!"YELLOW".equals(colorInDatabase(runtimeFixture))) {
                        throw new IllegalStateException("The ball must stay yellow");
                    }
                    return Payload.empty();
                });
    }

    private static String rootCause(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getClass().getSimpleName() + ": " + cause.getMessage();
    }

    private static EClass ballType(JudoRuntimeFixture runtimeFixture) {
        return runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_PACKAGE + ".Ball").orElseThrow();
    }

    private static Object colorInDatabase(JudoRuntimeFixture runtimeFixture) {
        return runtimeFixture.getDao().getAllOf(ballType(runtimeFixture)).iterator().next().get("color");
    }

    private static Payload call(JudoRuntimeFixture runtimeFixture, String operation, Map<String, Object> ball, Map<String, Object> input) {
        final Map<String, Object> exchange = exchange();
        exchange.put("__signedIdentifier", ball.get("__signedIdentifier"));
        if (input != null) {
            exchange.put("input", new HashMap<>(input));
        }
        final Map<String, Object> result = runtimeFixture.getDispatcher().callOperation(BALL_TO + "#" + operation, exchange);
        return result == null ? Payload.empty() : Payload.asPayload(result);
    }

    @SuppressWarnings("unchecked")
    private static Collection<Map<String, Object>> list(JudoRuntimeFixture runtimeFixture, String access) {
        return (Collection<Map<String, Object>>) runtimeFixture.getDispatcher()
                .callOperation(MODEL_NAME + ".BallActor#_list" + access, exchange()).get("output");
    }

    private static Map<String, Object> exchange() {
        final Map<String, Object> exchange = new HashMap<>();
        exchange.put("__exposed", true); // as REST calls do: signed identifiers and permissions are checked
        exchange.put(Dispatcher.PRINCIPAL_KEY, JudoPrincipal.builder().name(EMAIL).client(MODEL_NAME + ".BallActor")
                .attributes(Map.of("email", EMAIL)).build());
        return exchange;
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
}
