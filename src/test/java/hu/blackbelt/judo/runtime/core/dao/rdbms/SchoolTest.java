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
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.EnumerationType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.util.*;
import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;


@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class SchoolTest {

    public static final String MODEL_NAME = "schools";

    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getEsmModel() {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        NumericType doubleType = newNumericTypeBuilder().withName("Double").withPrecision(15).withScale(4).build();
        EnumerationType genderType = newEnumerationTypeBuilder().withName("Gender").withMembers(
                newEnumerationMemberBuilder().withName("MALE").withOrdinal(0).build(),
                newEnumerationMemberBuilder().withName("FEMALE").withOrdinal(1).build()
        ).build();

        Model model = NamespaceBuilders.newModelBuilder().withName(getModelName()).build();

        EntityType person = newEntityTypeBuilder().withName("Person")
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true).withMemberType(MemberType.STORED).build(),
                        newDataMemberBuilder().withName("height").withDataType(doubleType).withRequired(true).withMemberType(MemberType.STORED).build(),
                        newDataMemberBuilder().withName("gender").withDataType(genderType).withRequired(false).withMemberType(MemberType.STORED).build()
                ).build();

        person.setMapping(newMappingBuilder().withTarget(person).build());

        EntityType student = newEntityTypeBuilder().withName("Student")
                .withGeneralizations(newGeneralizationBuilder().withTarget(person))
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("parents")
                                .withRelationKind(RelationKind.ASSOCIATION)
                                .withTarget(person)
                                .withLower(0).withUpper(-1)
                                .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder().withName("mother")
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withTarget(person)
                        .withLower(1).withUpper(1)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.parents!filter(p | p.gender == schools::Gender#FEMALE)!any()").build())
                .build();

        student.setMapping(newMappingBuilder().withTarget(student).build());

        EntityType clazz = newEntityTypeBuilder().withName("Class")
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true).withMemberType(MemberType.STORED).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("students")
                            .withLower(0).withUpper(-1)
                            .withRelationKind(RelationKind.AGGREGATION)
                            .withTarget(student)
                            .withMemberType(MemberType.STORED)
                            .build())
                .withRelations(newOneWayRelationMemberBuilder().withName("tallestStudent")
                        .withLower(0).withUpper(1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withTarget(student)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.students!head(s | s.height DESC)")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder().withName("tallestStudents")
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withTarget(student)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.students!heads(s | s.height DESC)")
                        .build())
                .build();

        clazz.setMapping(newMappingBuilder().withTarget(clazz).build());

        EntityType school = newEntityTypeBuilder().withName("School")
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true).withMemberType(MemberType.STORED).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("classes")
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withTarget(clazz)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder().withName("tallestStudentMothers")
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withTarget(person)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.classes.tallestStudent.mother").build())
                .withRelations(newOneWayRelationMemberBuilder().withName("tallestStudentsMothers")
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withTarget(person)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.classes.tallestStudents.mother").build())
                .build();
        school.setMapping(newMappingBuilder().withTarget(school).build());

        TransferObjectType ap = newTransferObjectTypeBuilder()
                .withName("AP")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("tallestStudentInEachClass")
                        .withTarget(student)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(getModelName() + "::School.classes.tallestStudent")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("tallestStudentInEachClassMother")
                        .withTarget(student)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(getModelName() + "::School.classes.tallestStudent.mother")
                        .build())
                .withAttributes(newDataMemberBuilder()
                    .withName("tallestStudentInEachClassMotherHeightAvg")
                        .withDataType(doubleType)
                        .withGetterExpression(getModelName() + "::School.classes.tallestStudent.mother!avg(m | m.height)")
                        .withMemberType(MemberType.DERIVED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("tallestStudentsInEachClassMotherHeightAvg")
                        .withDataType(doubleType)
                        .withGetterExpression(getModelName() + "::School.classes.tallestStudents.mother!avg(m | m.height)")
                        .withMemberType(MemberType.DERIVED)
                        .build())
                .build();
        ActorType actor = newActorTypeBuilder().withName("actor").withPrincipal(ap).build();
        useTransferObjectType(ap).withActorType(actor).build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType, doubleType, genderType, school, clazz, person, student, ap, actor
        ));
        return model;
    }

    JudoRuntimeFixture runtimeFixture;

    @BeforeEach
    public void initFixture(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        this.runtimeFixture = runtimeFixture;
        this.runtimeFixture.init(getEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private Serializable createSchool(String name) {
        EClass schoolType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".School").orElseThrow();
        Payload school = runtimeFixture.getDao().create(schoolType, map("name", name), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        Serializable id = school.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        return id;
    }

    private Serializable createClass(String name, Serializable schoolId) {
        EClass schoolType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".School").orElseThrow();
        EReference schoolClasses = schoolType.getEAllReferences().stream().filter(r -> "classes".equals(r.getName())).findAny().orElseThrow();
        Payload classPayload = runtimeFixture.getDao().createNavigationInstanceAt(schoolId, schoolClasses, map("name", name), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        Serializable id = classPayload.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("Created class {} of school {} with ID: {}", new Object[]{name, schoolId, id});
        return id;
    }

    private Serializable createStudent(String name, double height, Serializable classId) {
        EClass classType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Class").orElseThrow();
        EReference classStudents = classType.getEAllReferences().stream().filter(r -> "students".equals(r.getName())).findAny().orElseThrow();
        Payload studentPayload = runtimeFixture.getDao().createNavigationInstanceAt(classId, classStudents, map("name", name, "height", height), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        Serializable id = studentPayload.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("Created student {} of class {} with ID: {}", new Object[]{name, classId, id});
        return id;
    }

    private Serializable createParent(String name, double height, int gender, Serializable studentId) {
        EClass studentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Student").orElseThrow();
        EReference studentParents = studentType.getEAllReferences().stream().filter(r -> "parents".equals(r.getName())).findAny().orElseThrow();
        Payload parentPayload = runtimeFixture.getDao().createNavigationInstanceAt(studentId, studentParents,
                map("name", name, "height", height, "gender", gender), DAO.QueryCustomizer.builder()
                        .mask(Collections.emptyMap())
                        .build());
        Serializable id = parentPayload.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("Created parent {} of student {} with ID: {}", new Object[]{name, studentId, id});
        return id;
    }

    @Test
    public void testDerivedHead() {
        Serializable school1 = createSchool("School1");
        Serializable class1 = createClass("Class1/School1", school1);
        Serializable class2 = createClass("Class2/School1", school1);
        Serializable student_1_1 = createStudent("Student1/Class1", 180, class1);
        @SuppressWarnings("unused")
        Serializable father_1_1 = createParent("Father/Student1", 190, 0, student_1_1);
        @SuppressWarnings("unused")
        Serializable mother_1_1 = createParent("Mother/Student1/Class1", 180, 1, student_1_1);
        Serializable student_2_1 = createStudent("Student2/Class1", 170, class1);
        @SuppressWarnings("unused")
        Serializable mother_2_1 = createParent("Mother/Student2/Class1", 160, 1, student_2_1);
        Serializable student_3_1 = createStudent("Student2/Class1", 180, class1);
        @SuppressWarnings("unused")
        Serializable mother_3_1 = createParent("Mother/Student3/Class1", 180, 1, student_3_1);
        Serializable student_1_2 = createStudent("Student1/Class2", 160, class2);
        @SuppressWarnings("unused")
        Serializable mother_1_2 = createParent("Mother/Student1/Class2", 150, 1, student_1_2);

        EClass apType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".AP").orElseThrow();
        EClass studentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Student").orElseThrow();
        EReference tallestStudentInEachClass = apType.getEAllReferences().stream().filter(r -> "tallestStudentInEachClass".equals(r.getName())).findAny().orElseThrow();
        List<Payload> tallestStudentInEachClassList = new ArrayList<>(runtimeFixture.getDao().getAllReferencedInstancesOf(tallestStudentInEachClass, studentType));
        assertThat(tallestStudentInEachClassList, hasSize(2));
        Payload tallestStudentInEachClassMotherHeightAvg = runtimeFixture.getDao().getStaticData(apType.getEAllAttributes().stream().filter(a -> "tallestStudentInEachClassMotherHeightAvg".equals(a.getName())).findAny().orElseThrow());
        Payload tallestStudentsInEachClassMotherHeightAvg = runtimeFixture.getDao().getStaticData(apType.getEAllAttributes().stream().filter(a -> "tallestStudentsInEachClassMotherHeightAvg".equals(a.getName())).findAny().orElseThrow());
        assertThat(tallestStudentInEachClassMotherHeightAvg.getAs(Double.class, "tallestStudentInEachClassMotherHeightAvg"), is(165.0));
        assertThat(tallestStudentsInEachClassMotherHeightAvg.getAs(Double.class, "tallestStudentsInEachClassMotherHeightAvg"), is(170.0));

        EClass schoolType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".School").orElseThrow();

        long allSchoolQueryStart = System.currentTimeMillis();
        Payload school1Payload = runtimeFixture.getDao().getAllOf(schoolType).get(0);
        log.debug("All school query time: {} ms", System.currentTimeMillis() - allSchoolQueryStart);
        log.debug("School1: \n {} ", school1Payload);
        Collection<Payload> tallestStudentMothers = school1Payload.getAsCollectionPayload("tallestStudentMothers");
        assertThat(tallestStudentMothers.size(), is(2));
        assertThat(tallestStudentMothers.stream().map(p -> p.getAs(Double.class, "height")).max(Double::compare).orElseThrow(), is(180.0));

        Collection<Payload> tallestStudentsMothers = school1Payload.getAsCollectionPayload("tallestStudentsMothers");
        assertThat(tallestStudentsMothers.size(), is(3));
        assertThat(tallestStudentMothers.stream().map(p -> p.getAs(Double.class, "height")).min(Double::compare).orElseThrow(), is(150.0));
    }
}
