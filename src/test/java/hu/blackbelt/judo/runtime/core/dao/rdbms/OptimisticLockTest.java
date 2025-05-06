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
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.EnumerationType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.executors.StatementExecutor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.function.Function;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class OptimisticLockTest {

    public static final String MODEL_NAME = "M";
    public static final String NAME = "name";
    public static final String GENDER = "gender";
    public static final String GENDERDERIVED = "genderDerived";
    public static final String CLASS = "class";

    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected String getModelName() {
        return MODEL_NAME;
    }

    @AfterEach
    public void teardown(final JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testSimpleOptimisticLock(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final EnumerationType genderType = newEnumerationTypeBuilder().withName("Gender").withMembers(
                newEnumerationMemberBuilder().withName("MALE").withOrdinal(0).build(),
                newEnumerationMemberBuilder().withName("FEMALE").withOrdinal(1).build()
        ).build();

        final DataMember name = newDataMemberBuilder()
                .withName(NAME)
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();

        final DataMember gender = newDataMemberBuilder()
                .withName(GENDER)
                .withDataType(genderType)
                .withMemberType(MemberType.STORED)
                .withDefaultExpression("0")
                .build();

        final EntityType person = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(name)
                .withAttributes(gender)
                .build();
        useEntityType(person)
                .withMapping(newMappingBuilder().withTarget(person).build())
                .build();

        final TransferObjectType personTransfer = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(person).build())
                .withName("PersonTransfer")
                .withAttributes(newDataMemberBuilder()
                        .withName(NAME)
                        .withMemberType(MemberType.MAPPED)
                        .withDataType(stringType)
                        .withBinding(name)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName(GENDERDERIVED)
                        .withMemberType(MemberType.DERIVED)
                        .withDataType(genderType)
                        .withGetterExpression("(self.gender)")
                        .build())
                .build();


        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, integerType, booleanType, genderType, person, personTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass personType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final EClass personTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PersonTransfer").orElseThrow();
        final Function<Payload, UUID> idExtractor = p -> p.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final LocalDateTime ts1 = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        final Payload p1 = runtimeFixture.getDao().create(personType, Payload.map(
                NAME, "Gipsz Jakab"
        ), null);
        final LocalDateTime ts2 = LocalDateTime.now();

        log.debug("Person #1: {}", p1);
        final UUID p1Id = idExtractor.apply(p1);
        final LocalDateTime createdTs1 = p1.getAs(LocalDateTime.class, StatementExecutor.ENTITY_CREATE_TIMESTAMP_MAP_KEY);

        assertThat(p1.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(1));
        assertTrue((ts1.isBefore(createdTs1) || ts1.isEqual(createdTs1)) && (ts2.isAfter(createdTs1) || ts2.isEqual(createdTs1)));

        // test update without version
        final Payload p2 = runtimeFixture.getDao().update(personType, Payload.map(
                runtimeFixture.getIdProvider().getName(), p1Id,
                NAME, "Teszt Elek"
        ), null);
        final LocalDateTime ts3 = LocalDateTime.now();

        log.debug("Person #2: {}", p2);
        final LocalDateTime updatedTs2 = p2.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);

        assertThat(p2.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));
        assertThat(p2.getAs(String.class, NAME), equalTo("Teszt Elek"));
        assertTrue((ts2.isBefore(updatedTs2) || ts2.isEqual(updatedTs2)) && (ts3.isAfter(updatedTs2) || ts3.isEqual(updatedTs2)));

        // test update with valid version
        final Payload p3 = runtimeFixture.getDao().update(personType, Payload.map(
                runtimeFixture.getIdProvider().getName(), p1Id,
                NAME, "Gipsz Jakab",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 2
        ), null);
        final LocalDateTime ts4 = LocalDateTime.now();

        log.debug("Person #3: {}", p3);
        final LocalDateTime updatedTs3 = p3.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);

        assertThat(p3.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(3));
        assertThat(p3.getAs(String.class, NAME), equalTo("Gipsz Jakab"));
        assertTrue((ts3.isBefore(updatedTs3) || ts3.isEqual(updatedTs3)) && (ts4.isAfter(updatedTs3) || ts4.isEqual(updatedTs3)));


        final Payload p4 = runtimeFixture.getDao().update(personType, Payload.map(
                runtimeFixture.getIdProvider().getName(), p1Id,
                NAME, "Gipsz Jakab",
                GENDER, 1,
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 3
        ), null);
        final LocalDateTime ts5 = LocalDateTime.now();

        log.debug("Person #4: {}", p4);
        final LocalDateTime updatedTs4 = p4.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);
        assertThat(p4.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(4));
        assertThat(p4.getAs(String.class, NAME), equalTo("Gipsz Jakab"));
        assertThat(p4.getAs(Integer.class, GENDER), equalTo(1));
        assertTrue((ts4.isBefore(updatedTs4) || ts4.isEqual(updatedTs4)) && (ts5.isAfter(updatedTs4) || ts5.isEqual(updatedTs4)));

        // test update with invalid version
        assertThrows(IllegalArgumentException.class, () -> runtimeFixture.getDao().update(personType, Payload.map(
                runtimeFixture.getIdProvider().getName(), p1Id,
                NAME, "Teszt Elek",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 2
        ), null));
        final LocalDateTime ts6 = LocalDateTime.now();

        // ensure update is not executed
        final Payload p5 = runtimeFixture.getDao().getByIdentifier(personType, p1Id).orElseThrow();
        log.debug("Person #5: {}", p5);
        final LocalDateTime updatedTs5 = p5.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);
        assertThat(p5.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(4));
        assertThat(p5.getAs(String.class, NAME), equalTo("Gipsz Jakab"));
        assertTrue((ts4.isBefore(updatedTs5) || ts4.isEqual(updatedTs5)) && (ts5.isAfter(updatedTs5) || ts5.isEqual(updatedTs5)));

        final LocalDateTime transferts1 = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        final Payload transferp1 = runtimeFixture.getDao().create(personTransferType, Payload.map(
                NAME, "Gipsz Jakab"
        ), null);
        final LocalDateTime transferts2 = LocalDateTime.now();

        log.debug("Person #1: {}", transferp1);
        final UUID transferp1Id = idExtractor.apply(transferp1);
        final LocalDateTime transfercreatedTs1 = transferp1.getAs(LocalDateTime.class, StatementExecutor.ENTITY_CREATE_TIMESTAMP_MAP_KEY);

        assertThat(transferp1.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(1));
        assertThat(transferp1.getAs(String.class, NAME), equalTo("Gipsz Jakab"));
        assertThat(transferp1.getAs(Integer.class, GENDERDERIVED), equalTo(0));
        assertTrue((transferts1.isBefore(transfercreatedTs1) || transferts1.isEqual(transfercreatedTs1)) && (transferts2.isAfter(transfercreatedTs1) || transferts2.isEqual(transfercreatedTs1)));

        final Payload p1Entity = runtimeFixture.getDao().getByIdentifier(personType, transferp1Id).orElseThrow();
        assertThat(p1Entity.getAs(Integer.class, GENDER), equalTo(0));
        assertThat(p1Entity.getAs(String.class, NAME), equalTo("Gipsz Jakab"));
        assertThat(p1Entity.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(1));

        // test update without version
        final Payload transferp2 = runtimeFixture.getDao().update(personTransferType, Payload.map(
                runtimeFixture.getIdProvider().getName(), transferp1Id,
                NAME, "Teszt Elek"
        ), null);
        final LocalDateTime transferts3 = LocalDateTime.now();

        log.debug("Person #2: {}", transferp2);
        final LocalDateTime transferupdatedTs2 = transferp2.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);

        assertThat(transferp2.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));
        assertThat(transferp2.getAs(String.class, NAME), equalTo("Teszt Elek"));
        assertThat(transferp2.getAs(Integer.class, GENDERDERIVED), equalTo(0));
        assertTrue((transferts2.isBefore(transferupdatedTs2) || transferts2.isEqual(transferupdatedTs2)) && (transferts3.isAfter(transferupdatedTs2) || transferts3.isEqual(transferupdatedTs2)));

        final Payload p2Entity = runtimeFixture.getDao().getByIdentifier(personType, transferp1Id).orElseThrow();
        assertThat(p2Entity.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));
        assertThat(p2Entity.getAs(String.class, NAME), equalTo("Teszt Elek"));

        // test update with valid version
        final Payload transferp3 = runtimeFixture.getDao().update(personTransferType, Payload.map(
                runtimeFixture.getIdProvider().getName(), transferp1Id,
                NAME, "Gipsz Jakab",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 2
        ), null);
        final LocalDateTime transferts4 = LocalDateTime.now();

        log.debug("Person #3: {}", transferp3);
        final LocalDateTime transferupdatedTs3 = transferp3.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);

        assertThat(transferp3.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(3));
        assertThat(transferp3.getAs(String.class, NAME), equalTo("Gipsz Jakab"));
        assertTrue((transferts3.isBefore(transferupdatedTs3) || transferts3.isEqual(transferupdatedTs3)) && (transferts4.isAfter(transferupdatedTs3) || transferts4.isEqual(transferupdatedTs3)));

        final Payload p3Entity = runtimeFixture.getDao().getByIdentifier(personType, transferp1Id).orElseThrow();
        assertThat(p3Entity.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(3));
        assertThat(p3Entity.getAs(String.class, NAME), equalTo("Gipsz Jakab"));

        final Payload transferp4 = runtimeFixture.getDao().update(personTransferType, Payload.map(
                runtimeFixture.getIdProvider().getName(), transferp1Id,
                NAME, "Teszt Elek",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 3
        ), null);
        final LocalDateTime transferts5 = LocalDateTime.now();

        log.debug("Person #4: {}", transferp4);
        final LocalDateTime transferupdatedTs4 = transferp4.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);
        assertThat(transferp4.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(4));
        assertThat(transferp4.getAs(String.class, NAME), equalTo("Teszt Elek"));

        final Payload p4Entity = runtimeFixture.getDao().getByIdentifier(personType, transferp1Id).orElseThrow();
        assertThat(p4Entity.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(4));
        assertThat(p4Entity.getAs(String.class, NAME), equalTo("Teszt Elek"));

        // test update with invalid version
        assertThrows(IllegalArgumentException.class, () -> runtimeFixture.getDao().update(personTransferType, Payload.map(
                runtimeFixture.getIdProvider().getName(), transferp1Id,
                NAME, "Elek Teszt",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 2
        ), null));
        final LocalDateTime transferts6 = LocalDateTime.now();

        // ensure update is not executed
        final Payload transferp5 = runtimeFixture.getDao().getByIdentifier(personTransferType, transferp1Id).orElseThrow();
        log.debug("Person #5: {}", transferp5);
        final LocalDateTime transferupdatedTs5 = transferp5.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);
        assertThat(transferp5.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(4));
        assertThat(transferp5.getAs(String.class, NAME), equalTo("Teszt Elek"));
        assertTrue((transferts4.isBefore(transferupdatedTs5) || transferts4.isEqual(transferupdatedTs5)) && (transferts5.isAfter(transferupdatedTs5) || transferts5.isEqual(transferupdatedTs5)));


        runtimeFixture.getDao().update(personType, Payload.map(
                runtimeFixture.getIdProvider().getName(), transferp1Id,
                NAME, "Gipsz Jakab",
                GENDER, 1
        ), null);

        final Payload t5AfterEntityUpdate = runtimeFixture.getDao().getByIdentifier(personTransferType, transferp1Id).orElseThrow();
        assertThat(t5AfterEntityUpdate.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(5));
        assertThat(t5AfterEntityUpdate.getAs(String.class, NAME), equalTo("Gipsz Jakab"));
        assertThat(t5AfterEntityUpdate.getAs(Integer.class, GENDERDERIVED), equalTo(1));

        final Payload p5AfterEntityUpdate = runtimeFixture.getDao().getByIdentifier(personType, transferp1Id).orElseThrow();
        assertThat(p5AfterEntityUpdate.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(5));
        assertThat(p5AfterEntityUpdate.getAs(String.class, NAME), equalTo("Gipsz Jakab"));

    }

    @Test
    public void testInheritance(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final EntityType person = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(newDataMemberBuilder()
                        .withName(NAME)
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(person)
                .withMapping(newMappingBuilder().withTarget(person).build())
                .build();

        final EntityType student = newEntityTypeBuilder()
                .withName("Student")
                .withAttributes(newDataMemberBuilder()
                        .withName(CLASS)
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(student)
                .withGeneralizations(newGeneralizationBuilder().withTarget(person).build())
                .withMapping(newMappingBuilder().withTarget(student).build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, integerType, booleanType, person, student)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass personType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final EClass studentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Student").orElseThrow();
        final Function<Payload, UUID> idExtractor = p -> p.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload p1 = runtimeFixture.getDao().create(studentType, Payload.map(
                NAME, "Gipsz Jakab"
        ), null);
        final UUID p1Id = idExtractor.apply(p1);
        assertThat(p1.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(1));
        final Payload p2 = runtimeFixture.getDao().create(studentType, Payload.map(
                NAME, "Teszt Elek",
                CLASS, "9/C"
        ), null);
        final UUID p2Id = idExtractor.apply(p2);
        assertThat(p2.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(1));

        final LocalDateTime ts1 = LocalDateTime.now();

        p1.put(NAME, "Jakab Gipsz");
        runtimeFixture.getDao().update(studentType, p1, null);

        p2.put(NAME, "Elek Teszt");
        runtimeFixture.getDao().update(personType, p2, null);

        final LocalDateTime ts2 = LocalDateTime.now();

        final Payload p1UpdatedAsStudent = runtimeFixture.getDao().getByIdentifier(studentType, p1Id).orElseThrow();
        final Payload p1UpdatedAsPerson = runtimeFixture.getDao().getByIdentifier(personType, p1Id).orElseThrow();
        final LocalDateTime p1UpdatedAsStudentTs = p1UpdatedAsStudent.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);
        final LocalDateTime p1UpdatedAsPersonTs = p1UpdatedAsPerson.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);

        log.debug("P1 as student: {}", p1UpdatedAsStudent);
        log.debug("P1 as person: {}", p1UpdatedAsPerson);
        assertThat(p1UpdatedAsStudent.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));
        assertThat(p1UpdatedAsPerson.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));
        assertTrue((p1UpdatedAsStudentTs.isBefore(ts2) || p1UpdatedAsStudentTs.isEqual(ts2)) && (p1UpdatedAsStudentTs.isAfter(ts1) || p1UpdatedAsStudentTs.isEqual(ts1)));
        assertTrue((p1UpdatedAsPersonTs.isBefore(ts2) || p1UpdatedAsPersonTs.isEqual(ts2)) && (p1UpdatedAsPersonTs.isAfter(ts1) || p1UpdatedAsPersonTs.isEqual(ts1)));

        final Payload p2UpdatedAsStudent = runtimeFixture.getDao().getByIdentifier(studentType, p2Id).orElseThrow();
        final Payload p2UpdatedAsPerson = runtimeFixture.getDao().getByIdentifier(personType, p2Id).orElseThrow();
        final LocalDateTime p2UpdatedAsStudentTs = p2UpdatedAsStudent.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);
        final LocalDateTime p2UpdatedAsPersonTs = p2UpdatedAsPerson.getAs(LocalDateTime.class, StatementExecutor.ENTITY_UPDATE_TIMESTAMP_MAP_KEY);

        log.debug("P2 as student: {}", p2UpdatedAsStudent);
        log.debug("P2 as person: {}", p2UpdatedAsPerson);
        assertThat(p2UpdatedAsStudent.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));
        assertThat(p2UpdatedAsPerson.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));
        assertTrue((p2UpdatedAsStudentTs.isBefore(ts2) || p2UpdatedAsStudentTs.isEqual(ts2)) && (p2UpdatedAsStudentTs.isAfter(ts1) || p2UpdatedAsStudentTs.isEqual(ts1)));
        assertTrue((p2UpdatedAsPersonTs.isBefore(ts2) || p2UpdatedAsPersonTs.isEqual(ts2)) && (p2UpdatedAsPersonTs.isAfter(ts1) || p2UpdatedAsPersonTs.isEqual(ts1)));
    }
}
