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

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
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

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MappedTransferCastingFunctionsTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testKindOfAndTypeOfOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Abstract base entity: Animal
        final DataMember animalName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType animal = newEntityTypeBuilder()
                .withName("Animal")
                .withAbstract_(true)
                .withAttributes(animalName)
                .build();
        animal.setMapping(newMappingBuilder().withTarget(animal).build());

        // Concrete subtype: Dog
        final DataMember breed = newDataMemberBuilder().withName("breed").withDataType(stringType).withMemberType(STORED).build();
        final EntityType dog = newEntityTypeBuilder()
                .withName("Dog")
                .withGeneralizations(newGeneralizationBuilder().withTarget(animal).build())
                .withAttributes(breed)
                .build();
        dog.setMapping(newMappingBuilder().withTarget(dog).build());

        // Concrete subtype: Cat
        final DataMember indoor = newDataMemberBuilder().withName("indoor").withDataType(booleanType).withMemberType(STORED).build();
        final EntityType cat = newEntityTypeBuilder()
                .withName("Cat")
                .withGeneralizations(newGeneralizationBuilder().withTarget(animal).build())
                .withAttributes(indoor)
                .build();
        cat.setMapping(newMappingBuilder().withTarget(cat).build());

        // Transfer object for Animal with kindOf/typeOf derived attributes
        final TransferObjectType animalTransfer = newTransferObjectTypeBuilder()
                .withName("AnimalTransfer")
                .withMappedEntity(animal)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(animalName).build(),
                        newDataMemberBuilder().withName("isDog").withDataType(booleanType).withMemberType(DERIVED)
                                .withGetterExpression("self!kindOf(" + MODEL_NAME + "::Dog)").build(),
                        newDataMemberBuilder().withName("isCat").withDataType(booleanType).withMemberType(DERIVED)
                                .withGetterExpression("self!kindOf(" + MODEL_NAME + "::Cat)").build(),
                        newDataMemberBuilder().withName("isExactlyDog").withDataType(booleanType).withMemberType(DERIVED)
                                .withGetterExpression("self!typeOf(" + MODEL_NAME + "::Dog)").build(),
                        newDataMemberBuilder().withName("isExactlyCat").withDataType(booleanType).withMemberType(DERIVED)
                                .withGetterExpression("self!typeOf(" + MODEL_NAME + "::Cat)").build(),
                        newDataMemberBuilder().withName("isAnimal").withDataType(booleanType).withMemberType(DERIVED)
                                .withGetterExpression("self!kindOf(" + MODEL_NAME + "::Animal)").build()
                )
                .build();

        // Transfer for Dog
        final TransferObjectType dogTransfer = newTransferObjectTypeBuilder()
                .withName("DogTransfer")
                .withMappedEntity(dog)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(animalName).build(),
                        newDataMemberBuilder().withName("breed").withDataType(stringType).withMemberType(MAPPED).withBinding(breed).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, animal, dog, cat, animalTransfer, dogTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass dogDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Dog").orElseThrow();
        final EClass catDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Cat").orElseThrow();
        final EClass animalTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".AnimalTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create a Dog and a Cat via entity DTOs
        final Payload dogPayload = runtimeFixture.getDao().create(dogDtoType, map("name", "Rex", "breed", "Labrador"), null);
        final Payload catPayload = runtimeFixture.getDao().create(catDtoType, map("name", "Whiskers", "indoor", true), null);

        // Read the Dog through AnimalTransfer
        final Payload dogAsAnimal = runtimeFixture.getDao().getByIdentifier(animalTransferType, dogPayload.getAs(UUID.class, idName)).orElseThrow();
        assertThat(dogAsAnimal.getAs(String.class, "name"), equalTo("Rex"));
        assertThat(dogAsAnimal.getAs(Boolean.class, "isDog"), equalTo(true));
        assertThat(dogAsAnimal.getAs(Boolean.class, "isCat"), equalTo(false));
        assertThat(dogAsAnimal.getAs(Boolean.class, "isExactlyDog"), equalTo(true));
        assertThat(dogAsAnimal.getAs(Boolean.class, "isExactlyCat"), equalTo(false));
        assertThat(dogAsAnimal.getAs(Boolean.class, "isAnimal"), equalTo(true));

        // Read the Cat through AnimalTransfer
        final Payload catAsAnimal = runtimeFixture.getDao().getByIdentifier(animalTransferType, catPayload.getAs(UUID.class, idName)).orElseThrow();
        assertThat(catAsAnimal.getAs(String.class, "name"), equalTo("Whiskers"));
        assertThat(catAsAnimal.getAs(Boolean.class, "isDog"), equalTo(false));
        assertThat(catAsAnimal.getAs(Boolean.class, "isCat"), equalTo(true));
        assertThat(catAsAnimal.getAs(Boolean.class, "isExactlyDog"), equalTo(false));
        assertThat(catAsAnimal.getAs(Boolean.class, "isExactlyCat"), equalTo(true));
        assertThat(catAsAnimal.getAs(Boolean.class, "isAnimal"), equalTo(true));
    }

    @Test
    public void testAsTypeOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember animalName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType animal = newEntityTypeBuilder()
                .withName("Animal")
                .withAbstract_(true)
                .withAttributes(animalName)
                .build();
        animal.setMapping(newMappingBuilder().withTarget(animal).build());

        final DataMember breed = newDataMemberBuilder().withName("breed").withDataType(stringType).withMemberType(STORED).build();
        final EntityType dog = newEntityTypeBuilder()
                .withName("Dog")
                .withGeneralizations(newGeneralizationBuilder().withTarget(animal).build())
                .withAttributes(breed)
                .build();
        dog.setMapping(newMappingBuilder().withTarget(dog).build());

        final EntityType cat = newEntityTypeBuilder()
                .withName("Cat")
                .withGeneralizations(newGeneralizationBuilder().withTarget(animal).build())
                .build();
        cat.setMapping(newMappingBuilder().withTarget(cat).build());

        // Transfer with asType-based derived attributes
        final TransferObjectType animalTransfer = newTransferObjectTypeBuilder()
                .withName("AnimalTransfer")
                .withMappedEntity(animal)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(animalName).build(),
                        newDataMemberBuilder().withName("dogBreed").withDataType(stringType).withMemberType(DERIVED)
                                .withGetterExpression("self!asType(" + MODEL_NAME + "::Dog).breed").build(),
                        newDataMemberBuilder().withName("isDogDefined").withDataType(booleanType).withMemberType(DERIVED)
                                .withGetterExpression("self!asType(" + MODEL_NAME + "::Dog)!isDefined()").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, animal, dog, cat, animalTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass dogDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Dog").orElseThrow();
        final EClass catDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Cat").orElseThrow();
        final EClass animalTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".AnimalTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload dogPayload = runtimeFixture.getDao().create(dogDtoType, map("name", "Rex", "breed", "Labrador"), null);
        final Payload catPayload = runtimeFixture.getDao().create(catDtoType, map("name", "Whiskers"), null);

        // Dog via AnimalTransfer — asType(Dog) should resolve breed
        final Payload dogTransfer = runtimeFixture.getDao().getByIdentifier(animalTransferType, dogPayload.getAs(UUID.class, idName)).orElseThrow();
        assertThat(dogTransfer.getAs(String.class, "dogBreed"), equalTo("Labrador"));
        assertThat(dogTransfer.getAs(Boolean.class, "isDogDefined"), equalTo(true));

        // Cat via AnimalTransfer — asType(Dog) should be undefined
        final Payload catTransfer = runtimeFixture.getDao().getByIdentifier(animalTransferType, catPayload.getAs(UUID.class, idName)).orElseThrow();
        assertNull(catTransfer.get("dogBreed"));
        assertThat(catTransfer.getAs(Boolean.class, "isDogDefined"), equalTo(false));
    }

    @Test
    public void testAsCollectionOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember animalName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType animal = newEntityTypeBuilder()
                .withName("Animal")
                .withAbstract_(true)
                .withAttributes(animalName)
                .build();
        animal.setMapping(newMappingBuilder().withTarget(animal).build());

        final EntityType dog = newEntityTypeBuilder()
                .withName("Dog")
                .withGeneralizations(newGeneralizationBuilder().withTarget(animal).build())
                .build();
        dog.setMapping(newMappingBuilder().withTarget(dog).build());

        final EntityType cat = newEntityTypeBuilder()
                .withName("Cat")
                .withGeneralizations(newGeneralizationBuilder().withTarget(animal).build())
                .build();
        cat.setMapping(newMappingBuilder().withTarget(cat).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, animal, dog, cat)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass dogDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Dog").orElseThrow();
        final EClass catDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Cat").orElseThrow();
        final EClass animalDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Animal").orElseThrow();

        // Create 2 dogs and 1 cat
        runtimeFixture.getDao().create(dogDtoType, map("name", "Rex"), null);
        runtimeFixture.getDao().create(dogDtoType, map("name", "Buddy"), null);
        runtimeFixture.getDao().create(catDtoType, map("name", "Whiskers"), null);

        // Query all animals — should include both dogs and cats
        final List<Payload> allAnimals = runtimeFixture.getDao().getAllOf(animalDtoType);
        assertThat(allAnimals.size(), equalTo(3));

        // Query dogs only
        final List<Payload> dogs = runtimeFixture.getDao().getAllOf(dogDtoType);
        assertThat(dogs.size(), equalTo(2));

        // Query cats only
        final List<Payload> cats = runtimeFixture.getDao().getAllOf(catDtoType);
        assertThat(cats.size(), equalTo(1));
    }

    @Test
    public void testSubTypeExpressionOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Base: Vehicle
        final DataMember vehicleName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType vehicle = newEntityTypeBuilder().withName("Vehicle").withAbstract_(true).withAttributes(vehicleName).build();
        vehicle.setMapping(newMappingBuilder().withTarget(vehicle).build());

        // Subtype: Car with doors
        final DataMember doors = newDataMemberBuilder().withName("doors").withDataType(integerType).withMemberType(STORED).build();
        final EntityType car = newEntityTypeBuilder().withName("Car")
                .withGeneralizations(newGeneralizationBuilder().withTarget(vehicle).build())
                .withAttributes(doors).build();
        car.setMapping(newMappingBuilder().withTarget(car).build());

        // Subtype: Motorcycle
        final DataMember hasSidecar = newDataMemberBuilder().withName("hasSidecar").withDataType(booleanType).withMemberType(STORED).build();
        final EntityType motorcycle = newEntityTypeBuilder().withName("Motorcycle")
                .withGeneralizations(newGeneralizationBuilder().withTarget(vehicle).build())
                .withAttributes(hasSidecar).build();
        motorcycle.setMapping(newMappingBuilder().withTarget(motorcycle).build());

        // Garage with vehicles composition
        final OneWayRelationMember garageVehicles = newOneWayRelationMemberBuilder()
                .withName("vehicles").withTarget(vehicle).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final DataMember garageName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType garage = newEntityTypeBuilder().withName("Garage")
                .withAttributes(garageName).withRelations(garageVehicles).build();
        garage.setMapping(newMappingBuilder().withTarget(garage).build());

        // Transfer for garage with derived counts by subtype
        final TransferObjectType garageTransfer = newTransferObjectTypeBuilder()
                .withName("GarageTransfer").withMappedEntity(garage)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(garageName).build(),
                        newDataMemberBuilder().withName("vehicleCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.vehicles!count()").build(),
                        newDataMemberBuilder().withName("carCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.vehicles!filter(v | v!kindOf(" + MODEL_NAME + "::Car))!count()").build(),
                        newDataMemberBuilder().withName("motorcycleCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.vehicles!filter(v | v!kindOf(" + MODEL_NAME + "::Motorcycle))!count()").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("vehicles").withTarget(vehicle)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(garageVehicles).withRelationKind(RelationKind.ASSOCIATION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, integerType, vehicle, car, motorcycle, garage, garageTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass carDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Car").orElseThrow();
        final EClass motorcycleDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Motorcycle").orElseThrow();
        final EClass garageTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".GarageTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create garage
        final Payload g = runtimeFixture.getDao().create(garageTransferType, map("name", "MyGarage"), null);

        // Create vehicles and link to garage
        final Payload car1 = runtimeFixture.getDao().create(carDtoType, map("name", "Sedan", "doors", 4), null);
        final Payload car2 = runtimeFixture.getDao().create(carDtoType, map("name", "SUV", "doors", 5), null);
        final Payload moto = runtimeFixture.getDao().create(motorcycleDtoType, map("name", "Harley", "hasSidecar", false), null);

        final EReference vehiclesRef = garageTransferType.getEAllReferences().stream()
                .filter(r -> "vehicles".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().addReferences(vehiclesRef, g.getAs(UUID.class, idName),
                Arrays.asList(car1.getAs(UUID.class, idName), car2.getAs(UUID.class, idName), moto.getAs(UUID.class, idName)));

        // Verify subtype-based counts
        final Payload read = runtimeFixture.getDao().getByIdentifier(garageTransferType, g.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(Integer.class, "vehicleCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "carCount"), equalTo(2));
        assertThat(read.getAs(Integer.class, "motorcycleCount"), equalTo(1));
    }

    @Test
    public void testCastNavigationOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Base entity
        final DataMember baseName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType base = newEntityTypeBuilder().withName("Base").withAbstract_(true).withAttributes(baseName).build();
        base.setMapping(newMappingBuilder().withTarget(base).build());

        // Sub entity with extra relation
        final DataMember tagValue = newDataMemberBuilder().withName("tagValue").withDataType(stringType).withMemberType(STORED).build();
        final EntityType tag = newEntityTypeBuilder().withName("Tag").withAttributes(tagValue).build();
        tag.setMapping(newMappingBuilder().withTarget(tag).build());

        final OneWayRelationMember subTag = newOneWayRelationMemberBuilder()
                .withName("tag").withTarget(tag).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final EntityType sub = newEntityTypeBuilder().withName("Sub")
                .withGeneralizations(newGeneralizationBuilder().withTarget(base).build())
                .withRelations(subTag).build();
        sub.setMapping(newMappingBuilder().withTarget(sub).build());

        // Transfer for Base that casts to Sub and navigates to tag.tagValue
        final TransferObjectType baseTransfer = newTransferObjectTypeBuilder()
                .withName("BaseTransfer").withMappedEntity(base)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(baseName).build(),
                        newDataMemberBuilder().withName("subTagValue").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self!asType(" + MODEL_NAME + "::Sub).tag.tagValue").build(),
                        newDataMemberBuilder().withName("isSub").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self!kindOf(" + MODEL_NAME + "::Sub)").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, base, tag, sub, baseTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass tagDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Tag").orElseThrow();
        final EClass subDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Sub").orElseThrow();
        final EClass baseTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".BaseTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create tag, sub entity, link them
        final Payload tagPayload = runtimeFixture.getDao().create(tagDtoType, map("tagValue", "important"), null);
        final Payload subPayload = runtimeFixture.getDao().create(subDtoType, map("name", "SubItem"), null);

        // Set tag reference on sub
        final EReference tagRef = subDtoType.getEAllReferences().stream()
                .filter(r -> "tag".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(tagRef, subPayload.getAs(UUID.class, idName),
                java.util.Collections.singletonList(tagPayload.getAs(UUID.class, idName)));

        // Read through base transfer — cast + navigation should resolve
        final Payload read = runtimeFixture.getDao().getByIdentifier(baseTransferType, subPayload.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "name"), equalTo("SubItem"));
        assertThat(read.getAs(Boolean.class, "isSub"), equalTo(true));
        assertThat(read.getAs(String.class, "subTagValue"), equalTo("important"));
    }
}
