package hu.blackbelt.judo.runtime.core.dao.rdbms;

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.util.builder.EntityTypeBuilder;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.validation.constraints.NotNull;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static java.util.stream.Collectors.toList;
import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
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

    final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getEsmModel() {

        Model model = NamespaceBuilders.newModelBuilder().withName(getModelName()).build();
        EntityType container1 = createEntity("Container1");
        EntityType container2 = createEntity("Container2");
        EntityType container3 = createEntity("Container3");
        EntityType containment = createEntity("Containment");
        EntityTypeBuilder.use(containment).
                withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("container1")
                                .withRelationKind(RelationKind.ASSOCIATION)
                                .withTarget(container1)
                                .withLower(1).withUpper(1)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self!container(" + getModelName() + "::Container1)")
                                .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("container1Name")
                        .withDataType(stringType)
                        .withRequired(false)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.container1.Container1Name")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("container2")
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withTarget(container2)
                        .withLower(1).withUpper(1)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self!container(" + getModelName() + "::Container2)")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("container2Name")
                        .withDataType(stringType)
                        .withRequired(false)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.container2.Container2Name")
                        .build())
                .build();

        EntityType c1 = createEntity("C1", containment);
        EntityType c2 = createEntity("C2", containment);
        EntityType d1_is_c1 = createEntity("D1", c1);
        EntityType d2_is_c1_c2 = createEntity("D2", c1, c2);
        addContainment(container1, containment, 0, 1);
        addContainment(container1, containment, 0, -1);
        addContainment(container1, containment, 0, 1);
        addContainment(container1, containment, 0, -1);
        addContainment(container2, containment, 0, 1);
        addContainment(container2, containment, 0, -1);

        addContainment(container3, containment, 1, 1);

        EntityType i1 = createEntity("I1");
        addContainment(c1, i1, 0, 1);
        addContainment(d1_is_c1, i1, 0, -1);

        EntityType related = createEntity("Related");
        EntityTypeBuilder.use(related)
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("relation")
                                .withRelationKind(RelationKind.ASSOCIATION)
                                .withTarget(containment)
                                .withLower(1).withUpper(1)
                                .withMemberType(MemberType.STORED)
                                .build())
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("relationD1")
                                .withRelationKind(RelationKind.ASSOCIATION)
                                .withTarget(d1_is_c1)
                                .withLower(0).withUpper(1)
                                .withMemberType(MemberType.STORED)
                                .build())
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("multiRelation")
                                .withRelationKind(RelationKind.ASSOCIATION)
                                .withTarget(containment)
                                .withLower(0).withUpper(-1)
                                .withMemberType(MemberType.STORED)
                                .build()).build();


        model.getElements().addAll(Arrays.asList(
                stringType, container1, container2, container3, containment, related, c1, c2, d1_is_c1, d2_is_c1_c2, i1
        ));

        return model;
    }

    private void addContainment(EntityType containerType, EntityType containmentType, int lower, int upper) {
        String relationName = containmentType.getName() + (upper != 1 ? "Multi" : "") + "Containment";
        long count = containerType.getRelations().stream().filter(r -> r.getName().matches(relationName + "\\d*")).count();
        String newRelationName = relationName + (count + 1);
        OneWayRelationMember relation = newOneWayRelationMemberBuilder()
                .withName(newRelationName)
                .withRelationKind(RelationKind.COMPOSITION)
                .withLower(lower).withUpper(upper)
                .withMemberType(MemberType.STORED)
                .withTarget(containmentType)
                .build();
        useEntityType(containerType).withRelations(relation).build();
    }

    @NotNull
    private EntityType createEntity(String entityName, EntityType... parents) {
        final EntityType entityType = newEntityTypeBuilder()
                .withName(entityName)
                .withAttributes(newDataMemberBuilder()
                        .withName(entityName + "Name")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        if (parents != null) {
            useEntityType(entityType)
                    .withGeneralizations(Arrays.stream(parents).map(e -> newGeneralizationBuilder().withTarget(e).build()).collect(toList())).build();
        }
        entityType.setMapping(newMappingBuilder().withTarget(entityType).build());
        return entityType;
    }

    JudoRuntimeFixture runtimeFixture;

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

    @Test
    public void testContainmentCreatedBeforeContainer(JudoRuntimeFixture runtimeFixture) {

        EClass container1Type = getClass("Container1");
        EClass containmentType = getClass("Containment");
        EClass c1Type = getClass("C1");
        EClass d1Type = getClass("D1");
        EClass d2Type = getClass("D2");
        EReference containment1Of1Reference = container1Type.getEAllReferences().stream().filter(r -> "ContainmentContainment1".equals(r.getName())).findAny().orElseThrow();
        final EReference containment1sOf1Reference = container1Type.getEAllReferences().stream().filter(r -> "ContainmentMultiContainment1".equals(r.getName())).findAny().orElseThrow();
        UUID container1Id = create(runtimeFixture, container1Type, "Container1");
        UUID containment1Id = create(runtimeFixture, containmentType, "C1");
        UUID d1Id = create(runtimeFixture, d1Type, "D1", "ContainmentName", "ContainmentName", "C1Name", "C1Name");
        UUID d2Id = create(runtimeFixture, d2Type, "D1", "ContainmentName", "ContainmentName", "C1Name", "C1Name", "C2Name", "C2Name");
        UUID containment5Id = create(runtimeFixture, containmentType, "C5", "C1Name", "C1Name");

        UUID containment2Id = create(runtimeFixture, containmentType, "C1");
        @SuppressWarnings("unused")
        UUID container2Id = create(runtimeFixture, container1Type, "Container2", "ContainmentContainment1", runtimeFixture.getDao().getByIdentifier(getClass("Containment"), containment2Id).orElseThrow());

        runtimeFixture.getDao().setReference(containment1Of1Reference, container1Id, Collections.singleton(containment1Id));
        runtimeFixture.getDao().setReference(containment1sOf1Reference, container1Id, Arrays.asList(containment1Id, containment5Id, d1Id, d2Id));
        runtimeFixture.getDao().delete(d1Type, d1Id);
        List<Payload> allContainers = runtimeFixture.getDao().getAllOf(container1Type);
        log.warn("Containers: {}", allContainers.size());
        log.debug("Child containments: {}", runtimeFixture.getDao().getAllOf(c1Type));
    }

    @Test
    public void testContainmentInRelation(JudoRuntimeFixture runtimeFixture) {

        UUID c1Id = create(runtimeFixture, getClass("C1"), "C1", "ContainmentName", "ContainmentName");
        UUID d1Id = create(runtimeFixture, getClass("D1"), "C1", "ContainmentName", "ContainmentName", "C1Name", "C1Name");
        UUID d1Id2 = create(runtimeFixture, getClass("D1"), "D12", "ContainmentName", "ContainmentName", "C1Name", "C1Name");
        UUID d1Id3 = create(runtimeFixture, getClass("D1"), "D13", "ContainmentName", "ContainmentName", "C1Name", "C1Name");
        UUID relatedId = create(runtimeFixture, getClass("Related"), "Related", "relation", runtimeFixture.getDao().getByIdentifier(getClass("D1"), d1Id).orElseThrow());
        EReference relationRef = getReference(getClass("Related"), "relation");
        runtimeFixture.getDao().setReference(relationRef, relatedId, Collections.singleton(d1Id));
        EReference relationD1Ref = getReference(getClass("Related"), "relationD1");
        runtimeFixture.getDao().setReference(relationD1Ref, relatedId, Collections.singleton(d1Id));
        EReference multiRelationRef = getReference(getClass("Related"), "multiRelation");
        runtimeFixture.getDao().setReference(multiRelationRef, relatedId, Arrays.asList(d1Id2, d1Id3));
        UUID container1Id = create(runtimeFixture, getClass("Container1"), "Container1");
        EReference containmentReference = getReference(getClass("Container1"), "ContainmentContainment1");
        EReference multiContainmentReference = getReference(getClass("Container1"), "ContainmentMultiContainment1");
        runtimeFixture.getDao().setReference(containmentReference, container1Id, Collections.singleton(d1Id));
        runtimeFixture.getDao().setReference(multiContainmentReference, container1Id, Arrays.asList(d1Id2, d1Id3));

        UUID i1Id = create(runtimeFixture, getClass("I1"), "I1");
        UUID i12Id = create(runtimeFixture, getClass("I1"), "I12");
        UUID i13Id = create(runtimeFixture, getClass("I1"), "I13");

        runtimeFixture.getDao().update(getClass("D1"), Payload.map(
                runtimeFixture.getIdProvider().getName(), d1Id,
                "D1Name", "D1Name-Updated"
        ), DAO.QueryCustomizer.<UUID>builder()
                .mask(Collections.emptyMap())
                .build());

        runtimeFixture.getDao().setReference(getReference(getClass("C1"), "I1Containment1"), c1Id, Arrays.asList(i1Id));
        runtimeFixture.getDao().setReference(getReference(getClass("D1"), "I1MultiContainment1"), d1Id, Arrays.asList(i12Id, i13Id));
        runtimeFixture.getDao().setReference(getReference(getClass("D1"), "I1MultiContainment1"), d1Id, Arrays.asList(i12Id, i13Id));

        Payload d1Result = runtimeFixture.getDao().getNavigationResultAt(relatedId, relationD1Ref).get(0);
        log.debug("Containments as relation: {} ", runtimeFixture.getDao().getNavigationResultAt(relatedId, relationRef));
        log.debug("D1 containment as relation: {} ", d1Result);
        assertThat(d1Result.getAs(String.class, "D1Name"), is("D1Name-Updated"));
    }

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

    @Test
    public void testContainment(JudoRuntimeFixture runtimeFixture) {

        EClass container1Type = getClass("Container1");
        EClass container2Type = getClass("Container2");
        EClass containmentType = getClass("Containment");
        EReference containment1Of1Reference = getReference(container1Type, "ContainmentContainment1");
        EReference containment1sOf1Reference = getReference(container1Type, "ContainmentMultiContainment1");
        EReference containment2Of1Reference = container1Type.getEAllReferences().stream().filter(r -> "ContainmentContainment2".equals(r.getName())).findAny().orElseThrow();
        EReference containment2sOf1Reference = container1Type.getEAllReferences().stream().filter(r -> "ContainmentMultiContainment2".equals(r.getName())).findAny().orElseThrow();
        EReference containment1Of2Reference = container2Type.getEAllReferences().stream().filter(r -> "ContainmentContainment1".equals(r.getName())).findAny().orElseThrow();
        EReference containment1sOf2Reference = container2Type.getEAllReferences().stream().filter(r -> "ContainmentMultiContainment1".equals(r.getName())).findAny().orElseThrow();
        UUID container1Id = create(runtimeFixture, container1Type, "Container1", REFERENCE_ID, "Container1");
        UUID container2Id = create(runtimeFixture, container2Type, "Container2");
        UUID containment1Id = createNavigation(runtimeFixture, container1Id, containment1Of1Reference, "C1");
        UUID containment5Id = createNavigation(runtimeFixture, container1Id, containment1sOf1Reference, "C5");
        UUID containment6Id = createNavigation(runtimeFixture, container1Id, containment1sOf1Reference, "C6");

        UUID containment2Id = createNavigation(runtimeFixture, container1Id, containment2Of1Reference, "C2");
        UUID containment7Id = createNavigation(runtimeFixture, container1Id, containment2sOf1Reference, "C7");

        UUID containment3Id = createNavigation(runtimeFixture, container2Id, containment1Of2Reference, "C3");
        UUID containment8Id = createNavigation(runtimeFixture, container2Id, containment1sOf2Reference, "C8");
        UUID containment4Id = create(runtimeFixture, containmentType, "C4");

        log.debug("Running query to get list of containments...");

        final List<Payload> containments = runtimeFixture.getDao().getAllOf(containmentType);

        log.debug("Containments: {}", containments);

        final Optional<Payload> containment1Loaded = containments.stream().filter(c -> containment1Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment2Loaded = containments.stream().filter(c -> containment2Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment3Loaded = containments.stream().filter(c -> containment3Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment4Loaded = containments.stream().filter(c -> containment4Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment5Loaded = containments.stream().filter(c -> containment5Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment6Loaded = containments.stream().filter(c -> containment6Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment7Loaded = containments.stream().filter(c -> containment7Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();
        final Optional<Payload> containment8Loaded = containments.stream().filter(c -> containment8Id.equals(c.getAs(UUID.class, runtimeFixture.getIdProvider().getName()))).findAny();

        assertThat(containment1Loaded.orElseThrow().getAs(String.class, "ContainmentName"), equalTo("C1"));
        assertThat(containment1Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("Container1"));
        assertThat(containment1Loaded.orElseThrow().getAs(String.class, "container2Name"), nullValue());

        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "ContainmentName"), equalTo("C2"));
        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("Container1"));
        assertThat(containment2Loaded.orElseThrow().getAs(String.class, "container2Name"), nullValue());

        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "ContainmentName"), equalTo("C3"));
        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "container1Name"), nullValue());
        assertThat(containment3Loaded.orElseThrow().getAs(String.class, "container2Name"), equalTo("Container2"));

        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "ContainmentName"), equalTo("C4"));
        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "container1Name"), nullValue());
        assertThat(containment4Loaded.orElseThrow().getAs(String.class, "container2Name"), nullValue());

        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "ContainmentName"), equalTo("C5"));
        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("Container1"));
        assertThat(containment5Loaded.orElseThrow().getAs(String.class, "container2Name"), nullValue());

        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "ContainmentName"), equalTo("C6"));
        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("Container1"));
        assertThat(containment6Loaded.orElseThrow().getAs(String.class, "container2Name"), nullValue());

        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "ContainmentName"), equalTo("C7"));
        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "container1Name"), equalTo("Container1"));
        assertThat(containment7Loaded.orElseThrow().getAs(String.class, "container2Name"), nullValue());

        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "ContainmentName"), equalTo("C8"));
        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "container1Name"), nullValue());
        assertThat(containment8Loaded.orElseThrow().getAs(String.class, "container2Name"), equalTo("Container2"));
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

    EClass getClass(String className){
        return runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + "." + className).orElseThrow();
    }

    EReference getReference(EClass type,String referenceName){
        return type.getEAllReferences().stream().filter(r -> referenceName.equals(r.getName())).findAny().orElseThrow();
    }
}
