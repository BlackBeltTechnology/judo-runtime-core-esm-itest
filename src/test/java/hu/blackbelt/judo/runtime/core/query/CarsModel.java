package hu.blackbelt.judo.runtime.core.query;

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
import hu.blackbelt.judo.meta.esm.structure.DataFeature;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.StringType;

import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;

import java.util.Collections;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newMappingBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newTransferObjectTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;

/**
 * Small ESM model of the query model fixture tests: {@code Car -> Person -> City -> Country} (associations; {@code Car.ownerCity}
 * is derived through the navigation), the transfer {@code CarInfo} of {@code Car} and the transfer {@code Tester} with the
 * derived relation {@code carsInHungary} (navigation inside a filter, target {@code CarInfo}).
 */
final class CarsModel {

    static final String MODEL_NAME = "M";
    static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    private CarsModel() {
    }

    static Model create() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EntityType country = newEntityTypeBuilder()
                .withName("Country")
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MemberType.STORED).build())
                .build();
        country.setMapping(newMappingBuilder().withTarget(country).build());

        final EntityType city = newEntityTypeBuilder()
                .withName("City")
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MemberType.STORED).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("country")
                        .withTarget(country)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        city.setMapping(newMappingBuilder().withTarget(city).build());

        final EntityType person = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MemberType.STORED).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("city")
                        .withTarget(city)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        final DataFeature licensePlate = newDataMemberBuilder().withName("licensePlate").withDataType(stringType).withMemberType(MemberType.STORED).build();
        final DataFeature ownerCity = newDataMemberBuilder()
                .withName("ownerCity")
                .withDataType(stringType)
                .withMemberType(MemberType.DERIVED)
                .withGetterExpression("self.owner.city.name")
                .build();
        final EntityType car = newEntityTypeBuilder()
                .withName("Car")
                .withAttributes(licensePlate)
                .withAttributes(ownerCity)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("owner")
                        .withTarget(person)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        car.setMapping(newMappingBuilder().withTarget(car).build());

        final TransferObjectType carInfo = newTransferObjectTypeBuilder()
                .withName("CarInfo")
                .withMapping(newMappingBuilder().withTarget(car).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("licensePlate")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(licensePlate)
                        .withDataType(stringType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("ownerCity")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(ownerCity)
                        .withDataType(stringType)
                        .build())
                .build();

        final TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("carsInHungary")
                        .withLower(0).withUpper(-1)
                        .withTarget(carInfo)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(MODEL_NAME + "::Car!filter(c | c.owner.city.country.name == 'Hungary')")
                        .build())
                .build();

        return newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, country, city, person, car, carInfo, tester)
                .build();
    }

    /**
     * @param fixture    initialized runtime of {@link #create()}
     * @param fqName     fully qualified name of the ASM class
     * @return the class
     */
    static EClass type(final JudoRuntimeFixture fixture, final String fqName) {
        return fixture.getAsmUtils().all(EClass.class)
                .filter(c -> fqName.equals(AsmUtils.getClassifierFQName(c)))
                .findAny().orElseThrow(() -> new IllegalStateException(fqName + " not found in the ASM model"));
    }

    /**
     * @param fixture initialized runtime of {@link #create()}
     * @return the {@code carsInHungary} reference of the {@code Tester} transfer
     */
    static EReference carsInHungary(final JudoRuntimeFixture fixture) {
        return type(fixture, MODEL_NAME + ".Tester").getEAllReferences().stream()
                .filter(r -> "carsInHungary".equals(r.getName())).findAny().orElseThrow();
    }

    /**
     * Three cars: ABC-123 (Gipsz Jakab, Budapest, Hungary), ABC-124 (Teszt Elek, Debrecen, Hungary), XYZ-001 (Franz, Wien, Austria).
     *
     * @param fixture initialized runtime of {@link #create()}
     */
    static void populate(final JudoRuntimeFixture fixture) {
        final DAO dao = fixture.getDao();
        final DAO.QueryCustomizer noMask = DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build();
        final EClass countryType = type(fixture, DTO_PACKAGE + ".Country");
        final EClass cityType = type(fixture, DTO_PACKAGE + ".City");
        final EClass personType = type(fixture, DTO_PACKAGE + ".Person");
        final EClass carType = type(fixture, DTO_PACKAGE + ".Car");

        final Payload hungary = dao.create(countryType, Payload.map("name", "Hungary"), noMask);
        final Payload austria = dao.create(countryType, Payload.map("name", "Austria"), noMask);
        final Payload budapest = dao.create(cityType, Payload.map("name", "Budapest", "country", hungary), noMask);
        final Payload debrecen = dao.create(cityType, Payload.map("name", "Debrecen", "country", hungary), noMask);
        final Payload wien = dao.create(cityType, Payload.map("name", "Wien", "country", austria), noMask);
        final Payload gipsz = dao.create(personType, Payload.map("name", "Gipsz Jakab", "city", budapest), noMask);
        final Payload teszt = dao.create(personType, Payload.map("name", "Teszt Elek", "city", debrecen), noMask);
        final Payload franz = dao.create(personType, Payload.map("name", "Franz", "city", wien), noMask);
        dao.create(carType, Payload.map("licensePlate", "ABC-123", "owner", gipsz), noMask);
        dao.create(carType, Payload.map("licensePlate", "ABC-124", "owner", teszt), noMask);
        dao.create(carType, Payload.map("licensePlate", "XYZ-001", "owner", franz), noMask);
    }
}
