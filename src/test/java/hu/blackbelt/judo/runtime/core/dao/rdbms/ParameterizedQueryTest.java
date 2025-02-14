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

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.measure.DurationType;
import hu.blackbelt.judo.meta.esm.measure.DurationUnit;
import hu.blackbelt.judo.meta.esm.measure.Measure;
import hu.blackbelt.judo.meta.esm.measure.MeasuredType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.NamespaceElement;
import hu.blackbelt.judo.meta.esm.operation.Operation;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.Class;
import hu.blackbelt.judo.meta.esm.type.*;
import hu.blackbelt.judo.runtime.core.dao.rdbms.custom.Gps;
import hu.blackbelt.judo.runtime.core.dao.rdbms.custom.StringToGpsConverter;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import org.eclipse.emf.ecore.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.measure.util.builder.MeasureBuilders.*;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newPackageBuilder;
import static hu.blackbelt.judo.meta.esm.operation.OperationType.STATIC;
import static hu.blackbelt.judo.meta.esm.operation.util.builder.OperationBuilders.newOperationBuilder;
import static hu.blackbelt.judo.meta.esm.operation.util.builder.OperationBuilders.newParameterBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.ASSOCIATION;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.core.IsNull.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class ParameterizedQueryTest {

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
    public void testParameterizedQuery(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Measure time = newMeasureBuilder().withName("Time").withSymbol("t").build();
        final DurationUnit day = newDurationUnitBuilder().withName("day").withSymbol("d").withRateDividend(86400).withRateDivisor(1).withUnitType(DurationType.DAY).build();
        useMeasure(time).withUnits(Arrays.asList(day)).build();

        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();
        final MeasuredType dayDurationType = newMeasuredTypeBuilder().withName("Day").withPrecision(15).withScale(4).withStoreUnit(day).build();

        final TransferObjectType queryParameter = newTransferObjectTypeBuilder()
                .withName("QueryParameter")
                .withAttributes(newDataMemberBuilder()
                        .withName("age")
                        .withDataType(integerType)
                        .withMemberType(MemberType.TRANSIENT)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("location")
                        .withDataType(stringType)
                        .withMemberType(MemberType.TRANSIENT)
                        .build())
                .build();

        final TransferObjectType queryParameter2 = newTransferObjectTypeBuilder()
                .withName("QueryParameter2")
                .withGeneralizations(newGeneralizationBuilder().withTarget(queryParameter).build())
                .build();

        final TransferObjectType durationQueryParameter = newTransferObjectTypeBuilder()
                .withName("IntervalQueryParameter")
                .withAttributes(newDataMemberBuilder()
                        .withName("duration")
                        .withDataType(dayDurationType)
                        .withMemberType(MemberType.TRANSIENT)
                        .build())
                .build();

        final DataMember overAge = newDataMemberBuilder()
                .withIsQuery(true)
                .withName("overage")
                .withDataType(booleanType)
                .withMemberType(MemberType.DERIVED)
                .withGetterExpression("self.age > input.age")
                .withInput(queryParameter2)
                .build();

        final EntityType exam = newEntityTypeBuilder()
                .withName("Exam")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("code")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("date")
                        .withDataType(dateType)
                        .build())
                .build();
        useEntityType(exam).withMapping(newMappingBuilder().withTarget(exam).build()).build();

        final EntityType person = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("city")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("age")
                        .withDataType(integerType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("exams")
                        .withTarget(exam)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .build())
                .withAttributes(overAge)
                .withQueries(overAge)
                .build();
        final OneWayRelationMember lastExams = newOneWayRelationMemberBuilder()
                .withName("lastExams")
                .withLower(0).withUpper(-1)
                .withTarget(exam)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withMemberType(MemberType.DERIVED)
                .withGetterExpression("self.exams!filter(e | " + MODEL_NAME + "::Date!now()!elapsedTimeFrom(e.date) < input.duration)")
                .withInput(durationQueryParameter)
                .build();
        useEntityType(person)
                .withMapping(newMappingBuilder().withTarget(person).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("mother")
                        .withLower(0).withUpper(1)
                        .withTarget(person)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("father")
                        .withLower(0).withUpper(1)
                        .withTarget(person)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(lastExams)
                .withQueries(lastExams)
                .build();

        final OneWayRelationMember people = newOneWayRelationMemberBuilder()
                .withName("people")
                .withIsQuery(true)
                .withLower(0).withUpper(-1)
                .withTarget(person)
                .withMemberType(MemberType.DERIVED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression(MODEL_NAME + "::Person!filter(p | p.overage)")
                .withInput(queryParameter)
                .build();

        final OneWayRelationMember peopleWithOldParent = newOneWayRelationMemberBuilder()
                .withName("peopleWithOldParent")
                .withIsQuery(true)
                .withLower(0).withUpper(-1)
                .withTarget(person)
                .withMemberType(MemberType.DERIVED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression(MODEL_NAME + "::Person!filter(p | p.mother.age > input.age or p.father.age > input.age)")
                .withInput(queryParameter)
                .build();

        final OneWayRelationMember peopleWithOldParentLivingAt = newOneWayRelationMemberBuilder()
                .withName("peopleWithOldParentLivingAt")
                .withIsQuery(true)
                .withLower(0).withUpper(-1)
                .withTarget(person)
                .withMemberType(MemberType.DERIVED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression(MODEL_NAME + "::Person!filter(p | p.mother.age > input.age and p.mother.city == input.location" +
                        " or p.father.age > input.age and p.father.city == input.location)")
                .withInput(queryParameter)
                .build();


        final TransferObjectType access = newTransferObjectTypeBuilder()
                .withName("Access")
                .withRelations(people, peopleWithOldParent, peopleWithOldParentLivingAt)
                .withQueries(people, peopleWithOldParent, peopleWithOldParentLivingAt)
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, integerType, booleanType, dateType, time, dayDurationType, person, exam, access, queryParameter, queryParameter2, durationQueryParameter)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass personType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final EClass examType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Exam").orElseThrow();
        final EClass accessType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Access").orElseThrow();
        final EReference peopleReference = accessType.getEAllReferences().stream().filter(r -> "people".equals(r.getName())).findAny().orElseThrow();
        final EReference lastExamsReference = personType.getEAllReferences().stream().filter(r -> "lastExams".equals(r.getName())).findAny().orElseThrow();
        final EReference peopleWithOldParentReference = accessType.getEAllReferences().stream().filter(r -> "peopleWithOldParent".equals(r.getName())).findAny().orElseThrow();
        final EReference peopleWithOldParentLivingAtReference = accessType.getEAllReferences().stream().filter(r -> "peopleWithOldParentLivingAt".equals(r.getName())).findAny().orElseThrow();
        final EReference motherReference = personType.getEAllReferences().stream().filter(r -> "mother".equals(r.getName())).findAny().orElseThrow();
        final EReference fatherReference = personType.getEAllReferences().stream().filter(r -> "father".equals(r.getName())).findAny().orElseThrow();

        final Function<Payload, UUID> idExtractor = p -> p.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload exam1 = runtimeFixture.getDao().create(examType, Payload.map(
                "name", "Oracle Certified Professional, Java SE 11 Developer",
                "code", "1Z0-819",
                "date", LocalDate.now().minus(400, ChronoUnit.DAYS)
        ), null);

        final Payload exam2 = runtimeFixture.getDao().create(examType, Payload.map(
                "name", "Oracle Certified Master, Java EE 6 Enterprise Architect",
                "code", "1Z0-807",
                "date", LocalDate.now().minus(1, ChronoUnit.MONTHS)
        ), null);

        final Payload p1 = runtimeFixture.getDao().create(personType, Payload.map(
                "name", "Gipsz Jakab",
                "age", 20,
                "city", "Budapest",
                "exams", Arrays.asList(exam1, exam2)
        ), null);
        final UUID p1Id = idExtractor.apply(p1);
        assertThat(p1.get("overage"), nullValue());

        final Optional<Boolean> p1Overage = runtimeFixture.getDao().search(personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.singletonMap("overage", true))
                        .instanceIds(Collections.singleton(p1Id))
                        .parameters(Collections.singletonMap("age", 21))
                        .build())
                .stream()
                .map(p -> p.getAs(Boolean.class, "overage"))
                .findAny();
        assertThat(p1Overage.orElseThrow(), equalTo(Boolean.FALSE));

        final List<Payload> lastExamsOfP1 = runtimeFixture.getDao().searchNavigationResultAt(p1Id, lastExamsReference, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(Collections.singletonMap("duration", 365))
                .build());
        assertThat(lastExamsOfP1, equalTo(Collections.singletonList(exam2)));

        final long lastExamsOfP1Count = runtimeFixture.getDao().countNavigationResultAt(p1Id, lastExamsReference, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(Collections.singletonMap("duration", 365))
                .build());
        assertThat(lastExamsOfP1Count, equalTo(1L));

        final Payload p2 = runtimeFixture.getDao().create(personType, Payload.map(
                "name", "Teszt Elek",
                "age", 16,
                "city", "Debrecen"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final UUID p2Id = idExtractor.apply(p2);
        final Boolean p2Overage = runtimeFixture.getDao().search(personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .instanceIds(Collections.singleton(p2Id))
                        .parameters(Collections.singletonMap("age", 21))
                        .build())
                .get(0).getAs(Boolean.class, "overage");
        assertThat(p2Overage, nullValue());

        final Payload p3 = runtimeFixture.getDao().create(personType, Payload.map(
                "name", "Nagy Piroska",
                "age", 50,
                "city", "Miskolc"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final UUID p3Id = idExtractor.apply(p3);
        final Payload p4 = runtimeFixture.getDao().create(personType, Payload.map(
                "name", "Kiss Péter",
                "age", 56,
                "city", "Debrecen"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final UUID p4Id = idExtractor.apply(p4);

        runtimeFixture.getDao().setReference(motherReference, p1Id, ImmutableSet.of(p3Id));
        runtimeFixture.getDao().setReference(fatherReference, p1Id, ImmutableSet.of(p4Id));
        runtimeFixture.getDao().setReference(motherReference, p2Id, ImmutableSet.of(p3Id));

        final List<Payload> over18 = runtimeFixture.getDao().searchReferencedInstancesOf(peopleReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 18
                )).build());
        final Set<UUID> over18Ids = over18.stream().map(idExtractor).collect(Collectors.toSet());
        assertThat(over18Ids, equalTo(ImmutableSet.of(p1Id, p3Id, p4Id)));

        final long over18Count = runtimeFixture.getDao().countReferencedInstancesOf(peopleReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 18
                )).build());
        assertThat(over18Count, equalTo(3L));

        final List<Payload> over12 = runtimeFixture.getDao().searchReferencedInstancesOf(peopleReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 12
                )).build());
        final Set<UUID> over12Ids = over12.stream().map(idExtractor).collect(Collectors.toSet());
        assertThat(over12Ids, equalTo(ImmutableSet.of(p1Id, p2Id, p3Id, p4Id)));

        final long over12Count = runtimeFixture.getDao().countReferencedInstancesOf(peopleReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 12
                )).build());
        assertThat(over12Count, equalTo(4L));

        final List<Payload> peopleWithOldParentRes = runtimeFixture.getDao().searchReferencedInstancesOf(peopleWithOldParentReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 55
                )).build());
        final Set<UUID> peopleWithOldParentIds = peopleWithOldParentRes.stream().map(idExtractor).collect(Collectors.toSet());
        assertThat(peopleWithOldParentIds, equalTo(ImmutableSet.of(p1Id)));

        final long peopleWithOldParentResCount = runtimeFixture.getDao().countReferencedInstancesOf(peopleWithOldParentReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 55
                )).build());
        assertThat(peopleWithOldParentResCount, equalTo(1L));

        final List<Payload> peopleWithOldParent2 = runtimeFixture.getDao().searchReferencedInstancesOf(peopleWithOldParentReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 40
                )).build());
        final Set<UUID> peopleWithOldParent2Ids = peopleWithOldParent2.stream().map(idExtractor).collect(Collectors.toSet());
        assertThat(peopleWithOldParent2Ids, equalTo(ImmutableSet.of(p1Id, p2Id)));

        final long peopleWithOldParent2Count = runtimeFixture.getDao().countReferencedInstancesOf(peopleWithOldParentReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 40
                )).build());
        assertThat(peopleWithOldParent2Count, equalTo(2L));

        final List<Payload> peopleWithOldParentLivingAtDebrecen = runtimeFixture.getDao().searchReferencedInstancesOf(peopleWithOldParentLivingAtReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 40,
                        "location", "Debrecen"
                )).build());
        final Set<UUID> peopleWithOldParentLivingAtDebrecenIds = peopleWithOldParentLivingAtDebrecen.stream().map(idExtractor).collect(Collectors.toSet());
        assertThat(peopleWithOldParentLivingAtDebrecenIds, equalTo(ImmutableSet.of(p1Id)));

        final long peopleWithOldParentLivingAtDebrecenCount = runtimeFixture.getDao().countReferencedInstancesOf(peopleWithOldParentLivingAtReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 40,
                        "location", "Debrecen"
                )).build());
        assertThat(peopleWithOldParentLivingAtDebrecenCount, equalTo(1L));

        final List<Payload> peopleWithOldParentLivingAtMiskolc = runtimeFixture.getDao().searchReferencedInstancesOf(peopleWithOldParentLivingAtReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 55,
                        "location", "Miskolc"
                )).build());
        final Set<UUID> peopleWithOldParentLivingAtMiskolcIds = peopleWithOldParentLivingAtMiskolc.stream().map(idExtractor).collect(Collectors.toSet());
        assertThat(peopleWithOldParentLivingAtMiskolcIds, equalTo(Collections.emptySet()));

        final long peopleWithOldParentLivingAtMiskolcCount = runtimeFixture.getDao().countReferencedInstancesOf(peopleWithOldParentLivingAtReference, personType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "age", 55,
                        "location", "Miskolc"
                )).build());
        assertThat(peopleWithOldParentLivingAtMiskolcCount, equalTo(0L));

    }


    @Test
    public void testParameterizedQueryCallsInScript(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        Map<String, NamespaceElement> namespaceElements = new HashMap<>();

        namespaceElements.put("string", newStringTypeBuilder().withName("String").withMaxLength(255).build());

        addQueryInput(namespaceElements);
        addQueryTarget(namespaceElements);
        addHelper(namespaceElements);
        addTesterScript(namespaceElements);

        Model model = newModelBuilder()
                .withName("M")
                .withElements(newPackageBuilder()
                                      .withName("Test")
                                      .withElements(namespaceElements.values())
                                      .build())
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        EClass queryTarget = runtimeFixture.getAsmUtils().getClassByFQName("M.Test.QueryTargetTO").orElseThrow();

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();

        dao.create(queryTarget, Payload.map("name", "qt"), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        dao.create(queryTarget, Payload.map("name", "qt"), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        dao.create(queryTarget, Payload.map("name", "qt1"), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        Collection<Payload> result = getOperationImplementation(runtimeFixture, "testCq")
                .apply(Payload.empty())
                .getAsCollectionPayload("output");
        assertEquals(2, result.size());
        result.forEach(p -> assertEquals("qt", p.getAs(String.class, "name")));

        assertEquals("qt",
                     getOperationImplementation(runtimeFixture, "testPq")
                             .apply(Payload.empty())
                             .getAsPayload("output")
                             .getAs(String.class, "name"));
    }

    private Function<Payload, Payload> getOperationImplementation(JudoRuntimeFixture runtimeFixture, String operationName) {
        return runtimeFixture.getOperationImplementations().entrySet().stream()
                         .filter(entry -> operationName.equals(entry.getKey()))
                         .findAny().orElseThrow()
                         .getValue();
    }

    private static void addQueryInput(Map<String, NamespaceElement> namespaceElements) {
        TransferObjectType queryInputTO = newTransferObjectTypeBuilder()
                .withName("QueryInputTO")
                .withAttributes(newDataMemberBuilder()
                                        .withName("name")
                                        .withRequired(true)
                                        .withMemberType(TRANSIENT)
                                        .withDataType((StringType) namespaceElements.get("string"))
                                        .build())
                .build();
        namespaceElements.put("QueryInputTO", queryInputTO);
    }

    private static void addQueryTarget(Map<String, NamespaceElement> namespaceElements) {
        StringType string = (StringType) namespaceElements.get("string");

        DataMember nameAttribute = newDataMemberBuilder()
                .withName("name")
                .withRequired(true)
                .withDataType(string)
                .withMemberType(STORED)
                .build();

        EntityType queryTarget = newEntityTypeBuilder()
                .withName("QueryTarget")
                .withAttributes(nameAttribute)
                .build();
        queryTarget.setMappedEntity(queryTarget);
        namespaceElements.put("QueryTarget", queryTarget);

        TransferObjectType queryTargetTO = newTransferObjectTypeBuilder()
                .withName("QueryTargetTO")
                .withMappedEntity(queryTarget)
                .withAttributes(newDataMemberBuilder()
                                        .withName("name")
                                        .withRequired(true)
                                        .withDataType(string)
                                        .withMemberType(MAPPED)
                                        .withBinding(nameAttribute)
                                        .build())
                .build();
        namespaceElements.put("QueryTargetTO", queryTargetTO);
    }

    private static void addHelper(Map<String, NamespaceElement> namespaceElements) {
        TransferObjectType queryInputTO = (TransferObjectType) namespaceElements.get("QueryInputTO");

        EntityType helper = newEntityTypeBuilder().withName("Helper").build();
        helper.setMapping(newMappingBuilder().withTarget(helper).build());
        namespaceElements.put("Helper", helper);

        DataMember pq = newDataMemberBuilder()
                .withName("pq")
                .withIsQuery(true)
                .withInput(queryInputTO)
                .withMemberType(DERIVED)
                .withGetterExpression("input.name")
                .withDataType((StringType) namespaceElements.get("string"))
                .build();
        pq.setBinding(pq);
        OneWayRelationMember cq = newOneWayRelationMemberBuilder()
                .withName("cq")
                .withIsQuery(true)
                .withInput(queryInputTO)
                .withMemberType(DERIVED)
                .withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withTarget((TransferObjectType) namespaceElements.get("QueryTargetTO"))
                .withGetterExpression("QueryTarget!filter(qi | qi.name == input.name)")
                .build();
        cq.setBinding(cq);

        TransferObjectType helperTO = newTransferObjectTypeBuilder()
                .withRelations(cq)
                .withAttributes(pq)
                .withQueries(pq, cq)
                .withName("HelperTO")
                .withMappedEntity(helper)
                .build();
        namespaceElements.put("HelperTO", helperTO);
    }

    private static void addTesterScript(Map<String, NamespaceElement> namespaceElements) {
        TransferObjectType testerTO = newTransferObjectTypeBuilder()
                .withName("TesterTO")
                .withOperations(
                        getTestOperation("testCq", "var HelperTO h = new HelperTO()\n" +
                                                   "return h.cq(new QueryInputTO(name = 'qt'))",
                                         -1, namespaceElements),
                        getTestOperation("testPq", "var HelperTO h = new HelperTO()\n" +
                                                   "var QueryTargetTO tr = new QueryTargetTO(name = h.pq(new QueryInputTO(name = 'qt')))\n" +
                                                   "return tr",
                                         1, namespaceElements))
                .build();
        namespaceElements.put("TesterTO", testerTO);
    }

    private static Operation getTestOperation(String operationName, String body, int outputUpper, Map<String, NamespaceElement> namespaceElements) {
        return newOperationBuilder()
                .withBody(body)
                .withBinding("")
                .withName(operationName)
                .withOperationType(STATIC)
                .withCustomImplementation(false)
                .withOutput(newParameterBuilder()
                                    .withName("output")
                                    .withLower(1).withUpper(outputUpper)
                                    .withTarget((Class) namespaceElements.get("QueryTargetTO"))
                                    .build())
                .build();
    }

    @Test
    public void testPrimitiveQueryCombinations(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();
        DateType dateType = newDateTypeBuilder().withName("Date").build();
        NumericType decimalType = newNumericTypeBuilder().withName("Decimal").withPrecision(15).withScale(5).build();
        EnumerationType enumerationType = newEnumerationTypeBuilder()
                .withName("Enum")
                .withMembers(newEnumerationMemberBuilder()
                                     .withName("E1")
                                     .withOrdinal(1)
                                     .build(),
                             newEnumerationMemberBuilder()
                                     .withName("E2")
                                     .withOrdinal(2)
                                     .build())
                .build();
        NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(15).withScale(0).build();
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        TimeType timeType = newTimeTypeBuilder().withName("Time").withBaseUnit(DurationType.SECOND).build();
        TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.MILLISECOND).build();
        CustomType gpsType = newCustomTypeBuilder().withName("Gps").build();

        TransferObjectType helper = newTransferObjectTypeBuilder()
                .withName("Helper")
                .withAttributes(createAttribute(booleanType),
                                createAttribute(dateType),
                                createAttribute(decimalType),
                                createAttribute(enumerationType),
                                createAttribute(integerType),
                                createAttribute(stringType),
                                createAttribute(timeType),
                                createAttribute(timestampType),
                                createAttribute(gpsType))
                .build();

        DataFeature booleanQuery = createQuery(booleanType, helper);
        DataFeature dateQuery = createQuery(dateType, helper);
        DataFeature decimalQuery = createQuery(decimalType, helper);
        DataFeature enumerationQuery = createQuery(enumerationType, helper);
        DataFeature integerQuery = createQuery(integerType, helper);
        DataFeature stringQuery = createQuery(stringType, helper);
        DataFeature timeQuery = createQuery(timeType, helper);
        DataFeature timestampQuery = createQuery(timestampType, helper);
        DataFeature gpsQuery = createQuery(gpsType, helper);

        EntityType tester = newEntityTypeBuilder()
                .withName("Tester")
                .withAttributes(booleanQuery, dateQuery, decimalQuery, enumerationQuery, integerQuery, stringQuery,
                                timeQuery, timestampQuery, gpsQuery)
                .withQueries(booleanQuery, dateQuery, decimalQuery, enumerationQuery, integerQuery, stringQuery,
                             timeQuery, timestampQuery, gpsQuery)
                .withOperations(newOperationBuilder()
                                        .withName("testOp")
                                        .withBinding("")
                                        .withStateful(true)
                                        .withOperationType(STATIC)
                                        .withCustomImplementation(false)
                                        .withOutput(newParameterBuilder()
                                                            .withName("output")
                                                            .withTarget(helper)
                                                            .withLower(1).withUpper(1)
                                                            .build())
                                        .withBody("var Tester t = new Tester()\n" +
                                                  "var M::Boolean b = t.booleanQuery(new M::Helper(booleanAttribute = true))\n" +
                                                  "var M::Date da = t.dateQuery(new M::Helper(dateAttribute = `2022-05-10`))\n" +
                                                  "var M::Decimal de = t.decimalQuery(new M::Helper(decimalAttribute = 10.5))\n" +
                                                  "var M::Enum e = t.enumQuery(new M::Helper(enumAttribute = M::Enum#E2))\n" +
                                                  "var M::Integer i = t.integerQuery(new M::Helper(integerAttribute = 5))\n" +
                                                  "var M::String s = t.stringQuery(new M::Helper(stringAttribute = 'str'))\n" +
                                                  "var M::Time ti = t.timeQuery(new M::Helper(timeAttribute = `10:30:00`))\n" +
                                                  "var M::Timestamp tt = t.timestampQuery(new M::Helper(timestampAttribute = `2022-05-10T10:30Z`))\n" +
                                                  "var M::Gps g = t.gpsQuery(new M::Helper(gpsAttribute = '123,456'))\n" +
                                                  "\n" +
                                                  "var M::Helper h = new M::Helper(\n" +
                                                  "    booleanAttribute = b,\n" +
                                                  "    dateAttribute = da,\n" +
                                                  "    decimalAttribute = de,\n" +
                                                  "    enumAttribute = e,\n" +
                                                  "    integerAttribute = i,\n" +
                                                  "    stringAttribute = s,\n" +
                                                  "    timeAttribute = ti,\n" +
                                                  "    timestampAttribute = tt,\n" +
                                                  "    gpsAttribute = g\n" +
                                                  ")\n" +
                                                  "return h")
                                        .build(),
                                newOperationBuilder()
                                        .withName("testOp1")
                                        .withBinding("")
                                        .withStateful(true)
                                        .withOperationType(STATIC)
                                        .withCustomImplementation(false)
                                        .withOutput(newParameterBuilder()
                                                            .withName("output")
                                                            .withTarget(helper)
                                                            .withLower(1).withUpper(1)
                                                            .build())
                                        .withBody("var Tester t = new Tester()\n" +
                                                  "var M::Boolean b = t.booleanQuery(new M::Helper(booleanAttribute = true)) or\n" +
                                                  "                   t.booleanQuery(new M::Helper(booleanAttribute = false))\n" +
                                                  "var M::Decimal de = t.decimalQuery(new M::Helper(decimalAttribute = 10.5)) + \n" +
                                                  "                    t.decimalQuery(new M::Helper(decimalAttribute = 20.4))\n" +
                                                  "var M::Integer i = t.integerQuery(new M::Helper(integerAttribute = 5)) -\n" +
                                                  "                   t.integerQuery(new M::Helper(integerAttribute = 2))" +
                                                  "var M::String s = t.stringQuery(new M::Helper(stringAttribute = 'str'))!first(1)\n" +
                                                  "\n" +
                                                  "var M::Helper h = new M::Helper(\n" +
                                                  "    booleanAttribute = b,\n" +
                                                  "    decimalAttribute = de,\n" +
                                                  "    integerAttribute = i,\n" +
                                                  "    stringAttribute = s\n" +
                                                  ")\n" +
                                                  "return h")
                                        .build())
                .build();
        tester.setMappedEntity(tester);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(
                        // types
                        booleanType, dateType, decimalType, enumerationType,
                        integerType, stringType, timeType, timestampType, gpsType,

                        // classes
                        helper, tester
                )
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());
        runtimeFixture.getDataTypeManager().registerCustomType((EDataType) runtimeFixture.getAsmUtils().resolve(MODEL_NAME + ".Gps").orElseThrow(),
                                             Gps.class.getName(),
                                             Collections.singletonList(new StringToGpsConverter()));

        Payload result = runtimeFixture.getOperationImplementations().get("testOp").apply(Payload.empty()).getAsPayload("output");

        assertTrue(result.getAs(Boolean.class, "booleanAttribute"));
        assertEquals(LocalDate.of(2022, 5, 10), result.getAs(LocalDate.class, "dateAttribute"));
        assertEquals(BigDecimal.valueOf(10.5), result.getAs(BigDecimal.class, "decimalAttribute"));
        assertEquals(2, result.getAs(Integer.class, "enumAttribute"));
        assertEquals(new BigInteger("5"), result.getAs(BigInteger.class, "integerAttribute"));
        assertEquals("str", result.getAs(String.class, "stringAttribute"));
        assertEquals(LocalTime.of(10, 30, 0), result.getAs(LocalTime.class, "timeAttribute"));
        assertEquals(LocalDateTime.of(2022, 5, 10, 10, 30), result.getAs(LocalDateTime.class, "timestampAttribute"));
        assertEquals(Gps.asString("123,456"), result.getAs(String.class, "gpsAttribute"));

        Payload result1 = runtimeFixture.getOperationImplementations().get("testOp1").apply(Payload.empty()).getAsPayload("output");
        assertTrue(result1.getAs(Boolean.class, "booleanAttribute"));
        assertEquals(new BigDecimal("30.9"), result1.getAs(BigDecimal.class, "decimalAttribute"));
        assertEquals(new BigInteger("3"), result1.getAs(BigInteger.class, "integerAttribute"));
        assertEquals("s", result1.getAs(String.class, "stringAttribute"));
    }

    private static DataFeature createAttribute(Primitive dateType) {
        return newDataMemberBuilder()
                .withName(dateType.getName().toLowerCase() + "Attribute")
                .withRequired(false)
                .withDataType(dateType)
                .withMemberType(TRANSIENT)
                .build();
    }

    private static DataFeature createQuery(Primitive dateType, TransferObjectType input) {
        String dataTypeName = dateType.getName().toLowerCase();
        return newDataMemberBuilder()
                .withName(dataTypeName + "Query")
                .withInput(input)
                .withIsQuery(true)
                .withRequired(false)
                .withDataType(dateType)
                .withMemberType(DERIVED)
                .withGetterExpression("input." + (dataTypeName + "Attribute"))
                .build();
    }

    @Test
    public void testStaticQueryForDataType(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        TransferObjectType queryInput = newTransferObjectTypeBuilder()
                .withName("QueryInput")
                .withAttributes(newDataMemberBuilder()
                                        .withName("attr")
                                        .withRequired(true)
                                        .withDataType(stringType)
                                        .withMemberType(TRANSIENT)
                                        .build())
                .build();

        DataMember query = newDataMemberBuilder()
                .withName("q")
                .withIsQuery(true)
                .withInput(queryInput)
                .withMemberType(DERIVED)
                .withDataType(stringType)
                .withGetterExpression("input.attr")
                .build();

        TransferObjectType ref = newTransferObjectTypeBuilder()
                .withName("Ref")
                .withAttributes(query)
                .withQueries(query)
                .build();


        TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withOperations(newOperationBuilder()
                                        .withName("testOp")
                                        .withBinding("")
                                        .withStateful(true)
                                        .withOperationType(STATIC)
                                        .withCustomImplementation(false)
                                        .withOutput(newParameterBuilder()
                                                            .withName("output")
                                                            .withTarget(queryInput)
                                                            .withLower(1).withUpper(1)
                                                            .build())
                                        .withBody("var String s = Ref.q(new QueryInput(attr = 'str'))\n" +
                                                  "var QueryInput qi = new QueryInput(attr = s)\n" +
                                                  "return qi")
                                        .build())
                .build();

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, queryInput, ref, tester)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass refType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Ref").orElseThrow();
        final EAttribute attrQType = refType.getEAllAttributes().stream().filter(r -> "q".equals(r.getName())).findAny().orElseThrow();

        final Payload match = runtimeFixture.getDao().getParameterizedStaticData(attrQType, Collections.singletonMap("attr", "str"));
        assertEquals("str", match.getAs(String.class, "q"));

        Payload result = runtimeFixture.getOperationImplementations().get("testOp").apply(Payload.empty()).getAsPayload("output");
        assertEquals("str", result.getAs(String.class, "attr"));
    }

    @Test
    public void testStaticQueryForTransferObject(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        TransferObjectType queryInput = newTransferObjectTypeBuilder()
                .withName("QueryInput")
                .withAttributes(newDataMemberBuilder()
                        .withName("attr")
                        .withRequired(true)
                        .withDataType(stringType)
                        .withMemberType(TRANSIENT)
                        .build())
                .build();


        DataMember qAttr = newDataMemberBuilder()
                .withName("test")
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();

        final EntityType q = newEntityTypeBuilder()
                .withName("Q")
                .withAttributes(qAttr)
                .build();
        useEntityType(q).withMapping(newMappingBuilder().withTarget(q).build()).build();

        final OneWayRelationMember query = newOneWayRelationMemberBuilder()
                .withName("q")
                .withIsQuery(true)
                .withLower(0).withUpper(-1)
                .withTarget(q)
                .withMemberType(MemberType.DERIVED)
                .withRelationKind(ASSOCIATION)
                .withGetterExpression(MODEL_NAME + "::Q!filter(p | p.test == input.attr)")
                .withInput(queryInput)
                .build();

        TransferObjectType ref = newTransferObjectTypeBuilder()
                .withName("Ref")
                .withRelations(query)
                .withQueries(query)
                .build();

        TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withOperations(newOperationBuilder()
                        .withName("testOp")
                        .withBinding("")
                        .withStateful(true)
                        .withOperationType(STATIC)
                        .withCustomImplementation(false)
                        .withOutput(newParameterBuilder()
                                .withName("output")
                                .withTarget(q)
                                .withLower(0).withUpper(-1)
                                .build())
                        .withBody(
                                "var Q[] values = Ref.q(new M::QueryInput(attr = 'str'))\n" +
                                        "return values")
                        .build())
                .build();

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, queryInput, q, ref, tester)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass qType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Q").orElseThrow();
        final EClass qTOType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Q").orElseThrow();

        final Payload data = runtimeFixture.getDao().create(qTOType, Payload.map(
                "test", "str"
        ), null);

        final EClass refType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Ref").orElseThrow();
        final EReference refQReference = refType.getEAllReferences().stream().filter(r -> "q".equals(r.getName())).findAny().orElseThrow();

        final List<Payload> listMatch = runtimeFixture.getDao().searchReferencedInstancesOf(refQReference, qTOType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "attr", "str"
                )).build());
        assertEquals(1, listMatch.size());
        assertEquals("str", listMatch.get(0).getAs(String.class, "test"));

        final long listMatchCount = runtimeFixture.getDao().countReferencedInstancesOf(refQReference, qTOType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "attr", "str"
                )).build());
        assertEquals(1, listMatchCount);

        final List<Payload> listUnMatch = runtimeFixture.getDao().searchReferencedInstancesOf(refQReference, qTOType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "attr", "str2"
                )).build());
        assertEquals(0, listUnMatch.size());

        final long listUnMatchCount = runtimeFixture.getDao().countReferencedInstancesOf(refQReference, qTOType, DAO.QueryCustomizer.<java.io.Serializable>builder()
                .parameters(ImmutableMap.of(
                        "attr", "str2"
                )).build());
        assertEquals(0, listUnMatchCount);

        List<Payload> testOpRes = new ArrayList<>(runtimeFixture.getOperationImplementations().get("testOp").apply(Payload.empty()).getAsCollectionPayload("output"));
        assertEquals(1, testOpRes.size());
        assertEquals("str", testOpRes.get(0).getAs(String.class, "test"));
    }

}
