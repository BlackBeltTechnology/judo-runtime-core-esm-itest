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
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MappedTransferNavigationTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testNavigateThroughSingleValuedRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // City entity
        final DataMember cityName = newDataMemberBuilder().withName("cityName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType city = newEntityTypeBuilder().withName("City").withAttributes(cityName).build();
        city.setMapping(newMappingBuilder().withTarget(city).build());

        // Person entity with city relation
        final DataMember personName = newDataMemberBuilder().withName("personName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember personCity = newOneWayRelationMemberBuilder()
                .withName("city")
                .withTarget(city)
                .withLower(0).withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final EntityType person = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(personName)
                .withRelations(personCity)
                .build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        // Transfer for Person with derived cityName through navigation
        final TransferObjectType personTransfer = newTransferObjectTypeBuilder()
                .withName("PersonTransfer")
                .withMappedEntity(person)
                .withAttributes(
                        newDataMemberBuilder().withName("personName").withDataType(stringType).withMemberType(MAPPED).withBinding(personName).build(),
                        newDataMemberBuilder().withName("cityName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.city.cityName").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, city, person, personTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass cityDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".City").orElseThrow();
        final EClass personDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final EClass personTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PersonTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create city and person
        final Payload cityPayload = runtimeFixture.getDao().create(cityDtoType, map("cityName", "Budapest"), null);
        final Payload personPayload = runtimeFixture.getDao().create(personDtoType, map("personName", "John"), null);

        // Set city reference on person
        final EReference cityRef = personDtoType.getEAllReferences().stream()
                .filter(r -> "city".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(cityRef, personPayload.getAs(UUID.class, idName),
                Collections.singletonList(cityPayload.getAs(UUID.class, idName)));

        // Read through transfer — derived cityName should resolve
        final Payload transfer = runtimeFixture.getDao().getByIdentifier(personTransferType,
                personPayload.getAs(UUID.class, idName)).orElseThrow();
        assertThat(transfer.getAs(String.class, "personName"), equalTo("John"));
        assertThat(transfer.getAs(String.class, "cityName"), equalTo("Budapest"));

        // Person without city
        final Payload person2 = runtimeFixture.getDao().create(personDtoType, map("personName", "Jane"), null);
        final Payload transfer2 = runtimeFixture.getDao().getByIdentifier(personTransferType,
                person2.getAs(UUID.class, idName)).orElseThrow();
        assertThat(transfer2.getAs(String.class, "personName"), equalTo("Jane"));
        assertThat(transfer2.get("cityName"), nullValue());
    }

    @Test
    public void testNavigateThroughMultiValuedRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Order item entity
        final DataMember itemName = newDataMemberBuilder().withName("itemName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember quantity = newDataMemberBuilder().withName("quantity").withDataType(integerType).withMemberType(STORED).build();
        final EntityType orderItem = newEntityTypeBuilder().withName("OrderItem").withAttributes(itemName, quantity).build();
        orderItem.setMapping(newMappingBuilder().withTarget(orderItem).build());

        // Order entity with items
        final DataMember orderName = newDataMemberBuilder().withName("orderName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("items")
                .withTarget(orderItem)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType order = newEntityTypeBuilder()
                .withName("Order")
                .withAttributes(orderName)
                .withRelations(items)
                .build();
        order.setMapping(newMappingBuilder().withTarget(order).build());

        // Transfer with derived navigation through multi-valued relation
        final TransferObjectType orderTransfer = newTransferObjectTypeBuilder()
                .withName("OrderTransfer")
                .withMappedEntity(order)
                .withAttributes(
                        newDataMemberBuilder().withName("orderName").withDataType(stringType).withMemberType(MAPPED).withBinding(orderName).build(),
                        newDataMemberBuilder().withName("itemCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!count()").build(),
                        newDataMemberBuilder().withName("totalQuantity").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!sum(i | i.quantity)").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("items").withTarget(orderItem)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(items).withRelationKind(COMPOSITION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, orderItem, order, orderTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass orderTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".OrderTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(orderTransferType, map(
                "orderName", "Order1",
                "items", List.of(
                        map("itemName", "Widget", "quantity", 5),
                        map("itemName", "Gadget", "quantity", 3),
                        map("itemName", "Doohickey", "quantity", 2)
                )
        ), null);

        final Payload read = runtimeFixture.getDao().getByIdentifier(orderTransferType,
                created.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(String.class, "orderName"), equalTo("Order1"));
        assertThat(read.getAs(Integer.class, "itemCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "totalQuantity"), equalTo(10));
    }

    @Test
    public void testSelfNavigationOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember firstName = newDataMemberBuilder().withName("firstName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember lastName = newDataMemberBuilder().withName("lastName").withDataType(stringType).withMemberType(STORED).build();

        final EntityType person = newEntityTypeBuilder().withName("Person").withAttributes(firstName, lastName).build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        // Transfer with derived fullName that concatenates two stored attributes
        final TransferObjectType personTransfer = newTransferObjectTypeBuilder()
                .withName("PersonTransfer")
                .withMappedEntity(person)
                .withAttributes(
                        newDataMemberBuilder().withName("firstName").withDataType(stringType).withMemberType(MAPPED).withBinding(firstName).build(),
                        newDataMemberBuilder().withName("lastName").withDataType(stringType).withMemberType(MAPPED).withBinding(lastName).build(),
                        newDataMemberBuilder().withName("fullName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.firstName + \" \" + self.lastName").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, person, personTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PersonTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(transferType, map("firstName", "John", "lastName", "Doe"), null);
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType, created.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(String.class, "fullName"), equalTo("John Doe"));
    }

    @Test
    public void testDeepMultiLevelNavigation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Country entity
        final DataMember countryName = newDataMemberBuilder().withName("countryName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType country = newEntityTypeBuilder().withName("Country").withAttributes(countryName).build();
        country.setMapping(newMappingBuilder().withTarget(country).build());

        // City entity with country association
        final DataMember cityNameAttr = newDataMemberBuilder().withName("cityName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember cityCountry = newOneWayRelationMemberBuilder()
                .withName("country").withTarget(country).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType city = newEntityTypeBuilder().withName("City")
                .withAttributes(cityNameAttr).withRelations(cityCountry).build();
        city.setMapping(newMappingBuilder().withTarget(city).build());

        // Person entity with city association
        final DataMember personNameAttr = newDataMemberBuilder().withName("personName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember personCityRel = newOneWayRelationMemberBuilder()
                .withName("city").withTarget(city).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType person = newEntityTypeBuilder().withName("Person")
                .withAttributes(personNameAttr).withRelations(personCityRel).build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        // Transfer that navigates 3 levels deep: person → city → country
        final TransferObjectType personTransfer = newTransferObjectTypeBuilder()
                .withName("PersonTransfer")
                .withMappedEntity(person)
                .withAttributes(
                        newDataMemberBuilder().withName("personName").withDataType(stringType).withMemberType(MAPPED).withBinding(personNameAttr).build(),
                        newDataMemberBuilder().withName("cityName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.city.cityName").build(),
                        newDataMemberBuilder().withName("countryName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.city.country.countryName").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, country, city, person, personTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass countryDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Country").orElseThrow();
        final EClass cityDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".City").orElseThrow();
        final EClass personDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PersonTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create country, city, person and link them
        final Payload hu = runtimeFixture.getDao().create(countryDtoType, map("countryName", "Hungary"), null);
        final Payload bp = runtimeFixture.getDao().create(cityDtoType, map("cityName", "Budapest"), null);
        final Payload john = runtimeFixture.getDao().create(personDtoType, map("personName", "John"), null);

        // Link city → country
        final EReference countryRef = cityDtoType.getEAllReferences().stream()
                .filter(r -> "country".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(countryRef, bp.getAs(UUID.class, idName),
                Collections.singletonList(hu.getAs(UUID.class, idName)));

        // Link person → city
        final EReference cityRef = personDtoType.getEAllReferences().stream()
                .filter(r -> "city".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(cityRef, john.getAs(UUID.class, idName),
                Collections.singletonList(bp.getAs(UUID.class, idName)));

        // Verify deep navigation
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType, john.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "personName"), equalTo("John"));
        assertThat(read.getAs(String.class, "cityName"), equalTo("Budapest"));
        assertThat(read.getAs(String.class, "countryName"), equalTo("Hungary"));

        // Person without city — deep navigation returns null
        final Payload jane = runtimeFixture.getDao().create(personDtoType, map("personName", "Jane"), null);
        final Payload janeRead = runtimeFixture.getDao().getByIdentifier(transferType, jane.getAs(UUID.class, idName)).orElseThrow();
        assertThat(janeRead.get("cityName"), nullValue());
        assertThat(janeRead.get("countryName"), nullValue());
    }

    @Test
    public void testNavigationWithInheritance(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Address entity
        final DataMember street = newDataMemberBuilder().withName("street").withDataType(stringType).withMemberType(STORED).build();
        final EntityType address = newEntityTypeBuilder().withName("Address").withAttributes(street).build();
        address.setMapping(newMappingBuilder().withTarget(address).build());

        // Base entity with address relation
        final DataMember baseName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember baseAddress = newOneWayRelationMemberBuilder()
                .withName("address").withTarget(address).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType base = newEntityTypeBuilder().withName("Base")
                .withAttributes(baseName).withRelations(baseAddress).build();
        base.setMapping(newMappingBuilder().withTarget(base).build());

        // Derived entity inherits address relation from Base
        final DataMember extra = newDataMemberBuilder().withName("extra").withDataType(stringType).withMemberType(STORED).build();
        final EntityType derived = newEntityTypeBuilder().withName("Derived")
                .withGeneralizations(newGeneralizationBuilder().withTarget(base).build())
                .withAttributes(extra).build();
        derived.setMapping(newMappingBuilder().withTarget(derived).build());

        // Transfer for Derived navigates through inherited address relation
        final TransferObjectType derivedTransfer = newTransferObjectTypeBuilder()
                .withName("DerivedTransfer")
                .withMappedEntity(derived)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(baseName).build(),
                        newDataMemberBuilder().withName("extra").withDataType(stringType).withMemberType(MAPPED).withBinding(extra).build(),
                        newDataMemberBuilder().withName("addressStreet").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.address.street").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("address").withTarget(address)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(baseAddress).withRelationKind(ASSOCIATION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, address, base, derived, derivedTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass addressDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Address").orElseThrow();
        final EClass derivedTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DerivedTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create address and derived entity
        final Payload addr = runtimeFixture.getDao().create(addressDtoType, map("street", "Main St 1"), null);
        final Payload entity = runtimeFixture.getDao().create(derivedTransferType, map("name", "Test", "extra", "Data"), null);

        // Set inherited address relation
        final EReference addrRef = derivedTransferType.getEAllReferences().stream()
                .filter(r -> "address".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(addrRef, entity.getAs(UUID.class, idName),
                Collections.singletonList(addr.getAs(UUID.class, idName)));

        // Verify navigation through inherited relation
        final Payload read = runtimeFixture.getDao().getByIdentifier(derivedTransferType, entity.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "name"), equalTo("Test"));
        assertThat(read.getAs(String.class, "extra"), equalTo("Data"));
        assertThat(read.getAs(String.class, "addressStreet"), equalTo("Main St 1"));
    }

    @Test
    public void testStaticNavigation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Entity C with name
        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityC = newEntityTypeBuilder().withName("C").withAttributes(cName).build();
        entityC.setMappedEntity(entityC);

        // Entity B with name and relation c -> C
        final DataMember bName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember bToC = newOneWayRelationMemberBuilder()
                .withName("c").withTarget(entityC).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType entityB = newEntityTypeBuilder().withName("B").withAttributes(bName).withRelations(bToC).build();
        entityB.setMappedEntity(entityB);

        // Entity A with:
        //   - stored blist: B[]
        //   - derived bbAll: B.all()
        //   - derived clist: self.blist.c
        final OneWayRelationMember blist = newOneWayRelationMemberBuilder()
                .withName("blist").withTarget(entityB).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final OneWayRelationMember bbAll = newOneWayRelationMemberBuilder()
                .withName("bbAll").withTarget(entityB).withLower(0).withUpper(-1)
                .withMemberType(DERIVED).withRelationKind(ASSOCIATION)
                .withGetterExpression(MODEL_NAME + "::B").build();
        final OneWayRelationMember clist = newOneWayRelationMemberBuilder()
                .withName("clist").withTarget(entityC).withLower(0).withUpper(-1)
                .withMemberType(DERIVED).withRelationKind(ASSOCIATION)
                .withGetterExpression("self.blist.c").build();
        final EntityType entityA = newEntityTypeBuilder().withName("A")
                .withRelations(blist, bbAll, clist).build();
        entityA.setMappedEntity(entityA);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityC, entityB, entityA).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass aType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".A").orElseThrow();
        final EClass bType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".B").orElseThrow();
        final EClass cType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".C").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();
        final DAO dao = runtimeFixture.getDao();

        // Create A (no B/C yet)
        final Payload a = dao.create(aType, map(), null);
        final UUID aId = a.getAs(UUID.class, idName);

        // Verify bbAll is empty (no B instances exist)
        final EReference bbAllRef = aType.getEAllReferences().stream()
                .filter(r -> "bbAll".equals(r.getName())).findFirst().orElseThrow();
        List<Payload> bbAllResult = dao.getNavigationResultAt(aId, bbAllRef);
        assertThat(bbAllResult.size(), equalTo(0));

        // Create C and B (B points to C)
        final Payload c = dao.create(cType, map("name", "c"), null);
        final UUID cId = c.getAs(UUID.class, idName);
        final Payload b = dao.create(bType, map("name", "b"), null);
        final UUID bId = b.getAs(UUID.class, idName);
        final EReference bToCRef = bType.getEAllReferences().stream()
                .filter(r -> "c".equals(r.getName())).findFirst().orElseThrow();
        dao.setReference(bToCRef, bId, Collections.singletonList(cId));

        // Add B to A's blist
        final EReference blistRef = aType.getEAllReferences().stream()
                .filter(r -> "blist".equals(r.getName())).findFirst().orElseThrow();
        dao.addReferences(blistRef, aId, Collections.singletonList(bId));

        // Now bbAll should return all B instances (1)
        bbAllResult = dao.getNavigationResultAt(aId, bbAllRef);
        assertThat(bbAllResult.size(), equalTo(1));
        assertThat(bbAllResult.get(0).getAs(UUID.class, idName), equalTo(bId));

        // clist (self.blist.c) should return the C through blist
        final EReference clistRef = aType.getEAllReferences().stream()
                .filter(r -> "clist".equals(r.getName())).findFirst().orElseThrow();
        List<Payload> clistResult = dao.getNavigationResultAt(aId, clistRef);
        assertThat(clistResult.size(), equalTo(1));
        assertThat(clistResult.get(0).getAs(UUID.class, idName), equalTo(cId));

        // Create another B (b2) pointing to C, verify bbAll grows to 2
        final Payload c2 = dao.create(cType, map("name", "c2"), null);
        final Payload b2 = dao.create(bType, map("name", "b2"), null);
        final UUID b2Id = b2.getAs(UUID.class, idName);
        dao.setReference(bToCRef, b2Id, Collections.singletonList(c.getAs(UUID.class, idName)));

        bbAllResult = dao.getNavigationResultAt(aId, bbAllRef);
        assertThat(bbAllResult.size(), equalTo(2));
    }
}
