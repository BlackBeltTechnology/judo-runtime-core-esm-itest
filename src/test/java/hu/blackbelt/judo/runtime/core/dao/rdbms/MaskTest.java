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
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.testcontainers.shaded.com.google.common.collect.ImmutableMap;

import java.lang.Class;
import java.util.*;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsCollectionWithSize.hasSize;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MaskTest {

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
    void testSimpleFilter(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("Entity")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("upperName")
                        .withDataType(stringType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.name!upperCase()")
                        .build())
                .build();
        final EntityType containment = newEntityTypeBuilder()
                .withName("Containment")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("number")
                        .withDataType(integerType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        final EntityType reference = newEntityTypeBuilder()
                .withName("Reference")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("number")
                        .withDataType(integerType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(entity)
                .withMapping(newMappingBuilder()
                        .withTarget(entity)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("singleContainment")
                        .withTarget(containment)
                        .withLower(0).withUpper(1)
                        .withRelationKind(RelationKind.COMPOSITION)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("manyContainment")
                        .withTarget(containment)
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.COMPOSITION)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("singleReference")
                        .withTarget(reference)
                        .withLower(0).withUpper(1)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("manyReference")
                        .withTarget(reference)
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("singleContainmentName")
                        .withDataType(stringType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.singleContainment.name")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("singleReferenceName")
                        .withDataType(stringType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.singleReference.name")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("sumManyContainment")
                        .withDataType(integerType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.manyContainment!sum(c | c.number)")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("sumManyReference")
                        .withDataType(integerType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.manyReference!sum(r | r.number)")
                        .build())
                .build();

        final TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("entities")
                        .withLower(0).withUpper(-1)
                        .withTarget(entity)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withGetterExpression(MODEL_NAME + "::Entity")
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, integerType, entity, containment, reference, tester)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".Entity").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass referenceType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".Reference").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass testerType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (MODEL_NAME + ".Tester").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EReference entitiesReference = testerType.getEAllReferences().stream().filter(r -> "entities".equals(r.getName())).findAny().orElseThrow();

        final Payload r1 = runtimeFixture.getDao().create(referenceType, Payload.map(
                "name", "Reference1",
                "number", 100
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final Payload r2 = runtimeFixture.getDao().create(referenceType, Payload.map(
                "name", "Reference2",
                "number", 200
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final Payload r3 = runtimeFixture.getDao().create(referenceType, Payload.map(
                "name", "Reference3",
                "number", 300
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final Payload e1 = runtimeFixture.getDao().create(entityType, Payload.map(
                "name", "Entity1",
                "singleContainment", Payload.map(
                        "name", "SingleContainment",
                        "number", 1
                ),
                "manyContainment", Arrays.asList(
                        Payload.map(
                                "name", "ManyContainment1",
                                "number", 2
                        ),
                        Payload.map(
                                "name", "ManyContainment2",
                                "number", 3
                        )
                ),
                "singleReference", r1,
                "manyReference", Arrays.asList(r2, r3)
        ), null);
        e1.remove("__$created");
        e1.getAsPayload("singleContainment").remove("__$created");
        e1.getAsCollectionPayload("manyContainment").stream().forEach(p -> p.remove("__$created"));

        @SuppressWarnings("unused")
        final UUID e1Id = e1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final List<Payload> result0 = runtimeFixture.getDao().searchReferencedInstancesOf(entitiesReference, entitiesReference.getEReferenceType(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .build());
        log.debug("Result0: {}", result0);
        assertThat(result0, hasSize(1));
        assertThat(result0.get(0), equalTo(e1));

        final List<Payload> result1 = runtimeFixture.getDao().searchReferencedInstancesOf(entitiesReference, entitiesReference.getEReferenceType(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .withoutFeatures(true)
                .build());
        log.debug("Result1: {}", result1);
        final Payload expected1 = Payload.asPayload(e1);
        expected1.entrySet().removeIf(e -> !e.getKey().startsWith("__"));
        assertThat(result1, hasSize(1));
        assertThat(result1.get(0), equalTo(expected1));

        final List<Payload> result2 = runtimeFixture.getDao().searchReferencedInstancesOf(entitiesReference, entitiesReference.getEReferenceType(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        log.debug("Result2: {}", result2);
        final Payload expected2 = Payload.asPayload(e1);
        expected2.entrySet().removeIf(e -> !e.getKey().startsWith("__"));
        assertThat(result2, hasSize(1));
        assertThat(result2.get(0), equalTo(expected2));

        final List<Payload> result3 = runtimeFixture.getDao().searchReferencedInstancesOf(entitiesReference, entitiesReference.getEReferenceType(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(ImmutableMap.of(
                        "name", true,
                        "upperName", true
                ))
                .build());
        log.debug("Result3: {}", result3);
        final Payload expected3 = Payload.asPayload(e1);
        expected3.entrySet().removeIf(e -> !e.getKey().startsWith("__") &&
                !e.getKey().equals("name") &&
                !e.getKey().equals("upperName"));
        assertThat(result3, hasSize(1));
        assertThat(result3.get(0), equalTo(expected3));

        final List<Payload> result4 = runtimeFixture.getDao().searchReferencedInstancesOf(entitiesReference, entitiesReference.getEReferenceType(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(ImmutableMap.<String, Object>builder()
                        .put("name", true)
                        .put("upperName", true)
                        .put("singleContainment", ImmutableMap.of(
                                "name", true,
                                "number", true
                        ))
                        .put("manyContainment", ImmutableMap.of(
                                "name", true,
                                "number", true
                        ))
                        .put("sumManyContainment", true)
                        .put("sumManyReference", true)
                        .put("singleContainmentName", true)
                        .put("singleReferenceName", true)
                        .build())
                .build());
        log.debug("Result4: {}", result4);
        assertThat(result4, hasSize(1));
        assertThat(result4.get(0), equalTo(e1));

        final List<Payload> result5 = runtimeFixture.getDao().searchReferencedInstancesOf(entitiesReference, entitiesReference.getEReferenceType(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(ImmutableMap.<String, Object>builder()
                        .put("name", true)
                        .put("singleContainment", Collections.emptyMap())
                        .build())
                .build());
        log.debug("Result5: {}", result5);
        final Payload expected5 = Payload.asPayload(e1);
        expected5.entrySet().removeIf(e -> !e.getKey().startsWith("__") &&
                !e.getKey().equals("name") &&
                !e.getKey().equals("singleContainment"));
        expected5.getAsPayload("singleContainment").entrySet().removeIf(e -> !e.getKey().startsWith("__"));
        assertThat(result5, hasSize(1));
        assertThat(result5.get(0), equalTo(expected5));

        final List<Payload> result6 = runtimeFixture.getDao().searchReferencedInstancesOf(entitiesReference, entitiesReference.getEReferenceType(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(ImmutableMap.<String, Object>builder()
                        .put("singleContainment", Collections.singletonMap("name", true))
                        .build())
                .build());
        log.debug("Result6: {}", result6);
        final Payload expected6 = Payload.asPayload(e1);
        expected6.entrySet().removeIf(e -> !e.getKey().startsWith("__") &&
                !e.getKey().equals("singleContainment"));
        expected6.getAsPayload("singleContainment").entrySet().removeIf(e -> !e.getKey().startsWith("__") &&
                !e.getKey().equals("name"));
        assertThat(result6, hasSize(1));
        assertThat(result6.get(0), equalTo(expected6));
    }

    @Test
    void testMultiLevelMask(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        /////////////////////////////////////////
        // MODEL
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        EntityType a = newEntityTypeBuilder().withName("A").withAttributes(createNameAttribute(stringType)).build();
        a.setMappedEntity(a);
        EntityType b = newEntityTypeBuilder().withName("B").withAttributes(createNameAttribute(stringType)).build();
        a.setMappedEntity(a);
        EntityType c = newEntityTypeBuilder().withName("C").withAttributes(createNameAttribute(stringType)).build();
        a.setMappedEntity(a);

        a.getRelations().add(createAggregation(b, "b", 0, 1));
        a.getRelations().add(createAggregation(c, "cs", 0, -1));
        b.getRelations().add(createAggregation(c, "c", 0, 1));
        c.getRelations().add(createAggregation(c, "cs", 0, -1));

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, a, b, c)
                .build();

        /////////////////////////////////////////
        // DAO INIT + PREP
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass aClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EClass bClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();
        EClass cClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".C").orElseThrow();

        EReference aToBReference = runtimeFixture.getAsmReferenceOf(aClass, "b").orElseThrow();
        EReference aToCReference = runtimeFixture.getAsmReferenceOf(aClass, "cs").orElseThrow();
        EReference bToCReference = runtimeFixture.getAsmReferenceOf(bClass, "c").orElseThrow();
        EReference cToCReference = runtimeFixture.getAsmReferenceOf(cClass, "cs").orElseThrow();

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        /////////////////////////////////////////
        // OPERATIONS AND ASSERTS
        UUID aId = dao.create(aClass, Payload.map(
                "name", "a"
        ), null).getAs(idType, idName);

        UUID bId = dao.createNavigationInstanceAt(aId, aToBReference, Payload.map(
                "name", "b"
        ), null).getAs(idType, idName);
        UUID c1I = dao.createNavigationInstanceAt(aId, aToCReference, Payload.map(
                "name", "c_1"
        ), null).getAs(idType, idName);
        UUID c11Id = dao.createNavigationInstanceAt(c1I, cToCReference, Payload.map(
                "name", "c_1_1"
        ), null).getAs(idType, idName);

        UUID c2Id = dao.createNavigationInstanceAt(bId, bToCReference, Payload.map(
                "name", "c_2"
        ), null).getAs(idType, idName);

        UUID c21Id = dao.createNavigationInstanceAt(c2Id, cToCReference, Payload.map(
                "name", "c_2_1"
        ), null).getAs(idType, idName);
        UUID c22Id = dao.createNavigationInstanceAt(c2Id, cToCReference, Payload.map(
                "name", "c_2_2"
        ), null).getAs(idType, idName);
        UUID c23Id = dao.createNavigationInstanceAt(c2Id, cToCReference, Payload.map(
                "name", "c_2_3"
        ), null).getAs(idType, idName);

        UUID c211Id = dao.createNavigationInstanceAt(c21Id, cToCReference, Payload.map(
                "name", "c_2_1_1"
        ), null).getAs(idType, idName);
        UUID c221Id = dao.createNavigationInstanceAt(c22Id, cToCReference, Payload.map(
                "name", "c_2_2_1"
        ), null).getAs(idType, idName);
        UUID c231Id = dao.createNavigationInstanceAt(c23Id, cToCReference, Payload.map(
                "name", "c_2_3_1"
        ), null).getAs(idType, idName);

        Map<String, Object> mask = Map.of(
                "name", true,
                "b", Map.of(
                        "name", true,
                        "c", Map.of(
                                "name", true,
                                "cs", Map.of(
                                        "name", true,
                                        "cs", Map.of(
                                                "name", true
                                        )
                                )
                        )
                ),
                "cs", Map.of(
                        "name", true,
                        "cs", Map.of(
                                "name", true,
                                "cs", Map.of(
                                        "name", true
                                )
                        )
                )
        );

        Optional<Payload> result = dao.searchByIdentifier(aClass, aId, DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        Optional<Payload> resultWithMask = dao.searchByIdentifier(aClass, aId, DAO.QueryCustomizer.<java.io.Serializable>builder().mask(mask).build());

        assertTrue(result.isPresent());
        assertTrue(resultWithMask.isPresent());

        log.debug(result.get().toString());
        log.debug(resultWithMask.get().toString());
        assertThat(result.get(), equalTo(resultWithMask.get()));
    }

    private static OneWayRelationMember createAggregation(EntityType target, String name, int lower, int upper) {
        return newOneWayRelationMemberBuilder()
                .withName(name)
                .withTarget(target)
                .withLower(lower).withUpper(upper)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.AGGREGATION)
                .build();
    }

    private static DataMember createNameAttribute(StringType stringType) {
        return newDataMemberBuilder()
                .withName("name")
                .withRequired(true)
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();
    }

}
