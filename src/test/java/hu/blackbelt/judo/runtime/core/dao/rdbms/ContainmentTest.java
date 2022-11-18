package hu.blackbelt.judo.runtime.core.dao.rdbms;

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
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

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
    public static final String REFERENCE_ID = "__referenceId";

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
                                        .withName("containerOptionalName")
                                        .withMemberType(DERIVED)
                                        .withDataType(stringType)
                                        .withGetterExpression("self.containerOptional.containerOptionalName")
                                        .build())
                .withAttributes(newDataMemberBuilder()
                                        .withName("containerMultiName")
                                        .withMemberType(DERIVED)
                                        .withDataType(stringType)
                                        .withGetterExpression("self.containerMulti.containerMultiName")
                                        .build())
                .build();

        EntityType containerOptional = createEntityWithNameAttribute("ContainerOptional", stringType, "containerOptionalName")
                .withRelations(getContainmentTo(containmentTarget, "containmentOptional", 0, 1),
                               getContainmentTo(containmentTarget, "containmentMulti", 0, -1), // TODO: move
                               getContainmentTo(containmentTarget, "containmentOptional1", 0, 1),
                               getContainmentTo(containmentTarget, "containmentMulti1", 0, -1)) // TODO: move
                .build();

        EntityType containerRequired = createEntityWithNameAttribute("ContainerRequired", stringType, "containerRequiredName")
                .withRelations(getContainmentTo(containmentTarget, "containmentRequired", 1, 1))
                .build();

        EntityType containerMulti = createEntityWithNameAttribute("ContainerMulti", stringType, "containerMultiName")
                .withRelations(getContainmentTo(containmentTarget, "containmentOptional", 0, 1), // TODO: move
                               getContainmentTo(containmentTarget, "containmentMulti", 0, -1))
                .build();

        containmentTarget.getRelations().addAll(List.of(
                newOneWayRelationMemberBuilder()
                        .withName("containerOptional")
                        .withMemberType(DERIVED)
                        .withLower(1).withUpper(1)
                        .withTarget(containerOptional)
                        .withRelationKind(ASSOCIATION)
                        .withGetterExpression("self!container(" + getModelName() + "::ContainerOptional)")
                        .build(),
                newOneWayRelationMemberBuilder()
                        .withName("containerMulti")
                        .withMemberType(DERIVED)
                        .withLower(1).withUpper(1)
                        .withTarget(containerMulti)
                        .withRelationKind(ASSOCIATION)
                        .withGetterExpression("self!container(" + getModelName() + "::ContainerMulti)")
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
                .withElements(stringType, containerOptional, containerMulti, containerRequired, containmentTarget, related, c1, c2, d1isC1, d2IsC1C2, i1)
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

    private EntityTypeBuilder createEntityWithNameAttribute(String entityName, Primitive stringType, String attributeName, EntityType... parents) {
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
    public void testContainmentCreatedBeforeContainer(JudoRuntimeFixture runtimeFixture) {
        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass containerOptionalType = getClass("ContainerOptional");
        EClass containmentTargetType = getClass("ContainmentTarget");
        EClass c1Type = getClass("C1");
        EClass d1Type = getClass("D1");
        EClass d2Type = getClass("D2");

        EReference containmentOptionalEReference = getReference(containerOptionalType, "containmentOptional");
        EReference containmentMultiEReference = getReference(containerOptionalType, "containmentMulti");

        UUID containerOptionalId = dao.create(containerOptionalType, map("containerOptionalName", "CO"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);
        UUID containmentTargetId = dao.create(containmentTargetType, map("containmentTargetName", "CT"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID d1Id = dao.create(d1Type, map(
                "d1Name", "D1",
                "c1Name", "C1_I",
                "containmentTargetName", "CT_I"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID d2Id = dao.create(d2Type, map(
                "d2Name", "D2",
                "c1Name", "C1_I1",
                "c2Name", "C2_I",
                "containmentTargetName", "CT_I1"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containmentTarget1Id = dao.create(containmentTargetType, map("containmentTargetName", "CT1"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);
        UUID containmentTarget2Id = dao.create(containmentTargetType, map("containmentTargetName", "CT2"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containerOptionalId1 = dao.create(containerOptionalType, map(
                "containerOptionalName", "CO",
                "containmentOptional", dao.getByIdentifier(containmentTargetType, containmentTarget2Id).orElseThrow()
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        dao.setReference(containmentOptionalEReference, containerOptionalId, Collections.singleton(containmentTargetId));
        dao.setReference(containmentMultiEReference, containerOptionalId, Arrays.asList(containmentTargetId, containmentTarget1Id, d1Id, d2Id));
        dao.delete(d1Type, d1Id);

        List<Payload> allContainers = dao.getAllOf(containerOptionalType);
        log.debug("Containers: {}", allContainers);
        log.debug("Child containments: {}", dao.getAllOf(c1Type));
    }

    @Test
    public void testContainmentInRelation(JudoRuntimeFixture runtimeFixture) {
        EClass c1Type = getClass("C1");
        EClass d1Type = getClass("D1");
        EClass relatedType = getClass("Related");
        EClass containerOptionalType = getClass("ContainerOptional");
        EClass i1Type = getClass("I1");

        EReference relationRef = getReference(relatedType, "relation");
        EReference relationD1Ref = getReference(relatedType, "relationD1");
        EReference multiRelationRef = getReference(relatedType, "multiRelation");
        EReference containmentOptionalEReference = getReference(containerOptionalType, "containmentOptional");
        EReference containmentMultiEReference = getReference(containerOptionalType, "containmentMulti");

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        UUID c1Id = dao.create(c1Type, map(
                "c1Name", "C1",
                "containmentTargetName", "CT_I"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID d1Id = dao.create(d1Type, map(
                "d1Name", "D1",
                "c1Name", "C1_I",
                "containmentTargetName", "CT_I1"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID d1Id1 = dao.create(d1Type, map(
                "d1Name", "D11",
                "c1Name", "C1_I1",
                "containmentTargetName", "CT_I2"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID d1Id2 = dao.create(d1Type, map(
                "d1Name", "D12",
                "c1Name", "C1_I2",
                "containmentTargetName", "CT_I3"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID relatedId = dao.create(relatedType, map(
                "relatedName", "R",
                "relation", dao.getByIdentifier(d1Type, d1Id).orElseThrow()
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);
        dao.setReference(relationRef, relatedId, Collections.singleton(d1Id));
        dao.setReference(relationD1Ref, relatedId, Collections.singleton(d1Id));
        dao.setReference(multiRelationRef, relatedId, Arrays.asList(d1Id1, d1Id2));

        UUID containerOptionalId = dao.create(containerOptionalType, map("containerOptionalName", "CO"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);
        dao.setReference(containmentOptionalEReference, containerOptionalId, Collections.singleton(d1Id));
        dao.setReference(containmentMultiEReference, containerOptionalId, Arrays.asList(d1Id1, d1Id2));

        UUID i1Id = dao.create(i1Type, map("i1Name", "I1"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);
        UUID i1Id1 = dao.create(i1Type, map("i1Name", "I11"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);
        UUID i1Id2 = dao.create(i1Type, map("i1Name", "I12"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        dao.update(d1Type, map(
                idName, d1Id,
                "d1Name", "D1Name-Updated"
        ), DAO.QueryCustomizer.<UUID>builder().mask(Collections.emptyMap()).build());

        dao.setReference(getReference(c1Type, "i1Optional"), c1Id, Arrays.asList(i1Id));
        dao.setReference(getReference(d1Type, "i1Multi"), d1Id, Arrays.asList(i1Id1, i1Id2));
        dao.setReference(getReference(d1Type, "i1Multi"), d1Id, Arrays.asList(i1Id1, i1Id2));

        Payload d1Result = dao.getNavigationResultAt(relatedId, relationD1Ref).get(0);
        log.debug("Containments as relation: {} ", dao.getNavigationResultAt(relatedId, relationRef));
        log.debug("D1 containment as relation: {} ", d1Result);
        assertThat(d1Result.getAs(String.class, "d1Name"), is("D1Name-Updated"));
    }

    @Test
    public void testContainment(JudoRuntimeFixture runtimeFixture) {
        EClass containerOptionalType = getClass("ContainerOptional");
        EClass containerMultiType = getClass("ContainerMulti");
        EClass containmentTargetType = getClass("ContainmentTarget");
        EReference containmentOptionalOfContainerOptional = getReference(containerOptionalType, "containmentOptional");
        EReference containmentMultiOfContainerOptional = getReference(containerOptionalType, "containmentMulti");
        EReference containmentOptional1OfContainerOptional = getReference(containerOptionalType, "containmentOptional1");
        EReference containmentMulti1OfContainerOptional = getReference(containerOptionalType, "containmentMulti1");
        EReference containmentOptionalOfContainerMulti = getReference(containerMultiType, "containmentOptional");
        EReference containmentMultiOfContainerMulti = getReference(containerMultiType, "containmentMulti");

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        UUID container1Id = dao.create(containerOptionalType, map(
                "containerOptionalName", "CRO",
                REFERENCE_ID, "CRO"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID container2Id = dao.create(containerMultiType, map("containerMultiName", "CRM"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containment1Id = dao.createNavigationInstanceAt(container1Id, containmentOptionalOfContainerOptional, map(
                "containmentTargetName", "C1",
                REFERENCE_ID, "C1"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containment5Id = dao.createNavigationInstanceAt(container1Id, containmentMultiOfContainerOptional, map(
                "containmentTargetName", "C5",
                REFERENCE_ID, "C5"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containment6Id = dao.createNavigationInstanceAt(container1Id, containmentMultiOfContainerOptional, map(
                "containmentTargetName", "C6",
                REFERENCE_ID, "C6"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containment2Id = dao.createNavigationInstanceAt(container1Id, containmentOptional1OfContainerOptional, map(
                "containmentTargetName", "C2",
                REFERENCE_ID, "C2"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containment7Id = dao.createNavigationInstanceAt(container1Id, containmentMulti1OfContainerOptional, map(
                "containmentTargetName", "C7",
                REFERENCE_ID, "C7"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containment3Id = dao.createNavigationInstanceAt(container2Id, containmentOptionalOfContainerMulti, map(
                "containmentTargetName", "C3",
                REFERENCE_ID, "C3"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containment8Id = dao.createNavigationInstanceAt(container2Id, containmentMultiOfContainerMulti, map(
                "containmentTargetName", "C8",
                REFERENCE_ID, "C8"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        UUID containment4Id = dao.create(containmentTargetType, map("containmentTargetName", "C4"), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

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
        assertThat(containment1Loaded.orElseThrow().getAs(String.class, "containerOptionalName"), equalTo("CRO"));
        assertThat(containment1Loaded.orElseThrow().getAs(String.class, "containerMultiName"), nullValue());

        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C2"));
        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "containerOptionalName"), equalTo("CRO"));
        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "containerMultiName"), nullValue());

        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C3"));
        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "containerOptionalName"), nullValue());
        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "containerMultiName"), equalTo("CRM"));

        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C4"));
        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "containerOptionalName"), nullValue());
        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "containerMultiName"), nullValue());

        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C5"));
        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "containerOptionalName"), equalTo("CRO"));
        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "containerMultiName"), nullValue());

        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C6"));
        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "containerOptionalName"), equalTo("CRO"));
        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "containerMultiName"), nullValue());

        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C7"));
        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "containerOptionalName"), equalTo("CRO"));
        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "containerMultiName"), nullValue());

        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "containmentTargetName"), equalTo("C8"));
        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "containerOptionalName"), nullValue());
        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "containerMultiName"), equalTo("CRM"));
    }

    @Test
    public void testContainmentInCompositionWhenSingle(JudoRuntimeFixture runtimeFixture) {

        EClass container1Type = getClass("Container1");
        EClass containmentType = getClass("Containment");
        EReference containment1Of1Reference = getReference(container1Type, "ContainmentContainment1");

        DAO<UUID> dao = runtimeFixture.getDao();
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        UUID container1ID = create(runtimeFixture, container1Type, "container1");

        //create Single Composition
        UUID containment1Id = createNavigation(runtimeFixture, container1ID, containment1Of1Reference, "C2");
        List<Payload> allReferencedInstancesOf = dao.getAllReferencedInstancesOf(containment1Of1Reference, containmentType);

        assertEquals(1, allReferencedInstancesOf.size());
        assertEquals(containment1Id, allReferencedInstancesOf.get(0).getAs(idType, idName));
        //The Composition is in the container
        assertTrue(dao.getNavigationResultAt(container1ID, containment1Of1Reference).stream()
                .map(c -> c.getAs(idType, idName)).collect(toList()).contains(containment1Id));

        //update name
        runtimeFixture.getDao().update(containmentType, Payload.map(
                runtimeFixture.getIdProvider().getName(), containment1Id,
                "ContainmentName", "C2 update"
        ), DAO.QueryCustomizer.<UUID>builder()
                .mask(Collections.emptyMap())
                .build());

        assertEquals("C2 update",
                dao.getByIdentifier(containmentType, containment1Id)
                .orElseThrow().getAs(String.class, "ContainmentName")
        );
        assertEquals("C2 update",
                dao.getNavigationResultAt(container1ID, containment1Of1Reference).get(0)
                .getAs(String.class, "ContainmentName")
        );

        assertFalse(dao.getByIdentifier(containmentType, containment1Id).isEmpty());

        //unset work and delete c2 from container1 //TODO Should not enabled this, unset mean we delete just te relation (its okey that is delete the containment because  is composition ) (TBD)
        dao.unsetReference(containment1Of1Reference, container1ID);

        assertEquals(0, dao.getAllReferencedInstancesOf(containment1Of1Reference, containmentType).size());
        assertEquals(0, dao.getNavigationResultAt(container1ID, containment1Of1Reference).size());
        assertTrue(dao.getByIdentifier(containmentType, containment1Id).isEmpty());

        UUID containmentC3 = create(runtimeFixture, containmentType, "containmentC3");
        //set is not throw an error //TODO JNG (We can set a reference? Its okay if the previous is deleted) But its not okay because we can just in create add a Composition
        dao.setReference(containment1Of1Reference, container1ID, Collections.singleton(containmentC3));
        assertEquals("containmentC3",
                dao.getNavigationResultAt(container1ID, containment1Of1Reference).get(0)
                .getAs(String.class, "ContainmentName")
        );

        //create new Composition throw error //TODO It is should be work? Set the new one and delete the previous
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> dao.createNavigationInstanceAt(
                        container1ID, containment1Of1Reference,
                        dao.getByIdentifier(
                                containmentType,
                                create(runtimeFixture, containmentType, "containmentC4")
                        ).orElseThrow(),
                        DAO.QueryCustomizer.<UUID>builder().build()
                )
        );
        assertTrue(exception.getMessage().contains("Containment already set"));
        assertEquals("containmentC3",
                dao.getNavigationResultAt(container1ID, containment1Of1Reference).get(0)
                .getAs(String.class, "ContainmentName")
        );

        //delete Single Composition
        dao.delete(containmentType, containmentC3);
        assertEquals(0, dao.getAllReferencedInstancesOf(containment1Of1Reference, containmentType).size());
    }

    @Test
    public void testContainmentInCompositionWhenIsRequired(JudoRuntimeFixture runtimeFixture) {

        EClass container1Type = getClass("Container1");
        EClass container3Type = getClass("Container3");
        EClass containmentType = getClass("Containment");
        EReference containment3Of1Reference = getReference(container3Type, "ContainmentContainment1");

        DAO<UUID> dao = runtimeFixture.getDao();
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        //create required relation exception
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> create(runtimeFixture, container3Type, "container3"));
        assertTrue(exception.getMessage().contains("There is missing mandatory attribute/reference"));

        //create required
        Payload requiredContainer3Loaded = dao.create(
                container3Type,
                Payload.map(
                        "Container3Name",
                        "Container3Name",
                        //not good , should be  throw error
                        "ContainmentContainment1",
                        dao.create(containmentType,
                                Payload.map("ContainmentName", "containmentC5"),
                                DAO.QueryCustomizer.<UUID>builder().build()
                        )
                ),
                DAO.QueryCustomizer.<UUID>builder().build()
        );

        UUID requiredContainer3ID = requiredContainer3Loaded.getAs(idType, idName);

        UUID containmentC5ID = dao.getAllOf(containmentType).stream()
                .filter(c -> "containmentC5".equals(c.getAs(String.class, "ContainmentName")))
                .collect(toList()).get(0).getAs(idType, idName);

        assertEquals(
                requiredContainer3Loaded.getAs(Payload.class, "ContainmentContainment1"),
                dao.getByIdentifier(containmentType, containmentC5ID).orElseThrow()
        );

        //create new Composition throw error //TODO I think is should work
        exception = assertThrows(IllegalArgumentException.class,
                () -> dao.createNavigationInstanceAt(requiredContainer3ID, containment3Of1Reference,
                        dao.getByIdentifier(
                                containmentType,
                                create(runtimeFixture, containmentType, "containmentC4")
                        ).orElseThrow(),
                        DAO.QueryCustomizer.<UUID>builder().build()
                )
        );
        assertTrue(exception.getMessage().contains("Containment already set"));
        assertEquals("containmentC5",
                dao.getNavigationResultAt(
                        requiredContainer3ID,
                        containment3Of1Reference
                ).get(0).getAs(String.class, "ContainmentName")
        );

        //update name
        runtimeFixture.getDao().update(
                containmentType,
                Payload.map(
                        runtimeFixture.getIdProvider().getName(), containmentC5ID,
                        "ContainmentName", "C5 update"
                ),
                DAO.QueryCustomizer.<UUID>builder().mask(Collections.emptyMap()).build()
        );

        assertEquals("C5 update",
                dao.getByIdentifier(
                        containmentType,
                        containmentC5ID
                ).orElseThrow().getAs(String.class, "ContainmentName")
        );
        assertEquals(
                "C5 update",
                dao.getNavigationResultAt(
                        requiredContainer3ID,
                        containment3Of1Reference
                ).get(0).getAs(String.class, "ContainmentName")
        );

        //set
        UUID containmentC6ID = create(runtimeFixture, containmentType, "C6");
        //set is not throw an error //TODO JNG Set an existent element in the Composition
        dao.setReference(containment3Of1Reference, requiredContainer3ID, Collections.singleton(containmentC6ID));
        assertEquals("C6",
                dao.getNavigationResultAt(
                        requiredContainer3ID,
                        containment3Of1Reference
                ).get(0).getAs(String.class, "ContainmentName"));
        assertTrue(dao.getByIdentifier(containmentType, containmentC5ID).isEmpty());

        //unset
        exception = assertThrows(IllegalArgumentException.class,
                () -> dao.unsetReference(containment3Of1Reference, requiredContainer3ID));

        assertTrue(exception.getMessage().contains("This operation can be called on single optional reference only"));
        assertEquals("C6",
                dao.getNavigationResultAt(
                        requiredContainer3ID,
                        containment3Of1Reference
                ).get(0).getAs(String.class, "ContainmentName")
        );

        //delete required relation
        dao.delete(containmentType, containmentC6ID);
        //not throw error because this is a required element and we delete this //TODO JNG ticket add is needing? Dont throw error when we delete a required element
        assertEquals(0, dao.getAllReferencedInstancesOf(containment3Of1Reference, containmentType).size());
    }


    @Test
    public void testContainmentInCompositionWhenIsCollection(JudoRuntimeFixture runtimeFixture) {

        EClass container1Type = getClass("Container1");
        EClass containmentType = getClass("Containment");
        EReference containment1sOf1Reference = getReference(container1Type,"ContainmentMultiContainment1");

        DAO<UUID> dao = runtimeFixture.getDao();
        Class<UUID> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        //create Collection Composition
        create(runtimeFixture, containmentType, "contaimentList1");
        create(runtimeFixture, containmentType, "contaimentList2");
        create(runtimeFixture, containmentType, "contaimentList3");

        List<Payload> containments = runtimeFixture.getDao().getAllOf(containmentType);
        Payload container1Payload = dao.create(
                container1Type,
                Payload.map("Container1Name", "Container1Name",
                        "ContainmentMultiContainment1", containments),
                DAO.QueryCustomizer.<UUID>builder().build()
        );
        UUID container1ID = container1Payload.getAs(idType, idName);

        assertEquals(3, dao.getAllReferencedInstancesOf(containment1sOf1Reference, containmentType).size());

        //TODO not should add an existent element
        UUID contaiment4ID = create(runtimeFixture, containmentType, "containmentList4");
        dao.addReferences(containment1sOf1Reference, container1ID, Collections.singleton(contaiment4ID));
        assertEquals(4, dao.getAllReferencedInstancesOf(containment1sOf1Reference, containmentType).size());

        //update name
        runtimeFixture.getDao().update(containmentType, Payload.map(
                runtimeFixture.getIdProvider().getName(), contaiment4ID,
                "ContainmentName", "containmentList4 updated"
        ), DAO.QueryCustomizer.<UUID>builder()
                .mask(Collections.emptyMap())
                .build());

        assertEquals("containmentList4 updated",
                dao.getByIdentifier(containmentType, contaiment4ID)
                .orElseThrow().getAs(String.class, "ContainmentName")
        );
        assertEquals(1,
                dao.getNavigationResultAt(container1ID, containment1sOf1Reference).stream()
                .filter(c -> "containmentList4 updated".equals(c.getAs(String.class, "ContainmentName")))
                .collect(toList()).size()
        );

        //delete C4
        dao.delete(containmentType, contaiment4ID);
        assertEquals(0,
                dao.getNavigationResultAt(container1ID, containment1sOf1Reference).stream()
                .filter(c -> "containmentList4 updated".equals(c.getAs(String.class, "ContainmentName")))
                .collect(toList()).size()
        );
        assertEquals(3, dao.getAllReferencedInstancesOf(containment1sOf1Reference, containmentType).size());

        //add a new list
        UUID newList1ID = create(runtimeFixture, containmentType, "containmentLists1");
        UUID newList2ID = create(runtimeFixture, containmentType, "containmentLists2");
        UUID newList3ID = create(runtimeFixture, containmentType, "containmentLists3");

        //TODO should not work because this containment's already exist
        dao.setReference(containment1sOf1Reference, container1ID, List.of(newList1ID, newList2ID, newList3ID));

        //the previous list is removed
        List<UUID> containmentTypes = dao.getAllOf(containmentType).stream()
                .map(c -> c.getAs(idType, idName)).collect(toList());
        assertEquals(3, dao.getAllReferencedInstancesOf(containment1sOf1Reference, containmentType).size());
        assertEquals(3, containmentTypes.size());
        assertThat(containmentTypes, hasItems(newList1ID, newList2ID, newList3ID));

        //delete container and this delete the composition elements to
        dao.delete(container1Type, container1ID);
        assertEquals(0, dao.getAllReferencedInstancesOf(containment1sOf1Reference, containmentType).size());

    }

    private EClass getClass(String entityName){
        return runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + "." + entityName).orElseThrow();
    }

    private EReference getReference(EClass type, String referenceName){
        return type.getEAllReferences().stream().filter(r -> referenceName.equals(r.getName())).findAny().orElseThrow();
    }

    @Deprecated
    private UUID create(JudoRuntimeFixture runtimeFixture, EClass type, String name, Object... customKeyValuePairs) {
        Map<String, Object> payloadMap = new HashMap<>();
        payloadMap.put(type.getName() + "Name", name);
        for (int i = 0; i < customKeyValuePairs.length; i += 2) {
            payloadMap.put((String) customKeyValuePairs[i], customKeyValuePairs[i + 1]);
        }
        Payload container1 = runtimeFixture.getDao().create(type, Payload.asPayload(payloadMap), DAO.QueryCustomizer.<UUID>builder()
                                                                                                                    .mask(Collections.emptyMap())
                                                                                                                    .build());
        return container1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
    }

    @Deprecated
    private UUID createNavigation(JudoRuntimeFixture runtimeFixture, UUID container1Id, EReference reference, String name) {
        Payload containment = runtimeFixture.getDao().createNavigationInstanceAt(container1Id, reference, map(
                                                                                         reference.getEType().getName() + "Name", name,
                                                                                         REFERENCE_ID, name
                                                                                 ),
                                                                                 DAO.QueryCustomizer.<UUID>builder()
                                                                                                    .mask(Collections.emptyMap())
                                                                                                    .build()
        );
        assertThat(containment.getAs(String.class, REFERENCE_ID), is(name));
        return containment.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
    }

}
