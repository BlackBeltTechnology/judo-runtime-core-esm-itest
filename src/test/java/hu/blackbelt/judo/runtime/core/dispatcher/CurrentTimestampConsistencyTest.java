package hu.blackbelt.judo.runtime.core.dispatcher;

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
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.measure.DurationType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.TimestampType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dispatcher.environment.RequestInstant;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDateTime;
import java.util.*;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * Current timestamp in expressions on a JVM not running in UTC. See change: JNG-6429.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class CurrentTimestampConsistencyTest {

    private static final String MODEL_NAME = "M";

    private TimeZone original;

    @BeforeAll
    static void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.MICROSECOND).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember created = newDataMemberBuilder().withName("created").withDataType(timestampType)
                .withMemberType(MemberType.STORED).withDefaultExpression("M::Timestamp!now()").build();
        final EntityType entity = newEntityTypeBuilder().withName("Item").withAttributes(created).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType itemTO = newTransferObjectTypeBuilder().withName("ItemTO")
                .withMapping(newMappingBuilder().withTarget(entity).build())
                .withAttributes(
                        newDataMemberBuilder().withName("created").withDataType(timestampType)
                                .withMemberType(MemberType.MAPPED).withBinding(created).build(),
                        derived("now1", timestampType, "M::Timestamp!now()"),
                        derived("now2", timestampType, "M::Timestamp!now()"),
                        derived("same", booleanType, "M::Timestamp!now() == M::Timestamp!now()"),
                        derived("past", booleanType, "self.created <= M::Timestamp!now()"))
                .build();
        final ActorType actor = newActorTypeBuilder().withName("PublicActor").withAnonymous(true).withKind(ActorKind.HUMAN)
                .withAccesses(newAccessBuilder().withName("items").withLower(0).withUpper(-1)
                        .withTarget(itemTO).withAccessType(AccessType.ALL).build())
                .build();
        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(timestampType, booleanType, entity, itemTO, actor));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    private static DataMember derived(String name, hu.blackbelt.judo.meta.esm.type.Primitive type, String expression) {
        return newDataMemberBuilder().withName(name).withDataType(type)
                .withMemberType(MemberType.DERIVED).withGetterExpression(expression).build();
    }

    @AfterAll
    static void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @BeforeEach
    void setTimeZone() {
        original = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Budapest"));
    }

    @AfterEach
    void restoreTimeZone() {
        TimeZone.setDefault(original);
    }

    @Test
    void currentTimestampIsTheSameInARequest(JudoRuntimeFixture runtimeFixture) {
        final Payload stored = create(runtimeFixture, Payload.empty());

        final Payload listed = list(runtimeFixture, stored);

        assertEquals(listed.get("now1"), listed.get("now2"));
        assertEquals(Boolean.TRUE, listed.get("same"));
        assertEquals(Boolean.TRUE, listed.get("past"), "created by the default expression is not in the future: " + listed);
    }

    @Test
    void requestInstantIsReleasedAfterTheCall(JudoRuntimeFixture runtimeFixture) {
        list(runtimeFixture, create(runtimeFixture, Payload.empty()));
        assertNoRequestInstant();

        assertThrows(Exception.class, () -> runtimeFixture.getDispatcher().callOperation("M.Unknown#_list", new HashMap<>()));
        assertNoRequestInstant();
    }

    private static void assertNoRequestInstant() {
        try {
            assertTrue(RequestInstant.open());
        } finally {
            RequestInstant.close();
        }
    }

    /**
     * 02:30 does not exist in Budapest on this day, but it is a valid UTC timestamp.
     */
    @Test
    void timestampInDaylightSavingGapOfTheJvmIsReadUnchanged(JudoRuntimeFixture runtimeFixture) {
        assumeFalse("hsqldb".equals(System.getProperty("dialect", "hsqldb")), "HSQLDB driver shifts the value when it is stored");
        final LocalDateTime gap = LocalDateTime.parse("2026-03-29T02:30:00");

        final Payload stored = create(runtimeFixture, Payload.map("created", gap));

        assertEquals(gap, list(runtimeFixture, stored).get("created"));
    }

    private static Payload create(JudoRuntimeFixture runtimeFixture, Payload payload) {
        final EClass type = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + "._default_transferobjecttypes.Item").orElseThrow();
        return runtimeFixture.getDao().create(type, payload, DAO.QueryCustomizer.builder().build());
    }

    @SuppressWarnings("unchecked")
    private static Payload list(JudoRuntimeFixture runtimeFixture, Payload stored) {
        final String idName = runtimeFixture.getIdProvider().getName();
        final EClass actorType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PublicActor").orElseThrow();
        return ((Collection<Map<String, Object>>) runtimeFixture.getDispatcher()
                .callOperation(AsmUtils.getClassifierFQName(actorType) + "#_listItems", new HashMap<>()).get("output")).stream()
                .map(Payload::asPayload)
                .filter(p -> stored.get(idName).equals(p.get(idName)))
                .findAny().orElseThrow();
    }
}
