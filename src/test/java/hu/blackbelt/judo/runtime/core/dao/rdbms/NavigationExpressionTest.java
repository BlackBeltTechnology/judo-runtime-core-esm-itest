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
import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.IdentifierProvider;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.NamespaceElement;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.ModelBuilder;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.structure.TwoWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.util.builder.*;
import hu.blackbelt.judo.meta.esm.type.*;
import hu.blackbelt.judo.meta.esm.type.util.builder.*;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;
import java.util.stream.Collectors;

import static com.google.common.collect.ImmutableSet.of;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class NavigationExpressionTest {
    private static final String MODEL_NAME = "M";
    private static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    private static final NumericType INTEGER = NumericTypeBuilder.create().withName("Integer").withPrecision(3).withScale(0).build();

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testCollectionToObjectNavigationFromSelf(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityA = EntityTypeBuilder.create()
                .withName("A")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityA.setMapping(MappingBuilder.create().withTarget(entityA).build());
        namespaceElements.add(entityA);

        final EntityType entityB = EntityTypeBuilder.create()
                .withName("B")
                .withRelations(
                        OneWayRelationMemberBuilder.create()
                                .withName("a")
                                .withMemberType(STORED)
                                .withRelationKind(AGGREGATION)
                                .withLower(1)
                                .withUpper(1)
                                .withCreateable(true)
                                .withTarget(entityA)
                                .build())
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityB.setMapping(MappingBuilder.create().withTarget(entityB).build());
        namespaceElements.add(entityB);


        final EntityType entityBase = EntityTypeBuilder.create()
                .withName("Base")
                .withRelations(
                        OneWayRelationMemberBuilder.create()
                                .withName("bs")
                                .withMemberType(STORED)
                                .withRelationKind(AGGREGATION)
                                .withLower(0)
                                .withUpper(-1)
                                .withCreateable(true)
                                .withTarget(entityB)
                                .build())
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("self.bs.a!sum(e | e.number)")
                                .build())
                .build();
        entityBase.setMapping(MappingBuilder.create().withTarget(entityBase).build());
        namespaceElements.add(entityBase);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityBaseEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();

        final Payload entityBasePayload = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("bs",
                        of(Payload.map("number", 1,
                                "a", Payload.map("number", 3)),
                                Payload.map("number", 2,
                                        "a", Payload.map("number", 4)))),
                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                .mask(Collections.singletonMap("testAttribute", true))
                                .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBasePayload);

        assertThat(entityBasePayload.getAs(Integer.class, "testAttribute"), equalTo(7));
    }

    @Test
    public void testCollectionToObjectNavigationFromAll(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityA = EntityTypeBuilder.create()
                .withName("A")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityA.setMapping(MappingBuilder.create().withTarget(entityA).build());
        namespaceElements.add(entityA);

        final EntityType entityBase = EntityTypeBuilder.create()
                .withName("Base")
                .withRelations(
                        OneWayRelationMemberBuilder.create()
                                .withName("a")
                                .withMemberType(STORED)
                                .withRelationKind(AGGREGATION)
                                .withLower(1)
                                .withUpper(1)
                                .withCreateable(true)
                                .withTarget(entityA)
                                .build())
                .build();
        entityBase.setMapping(MappingBuilder.create().withTarget(entityBase).build());
        namespaceElements.add(entityBase);

        final TransferObjectType derivedAttributeCollector = TransferObjectTypeBuilder.create()
                .withName("DerivedAttributeCollector")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("M::Base.a!sum(e | e.number)")
                                .build())
                .build();
        namespaceElements.add(derivedAttributeCollector);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityBaseEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();
        final EAttribute testEAttribute = runtimeFixture.getAsmUtils().resolveAttribute(MODEL_NAME + ".DerivedAttributeCollector#testAttribute").orElseThrow();

        final Payload entityBase1 = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("a", Payload.map("number", 1)), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBase1);

        final Payload entityBase2 = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("a", Payload.map("number", 2)), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBase2);

        final Payload entityBase3 = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("a", Payload.map("number", 3)), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBase3);

        assertThat(runtimeFixture.getDao().getStaticData(testEAttribute).getAs(Integer.class, "testAttribute"), equalTo(6));
    }

    @Test
    public void testCollectionToCollectionNavigationFromAll(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityB = EntityTypeBuilder.create()
                .withName("B")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityB.setMapping(MappingBuilder.create().withTarget(entityB).build());
        namespaceElements.add(entityB);

        final EntityType entityBase = EntityTypeBuilder.create()
                .withName("Base")
                .withRelations(
                        OneWayRelationMemberBuilder.create()
                                .withName("bs")
                                .withMemberType(STORED)
                                .withRelationKind(AGGREGATION)
                                .withLower(0)
                                .withUpper(-1)
                                .withCreateable(true)
                                .withTarget(entityB)
                                .build())
                .build();
        entityBase.setMapping(MappingBuilder.create().withTarget(entityBase).build());
        namespaceElements.add(entityBase);

        final TransferObjectType derivedAttributeCollector = TransferObjectTypeBuilder.create()
                .withName("DerivedAttributeCollector")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("M::Base.bs!sum(e | e.number)")
                                .build())
                .build();
        namespaceElements.add(derivedAttributeCollector);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityBaseEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();
        final EAttribute testEAttribute = runtimeFixture.getAsmUtils().resolveAttribute(MODEL_NAME + ".DerivedAttributeCollector#testAttribute").orElseThrow();

        final Payload entityBase1 = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("bs", of(Payload.map("number", 1), Payload.map("number", 2))), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBase1);

        final Payload entityBase2 = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("bs", of(Payload.map("number", 3), Payload.map("number", 4))), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBase2);

        final Payload entityBase3 = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("bs", of(Payload.map("number", 5), Payload.map("number", 6))), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBase3);

        assertThat(runtimeFixture.getDao().getStaticData(testEAttribute).getAs(Integer.class, "testAttribute"), equalTo(21));
    }

    @Test
    public void testObjectToContainerNavigationFromSelf(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityA = EntityTypeBuilder.create().withName("A").build();
        entityA.setMapping(MappingBuilder.create().withTarget(entityA).build());
        namespaceElements.add(entityA);

        final EntityType entityBase = EntityTypeBuilder.create()
                .withName("Base")
                .withRelations(
                        OneWayRelationMemberBuilder.create()
                                .withName("a")
                                .withMemberType(STORED)
                                .withRelationKind(COMPOSITION)
                                .withLower(1)
                                .withUpper(1)
                                .withCreateable(true)
                                .withTarget(entityA)
                                .build())
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build(),
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("self.a!container(M::Base).number")
                                .build())
                .build();
        entityBase.setMapping(MappingBuilder.create().withTarget(entityBase).build());
        namespaceElements.add(entityBase);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityBaseEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();

        final Payload entityBasePayload = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("a", Payload.empty(),
                        "number", 420), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.singletonMap("testAttribute", true))
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBasePayload);

        assertThat(entityBasePayload.getAs(Integer.class, "testAttribute"), equalTo(420));
    }

    @Test
    public void testObjectToObjectAsTypeFromSelf(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityNativeA = EntityTypeBuilder.create()
                .withName("NativeA")
                .withAbstract_(true)
                .build();
        entityNativeA.setMapping(MappingBuilder.create().withTarget(entityNativeA).build());
        namespaceElements.add(entityNativeA);

        final EntityType entityA = EntityTypeBuilder.create()
                .withName("A")
                .withGeneralizations(GeneralizationBuilder.create().withTarget(entityNativeA).build())
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityA.setMapping(MappingBuilder.create().withTarget(entityA).build());
        namespaceElements.add(entityA);

        final EntityType entityBase = EntityTypeBuilder.create()
                .withName("Base")
                .withRelations(
                        OneWayRelationMemberBuilder.create()
                                .withName("a")
                                .withMemberType(STORED)
                                .withRelationKind(AGGREGATION)
                                .withLower(1)
                                .withUpper(1)
                                .withCreateable(true)
                                .withTarget(entityNativeA)
                                .build())
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("self.a!asType(M::A).number")
                                .build())
                .build();
        entityBase.setMapping(MappingBuilder.create().withTarget(entityBase).build());
        namespaceElements.add(entityBase);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityBaseEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();
        final EClass entityAEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".A").orElseThrow();

        final UUID entityAID = runtimeFixture.getDao()
                .create(entityAEClass, Payload.map("number", 314), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build())
                .getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("{} created with id: {}", entityAEClass.getName(), entityAID);

        final Payload entityBasePayload = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("a", Payload.map(runtimeFixture.getIdProvider().getName(), entityAID)), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.singletonMap("testAttribute", true))
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBasePayload);

        assertThat(entityBasePayload.getAs(Integer.class, "testAttribute"), equalTo(314));
    }

    @Test
    public void testObjectToCollectionAsTypeFromSelf(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityNativeB = EntityTypeBuilder.create()
                .withName("NativeB")
                .withAbstract_(true)
                .build();
        entityNativeB.setMapping(MappingBuilder.create().withTarget(entityNativeB).build());
        namespaceElements.add(entityNativeB);

        final EntityType entityB = EntityTypeBuilder.create()
                .withName("B")
                .withGeneralizations(GeneralizationBuilder.create().withTarget(entityNativeB).build())
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityB.setMapping(MappingBuilder.create().withTarget(entityB).build());
        namespaceElements.add(entityB);

        final EntityType entityBase = EntityTypeBuilder.create()
                .withName("Base")
                .withRelations(
                        OneWayRelationMemberBuilder.create()
                                .withName("bs")
                                .withMemberType(STORED)
                                .withRelationKind(AGGREGATION)
                                .withLower(0)
                                .withUpper(-1)
                                .withCreateable(true)
                                .withTarget(entityNativeB)
                                .build())
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("self.bs!asCollection(M::B)!sum(e | e.number)")
                                .build())
                .build();
        entityBase.setMapping(MappingBuilder.create().withTarget(entityBase).build());
        namespaceElements.add(entityBase);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityBaseEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();
        final EClass entityBEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".B").orElseThrow();

        final UUID entityB1ID = runtimeFixture.getDao()
                .create(entityBEClass, Payload.map("number", 1), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build())
                .getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("{} created with id: {}", entityBEClass.getName(), entityB1ID);

        final UUID entityB2ID = runtimeFixture.getDao()
                .create(entityBEClass, Payload.map("number", 2), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build())
                .getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("{} created with id: {}", entityBEClass.getName(), entityB2ID);

        final UUID entityB3ID = runtimeFixture.getDao()
                .create(entityBEClass, Payload.map("number", 3), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build())
                .getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("{} created with id: {}", entityBEClass.getName(), entityB3ID);

        final Payload entityBasePayload = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("bs",
                        of(Payload.map(runtimeFixture.getIdProvider().getName(), entityB1ID),
                                Payload.map(runtimeFixture.getIdProvider().getName(), entityB2ID),
                                Payload.map(runtimeFixture.getIdProvider().getName(), entityB3ID))), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.singletonMap("testAttribute", true))
                        .build());
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBasePayload);

        assertThat(entityBasePayload.getAs(Integer.class, "testAttribute"), equalTo(6));
    }

    @Test
    public void testCollectionAsTypeFromAll(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityNativeA = EntityTypeBuilder.create()
                .withName("NativeA")
                .withAbstract_(true)
                .build();
        entityNativeA.setMapping(MappingBuilder.create().withTarget(entityNativeA).build());
        namespaceElements.add(entityNativeA);

        final EntityType entityA = EntityTypeBuilder.create()
                .withName("A")
                .withGeneralizations(GeneralizationBuilder.create().withTarget(entityNativeA).build())
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityA.setMapping(MappingBuilder.create().withTarget(entityA).build());
        namespaceElements.add(entityA);

        final TransferObjectType derivedAttributeCollector = TransferObjectTypeBuilder.create()
                .withName("DerivedAttributeCollector")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("M::NativeA!asCollection(M::A)!sum(e | e.number)")
                                .build())
                .build();
        namespaceElements.add(derivedAttributeCollector);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityAEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".A").orElseThrow();
        final EAttribute testEAttribute = runtimeFixture.getAsmUtils().resolveAttribute(MODEL_NAME + ".DerivedAttributeCollector#testAttribute").orElseThrow();

        final UUID entityA1ID = runtimeFixture.getDao()
                .create(entityAEClass, Payload.map("number", 1), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build())
                .getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("{} created with id: {}", entityAEClass.getName(), entityA1ID);

        final UUID entityA2ID = runtimeFixture.getDao()
                .create(entityAEClass, Payload.map("number", 2), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build())
                .getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("{} created with id: {}", entityAEClass.getName(), entityA2ID);

        final UUID entityA3ID = runtimeFixture.getDao()
                .create(entityAEClass, Payload.map("number", 3), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build())
                .getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("{} created with id: {}", entityAEClass.getName(), entityA3ID);

        assertThat(runtimeFixture.getDao().getStaticData(testEAttribute).getAs(Integer.class, "testAttribute"), equalTo(6));
    }

    @Test
    public void testObjectFilterFromSelf(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityBase = EntityTypeBuilder.create()
                .withName("Base")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .withRequired(true)
                                .build(),
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("self!filter(e | e.number == 100).number")
                                .build())
                .build();
        entityBase.setMapping(MappingBuilder.create().withTarget(entityBase).build());
        namespaceElements.add(entityBase);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityBaseEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();

        final Payload entityBasePayload1 = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("number", 25), null);
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBasePayload1);

        final Payload entityBasePayload2 = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("number", 100), null);
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBasePayload2);

        assertThat(entityBasePayload1.getAs(Integer.class, "testAttribute"), nullValue());
        assertThat(entityBasePayload2.getAs(Integer.class, "testAttribute"), equalTo(100));
    }

    @Test
    public void testObjectToObjectFilterFromSelf(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityA = EntityTypeBuilder.create()
                .withName("A")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityA.setMapping(MappingBuilder.create().withTarget(entityA).build());
        namespaceElements.add(entityA);

        final EntityType entityBase = EntityTypeBuilder.create()
                .withName("Base")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withMemberType(DERIVED)
                                .withDataType(INTEGER)
                                .withGetterExpression("self.a!filter(e | e.number == 100).number")
                                .build())
                .withRelations(
                        OneWayRelationMemberBuilder.create()
                                .withName("a")
                                .withMemberType(STORED)
                                .withRelationKind(AGGREGATION)
                                .withLower(1)
                                .withUpper(1)
                                .withCreateable(true)
                                .withTarget(entityA)
                                .build())
                .build();
        entityBase.setMapping(MappingBuilder.create().withTarget(entityBase).build());
        namespaceElements.add(entityBase);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityBaseEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();

        final Payload entityBase1Payload = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("a", Payload.map("number", 25)), null);
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBase1Payload);

        final Payload entityBase2Payload = runtimeFixture.getDao()
                .create(entityBaseEClass, Payload.map("a", Payload.map("number", 100)), null);
        log.debug("{} created with payload: {}", entityBaseEClass.getName(), entityBase2Payload);

        assertThat(entityBase1Payload.getAs(Integer.class, "testAttribute"), nullValue());
        assertThat(entityBase2Payload.getAs(Integer.class, "testAttribute"), equalTo(100));

    }

    @Test
    public void testNavigatingBetweenTwoWayRelations(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityA = EntityTypeBuilder.create()
                .withName("A")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build(),
                        DataMemberBuilder.create()
                                .withName("testAttribute_from_a")
                                .withDataType(INTEGER)
                                .withMemberType(DERIVED)
                                .withGetterExpression("self.bs.a!sum(e | e.number)")
                                .build(),
                        DataMemberBuilder.create()
                                .withName("testAttribute_from_a_to_b")
                                .withDataType(INTEGER)
                                .withMemberType(DERIVED)
                                .withGetterExpression("self.bs.a.bs!sum(e | e.number)")
                                .build())
                .build();
        entityA.setMapping(MappingBuilder.create().withTarget(entityA).build());
        namespaceElements.add(entityA);

        final EntityType entityB = EntityTypeBuilder.create()
                .withName("B")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build(),
                        DataMemberBuilder.create()
                                .withName("testAttribute_from_b")
                                .withDataType(INTEGER)
                                .withMemberType(DERIVED)
                                .withGetterExpression("self.a.bs!sum(e | e.number)")
                                .build(),
                        DataMemberBuilder.create()
                                .withName("testAttribute_from_b_to_a")
                                .withDataType(INTEGER)
                                .withMemberType(DERIVED)
                                .withGetterExpression("self.a.bs.a!sum(e | e.number)")
                                .build())
                .build();
        entityB.setMapping(MappingBuilder.create().withTarget(entityB).build());
        namespaceElements.add(entityB);

        final TwoWayRelationMember toA = TwoWayRelationMemberBuilder.create()
                .withName("a")
                .withTarget(entityA)
                .withLower(0)
                .withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();

        final TwoWayRelationMember toB = TwoWayRelationMemberBuilder.create()
                .withName("bs")
                .withTarget(entityB)
                .withLower(0)
                .withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(AGGREGATION)
                .build();

        toA.setPartner(toB);
        toB.setPartner(toA);

        entityA.getRelations().add(toB);
        entityB.getRelations().add(toA);

        final TransferObjectType derivedAttributeCollector = TransferObjectTypeBuilder.create()
                .withName("DerivedAttributeCollector")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute_from_all_b")
                                .withDataType(INTEGER)
                                .withMemberType(DERIVED)
                                .withGetterExpression("M::B.a.bs!sum(e | e.number)")
                                .build(),
                        DataMemberBuilder.create()
                                .withName("testAttribute_from_all_b_filtered")
                                .withDataType(INTEGER)
                                .withMemberType(DERIVED)
                                .withGetterExpression("M::B!filter(b | M::B.a.bs!contains(b))!sum(e | e.number)")
                                .build(),
                        DataMemberBuilder.create()
                                .withName("testAttribute_from_all_a")
                                .withDataType(INTEGER)
                                .withMemberType(DERIVED)
                                .withGetterExpression("M::A.bs.a!sum(e | e.number)")
                                .build())
                .build();
        namespaceElements.add(derivedAttributeCollector);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityAEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".A").orElseThrow();
        final EClass entityBEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".B").orElseThrow();

        final Payload entityAPayload = runtimeFixture.getDao()
                .create(entityAEClass, Payload.map("number", 10,
                        "bs", of(Payload.map("number", 1),
                                Payload.map("number", 2),
                                Payload.map("number", 3))), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(ImmutableMap.of(
                                "testAttribute_from_a", true,
                                "testAttribute_from_a_to_b", true))
                        .build());
        log.debug("{} created with payload: {}", entityAEClass.getName(), entityAPayload);

        assertThat(entityAPayload.getAs(Integer.class, "testAttribute_from_a"), equalTo(10));
        assertThat(entityAPayload.getAs(Integer.class, "testAttribute_from_a_to_b"), equalTo(6));

        final List<Payload> allOfEntityB = runtimeFixture.getDao().getAllOf(entityBEClass);
        final Set<Integer> testAttributeResults1 = allOfEntityB.stream()
                .map(b -> b.getAs(Integer.class, "testAttribute_from_b"))
                .collect(Collectors.toSet());
        final Set<Integer> testAttributeResults2 = allOfEntityB.stream()
                .map(b -> b.getAs(Integer.class, "testAttribute_from_b_to_a"))
                .collect(Collectors.toSet());
        assertThat(testAttributeResults1, equalTo(of(6)));
        assertThat(testAttributeResults2, equalTo(of(10)));

        final EAttribute testEAttribute1 = runtimeFixture.getAsmUtils().resolveAttribute("M.DerivedAttributeCollector#testAttribute_from_all_a").orElseThrow();
        final EAttribute testEAttribute2 = runtimeFixture.getAsmUtils().resolveAttribute("M.DerivedAttributeCollector#testAttribute_from_all_b_filtered").orElseThrow();
        final EAttribute testEAttribute3 = runtimeFixture.getAsmUtils().resolveAttribute("M.DerivedAttributeCollector#testAttribute_from_all_b").orElseThrow();
        assertThat(runtimeFixture.getDao().getStaticData(testEAttribute1).getAs(Integer.class, "testAttribute_from_all_a"), equalTo(10));
        assertThat(runtimeFixture.getDao().getStaticData(testEAttribute2).getAs(Integer.class, "testAttribute_from_all_b_filtered"), equalTo(6));
        assertThat(runtimeFixture.getDao().getStaticData(testEAttribute3).getAs(Integer.class, "testAttribute_from_all_b"), equalTo(6));
    }

    @Test
    public void testTwoWayNavigationLinkedToSort(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>(Collections.singleton(INTEGER));

        final EntityType entityA = EntityTypeBuilder.create()
                .withName("A")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityA.setMapping(MappingBuilder.create().withTarget(entityA).build());
        namespaceElements.add(entityA);

        final EntityType entityB = EntityTypeBuilder.create()
                .withName("B")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("number")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(INTEGER)
                                .build())
                .build();
        entityB.setMapping(MappingBuilder.create().withTarget(entityB).build());
        namespaceElements.add(entityB);

        final TwoWayRelationMember toA = TwoWayRelationMemberBuilder.create()
                .withName("a")
                .withTarget(entityA)
                .withLower(0)
                .withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();

        final TwoWayRelationMember toB = TwoWayRelationMemberBuilder.create()
                .withName("bs")
                .withTarget(entityB)
                .withLower(0)
                .withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(AGGREGATION)
                .build();

        toA.setPartner(toB);
        toB.setPartner(toA);

        entityA.getRelations().add(toB);
        entityB.getRelations().add(toA);

        final TransferObjectType derivedAttributeCollector = TransferObjectTypeBuilder.create()
                .withName("DerivedAttributeCollector")
                .withAttributes(
                        DataMemberBuilder.create()
                                .withName("testAttribute")
                                .withDataType(INTEGER)
                                .withMemberType(DERIVED)
                                .withGetterExpression("M::A.bs.a!sort(e | e.number desc)!sum(e | e.number)")
                                .build())
                .build();
        namespaceElements.add(derivedAttributeCollector);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass entityAEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".A").orElseThrow();

        final Payload entityAPayload = runtimeFixture.getDao()
                .create(entityAEClass, Payload.map("number", 10,
                        "bs", of(Payload.map("number", 1),
                                Payload.map("number", 2),
                                Payload.map("number", 3))), DAO.QueryCustomizer.<java.io.Serializable>builder()
                        .mask(Collections.emptyMap())
                        .build());
        log.debug("{} created with payload: {}", entityAEClass.getName(), entityAPayload);

        final EAttribute testEAttribute = runtimeFixture.getAsmUtils().resolveAttribute("M.DerivedAttributeCollector#testAttribute").orElseThrow();
        assertThat(runtimeFixture.getDao().getStaticData(testEAttribute).getAs(Integer.class, "testAttribute"), equalTo(10));
    }

    @Test
    public void testContainsFunction(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = StringTypeBuilder.create().withName("String").withMaxLength(255).build();
        BooleanType booleanType = BooleanTypeBuilder.create().withName("Boolean").build();

        EntityType b = newEntityTypeBuilder()
                .withName("B")
                .withAttributes(newDataMemberBuilder()
                                        .withName("name")
                                        .withDataType(stringType)
                                        .withMemberType(STORED)
                                        .withRequired(true)
                                        .build())
                .build();
        b.setMappedEntity(b);

        EntityType a = newEntityTypeBuilder()
                .withName("A")
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("bs")
                                       .withTarget(b)
                                       .withMemberType(STORED)
                                       .withLower(0).withUpper(-1)
                                       .withRelationKind(ASSOCIATION)
                                       .build(),
                               newOneWayRelationMemberBuilder()
                                       .withName("b")
                                       .withTarget(b)
                                       .withMemberType(STORED)
                                       .withLower(0).withUpper(1)
                                       .withRelationKind(ASSOCIATION)
                                       .build())
                .withAttributes(newDataMemberBuilder()
                                        .withName("containsTest")
                                        .withMemberType(DERIVED)
                                        .withDataType(booleanType)
                                        .withGetterExpression("self.bs!contains(M::B!any())")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("containsTest1")
                                        .withMemberType(DERIVED)
                                        .withDataType(booleanType)
                                        .withGetterExpression("self.bs!contains(self.b)")
                                        .build())
                .build();
        a.setMappedEntity(a);

        Model model = newModelBuilder()
                .withName("M")
                .withElements(stringType, booleanType, a, b)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass aEClass = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.A").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.B").orElseThrow();

        Payload payload = runtimeFixture.getDao().create(aEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        assertFalse(payload.getAs(Boolean.class, "containsTest"));
        assertFalse(payload.getAs(Boolean.class, "containsTest1"));

        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        UUID bId = runtimeFixture.getDao().create(bEClass, Payload.map("name", "test"), DAO.QueryCustomizer.<java.io.Serializable>builder().build())
                                 .getAs(idType, idName);

        Payload payload1 = runtimeFixture.getDao().create(aEClass, Payload.map("b", Payload.map(idName, bId),
                                                                               "bs", List.of(Payload.map(idName, bId))),
                                                          DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        assertTrue(payload1.getAs(Boolean.class, "containsTest"));
        assertTrue(payload1.getAs(Boolean.class, "containsTest1"));
    }

    @Test
    @Disabled("https://blackbelt.atlassian.net/browse/JNG-4986")
    public void testInheritedRelationNavigationAfterAny(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        System.setProperty("email", "test@employee");

        StringType stringType = StringTypeBuilder.create().withName("String").withMaxLength(255).build();

        EntityType b = newEntityTypeBuilder()
                .withName("B")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(STORED)
                        .withRequired(true)
                        .build())
                .build();
        b.setMappedEntity(b);

        EntityType pa = newEntityTypeBuilder()
                .withName("PA")
                .withAttributes(newDataMemberBuilder()
                        .withName("email")
                        .withDataType(stringType)
                        .withMemberType(STORED)
                        .withRequired(true)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                                .withName("bs")
                                .withTarget(b)
                                .withMemberType(STORED)
                                .withLower(0).withUpper(-1)
                                .withRelationKind(ASSOCIATION)
                                .build())
                .build();
        pa.setMappedEntity(pa);

        EntityType a = newEntityTypeBuilder()
                .withGeneralizations(newGeneralizationBuilder().withTarget(pa).build())
                .withName("A")
                .build();
        a.setMappedEntity(a);

        EntityType tester = newEntityTypeBuilder()
                .withName("Tester")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("AnyBFromAnyA")
                        .withTarget(b)
                        .withMemberType(DERIVED)
                        .withGetterExpression("M::A!filter(a | a.email == M::String!getVariable(\"ENVIRONMENT\", \"email\"))!any().bs!filter(b | b.name == \"sameName\")!any()")
                        .build())
                .build();

        Model model = newModelBuilder()
                .withName("M")
                .withElements(stringType, pa, a, b, tester)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass aEClass = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.A").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.B").orElseThrow();
        EClass testerEClass = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.Tester").orElseThrow();
        EReference anyBFromAnyAReference = runtimeFixture.getAsmUtils().resolveReference("M._default_transferobjecttypes.Tester#AnyBFromAnyA").orElseThrow();

        Payload aPayload = runtimeFixture.getDao().create(aEClass,
                Payload.map("email", "test@employee",
                        "bs", List.of(
                                Payload.map("name", "sameName"),
                                Payload.map("name", "sameName")
                        )
                ),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()
        );

        Payload testerPayload = runtimeFixture.getDao().create(testerEClass,
                Payload.empty(),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()
        );

        List<Payload> anyBFromAnyAPayload = runtimeFixture.getDao().getNavigationResultAt(testerPayload.getAs(idType, idName), anyBFromAnyAReference);
        assertFalse(anyBFromAnyAPayload.isEmpty());
        List<Payload> allB = runtimeFixture.getDao().getAllOf(bEClass);
        assertTrue(allB.stream().map(p -> p.getAs(idType, idName)).collect(Collectors.toSet()).contains(anyBFromAnyAPayload.get(0).getAs(idType, idName)));

        runtimeFixture.getDao().deleteAll(bEClass, allB.stream().map(p -> p.getAs(idType, idName)).collect(Collectors.toSet()));

        anyBFromAnyAPayload = runtimeFixture.getDao().getNavigationResultAt(testerPayload.getAs(idType, idName), anyBFromAnyAReference);
        assertTrue(anyBFromAnyAPayload.isEmpty());

        runtimeFixture.getDao().delete(aEClass, aPayload.getAs(idType, idName));

        anyBFromAnyAPayload = runtimeFixture.getDao().getNavigationResultAt(testerPayload.getAs(idType, idName), anyBFromAnyAReference);
        assertTrue(anyBFromAnyAPayload.isEmpty());

    }

}
