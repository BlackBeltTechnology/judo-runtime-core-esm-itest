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

import java.lang.Class;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.ASSOCIATION;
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

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass childEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Child").orElseThrow();

        UUID c1ID = dao.create(childEClass, Payload.map(
                "name", "C1"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        Payload c2Payload = dao.create(childEClass, Payload.map(
                "name", "C2",
                "parent", Payload.map(idName, c1ID)
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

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

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass gadgetEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Gadget").orElseThrow();
        EClass laptopEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Laptop").orElseThrow();
        EClass developerEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Developer").orElseThrow();
        EReference gadgetERereference = runtimeFixture.getAsmReferenceOf(developerEClass, "gadget").orElseThrow();
        EReference laptopERereference = runtimeFixture.getAsmReferenceOf(developerEClass, "laptop").orElseThrow();

        // prep gadgets
        UUID laptopId = dao.create(laptopEClass, Payload.map(
                "name", "M1 Pro",
                "modelYear", 2021
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        dao.create(laptopEClass, Payload.map(
                "name", "M2 Max",
                "modelYear", 2023
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        UUID gadgetId = dao.create(gadgetEClass, Payload.map(
                "name", "XDR"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        // create dev without gadget and check empty relations
        Payload devPayload = dao.create(developerEClass, Payload.map(
                "name", "Dev"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        assertNull(devPayload.getAsPayload("gadget"));
        assertNull(devPayload.getAsPayload("laptop"));

        List<Payload> laptopReferenceResult = dao.getNavigationResultAt(devPayload.getAs(idType, idName), laptopERereference);
        assertTrue(laptopReferenceResult.isEmpty());

        // create dev with gadget (laptop) and check relations for correct laptop
        Payload devPayload2 = dao.create(developerEClass, Payload.map(
                "name", "Dev2",
                "gadget", Payload.map(idName, laptopId)
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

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
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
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

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();
        EClass cEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".C").orElseThrow();

        // create b, delete as a
        UUID bID = dao.create(bEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, bID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, bID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, bID).isEmpty());

        dao.delete(aEClass, bID);

        assertTrue(dao.getByIdentifier(aEClass, bID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, bID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, bID).isEmpty());

        // create b, delete as b
        UUID b1ID = dao.create(bEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, b1ID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, b1ID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, b1ID).isEmpty());

        dao.delete(bEClass, b1ID);

        assertTrue(dao.getByIdentifier(aEClass, b1ID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, b1ID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, b1ID).isEmpty());

        // create c, delete as a
        UUID cID = dao.create(cEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, cID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, cID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, cID).isPresent());

        dao.delete(aEClass, cID);

        assertTrue(dao.getByIdentifier(aEClass, cID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, cID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, cID).isEmpty());

        // create c, delete as b
        UUID c1ID = dao.create(cEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, c1ID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, c1ID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, c1ID).isPresent());

        dao.delete(bEClass, c1ID);

        assertTrue(dao.getByIdentifier(aEClass, c1ID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, c1ID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, c1ID).isEmpty());

        // create c, delete as c
        UUID c2ID = dao.create(cEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build()).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, c2ID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, c2ID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, c2ID).isPresent());

        dao.delete(cEClass, c2ID);

        assertTrue(dao.getByIdentifier(aEClass, c2ID).isEmpty());
        assertTrue(dao.getByIdentifier(bEClass, c2ID).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, c2ID).isEmpty());
    }

}
