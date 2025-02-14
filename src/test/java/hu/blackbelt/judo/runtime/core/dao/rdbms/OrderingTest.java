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
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.measure.DurationType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.*;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.testcontainers.shaded.com.google.common.collect.ImmutableMap;

import java.lang.Class;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class OrderingTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected String getModelName() {
        return MODEL_NAME;
    }

    @AfterEach
    public void teardown(final JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    void testComplexOrderBy(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final EntityType user = newEntityTypeBuilder()
                .withName("User")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("age")
                        .withDataType(integerType)
                        .withRequired(false)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(user).withMapping(newMappingBuilder().withTarget(user).build()).build();

        final EntityType group = newEntityTypeBuilder()
                .withName("Group")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("label")
                        .withDataType(stringType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("(self.name + ' ' + (self.owner!isDefined() ? self.owner.name : '') + ' ' + (self.owner!isDefined() ? self.owner.age!asString() : ''))!trim()")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("owner")
                        .withLower(0).withUpper(1)
                        .withTarget(user)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        useEntityType(group).withMapping(newMappingBuilder().withTarget(group).build()).build();

        final TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("groups")
                        .withTarget(group)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(getModelName() + "::Group!sort(g | g.label)")
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, integerType, user, group, tester)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass userType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".User").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass groupType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".Group").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass testerType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (MODEL_NAME + ".Tester").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EReference groupsReference = testerType.getEAllReferences().stream().filter(r -> "groups".equals(r.getName())).findAny().orElseThrow();


        final Payload user1 = runtimeFixture.getDao().create(userType, Payload.map(
                "name", "Gipsz Jakab",
                "age", 30
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        final Payload user2 = runtimeFixture.getDao().create(userType, Payload.map(
                "name", "Teszt Elek",
                "age", 35
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        @SuppressWarnings("unused")
        final Payload group4 = runtimeFixture.getDao().create(groupType, Payload.map(
                "name", "Group4",
                "owner", user1
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        @SuppressWarnings("unused")
        final Payload group3 = runtimeFixture.getDao().create(groupType, Payload.map(
                "name", "Group3"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        @SuppressWarnings("unused")
        final Payload group2 = runtimeFixture.getDao().create(groupType, Payload.map(
                "name", "Group2",
                "owner", user2
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        @SuppressWarnings("unused")
        final Payload group1 = runtimeFixture.getDao().create(groupType, Payload.map(
                "name", "Group1",
                "owner", user1
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        final List<Payload> groups = runtimeFixture.getDao().getAllReferencedInstancesOf(groupsReference, groupsReference.getEReferenceType());
        final List<String> groupLabels = groups.stream()
                .map(g -> g.getAs(String.class, "label"))
                .collect(Collectors.toList());

        assertThat(groupLabels, equalTo(Arrays.asList(
                "Group1 Gipsz Jakab 30",
                "Group2 Teszt Elek 35",
                "Group3",
                "Group4 Gipsz Jakab 30"
        )));
    }

    @Test
    void testSeekingByDerivedContainingConstant(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EntityType user = newEntityTypeBuilder()
                .withName("User")
                .withAttributes(newDataMemberBuilder()
                        .withName("firstName")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("lastName")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.lastName + ' ' + self.firstName")
                        .build())
                .build();
        final EntityType group = newEntityTypeBuilder()
                .withName("Group")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();

        final TwoWayRelationMember groupsOfUser = newTwoWayRelationMemberBuilder()
                .withName("groups")
                .withTarget(group)
                .withLower(0).withUpper(-1)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withMemberType(MemberType.STORED)
                .build();
        final TwoWayRelationMember membersOfGroup = newTwoWayRelationMemberBuilder()
                .withName("members")
                .withTarget(user)
                .withLower(0).withUpper(-1)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withMemberType(MemberType.STORED)
                .withPartner(groupsOfUser)
                .build();
        useTwoWayRelationMember(groupsOfUser)
                .withPartner(membersOfGroup)
                .build();

        useEntityType(user)
                .withMapping(newMappingBuilder().withTarget(user).build())
                .withRelations(groupsOfUser)
                .build();
        useEntityType(group)
                .withMapping(newMappingBuilder().withTarget(group).build())
                .withRelations(membersOfGroup)
                .build();

        final TransferObjectType access = newTransferObjectTypeBuilder()
                .withName("Access")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("allGroupMembers")
                        .withTarget(user)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withGetterExpression(getModelName() + "::Group.members")
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, user, group, access)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass userType = (EClass) runtimeFixture.getAsmUtils().resolve(DTO_PACKAGE + ".User").orElseThrow();
        final EClass groupType = (EClass) runtimeFixture.getAsmUtils().resolve(DTO_PACKAGE + ".Group").orElseThrow();
        final EAttribute nameOfUserAttribute = runtimeFixture.getAsmUtils().resolveAttribute(DTO_PACKAGE + ".User#name").orElseThrow();
        final EReference allGroupMembersReference = runtimeFixture.getAsmUtils().resolveReference(MODEL_NAME + ".Access#allGroupMembers").orElseThrow();

        final Payload u1 = runtimeFixture.getDao().create(userType, Payload.map(
                "firstName", "Eszter",
                "lastName", "Vincs"
        ), null);
        final Payload u2 = runtimeFixture.getDao().create(userType, Payload.map(
                "firstName", "Jakab",
                "lastName", "Gipsz"
        ), null);
        final Payload u3 = runtimeFixture.getDao().create(userType, Payload.map(
                "firstName", "Elek",
                "lastName", "Teszt"
        ), null);

        @SuppressWarnings("unused")
        final Payload g1 = runtimeFixture.getDao().create(groupType, Payload.map(
                "name", "Manager",
                "members", Arrays.asList(u1, u2, u3)
        ), null);
        @SuppressWarnings("unused")
        final Payload g2 = runtimeFixture.getDao().create(groupType, Payload.map(
                "name", "Employee",
                "members", Arrays.asList(u1, u2, u3)
        ), null);

        final List<String> users = runtimeFixture.getDao().search(userType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(ImmutableMap.of("lastName", true, "firstName", true))
                        .orderBy(DAO.OrderBy.builder()
                                .attribute(nameOfUserAttribute)
                                .descending(false)
                                .build())
                        .seek(DAO.Seek.builder()
                                .limit(2)
                                .reverse(false)
                                .build())
                        .build())
                .stream()
                .map(p -> p.getAs(String.class, "lastName") + " " + p.getAs(String.class, "firstName"))
                .collect(Collectors.toList());

        assertThat(users, equalTo(Arrays.asList(
                "Gipsz Jakab",
                "Teszt Elek"
        )));

        final List<String> allGroupMembers = runtimeFixture.getDao().searchReferencedInstancesOf(allGroupMembersReference, userType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(ImmutableMap.of("lastName", true, "firstName", true))
                        .orderBy(DAO.OrderBy.builder()
                                .attribute(nameOfUserAttribute)
                                .descending(false)
                                .build())
                        .seek(DAO.Seek.builder()
                                .limit(2)
                                .reverse(false)
                                .build())
                        .build())
                .stream()
                .map(p -> p.getAs(String.class, "lastName") + " " + p.getAs(String.class, "firstName"))
                .collect(Collectors.toList());
        log.info("All members: {}", allGroupMembers);

        assertThat(allGroupMembers, equalTo(Arrays.asList(
                "Gipsz Jakab",
                "Teszt Elek"
        )));
    }

    private void createWatchSchemaAndRecords(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        // Create Watch schema
        StringType stringType = newStringTypeBuilder().withName("string").withMaxLength(255).build();
        TimestampType timestampType = newTimestampTypeBuilder().withName("timestampType").withBaseUnit(DurationType.SECOND).build();
        BooleanType booleanType = newBooleanTypeBuilder().withName("boolean").build();
        final EnumerationType enumType = newEnumerationTypeBuilder()
                .withName("Timezone")
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Africa")
                        .withOrdinal(0)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Asia")
                        .withOrdinal(1)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Europe")
                        .withOrdinal(2)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("America")
                        .withOrdinal(3)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Antarctica")
                        .withOrdinal(4)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Australia")
                        .withOrdinal(5)
                        .build())
                .build();


        EntityType watch = newEntityTypeBuilder()
                .withName("Watch")
                .withAttributes(
                        newDataMemberBuilder()
                                .withName("name")
                                .withRequired(true)
                                .withDataType(stringType)
                                .withMemberType(MemberType.STORED)
                                .build(),
                        newDataMemberBuilder()
                                .withName("autoTime")
                                .withDataType(timestampType)
                                .withMemberType(STORED)
                                .withDefaultExpression(getModelName() + "::timestampType!now()")
                                .build(),
                        newDataMemberBuilder()
                                .withName("time")
                                .withRequired(true)
                                .withDataType(timestampType)
                                .withMemberType(MemberType.STORED)
                                .build(),
                        newDataMemberBuilder()
                                .withName("isGolden")
                                .withRequired(false)
                                .withDataType(booleanType)
                                .withMemberType(MemberType.STORED)
                                .build(),
                        newDataMemberBuilder()
                                .withName("timeZone")
                                .withRequired(false)
                                .withDataType(enumType)
                                .withMemberType(MemberType.STORED)
                                .build()
                        )
                .build();
        watch.setMapping(newMappingBuilder().withTarget(watch).build());

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(timestampType, stringType, watch, booleanType, enumType)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        // Create Watch records
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        EClass watchEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Watch").orElseThrow();

        var rolexName = "rolex";
        UUID rolexId = runtimeFixture.getDao()
                .create(watchEClass,
                        Payload.map(
                            "name", rolexName,
                            "time", OffsetDateTime.of(2021, 7, 28, 10, 30, 1, 111_000_000, ZoneOffset.UTC),
                            "isGolden", false,
                            "timeZone", 5
                        ),
                        DAO.QueryCustomizer.<java.io.Serializable>builder().build())
                .getAs(idType, idName);
        log.debug("Watch '{}' created with id {}", rolexName, rolexId);

        var omegaName = "omega";
        UUID omegaId = runtimeFixture.getDao()
                .create(watchEClass,
                        Payload.map(
                            "name", omegaName,
                            "time", OffsetDateTime.of(2021, 7, 28, 10, 30, 1, 110_000_000, ZoneOffset.UTC),
                            "isGolden", null,
                            "timeZone", 1
                        ),
                        DAO.QueryCustomizer.<java.io.Serializable>builder().build())
                .getAs(idType, idName);
        log.debug("Watch '{}' created with id {}", omegaName, omegaId);

        var bulgariName = "bulgari";
        UUID bulgariId = runtimeFixture.getDao()
                .create(watchEClass,
                        Payload.map(
                            "name", bulgariName,
                            "time", OffsetDateTime.of(2021, 7, 28, 10, 30, 1, 100_000_000, ZoneOffset.UTC),
                            "isGolden", true,
                                "timeZone", 3
                        ),
                        DAO.QueryCustomizer.<java.io.Serializable>builder().build())
                .getAs(idType, idName);
        log.debug("Watch '{}' created with id {}", bulgariName, bulgariId);

        var hamiltonName = "hamilton";
        UUID hamiltonId = runtimeFixture.getDao()
                .create(watchEClass,
                        Payload.map(
                            "name", hamiltonName,
                            "time", OffsetDateTime.of(2021, 7, 28, 10, 30, 1, 0, ZoneOffset.UTC),
                            "isGolden", null,
                                "timeZone", null
                        ),
                        DAO.QueryCustomizer.<java.io.Serializable>builder().build())
                .getAs(idType, idName);
        log.debug("Watch '{}' created with id {}", hamiltonName, hamiltonId);
    }

    @Test
    @DisplayName("Test TimestampOrder")
    public void testTimestampOrder(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        createWatchSchemaAndRecords(runtimeFixture, datasourceFixture);

        EClass watchEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Watch").orElseThrow();
        EAttribute time = watchEClass.getEAllAttributes().stream().filter(a -> "time".equals(a.getName())).collect(Collectors.toList()).get(0);

        List<Payload> watches = runtimeFixture.getDao()
                .search(watchEClass,
                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                .orderBy(DAO.OrderBy.builder()
                                                 .attribute(time)
                                                 .descending(false)
                                                 .build())
                                .build());

        log.debug(watches.stream().map(p -> {
            LocalDateTime localDateTime = p.getAs(LocalDateTime.class, "time");
            return "[" + p.getAs(String.class, "name") + " - " + localDateTime + " (nano: " + localDateTime.getNano() + ")]";
        }).collect(Collectors.joining(", ")));

        assertEquals(
                Arrays.asList("hamilton", "bulgari", "omega", "rolex"),
                watches.stream().map(p -> (String)p.get("name")).collect(Collectors.toList())
        );
    }

    @Test
    @DisplayName("testBooleanOrder")
    public void testBooleanOrder(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        createWatchSchemaAndRecords(runtimeFixture, datasourceFixture);

        EClass watchEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Watch").orElseThrow();
        EAttribute isGolden = watchEClass.getEAllAttributes().stream().filter(a -> "isGolden".equals(a.getName())).collect(Collectors.toList()).get(0);

        // ascending order
        List<Payload> watchesAsc = runtimeFixture.getDao()
                .search(watchEClass,
                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                .orderBy(DAO.OrderBy.builder()
                                        .attribute(isGolden)
                                        .descending(false)
                                        .build())
                                .build());
        assertEquals(
                Arrays.asList(false, true, null, null),
                watchesAsc.stream().map(p -> (Boolean)p.get("isGolden")).collect(Collectors.toList())
        );

        // descending order
        List<Payload> watchesDesc = runtimeFixture.getDao()
                .search(watchEClass,
                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                .orderBy(DAO.OrderBy.builder()
                                        .attribute(isGolden)
                                        .descending(true)
                                        .build())
                                .build());
        assertEquals(
                Arrays.asList(null, null, true, false),
                watchesDesc.stream().map(p -> (Boolean)p.get("isGolden")).collect(Collectors.toList())
        );
    }

    @Test
    @DisplayName("Test EnumerationOrder")
    public void testEnumerationOrder(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        createWatchSchemaAndRecords(runtimeFixture, datasourceFixture);

        EClass watchEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Watch").orElseThrow();
        EAttribute timeZone = watchEClass.getEAllAttributes().stream().filter(a -> "timeZone".equals(a.getName())).collect(Collectors.toList()).get(0);

        List<Payload> watches = runtimeFixture.getDao()
                .search(watchEClass,
                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                .orderBy(DAO.OrderBy.builder()
                                        .attribute(timeZone)
                                        .descending(false)
                                        .build())
                                .build());

        log.debug(watches.stream().map(p -> {
            Integer localTimeZone = p.getAs(Integer.class, "timeZone");
            return "[" + p.getAs(String.class, "name") + " - " + localTimeZone + "]";
        }).collect(Collectors.joining(", ")));

        assertEquals(
                Arrays.asList(1, 3, 5, null),
                watches.stream().map(p -> (Integer)p.get("timeZone")).collect(Collectors.toList())
        );
    }


    @Test
    @DisplayName("Test TimestampPaging")
    public void testTimestampPaging(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        createWatchSchemaAndRecords(runtimeFixture, datasourceFixture);

        EClass watchEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Watch").orElseThrow();
        EAttribute time = watchEClass.getEAllAttributes().stream().filter(a -> "time".equals(a.getName())).collect(Collectors.toList()).get(0);

        List<Payload> watches1to2 = runtimeFixture.getDao()
                .search(watchEClass,
                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                .orderBy(DAO.OrderBy.builder()
                                                 .attribute(time)
                                                 .descending(false)
                                                 .build())
                                .seek(DAO.Seek.builder()
                                              .limit(2)
                                              .lastItem(null)
                                              .build())
                                .build());
        log.debug(watches1to2.stream().map(p -> {
            LocalDateTime localDateTime = p.getAs(LocalDateTime.class, "time");
            return "[" + p.getAs(String.class, "name") + " - " + localDateTime + " (nano: " + localDateTime.getNano() + ")]";
        }).collect(Collectors.joining(", ")));

        List<Payload> watches3to4 = runtimeFixture.getDao()
                .search(watchEClass,
                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                .orderBy(DAO.OrderBy.builder()
                                                 .attribute(time)
                                                 .descending(false)
                                                 .build())
                                .seek(DAO.Seek.builder()
                                              .limit(2)
                                              .lastItem(watches1to2.get(watches1to2.size() - 1))
                                              .build())
                                .build());
        log.debug(watches3to4.stream().map(p -> {
            LocalDateTime localDateTime = p.getAs(LocalDateTime.class, "time");
            return "[" + p.getAs(String.class, "name") + " - " + localDateTime + " (nano: " + localDateTime.getNano() + ")]";
        }).collect(Collectors.joining(", ")));

        assertEquals(Arrays.asList("hamilton", "bulgari"),
                     watches1to2.stream().map(p -> (String)p.get("name")).collect(Collectors.toList()));
        assertEquals(Arrays.asList("omega", "rolex"),
                     watches3to4.stream().map(p -> (String)p.get("name")).collect(Collectors.toList()));


        List<Payload> watches3to4WithOffset = runtimeFixture.getDao()
                .search(watchEClass,
                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                .orderBy(DAO.OrderBy.builder()
                                        .attribute(time)
                                        .descending(false)
                                        .build())
                                .seek(DAO.Seek.builder()
                                        .limit(2)
                                        .offset(2)
                                        .build())
                                .build());
        log.debug(watches3to4WithOffset.stream().map(p -> {
            LocalDateTime localDateTime = p.getAs(LocalDateTime.class, "time");
            return "[" + p.getAs(String.class, "name") + " - " + localDateTime + " (nano: " + localDateTime.getNano() + ")]";
        }).collect(Collectors.joining(", ")));

        assertEquals(Arrays.asList("omega", "rolex"),
                watches3to4WithOffset.stream().map(p -> (String)p.get("name")).collect(Collectors.toList()));

    }

}
