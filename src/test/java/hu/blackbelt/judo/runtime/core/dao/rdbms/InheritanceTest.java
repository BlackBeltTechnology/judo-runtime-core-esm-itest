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
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.Serializable;
import java.lang.Class;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.ASSOCIATION;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class InheritanceTest {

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
    void testCar(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("Entity")
                .withAbstract_(true)
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(STORED)
                        .build())
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity)).build();

        final EntityType company = newEntityTypeBuilder()
                .withName("Company")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entity).build())
                .build();
        useEntityType(company).withMapping(newMappingBuilder().withTarget(company)).build();

        final EntityType vehicle = newEntityTypeBuilder()
                .withName("Vehicle")
                .withAbstract_(true)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("manufacturer")
                        .withLower(0).withUpper(1)
                        .withTarget(company)
                        .withRelationKind(ASSOCIATION)
                        .withMemberType(STORED)
                        .build())
                .build();
        useEntityType(vehicle).withMapping(newMappingBuilder().withTarget(vehicle)).build();

        final EntityType car = newEntityTypeBuilder()
                .withName("Car")
                .withGeneralizations(newGeneralizationBuilder().withTarget(vehicle).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("licensePlate")
                        .withDataType(stringType)
                        .withMemberType(STORED)
                        .build())
                .build();
        useEntityType(car).withMapping(newMappingBuilder().withTarget(car)).build();

        final EntityType person = newEntityTypeBuilder()
                .withName("Person")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entity).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("carInfo")
                        .withDataType(stringType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.car.licensePlate + ' ' + self.car.manufacturer.name")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("car")
                        .withLower(0).withUpper(1)
                        .withTarget(car)
                        .withRelationKind(ASSOCIATION)
                        .withMemberType(STORED)
                        .build())
                .build();
        useEntityType(person).withMapping(newMappingBuilder().withTarget(person)).build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, entity, company, vehicle, car, person)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass companyType = (EClass) runtimeFixture.getAsmUtils().resolve(DTO_PACKAGE + ".Company").orElseThrow();
        final EClass carType = (EClass) runtimeFixture.getAsmUtils().resolve(DTO_PACKAGE + ".Car").orElseThrow();
        final EClass personType = (EClass) runtimeFixture.getAsmUtils().resolve(DTO_PACKAGE + ".Person").orElseThrow();

        final Payload bmw = runtimeFixture.getDao().create(companyType, Payload.map(
                "name", "BMW"
        ), null);
        @SuppressWarnings("unused")
        final Payload vw = runtimeFixture.getDao().create(companyType, Payload.map(
                "name", "VW"
        ), null);

        final Payload car1 = runtimeFixture.getDao().create(carType, Payload.map(
                "licensePlate", "ABC-123",
                "manufacturer", bmw
        ), null);

        final Payload person1 = runtimeFixture.getDao().create(personType, Payload.map(
                "name", "Gipsz Jakab",
                "car", car1
        ), null);

        log.debug("Person1: {}", person1);
        assertThat(person1.get("carInfo"), equalTo("ABC-123 BMW"));
    }

    @Test
    void testFamily(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        EntityType parent = newEntityTypeBuilder()
                .withName("Parent")
                .withAttributes(createNameAttribute(stringType))
                .build();
        parent.setMappedEntity(parent);

        EntityType child = newEntityTypeBuilder()
                .withName("Child")
                .withGeneralizations(newGeneralizationBuilder().withTarget(parent).build())
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("parent")
                                       .withTarget(parent)
                                       .withMemberType(STORED)
                                       .withLower(0).withUpper(1)
                                       .withRelationKind(ASSOCIATION)
                                       .build())
                .build();
        child.setMappedEntity(child);

        child.getRelations().add(newOneWayRelationMemberBuilder()
                                         .withName("asChildType")
                                         .withTarget(child)
                                         .withMemberType(DERIVED)
                                         .withLower(0).withUpper(1)
                                         .withRelationKind(AGGREGATION)
                                         .withGetterExpression("self.parent!asType(Child)")
                                         .build());

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, parent, child)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass childEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Child").orElseThrow();

        Serializable c1ID = dao.create(childEClass, Payload.map(
                "name", "C1"
        ), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        Payload c2Payload = dao.create(childEClass, Payload.map(
                "name", "C2",
                "parent", Payload.map(idName, c1ID)
        ), DAO.QueryCustomizer.builder().build());

        Payload parentPayload = c2Payload.getAsPayload("asChildType");
        assertNotNull(parentPayload);
        assertEquals(c1ID, parentPayload.getAs(idType, idName));
        assertEquals("C1", parentPayload.getAs(String.class, "name"));
    }

    @Test
    public void testDeveloper(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(15).withScale(0).build();

        EntityType tool = newEntityTypeBuilder()
                .withName("Tool")
                .withAttributes(createNameAttribute(stringType))
                .build();
        tool.setMappedEntity(tool);

        EntityType gadget = newEntityTypeBuilder()
                .withName("Gadget")
                .withGeneralizations(newGeneralizationBuilder().withTarget(tool).build())
                .build();
        gadget.setMappedEntity(gadget);

        EntityType laptop = newEntityTypeBuilder()
                .withName("Laptop")
                .withGeneralizations(newGeneralizationBuilder().withTarget(gadget).build())
                .withAttributes(newDataMemberBuilder()
                                        .withName("modelYear")
                                        .withRequired(true)
                                        .withMemberType(STORED)
                                        .withDataType(integerType)
                                        .build())
                .build();
        laptop.setMappedEntity(laptop);

        EntityType developer = newEntityTypeBuilder()
                .withName("Developer")
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("gadget")
                                .withTarget(gadget)
                                .withMemberType(STORED)
                                .withLower(0).withUpper(1)
                                .withRelationKind(ASSOCIATION)
                                .build(),
                        newOneWayRelationMemberBuilder()
                                .withName("laptop")
                                .withTarget(laptop)
                                .withMemberType(DERIVED)
                                .withLower(0).withUpper(1)
                                .withRelationKind(AGGREGATION)
                                .withGetterExpression("self.gadget!asType(Laptop)")
                                .build()
                )
                .build();
        developer.setMappedEntity(developer);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, integerType, tool, gadget, laptop, developer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass gadgetEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Gadget").orElseThrow();
        EClass laptopEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Laptop").orElseThrow();
        EClass developerEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Developer").orElseThrow();
        EReference gadgetERereference = runtimeFixture.getAsmReferenceOf(developerEClass, "gadget").orElseThrow();
        EReference laptopERereference = runtimeFixture.getAsmReferenceOf(developerEClass, "laptop").orElseThrow();

        // prep gadgets
        Serializable laptopId = dao.create(laptopEClass, Payload.map(
                "name", "M1 Pro",
                "modelYear", 2021
        ), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        dao.create(laptopEClass, Payload.map(
                "name", "M2 Max",
                "modelYear", 2023
        ), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        Serializable gadgetId = dao.create(gadgetEClass, Payload.map(
                "name", "XDR"
        ), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        // create dev without gadget and check empty relations
        Payload devPayload = dao.create(developerEClass, Payload.map(
                "name", "Dev"
        ), DAO.QueryCustomizer.builder().build());
        assertNull(devPayload.getAsPayload("gadget"));
        assertNull(devPayload.getAsPayload("laptop"));

        List<Payload> laptopReferenceResult = dao.getNavigationResultAt(devPayload.getAs(idType, idName), laptopERereference);
        assertTrue(laptopReferenceResult.isEmpty());

        // create dev with gadget (laptop) and check relations for correct laptop
        Payload devPayload2 = dao.create(developerEClass, Payload.map(
                "name", "Dev2",
                "gadget", Payload.map(idName, laptopId)
        ), DAO.QueryCustomizer.builder().build());

        Payload laptopPayload = devPayload2.getAsPayload("laptop");
        assertNotNull(laptopPayload);
        assertEquals(laptopId, laptopPayload.getAs(idType, idName));

        List<Payload> laptopReferenceResult2 = dao.getNavigationResultAt(devPayload2.getAs(idType, idName), laptopERereference);
        assertNotNull(laptopReferenceResult2);
        assertEquals(1, laptopReferenceResult2.size());
        assertEquals(laptopId, laptopReferenceResult2.get(0).getAs(idType, idName));

        // create dev with gadget, but not a laptop
        Payload devPayload3 = dao.create(developerEClass, Payload.map(
                "name", "Dev3",
                "gadget", Payload.map(idName, gadgetId)
        ), DAO.QueryCustomizer.builder().build());
        assertNull(devPayload3.getAsPayload("laptop"));

        List<Payload> gadgetReferenceResult = dao.getNavigationResultAt(devPayload3.getAs(idType, idName), gadgetERereference);
        assertNotNull(gadgetReferenceResult);
        assertEquals(1, gadgetReferenceResult.size());
        assertEquals(gadgetId, gadgetReferenceResult.get(0).getAs(idType, idName));

        List<Payload> laptopReferenceResult3 = dao.getNavigationResultAt(devPayload.getAs(idType, idName), laptopERereference);
        assertTrue(laptopReferenceResult3.isEmpty());
    }

    private static DataMember createNameAttribute(StringType stringType) {
        return newDataMemberBuilder()
                .withName("name")
                .withRequired(true)
                .withMemberType(STORED)
                .withDataType(stringType)
                .build();
    }

    @Test
    public void testDelete(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        EntityType entityA = newEntityTypeBuilder()
                .withName("A")
                .withAbstract_(true)
                .build();
        entityA.setMappedEntity(entityA);

        EntityType entityB = newEntityTypeBuilder()
                .withName("B")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityA).build())
                .build();
        entityB.setMappedEntity(entityB);

        EntityType entityC = newEntityTypeBuilder()
                .withName("C")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityB).build())
                .build();
        entityC.setMappedEntity(entityC);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(entityA, entityB, entityC)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();
        EClass cEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".C").orElseThrow();

        // create b, delete as a
        Serializable bID = dao.create(bEClass, Payload.empty(), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, bID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, bID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, bID).isEmpty());

        dao.delete(aEClass, bID);

        assertTrue(dao.getByIdentifier(aEClass, bID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, bID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, bID).isEmpty());

        // create b, delete as b
        Serializable b1ID = dao.create(bEClass, Payload.empty(), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, b1ID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, b1ID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, b1ID).isEmpty());

        dao.delete(bEClass, b1ID);

        assertTrue(dao.getByIdentifier(aEClass, b1ID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, b1ID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, b1ID).isEmpty());

        // create c, delete as a
        Serializable cID = dao.create(cEClass, Payload.empty(), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, cID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, cID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, cID).isPresent());

        dao.delete(aEClass, cID);

        assertTrue(dao.getByIdentifier(aEClass, cID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, cID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, cID).isEmpty());

        // create c, delete as b
        Serializable c1ID = dao.create(cEClass, Payload.empty(), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, c1ID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, c1ID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, c1ID).isPresent());

        dao.delete(bEClass, c1ID);

        assertTrue(dao.getByIdentifier(aEClass, c1ID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, c1ID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, c1ID).isEmpty());

        // create c, delete as c
        Serializable c2ID = dao.create(cEClass, Payload.empty(), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, c2ID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, c2ID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, c2ID).isPresent());

        dao.delete(cEClass, c2ID);

        assertTrue(dao.getByIdentifier(aEClass, c2ID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, c2ID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, c2ID).isEmpty());
    }

    // =========================================================================
    // Shared model for inheritance hierarchy tests
    // =========================================================================

    private record InheritanceTestModel(
            Model model,
            StringType stringType,
            EntityType parentA,
            EntityType parentB,
            EntityType entityE,
            EntityType entityG,
            EntityType compositionEntity,
            EntityType relationEntity,
            DataMember nameAAttr,
            DataMember nameBAttr,
            DataMember nameEAttr,
            DataMember compositionNameAttr,
            DataMember relationNameAttr,
            OneWayRelationMember entityComposition,
            OneWayRelationMember relationEntitiesRel
    ) {}

    private static InheritanceTestModel buildInheritanceModel() {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        DataMember compositionNameAttr = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withMemberType(STORED).build();
        EntityType compositionEntity = newEntityTypeBuilder()
                .withName("CompositionEntity")
                .withAttributes(compositionNameAttr)
                .build();
        compositionEntity.setMappedEntity(compositionEntity);

        DataMember relationNameAttr = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withMemberType(STORED).build();
        EntityType relationEntity = newEntityTypeBuilder()
                .withName("RelationEntity")
                .withAttributes(relationNameAttr)
                .build();
        relationEntity.setMappedEntity(relationEntity);

        OneWayRelationMember entityComposition = newOneWayRelationMemberBuilder()
                .withName("entity")
                .withTarget(compositionEntity)
                .withLower(0).withUpper(1)
                .withRelationKind(COMPOSITION)
                .withMemberType(STORED)
                .build();

        OneWayRelationMember relationEntitiesRel = newOneWayRelationMemberBuilder()
                .withName("relationEntities")
                .withTarget(relationEntity)
                .withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();

        DataMember nameAAttr = newDataMemberBuilder()
                .withName("nameA").withDataType(stringType).withMemberType(STORED).build();
        EntityType parentA = newEntityTypeBuilder()
                .withName("ParentA")
                .withAttributes(nameAAttr)
                .withRelations(entityComposition, relationEntitiesRel)
                .build();
        parentA.setMappedEntity(parentA);

        DataMember nameBAttr = newDataMemberBuilder()
                .withName("nameB").withDataType(stringType).withMemberType(STORED).build();
        EntityType parentB = newEntityTypeBuilder()
                .withName("ParentB")
                .withAttributes(nameBAttr)
                .build();
        parentB.setMappedEntity(parentB);

        DataMember nameEAttr = newDataMemberBuilder()
                .withName("nameE").withDataType(stringType).withMemberType(STORED).build();
        EntityType entityE = newEntityTypeBuilder()
                .withName("E")
                .withGeneralizations(newGeneralizationBuilder().withTarget(parentA).build())
                .withAttributes(nameEAttr)
                .build();
        entityE.setMappedEntity(entityE);

        EntityType entityG = newEntityTypeBuilder()
                .withName("G")
                .withGeneralizations(
                        newGeneralizationBuilder().withTarget(entityE).build(),
                        newGeneralizationBuilder().withTarget(parentB).build())
                .build();
        entityG.setMappedEntity(entityG);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, compositionEntity, relationEntity, parentA, parentB, entityE, entityG)
                .build();

        return new InheritanceTestModel(model, stringType, parentA, parentB, entityE, entityG,
                compositionEntity, relationEntity, nameAAttr, nameBAttr, nameEAttr,
                compositionNameAttr, relationNameAttr, entityComposition, relationEntitiesRel);
    }

    // =========================================================================
    // Multi-level inheritance
    // =========================================================================

    @Test
    public void testMultiLevelInheritanceIsAllowed(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        InheritanceTestModel m = buildInheritanceModel();
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        EClass gEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".G").orElseThrow();

        // G extends E (extends ParentA), ParentB — should have attributes from all ancestors
        Payload g = dao.create(gEClass, Payload.map(
                "nameA", "fromA",
                "nameB", "fromB",
                "nameE", "fromE"
        ), null);

        assertEquals("fromA", g.getAs(String.class, "nameA"));
        assertEquals("fromB", g.getAs(String.class, "nameB"));
        assertEquals("fromE", g.getAs(String.class, "nameE"));
    }

    // =========================================================================
    // Multiple query by ID
    // =========================================================================

    @Test
    public void testMultipleQueryByID(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        InheritanceTestModel m = buildInheritanceModel();
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass parentAEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".ParentA").orElseThrow();
        EClass parentBEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".ParentB").orElseThrow();
        EClass eEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".E").orElseThrow();
        EReference relationEntitiesRef = runtimeFixture.getAsmReferenceOf(parentAEClass, "relationEntities").orElseThrow();

        // Create ParentA instances with compositions and relations
        Payload parentA1 = dao.create(parentAEClass, Payload.map(
                "nameA", "A1", "entity", Payload.map("name", "C1")), null);
        Serializable parentA1Id = parentA1.getAs(idType, idName);

        Payload parentA2 = dao.create(parentAEClass, Payload.map(
                "nameA", "A2", "entity", Payload.map("name", "C2")), null);
        Serializable parentA2Id = parentA2.getAs(idType, idName);

        Payload parentA3 = dao.create(parentAEClass, Payload.map("nameA", "A3"), null);
        Serializable parentA3Id = parentA3.getAs(idType, idName);

        // Add relation entities
        dao.createNavigationInstanceAt(parentA1Id, relationEntitiesRef, Payload.map("name", "R1"), null);
        dao.createNavigationInstanceAt(parentA1Id, relationEntitiesRef, Payload.map("name", "R2"), null);
        dao.createNavigationInstanceAt(parentA2Id, relationEntitiesRef, Payload.map("name", "R3"), null);

        // Single ID
        List<Payload> results = dao.getByIdentifiers(parentAEClass, List.of(parentA1Id));
        assertEquals(1, results.size());
        Payload a1Result = results.stream()
                .filter(p -> "A1".equals(p.getAs(String.class, "nameA"))).findFirst().orElseThrow();
        assertEquals(parentA1Id, a1Result.getAs(idType, idName));
        assertNotNull(a1Result.getAsPayload("entity"));
        assertEquals("C1", a1Result.getAsPayload("entity").getAs(String.class, "name"));

        // Check relations via navigation
        List<Payload> rels = dao.getNavigationResultAt(parentA1Id, relationEntitiesRef);
        assertEquals(2, rels.size());
        assertEquals(1, rels.stream().filter(r -> "R1".equals(r.getAs(String.class, "name"))).count());
        assertEquals(1, rels.stream().filter(r -> "R2".equals(r.getAs(String.class, "name"))).count());

        // Multiple IDs
        List<Serializable> ids = new ArrayList<>(List.of(parentA1Id, parentA2Id, parentA3Id));
        results = dao.getByIdentifiers(parentAEClass, ids);
        assertEquals(3, results.size());

        // E is a descendant of ParentA — should be found when querying ParentA
        Payload entityE = dao.create(eEClass, Payload.map("nameA", "AInherited", "nameE", "E1"), null);
        Serializable eId = entityE.getAs(idType, idName);
        ids.add(eId);

        results = dao.getByIdentifiers(parentAEClass, ids);
        assertEquals(4, results.size());
        assertEquals(1, results.stream()
                .filter(p -> "AInherited".equals(p.getAs(String.class, "nameA"))).count());

        // ParentB is NOT a descendant of ParentA — should NOT be found
        Payload parentB = dao.create(parentBEClass, Payload.map("nameB", "B1"), null);
        ids.add(parentB.getAs(idType, idName));

        results = dao.getByIdentifiers(parentAEClass, ids);
        assertEquals(4, results.size()); // Still 4, ParentB filtered out
    }

    @Test
    public void testMultipleQueryByIDOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        InheritanceTestModel m = buildInheritanceModel();

        // Add explicit transfer types
        TransferObjectType compositionTransfer = newTransferObjectTypeBuilder()
                .withName("CompositionTransfer")
                .withMappedEntity(m.compositionEntity())
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(m.stringType())
                        .withMemberType(MAPPED).withBinding(m.compositionNameAttr()).build())
                .build();

        TransferObjectType relationTransfer = newTransferObjectTypeBuilder()
                .withName("RelationTransfer")
                .withMappedEntity(m.relationEntity())
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(m.stringType())
                        .withMemberType(MAPPED).withBinding(m.relationNameAttr()).build())
                .build();

        TransferObjectType parentATransfer = newTransferObjectTypeBuilder()
                .withName("ParentATransfer")
                .withMappedEntity(m.parentA())
                .withAttributes(newDataMemberBuilder().withName("nameA").withDataType(m.stringType())
                        .withMemberType(MAPPED).withBinding(m.nameAAttr()).build())
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("entity").withTarget(compositionTransfer)
                                .withLower(0).withUpper(1)
                                .withMemberType(MAPPED).withBinding(m.entityComposition())
                                .withRelationKind(AGGREGATION).withCreateable(true).build(),
                        newOneWayRelationMemberBuilder()
                                .withName("relationTransfers").withTarget(relationTransfer)
                                .withLower(0).withUpper(-1)
                                .withMemberType(MAPPED).withBinding(m.relationEntitiesRel())
                                .withRelationKind(AGGREGATION).withCreateable(true).build())
                .build();

        TransferObjectType transferE = newTransferObjectTypeBuilder()
                .withName("TransferE")
                .withMappedEntity(m.entityE())
                .withAttributes(
                        newDataMemberBuilder().withName("nameA").withDataType(m.stringType())
                                .withMemberType(MAPPED).withBinding(m.nameAAttr()).build(),
                        newDataMemberBuilder().withName("nameE").withDataType(m.stringType())
                                .withMemberType(MAPPED).withBinding(m.nameEAttr()).build())
                .build();

        TransferObjectType parentBTransfer = newTransferObjectTypeBuilder()
                .withName("ParentBTransfer")
                .withMappedEntity(m.parentB())
                .withAttributes(newDataMemberBuilder().withName("nameB").withDataType(m.stringType())
                        .withMemberType(MAPPED).withBinding(m.nameBAttr()).build())
                .build();

        m.model().getElements().addAll(List.of(compositionTransfer, relationTransfer,
                parentATransfer, transferE, parentBTransfer));
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass parentATEClass = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ParentATransfer").orElseThrow();
        EClass transferEEClass = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferE").orElseThrow();
        EClass parentBTEClass = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ParentBTransfer").orElseThrow();
        EReference relationTransfersRef = runtimeFixture.getAsmReferenceOf(parentATEClass, "relationTransfers").orElseThrow();

        // Create via transfer types
        Payload parentA1 = dao.create(parentATEClass, Payload.map(
                "nameA", "A1", "entity", Payload.map("name", "C1")), null);
        Serializable parentA1Id = parentA1.getAs(idType, idName);

        Payload parentA2 = dao.create(parentATEClass, Payload.map(
                "nameA", "A2", "entity", Payload.map("name", "C2")), null);
        Serializable parentA2Id = parentA2.getAs(idType, idName);

        Payload parentA3 = dao.create(parentATEClass, Payload.map("nameA", "A3"), null);
        Serializable parentA3Id = parentA3.getAs(idType, idName);

        // Add relation transfers
        dao.createNavigationInstanceAt(parentA1Id, relationTransfersRef, Payload.map("name", "R1"), null);
        dao.createNavigationInstanceAt(parentA1Id, relationTransfersRef, Payload.map("name", "R2"), null);
        dao.createNavigationInstanceAt(parentA2Id, relationTransfersRef, Payload.map("name", "R3"), null);

        // Single ID
        List<Payload> results = dao.getByIdentifiers(parentATEClass, List.of(parentA1Id));
        assertEquals(1, results.size());
        assertEquals("A1", results.get(0).getAs(String.class, "nameA"));
        assertNotNull(results.get(0).getAsPayload("entity"));
        assertEquals("C1", results.get(0).getAsPayload("entity").getAs(String.class, "name"));

        // Check relations via navigation
        List<Payload> rels = dao.getNavigationResultAt(parentA1Id, relationTransfersRef);
        assertEquals(2, rels.size());
        assertEquals(1, rels.stream().filter(r -> "R1".equals(r.getAs(String.class, "name"))).count());
        assertEquals(1, rels.stream().filter(r -> "R2".equals(r.getAs(String.class, "name"))).count());

        // Multiple IDs
        List<Serializable> ids = new ArrayList<>(List.of(parentA1Id, parentA2Id, parentA3Id));
        results = dao.getByIdentifiers(parentATEClass, ids);
        assertEquals(3, results.size());

        // TransferE maps E which extends ParentA — should be found via ParentATransfer
        Payload te = dao.create(transferEEClass, Payload.map("nameA", "AInherited", "nameE", "E1"), null);
        ids.add(te.getAs(idType, idName));

        results = dao.getByIdentifiers(parentATEClass, ids);
        assertEquals(4, results.size());
        assertEquals(1, results.stream()
                .filter(p -> "AInherited".equals(p.getAs(String.class, "nameA"))).count());

        // ParentBTransfer should NOT match ParentATransfer queries
        Payload pb = dao.create(parentBTEClass, Payload.map("nameB", "B1"), null);
        ids.add(pb.getAs(idType, idName));

        results = dao.getByIdentifiers(parentATEClass, ids);
        assertEquals(4, results.size());
    }

    // =========================================================================
    // Exists by ID
    // =========================================================================

    @Test
    public void testExistsByID(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        InheritanceTestModel m = buildInheritanceModel();
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass parentAEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".ParentA").orElseThrow();
        EClass parentBEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".ParentB").orElseThrow();
        EClass eEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".E").orElseThrow();
        EClass compositionEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".CompositionEntity").orElseThrow();
        EClass relationEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".RelationEntity").orElseThrow();
        EReference relationEntitiesRef = runtimeFixture.getAsmReferenceOf(parentAEClass, "relationEntities").orElseThrow();

        // Create ParentA with composition and relation
        Payload parentA1 = dao.create(parentAEClass, Payload.map(
                "nameA", "A1", "entity", Payload.map("name", "C1")), null);
        Serializable parentA1Id = parentA1.getAs(idType, idName);
        Serializable compositionId = parentA1.getAsPayload("entity").getAs(idType, idName);

        Payload r1 = dao.createNavigationInstanceAt(parentA1Id, relationEntitiesRef, Payload.map("name", "R1"), null);
        Serializable r1Id = r1.getAs(idType, idName);

        // Verify existence
        assertTrue(dao.existsById(parentAEClass, parentA1Id));
        assertEquals("A1", dao.getByIdentifier(parentAEClass, parentA1Id).orElseThrow().getAs(String.class, "nameA"));
        assertTrue(dao.existsById(compositionEClass, compositionId));
        assertTrue(dao.existsById(relationEClass, r1Id));
        assertEquals("R1", dao.getByIdentifier(relationEClass, r1Id).orElseThrow().getAs(String.class, "name"));

        // Delete parent — composition cascades, association survives
        dao.delete(parentAEClass, parentA1Id);

        assertFalse(dao.existsById(parentAEClass, parentA1Id));
        assertFalse(dao.existsById(compositionEClass, compositionId));
        assertTrue(dao.existsById(relationEClass, r1Id));
        assertEquals("R1", dao.getByIdentifier(relationEClass, r1Id).orElseThrow().getAs(String.class, "name"));

        // E accessible as ParentA
        Payload entityE = dao.create(eEClass, Payload.map("nameA", "E1"), null);
        Serializable eId = entityE.getAs(idType, idName);

        assertTrue(dao.existsById(eEClass, eId));
        assertTrue(dao.existsById(parentAEClass, eId));
        assertEquals("E1", dao.getByIdentifier(parentAEClass, eId).orElseThrow().getAs(String.class, "nameA"));

        dao.delete(eEClass, eId);
        assertFalse(dao.existsById(eEClass, eId));

        // ParentB NOT accessible as ParentA
        Payload parentB = dao.create(parentBEClass, Payload.map("nameB", "B1"), null);
        assertFalse(dao.existsById(parentAEClass, parentB.getAs(idType, idName)));
    }

    @Test
    public void testExistsByIDOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        InheritanceTestModel m = buildInheritanceModel();

        // Add explicit transfer types
        TransferObjectType compositionTransfer = newTransferObjectTypeBuilder()
                .withName("CompositionTransfer")
                .withMappedEntity(m.compositionEntity())
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(m.stringType())
                        .withMemberType(MAPPED).withBinding(m.compositionNameAttr()).build())
                .build();

        TransferObjectType relationTransfer = newTransferObjectTypeBuilder()
                .withName("RelationTransfer")
                .withMappedEntity(m.relationEntity())
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(m.stringType())
                        .withMemberType(MAPPED).withBinding(m.relationNameAttr()).build())
                .build();

        TransferObjectType parentATransfer = newTransferObjectTypeBuilder()
                .withName("ParentATransfer")
                .withMappedEntity(m.parentA())
                .withAttributes(newDataMemberBuilder().withName("nameA").withDataType(m.stringType())
                        .withMemberType(MAPPED).withBinding(m.nameAAttr()).build())
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("entity").withTarget(compositionTransfer)
                                .withLower(0).withUpper(1)
                                .withMemberType(MAPPED).withBinding(m.entityComposition())
                                .withRelationKind(AGGREGATION).withCreateable(true).build(),
                        newOneWayRelationMemberBuilder()
                                .withName("relationTransfers").withTarget(relationTransfer)
                                .withLower(0).withUpper(-1)
                                .withMemberType(MAPPED).withBinding(m.relationEntitiesRel())
                                .withRelationKind(AGGREGATION).withCreateable(true).build())
                .build();

        TransferObjectType transferE = newTransferObjectTypeBuilder()
                .withName("TransferE")
                .withMappedEntity(m.entityE())
                .withAttributes(
                        newDataMemberBuilder().withName("nameA").withDataType(m.stringType())
                                .withMemberType(MAPPED).withBinding(m.nameAAttr()).build(),
                        newDataMemberBuilder().withName("nameE").withDataType(m.stringType())
                                .withMemberType(MAPPED).withBinding(m.nameEAttr()).build())
                .build();

        TransferObjectType parentBTransfer = newTransferObjectTypeBuilder()
                .withName("ParentBTransfer")
                .withMappedEntity(m.parentB())
                .withAttributes(newDataMemberBuilder().withName("nameB").withDataType(m.stringType())
                        .withMemberType(MAPPED).withBinding(m.nameBAttr()).build())
                .build();

        m.model().getElements().addAll(List.of(compositionTransfer, relationTransfer,
                parentATransfer, transferE, parentBTransfer));
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass parentATEClass = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ParentATransfer").orElseThrow();
        EClass transferEEClass = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferE").orElseThrow();
        EClass parentBTEClass = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ParentBTransfer").orElseThrow();
        EClass compositionTEClass = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CompositionTransfer").orElseThrow();
        EClass relationTEClass = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".RelationTransfer").orElseThrow();
        EReference relationTransfersRef = runtimeFixture.getAsmReferenceOf(parentATEClass, "relationTransfers").orElseThrow();

        // Create ParentATransfer with composition and relation
        Payload parentA1 = dao.create(parentATEClass, Payload.map(
                "nameA", "A1", "entity", Payload.map("name", "C1")), null);
        Serializable parentA1Id = parentA1.getAs(idType, idName);
        Serializable compositionId = parentA1.getAsPayload("entity").getAs(idType, idName);

        Payload r1 = dao.createNavigationInstanceAt(parentA1Id, relationTransfersRef, Payload.map("name", "R1"), null);
        Serializable r1Id = r1.getAs(idType, idName);

        // Verify existence via transfer types
        assertTrue(dao.existsById(parentATEClass, parentA1Id));
        assertEquals("A1", dao.getByIdentifier(parentATEClass, parentA1Id).orElseThrow().getAs(String.class, "nameA"));
        assertTrue(dao.existsById(compositionTEClass, compositionId));
        assertTrue(dao.existsById(relationTEClass, r1Id));

        // Delete — composition cascades, relation survives
        dao.delete(parentATEClass, parentA1Id);

        assertFalse(dao.existsById(parentATEClass, parentA1Id));
        assertFalse(dao.existsById(compositionTEClass, compositionId));
        assertTrue(dao.existsById(relationTEClass, r1Id));

        // TransferE accessible as ParentATransfer
        Payload te = dao.create(transferEEClass, Payload.map("nameA", "E1", "nameE", "E1name"), null);
        Serializable teId = te.getAs(idType, idName);

        assertTrue(dao.existsById(transferEEClass, teId));
        assertTrue(dao.existsById(parentATEClass, teId));
        assertEquals("E1", dao.getByIdentifier(parentATEClass, teId).orElseThrow().getAs(String.class, "nameA"));

        dao.delete(transferEEClass, teId);
        assertFalse(dao.existsById(transferEEClass, teId));

        // ParentBTransfer NOT accessible as ParentATransfer
        Payload pb = dao.create(parentBTEClass, Payload.map("nameB", "B1"), null);
        assertFalse(dao.existsById(parentATEClass, pb.getAs(idType, idName)));
    }
}
