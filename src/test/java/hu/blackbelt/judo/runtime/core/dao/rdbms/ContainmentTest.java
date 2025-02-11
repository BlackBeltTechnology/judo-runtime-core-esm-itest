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

import hu.blackbelt.judo.dao.api.*;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.util.builder.EntityTypeBuilder;
import hu.blackbelt.judo.meta.esm.type.Primitive;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.hamcrest.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.ASSOCIATION;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static java.util.stream.Collectors.toList;
import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.core.IsNull.nullValue;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class ContainmentTest {

    public static final String MODEL_NAME = "C";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    private JudoRuntimeFixture runtimeFixture;

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        this.runtimeFixture = runtimeFixture;
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getEsmModel() {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        EntityType containmentTarget = createEntityWithNameAttribute("ContainmentTarget", stringType, "containmentTargetName")
                .withAttributes(newDataMemberBuilder()
                        .withName("container1Name")
                        .withMemberType(DERIVED)
                        .withDataType(stringType)
                        .withGetterExpression("self.container1.container1Name")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("container3Name")
                        .withMemberType(DERIVED)
                        .withDataType(stringType)
                        .withGetterExpression("self.container3.container3Name")
                        .build())
                .build();

        EntityType container1 = createEntityWithNameAttribute("Container1", stringType, "container1Name")
                .withRelations(getContainmentTo(containmentTarget, "containmentOptional", 0, 1),
                        getContainmentTo(containmentTarget, "containmentMulti", 0, -1),
                        getContainmentTo(containmentTarget, "containmentOptional1", 0, 1),
                        getContainmentTo(containmentTarget, "containmentMulti1", 0, -1))
                .build();

        EntityType container2 = createEntityWithNameAttribute("Container2", stringType, "container2Name")
                .withRelations(getContainmentTo(containmentTarget, "containmentRequired", 1, 1))
                .build();

        EntityType container3 = createEntityWithNameAttribute("Container3", stringType, "container3Name")
                .withRelations(getContainmentTo(containmentTarget, "containmentOptional", 0, 1),
                        getContainmentTo(containmentTarget, "containmentMulti", 0, -1))
                .build();

        containmentTarget.getRelations().addAll(List.of(
                newOneWayRelationMemberBuilder()
                        .withName("container1")
                        .withMemberType(DERIVED)
                        .withLower(1).withUpper(1)
                        .withTarget(container1)
                        .withRelationKind(ASSOCIATION)
                        .withGetterExpression("self!container(" + getModelName() + "::Container1)")
                        .build(),
                newOneWayRelationMemberBuilder()
                        .withName("container3")
                        .withMemberType(DERIVED)
                        .withLower(1).withUpper(1)
                        .withTarget(container3)
                        .withRelationKind(ASSOCIATION)
                        .withGetterExpression("self!container(" + getModelName() + "::Container3)")
                        .build()
        ));

        EntityType i1 = createEntityWithNameAttribute("I1", stringType, "i1Name").build();

        EntityType c1 = createEntityWithNameAttribute("C1", stringType, "c1Name", containmentTarget)
                .withRelations(getContainmentTo(i1, "i1Optional", 0, 1))
                .build();
        EntityType c2 = createEntityWithNameAttribute("C2", stringType, "c2Name", containmentTarget).build();

        EntityType d1isC1 = createEntityWithNameAttribute("D1", stringType, "d1Name", c1)
                .withRelations(getContainmentTo(i1, "i1Multi", 0, -1))
                .build();
        EntityType d2IsC1C2 = createEntityWithNameAttribute("D2", stringType, "d2Name", c1, c2).build();

        EntityType related = createEntityWithNameAttribute("Related", stringType, "relatedName")
                .withRelations(newOneWayRelationMemberBuilder()
                                .withName("relation")
                                .withMemberType(STORED)
                                .withLower(1).withUpper(1)
                                .withRelationKind(ASSOCIATION)
                                .withTarget(containmentTarget)
                                .build(),
                        newOneWayRelationMemberBuilder()
                                .withName("relationD1")
                                .withTarget(d1isC1)
                                .withMemberType(STORED)
                                .withLower(0).withUpper(1)
                                .withRelationKind(ASSOCIATION)
                                .build(),
                        newOneWayRelationMemberBuilder()
                                .withName("multiRelation")
                                .withMemberType(STORED)
                                .withLower(0).withUpper(-1)
                                .withRelationKind(ASSOCIATION)
                                .withTarget(containmentTarget)
                                .build())
                .build();

        return newModelBuilder()
                .withElements(stringType, container1, container3, container2, containmentTarget, related, c1, c2, d1isC1, d2IsC1C2, i1)
                .withName(getModelName())
                .build();
    }

    private OneWayRelationMember getContainmentTo(EntityType target, String name, int lower, int upper) {
        return newOneWayRelationMemberBuilder()
                .withName(name)
                .withTarget(target)
                .withLower(lower).withUpper(upper)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
    }

    private EntityTypeBuilder createEntityWithNameAttribute(String entityName, StringType stringType, String attributeName, EntityType... parents) {
        EntityTypeBuilder entityTypeBuilder = newEntityTypeBuilder()
                .withName(entityName)
                .withAttributes(newDataMemberBuilder()
                        .withName(attributeName)
                        .withRequired(true)
                        .withDataType(stringType)
                        .withMemberType(STORED)
                        .build());
        if (parents != null) {
            entityTypeBuilder.withGeneralizations(Arrays.stream(parents).map(e -> newGeneralizationBuilder().withTarget(e).build()).collect(toList())).build();
        }
        EntityType entityType = entityTypeBuilder.build();
        entityType.setMappedEntity(entityType);
        return EntityTypeBuilder.use(entityType);
    }

    @Test
    public void testContainmentCreatedBeforeContainer() {
        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass container1Type = getClass("Container1");
        EClass containmentTargetType = getClass("ContainmentTarget");
        EClass c1Type = getClass("C1");
        EClass d1Type = getClass("D1");
        EClass d2Type = getClass("D2");

        EReference containmentOptionalEReference = getReference(container1Type, "containmentOptional");
        EReference containmentMultiEReference = getReference(container1Type, "containmentMulti");

        UUID container1Id = dao.create(container1Type, map("container1Name", "CO"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        UUID containmentTargetId = dao.create(containmentTargetType, map("containmentTargetName", "CT"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID d1Id = dao.create(d1Type, map(
                "d1Name", "D1",
                "c1Name", "C1_I",
                "containmentTargetName", "CT_I"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID d2Id = dao.create(d2Type, map(
                "d2Name", "D2",
                "c1Name", "C1_I1",
                "c2Name", "C2_I",
                "containmentTargetName", "CT_I1"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containmentTarget1Id = dao.create(containmentTargetType, map("containmentTargetName", "CT1"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        UUID containmentTarget2Id = dao.create(containmentTargetType, map("containmentTargetName", "CT2"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        dao.create(container1Type, map(
                "container1Name", "CO",
                "containmentOptional", dao.getByIdentifier(containmentTargetType, containmentTarget2Id).orElseThrow()
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        dao.setReference(containmentOptionalEReference, container1Id, Collections.singleton(containmentTargetId));
        dao.setReference(containmentMultiEReference, container1Id, Arrays.asList(containmentTargetId, containmentTarget1Id, d1Id, d2Id));
        dao.delete(d1Type, d1Id);

        List<Payload> allContainers = dao.getAllOf(container1Type);
        log.debug("Containers: {}", allContainers);
        log.debug("Child containments: {}", dao.getAllOf(c1Type));
    }

    @Test
    public void testContainmentInRelation() {
        EClass c1Type = getClass("C1");
        EClass d1Type = getClass("D1");
        EClass relatedType = getClass("Related");
        EClass container1Type = getClass("Container1");
        EClass i1Type = getClass("I1");

        EReference relationRef = getReference(relatedType, "relation");
        EReference relationD1Ref = getReference(relatedType, "relationD1");
        EReference multiRelationRef = getReference(relatedType, "multiRelation");
        EReference containmentOptionalEReference = getReference(container1Type, "containmentOptional");
        EReference containmentMultiEReference = getReference(container1Type, "containmentMulti");

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        UUID c1Id = dao.create(c1Type, map(
                "c1Name", "C1",
                "containmentTargetName", "CT_I"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID d1Id = dao.create(d1Type, map(
                "d1Name", "D1",
                "c1Name", "C1_I",
                "containmentTargetName", "CT_I1"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID d1Id1 = dao.create(d1Type, map(
                "d1Name", "D11",
                "c1Name", "C1_I1",
                "containmentTargetName", "CT_I2"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID d1Id2 = dao.create(d1Type, map(
                "d1Name", "D12",
                "c1Name", "C1_I2",
                "containmentTargetName", "CT_I3"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID relatedId = dao.create(relatedType, map(
                "relatedName", "R",
                "relation", dao.getByIdentifier(d1Type, d1Id).orElseThrow()
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        dao.setReference(relationRef, relatedId, Collections.singleton(d1Id));
        dao.setReference(relationD1Ref, relatedId, Collections.singleton(d1Id));
        dao.setReference(multiRelationRef, relatedId, Arrays.asList(d1Id1, d1Id2));

        UUID container1Id = dao.create(container1Type, map("container1Name", "CO"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        dao.setReference(containmentOptionalEReference, container1Id, Collections.singleton(d1Id));
        dao.setReference(containmentMultiEReference, container1Id, Arrays.asList(d1Id1, d1Id2));

        UUID i1Id = dao.create(i1Type, map("i1Name", "I1"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        UUID i1Id1 = dao.create(i1Type, map("i1Name", "I11"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        UUID i1Id2 = dao.create(i1Type, map("i1Name", "I12"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        dao.update(d1Type, map(
                idName, d1Id,
                "d1Name", "D1Name-Updated"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().mask(Collections.emptyMap()).build());

        dao.setReference(getReference(c1Type, "i1Optional"), c1Id, Collections.singletonList(i1Id));
        dao.setReference(getReference(d1Type, "i1Multi"), d1Id, Arrays.asList(i1Id1, i1Id2));
        dao.setReference(getReference(d1Type, "i1Multi"), d1Id, Arrays.asList(i1Id1, i1Id2));

        Payload d1Result = dao.getNavigationResultAt(relatedId, relationD1Ref).get(0);
        log.debug("Containments as relation: {} ", dao.getNavigationResultAt(relatedId, relationRef));
        log.debug("D1 containment as relation: {} ", d1Result);
        assertThat(d1Result.getAs(String.class, "d1Name"), is("D1Name-Updated"));
    }

    @Test
    public void testContainment() {
        EClass container1Type = getClass("Container1");
        EClass container3Type = getClass("Container3");
        EClass containmentTargetType = getClass("ContainmentTarget");
        EReference containmentOptionalOfContainer1 = getReference(container1Type, "containmentOptional");
        EReference containmentMultiOfContainer1 = getReference(container1Type, "containmentMulti");
        EReference containmentOptional1OfContainer1 = getReference(container1Type, "containmentOptional1");
        EReference containmentMulti1OfContainer1 = getReference(container1Type, "containmentMulti1");
        EReference containmentOptionalOfContainer3 = getReference(container3Type, "containmentOptional");
        EReference containmentMultiOfContainer3 = getReference(container3Type, "containmentMulti");

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        UUID container1Id = dao.create(container1Type, map(
                "container1Name", "CRO"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID container2Id = dao.create(container3Type, map("container3Name", "CRM"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containment1Id = dao.createNavigationInstanceAt(container1Id, containmentOptionalOfContainer1, map(
                "containmentTargetName", "C1"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containment5Id = dao.createNavigationInstanceAt(container1Id, containmentMultiOfContainer1, map(
                "containmentTargetName", "C5"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containment6Id = dao.createNavigationInstanceAt(container1Id, containmentMultiOfContainer1, map(
                "containmentTargetName", "C6"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containment2Id = dao.createNavigationInstanceAt(container1Id, containmentOptional1OfContainer1, map(
                "containmentTargetName", "C2"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containment7Id = dao.createNavigationInstanceAt(container1Id, containmentMulti1OfContainer1, map(
                "containmentTargetName", "C7"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containment3Id = dao.createNavigationInstanceAt(container2Id, containmentOptionalOfContainer3, map(
                "containmentTargetName", "C3"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containment8Id = dao.createNavigationInstanceAt(container2Id, containmentMultiOfContainer3, map(
                "containmentTargetName", "C8"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID containment4Id = dao.create(containmentTargetType, map("containmentTargetName", "C4"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        log.debug("Running query to get list of containments...");

        final List<Payload> containments = dao.getAllOf(containmentTargetType);

        log.debug("Containments: {}", containments);

        final Optional<Payload> containment1Loaded = containments.stream().filter(c -> containment1Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment2Loaded = containments.stream().filter(c -> containment2Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment3Loaded = containments.stream().filter(c -> containment3Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment4Loaded = containments.stream().filter(c -> containment4Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment5Loaded = containments.stream().filter(c -> containment5Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment6Loaded = containments.stream().filter(c -> containment6Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment7Loaded = containments.stream().filter(c -> containment7Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment8Loaded = containments.stream().filter(c -> containment8Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();

        assertThat(containment1Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C1"));
        assertThat(containment1Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("CRO"));
        assertThat(containment1Loaded.orElseThrow().getAs(String.class, "container3Name"), nullValue());

        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C2"));
        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("CRO"));
        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "container3Name"), nullValue());

        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C3"));
        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "container1Name"), nullValue());
        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "container3Name"), equalTo("CRM"));

        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C4"));
        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "container1Name"), nullValue());
        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "container3Name"), nullValue());

        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C5"));
        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("CRO"));
        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "container3Name"), nullValue());

        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C6"));
        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("CRO"));
        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "container3Name"), nullValue());

        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C7"));
        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("CRO"));
        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "container3Name"), nullValue());

        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C8"));
        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "container1Name"), nullValue());
        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "container3Name"), equalTo("CRM"));
    }

    @Test
    @Disabled("https://blackbelt.atlassian.net/browse/JNG-4286, https://blackbelt.atlassian.net/browse/JNG-4285")
    public void testOptionalContainment() {
        EClass container1Type = getClass("Container1");
        EClass containmentType = getClass("ContainmentTarget");
        EReference containmentOptional = getReference(container1Type, "containmentOptional");

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        UUID container1Id = dao.create(container1Type, map(
                "container1Name", "container"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        // #1 Create
        UUID containmentC1Id = dao.createNavigationInstanceAt(container1Id, containmentOptional, map(
                "containmentTargetName", "C1"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().mask(Collections.emptyMap()).build()).getAs(idType, idName);

        List<Payload> containmentsOfContainerAfterCreate = dao.getNavigationResultAt(container1Id, containmentOptional);
        assertEquals(1, containmentsOfContainerAfterCreate.size());
        assertEquals(containmentC1Id, containmentsOfContainerAfterCreate.get(0).getAs(idType, idName));

        // #2 Create on non-empty relation
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> dao.createNavigationInstanceAt(container1Id, containmentOptional, map(
                        "containmentTargetName", "C2"
                ), DAO.QueryCustomizer.<java.io.Serializable>builder().mask(Collections.emptyMap()).build()).getAs(idType, idName)
        );
        assertThat(exception, CoreMatchers.instanceOf(IllegalArgumentException.class));
        assertThat(exception.getMessage(), CoreMatchers.containsString("Containment already set"));

        List<Payload> containmentsOfContainerAfterCreate1 = dao.getNavigationResultAt(container1Id, containmentOptional);
        assertEquals(1, containmentsOfContainerAfterCreate1.size());
        assertEquals(containmentC1Id, containmentsOfContainerAfterCreate1.get(0).getAs(idType, idName));

        // #3 Update
        dao.update(containmentType, map(
                idName, containmentC1Id,
                "containmentTargetName", "C1 update"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().mask(Collections.emptyMap()).build());

        assertEquals("C1 update", dao.getNavigationResultAt(container1Id, containmentOptional).get(0).getAs(String.class, "containmentTargetName"));

        // #4 Unset // TODO: JNG-4286
        assertThrows(RuntimeException.class, () -> dao.unsetReference(containmentOptional, container1Id));

        assertEquals(1, dao.getNavigationResultAt(container1Id, containmentOptional).size());
        assertTrue(dao.getByIdentifier(containmentType, containmentC1Id).isPresent());

        // #5 Set
        UUID containmentC3Id = dao.create(containmentType, map(
                "containmentTargetName", "C3"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        // TODO: JNG-4285
        assertThrows(RuntimeException.class, () -> dao.setReference(containmentOptional, container1Id, Collections.singleton(containmentC3Id)));
        assertEquals(1, dao.getNavigationResultAt(container1Id, containmentOptional).size());

        // #6 Delete
        dao.delete(container1Type, container1Id);
        assertTrue(dao.getByIdentifier(container1Type, container1Id).isEmpty());
        assertTrue(dao.getByIdentifier(containmentType, containmentC1Id).isEmpty());
    }

    @Test
    @Disabled("https://blackbelt.atlassian.net/browse/JNG-4285, https://blackbelt.atlassian.net/browse/JNG-4286")
    public void testRequiredContainment() {

        EClass container2Type = getClass("Container2");
        EClass containmentType = getClass("ContainmentTarget");
        EReference containmentRequiredReference = getReference(container2Type, "containmentRequired");

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        //1# Create without required relation
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> dao.create(container2Type, Payload.map("container2Name", "container2"), DAO.QueryCustomizer.<java.io.Serializable>builder().build()));

        assertTrue(exception.getMessage().contains("There is missing mandatory attribute/reference"));

        //2# Create with required relation
        Payload container2 = dao.create(
                container2Type,
                Payload.map(
                        "container2Name", "container2",
                        "containmentRequired", map("containmentTargetName", "C1")
                ),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()
        );
        UUID container2ID = container2.getAs(idType, idName);

        UUID containmentC1ID = container2.getAsPayload("containmentRequired").getAs(idType, idName);

        //3# Create on non-empty relation
        exception = assertThrows(IllegalArgumentException.class,
                () -> dao.createNavigationInstanceAt(container2ID, containmentRequiredReference,
                        map("containmentTargetName", "C2"),
                        DAO.QueryCustomizer.<java.io.Serializable>builder().build()
                )
        );
        assertTrue(exception.getMessage().contains("Containment already set"));

        assertEquals(containmentC1ID,
                dao.getNavigationResultAt(container2ID, containmentRequiredReference).get(0)
                        .getAs(idType, idName)
        );

        //4# Update
        dao.update(
                containmentType,
                Payload.map(
                        idName, containmentC1ID,
                        "containmentTargetName", "C1 update"
                ),
                DAO.QueryCustomizer.<java.io.Serializable>builder().mask(Collections.emptyMap()).build()
        );

        assertEquals(
                "C1 update",
                dao.getNavigationResultAt(container2ID, containmentRequiredReference).get(0).getAs(String.class, "containmentTargetName")
        );

        //5# Set
        UUID containmentC3ID = dao.create(containmentType,
                map("containmentTargetName", "C3"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        // TODO: JNG-4285: set should not be allowed, exception is thrown but for different reason
        assertThrows(RuntimeException.class, () -> dao.setReference(containmentRequiredReference, container2ID, Collections.singleton(containmentC3ID)));
        assertEquals(1, dao.getNavigationResultAt(container2ID, containmentRequiredReference).size());

        //6# Unset
        // TODO : JNG-4286: unset should not be allowed, exception is thrown but for different reason
        assertThrows(RuntimeException.class,() -> dao.unsetReference(containmentRequiredReference, container2ID));
        assertEquals(
                containmentC1ID,
                dao.getNavigationResultAt(container2ID, containmentRequiredReference).get(0).getAs(idType, idName)
        );

        assertThrows(RuntimeException.class,
                () -> dao.deleteNavigationInstanceAt(container2ID, containmentRequiredReference, map(idName, containmentC1ID))
        );
        assertThrows(RuntimeException.class, () -> dao.delete(containmentType, containmentC1ID));
        assertEquals(1, dao.getNavigationResultAt(container2ID, containmentRequiredReference).size());
        assertEquals(containmentC1ID, dao.getNavigationResultAt(container2ID, containmentRequiredReference).get(0).getAs(idType, idName));
    }

    @Test
    @Disabled("https://blackbelt.atlassian.net/browse/JNG-4285, https://blackbelt.atlassian.net/browse/JNG-4288")
    public void testMultiContainment() {

        EClass container3Type = getClass("Container3");
        EClass containmentType = getClass("ContainmentTarget");
        EReference containmentMultiReference = getReference(container3Type, "containmentMulti");

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        //1# Create in the wrong way
        dao.create(containmentType,
                map("containmentTargetName", "containmentList1"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        dao.create(containmentType,
                map("containmentTargetName", "containmentList2"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        dao.create(containmentType,
                map("containmentTargetName", "containmentList3"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        List<Payload> containments = runtimeFixture.getDao().getAllOf(containmentType);

        //TODO : JNG-4285
        assertThrows(RuntimeException.class, () -> dao.create(
                container3Type,
                Payload.map("container1Name", "container1Name",
                        "containmentMulti", containments),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()
        ).getAs(idType, idName));
        assertEquals(0, dao.getAllOf(container3Type).size());

        //2# Create
        UUID container3ID = dao.create(
                container3Type,
                map("container3Name", "container3Name",
                        "containmentMulti", List.of(
                                map("containmentTargetName", "containmentList1"),
                                map("containmentTargetName", "containmentList2"),
                                map("containmentTargetName", "containmentList3")
                        )),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()
        ).getAs(idType, idName);


        //3# Add in a wrong way
        UUID containment4ID = dao.create(containmentType,
                map("containmentTargetName", "containmentList4"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        //TODO : JNG-4285
        assertThrows(RuntimeException.class, () -> dao.addReferences(containmentMultiReference, container3ID, Collections.singleton(containment4ID)));
        assertFalse(dao.getNavigationResultAt(container3ID, containmentMultiReference).stream().map(c->c.getAs(idType,idName)).collect(toList()).contains(containment4ID));

        //4# Create additional
        UUID containment5ID = dao.createNavigationInstanceAt(
                        container3ID,
                        containmentMultiReference,
                        map("containmentTargetName", "containmentList5"),
                        DAO.QueryCustomizer.<java.io.Serializable>builder().build())
                .getAs(idType, idName);
        assertEquals(4, dao.getNavigationResultAt(container3ID, containmentMultiReference).size());

        //5# Update
        runtimeFixture.getDao().update(containmentType, Payload.map(
                idName, containment5ID,
                "containmentTargetName", "containmentList5 updated"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        assertTrue(
                dao.getNavigationResultAt(container3ID, containmentMultiReference).stream()
                        .anyMatch(c -> "containmentList5 updated".equals(c.getAs(String.class, "containmentTargetName")))
        );

        //6# Remove //TODO JNG-4288
        assertThrows(RuntimeException.class, () -> dao.removeReferences(containmentMultiReference, container3ID, dao.getNavigationResultAt(
                container3ID, containmentMultiReference).stream().map(c -> c.getAs(idType, idName)).collect(toList())));

        //7# Delete C5
        dao.delete(containmentType, containment5ID);
        assertFalse(
                dao.getNavigationResultAt(container3ID, containmentMultiReference).stream()
                        .anyMatch(c -> (containment5ID).equals(c.getAs(idType, idName)))
        );
        assertEquals(3, dao.getNavigationResultAt(container3ID, containmentMultiReference).size());

        //8# Set
        UUID List6ID = dao.create(containmentType,
                map("containmentTargetName", "containmentList6"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        UUID List7ID = dao.create(containmentType,
                map("containmentTargetName", "containmentList7"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);
        UUID List8ID = dao.create(containmentType,
                map("containmentTargetName", "containmentList8"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        Set<UUID> collectContainer3BeforeSet = dao.getNavigationResultAt(container3ID, containmentMultiReference).stream().map(c -> c.getAs(idType, idName)).collect(Collectors.toSet());

        // TODO : JNG-4285
        assertThrows(RuntimeException.class,
                () -> dao.setReference(containmentMultiReference, container3ID, List.of(List6ID, List7ID, List8ID)));

        Set<UUID> collectContainer3AfterSet = dao.getNavigationResultAt(container3ID, containmentMultiReference).stream().map(c -> c.getAs(idType, idName)).collect(Collectors.toSet());
        assertEquals(collectContainer3BeforeSet, collectContainer3AfterSet);

        //9# Delete the container
        List<UUID> containerContained = dao.getNavigationResultAt(container3ID, containmentMultiReference).stream().map(c -> c.getAs(idType, idName)).collect(toList());
        dao.delete(container3Type, container3ID);
        assertTrue(containerContained.stream().allMatch(c -> dao.getByIdentifier(containmentType, c).isEmpty()));

    }

    @Test
    @Disabled("https://blackbelt.atlassian.net/browse/JNG-4317")
    public void testCopyOnCompositionAttribute() {

        EClass container1Type = getClass("Container1");
        EClass containmentType = getClass("ContainmentTarget");
        EReference containmentReference = getReference(container1Type, "containmentOptional");

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        UUID container1ID = dao.create(
                container1Type,
                map("container1Name", "container3Name"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()
        ).getAs(idType, idName);
        assertEquals(1, dao.getAllOf(container1Type).size());

        UUID containment1ID = dao.create(containmentType,
                map("containmentTargetName", "containment1"),
                DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        dao.setReference(containmentReference, container1ID, Collections.singleton(containment1ID));
        //TODO-JNG-4317
        assertNotEquals(containment1ID, dao.getNavigationResultAt(container1ID, containmentReference).get(0).getAs(idType, idName));

    }

    @Test
    public void testDeleteInstanceOfRequiredComposition() {
        EClass container2 = getClass("Container2");
        EClass containmentTarget = getClass("ContainmentTarget");

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        Payload containerPayload = dao.create(container2, map(
                "container2Name", "c2",
                "containmentRequired", map("containmentTargetName", "cr")
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        UUID containmentID = containerPayload.getAsPayload("containmentRequired").getAs(idType, idName);

        Optional<Payload> containmentTargetInstance = dao.getByIdentifier(containmentTarget, containmentID);
        assertTrue(containmentTargetInstance.isPresent());
        assertEquals("cr", containmentTargetInstance.get().getAs(String.class, "containmentTargetName"));

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> dao.delete(containmentTarget, containmentID));
        MatcherAssert.assertThat(exception.getMessage(), CoreMatchers.startsWith("There are mandatory references that cannot be removed"));
    }


    private EClass getClass(String entityName) {
        return runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + "." + entityName).orElseThrow();
    }

    private EReference getReference(EClass type, String referenceName) {
        return type.getEAllReferences().stream().filter(r -> referenceName.equals(r.getName())).findAny().orElseThrow();
    }

}
