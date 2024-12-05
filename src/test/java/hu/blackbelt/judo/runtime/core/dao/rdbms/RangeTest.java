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

import com.google.common.collect.ImmutableList;
import com.google.inject.AbstractModule;
import com.google.inject.name.Names;
import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dao.api.ValidationResult;
import hu.blackbelt.judo.meta.esm.accesspoint.Access;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.NamespaceElement;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.ModelBuilder;
import hu.blackbelt.judo.meta.esm.operation.OperationType;
import hu.blackbelt.judo.meta.esm.operation.util.builder.OperationBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.util.builder.*;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.meta.esm.ui.util.builder.UiBuilders;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.shaded.com.google.common.collect.ImmutableSet;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newAccessBuilder;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static hu.blackbelt.judo.runtime.core.guice.dao.rdbms.RdbmsDAOProvider.RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsCollectionWithSize.hasSize;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class RangeTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getFruitEsmModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final Model model = newModelBuilder().withName(getModelName()).build();

        final EntityType fruit = newEntityTypeBuilder()
                .withName("Fruit")
                .withAbstract_(true)
                .withAttributes(newDataMemberBuilder()
                        .withName("variety")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(fruit)
                .withMapping(newMappingBuilder().withTarget(fruit).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("range")
                        .withTarget(fruit)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(getModelName() + "::Apple!filter(a | a.variety == 'GALA')")
                        .build())
                .build();

        final EntityType apple = newEntityTypeBuilder()
                .withName("Apple")
                .withGeneralizations(newGeneralizationBuilder().withTarget(fruit).build())
                .build();
        apple.setMapping(newMappingBuilder().withTarget(apple).build());

        final EntityType pear = newEntityTypeBuilder()
                .withName("Pear")
                .withGeneralizations(newGeneralizationBuilder().withTarget(fruit).build())
                .build();
        pear.setMapping(newMappingBuilder().withTarget(pear).build());

        final EntityType basket = newEntityTypeBuilder()
                .withName("Basket")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("breakfast")
                        .withTarget(fruit)
                        .withLower(0).withUpper(1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withMemberType(MemberType.STORED)
                        .withRangeType(RangeType.DERIVED)
                        .withRangeExpression(getModelName() + "::Apple")
                        .build())
                .build();
        basket.setMapping(newMappingBuilder().withTarget(basket).build());

        final EntityType shelfEntity = newEntityTypeBuilder()
                .withName("ShelfEntity")
                .build();
        shelfEntity.setMapping(newMappingBuilder().withTarget(shelfEntity).build());


        final TransferObjectType shelf = newTransferObjectTypeBuilder()
                .withName("Shelf")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("fromPearFruits")
                        .withTarget(fruit)
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withMemberType(MemberType.TRANSIENT)
                        .withRangeType(RangeType.DERIVED)
                        .withRangeExpression(getModelName() + "::Pear")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("fromAnyFruits")
                        .withTarget(fruit)
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withMemberType(MemberType.TRANSIENT)
                        .withRangeType(RangeType.ANY)
                        .build())
                .withView(UiBuilders.newTransferObjectViewBuilder().withName("view").build())
                .withForm(UiBuilders.newTransferObjectFormBuilder().withName("form").build())
                .withTable(UiBuilders.newTransferObjectTableBuilder().withName("table").build())
                .withMappedEntity(shelfEntity)
                .build();

        final EntityType storeFront = newEntityTypeBuilder()
                .withName("StoreFront")
                .withOperations(OperationBuilders.newOperationBuilder().withName("decorateShelf")
                        .withInput(OperationBuilders.newParameterBuilder().withName("input").withTarget(shelf).withLower(1).withUpper(1).build())
                        .withOperationType(OperationType.INSTANCE)
                        .withBody("//todo")
                        .withBinding("decorateShelf")
                        .build())
                .build();
        storeFront.setMapping(newMappingBuilder().withTarget(storeFront).build());

        final TransferObjectType storeFrontDTO = newTransferObjectTypeBuilder()
                .withName("Window")
                .withOperations(OperationBuilders.newOperationBuilder().withName("decorateShelf")
                        .withInput(OperationBuilders.newParameterBuilder().withName("input").withTarget(shelf).withLower(1).withUpper(1).build())
                        .withOperationType(OperationType.MAPPED)
                        .withBinding("decorateShelf")
                        .build())
                .build();
        storeFrontDTO.setMapping(newMappingBuilder().withTarget(storeFront).build());

        ActorType actor = newActorTypeBuilder().withName("Actor").withAccesses(
                newAccessBuilder().withName("baskets").withTarget(basket).withUpper(-1).withCreateable(true).withUpdateable(true).withDeleteable(true).build(),
                newAccessBuilder().withName("windows").withTarget(storeFrontDTO).withUpper(-1).withCreateable(false).withUpdateable(false).withDeleteable(false).build()
        ).build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType, booleanType, fruit, apple, pear, basket, shelfEntity, shelf, actor, storeFront, storeFrontDTO
        ));
        return model;
    }


    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.init(getFruitEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass appleType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Apple").orElseThrow();
        final EClass pearType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Pear").orElseThrow();
        final EClass basketType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Basket").orElseThrow();
        final EClass fruitType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Fruit").orElseThrow();
        final EClass shelfType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Shelf").orElseThrow();
        final EReference breakfastInBasket = basketType.getEAllReferences().stream().filter(r -> "breakfast".equals(r.getName())).findAny().orElseThrow();
        final EReference rangeInFruit = fruitType.getEAllReferences().stream().filter(r -> "range".equals(r.getName())).findAny().orElseThrow();
        final EReference fromPearFruitsOnShelf = shelfType.getEAllReferences().stream().filter(r -> "fromPearFruits".equals(r.getName())).findAny().orElseThrow();

        final Payload galaApple = runtimeFixture.getDao().create(appleType, map(
                "variety", "GALA"
        ), DAO.QueryCustomizer.<UUID>builder()
                .mask(Collections.emptyMap())
                .build());
        log.debug("Saved GALA apple: {}", galaApple);
        final UUID galaAppleId = galaApple.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final Payload pinkLadyApple = runtimeFixture.getDao().create(appleType, map(
                "variety", "PINK_LADY"
        ), DAO.QueryCustomizer.<UUID>builder()
                .mask(Collections.emptyMap())
                .build());
        log.debug("Saved PINK LADY apple: {}", pinkLadyApple);
        final UUID pinkLadyAppleId = pinkLadyApple.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final Payload williamsPear = runtimeFixture.getDao().create(pearType, map(
                "variety", "WILLIAMS"
        ), DAO.QueryCustomizer.<UUID>builder()
                .mask(Collections.emptyMap())
                .build());
        log.debug("Saved WILLIAMS pear: {}", williamsPear);
        final UUID williamsPearId = williamsPear.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final Collection<Payload> rangeOfBreakfast = runtimeFixture.getDao().getRangeOf(breakfastInBasket, null, DAO.QueryCustomizer.<UUID>builder()
                .withoutFeatures(true)
                .build(),
                true);
        log.debug("Range of breakfast: {}", rangeOfBreakfast);
        final Set<UUID> rangeOfBreakfastIds = rangeOfBreakfast.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet());
        assertThat(rangeOfBreakfastIds, equalTo(ImmutableSet.of(galaAppleId, pinkLadyAppleId)));

        final UUID firstRangeOption = rangeOfBreakfast.iterator().next().getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final Payload basket = runtimeFixture.getDao().create(basketType, map(
                "breakfast", map(runtimeFixture.getIdProvider().getName(), firstRangeOption)
        ), null);
        log.debug("Saved basket: {}", basket);
        @SuppressWarnings("unused")
        final UUID basketId = basket.getAs(UUID.class, runtimeFixture.getIdProvider().getName());
        assertThat(basket.getAsPayload("breakfast").getAs(UUID.class, runtimeFixture.getIdProvider().getName()), equalTo(firstRangeOption));

        List<Payload> range = runtimeFixture.getDao().getAllReferencedInstancesOf(rangeInFruit, rangeInFruit.getEReferenceType());
        log.debug("Range: {}", range);
        final Set<UUID> rangeIds = range.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet());
        assertThat(rangeIds, equalTo(ImmutableSet.of(galaAppleId)));

        Collection<Payload> rangeOfFruits = runtimeFixture.getDao().getRangeOf(fromPearFruitsOnShelf, null, null, true);
        log.debug("Range of fruits: {}", rangeOfFruits);
        rangeOfFruits.forEach(payload -> assertFalse(payload.containsKey("__selected")));
        Set<UUID> rangeOfFruitsIds = rangeOfFruits.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet());
        assertThat(rangeOfFruitsIds, equalTo(ImmutableSet.of(williamsPearId)));

        // with owner
        final Payload shelf = runtimeFixture.getDao().create(shelfType, map(), null);
        rangeOfFruits = runtimeFixture.getDao().getRangeOf(fromPearFruitsOnShelf, shelf, null, true);
        rangeOfFruits.stream().forEach(payload -> assertFalse(payload.containsKey("__selected")));
        log.debug("Range of fruits: {}", rangeOfFruits);
        rangeOfFruitsIds = rangeOfFruits.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet());
        assertThat(rangeOfFruitsIds, equalTo(ImmutableSet.of(williamsPearId)));
    }

    @Test
    public void testTransientAnyRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });

        runtimeFixture.init(getFruitEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass appleType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Apple").orElseThrow();
        final EClass pearType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Pear").orElseThrow();
        final EClass shelfType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Shelf").orElseThrow();
        final EReference fromAnyFruitsOnShelf = shelfType.getEAllReferences().stream().filter(r -> "fromAnyFruits".equals(r.getName())).findAny().orElseThrow();

        final Payload galaApple = runtimeFixture.getDao().create(appleType, map("variety", "GALA"), null);
        log.debug("Saved GALA apple: {}", galaApple);
        final UUID galaAppleId = galaApple.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final Payload pinkLadyApple = runtimeFixture.getDao().create(appleType, map("variety", "PINK_LADY"), null);
        log.debug("Saved PINK LADY apple: {}", pinkLadyApple);
        final UUID pinkLadyAppleId = pinkLadyApple.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final Payload williamsPear = runtimeFixture.getDao().create(pearType, map("variety", "WILLIAMS"), null);
        log.debug("Saved WILLIAMS pear: {}", williamsPear);
        final UUID williamsPearId = williamsPear.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        // without instance
        Collection<Payload> rangeOfFruits = runtimeFixture.getDao().getRangeOf(fromAnyFruitsOnShelf, null, null, true);
        log.debug("Range of any fruits on transient relation: {}", rangeOfFruits);
        rangeOfFruits.stream().forEach(payload -> assertFalse(payload.containsKey("__selected")));
        Set<UUID> rangeOfFruitsIds = rangeOfFruits.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet());
        assertThat(rangeOfFruitsIds, equalTo(ImmutableSet.of(williamsPearId, pinkLadyAppleId, galaAppleId)));

        // with owner
        final Payload shelf = runtimeFixture.getDao().create(shelfType, map(), null);
        rangeOfFruits = runtimeFixture.getDao().getRangeOf(fromAnyFruitsOnShelf, shelf, null, true);
        rangeOfFruits.stream().forEach(payload -> assertFalse(payload.containsKey("__selected")));
        log.debug("Range of any fruits on transient relation: {}", rangeOfFruits);
        rangeOfFruitsIds = rangeOfFruits.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet());
        assertThat(rangeOfFruitsIds, equalTo(ImmutableSet.of(williamsPearId, pinkLadyAppleId, galaAppleId)));
    }

    @Test
    public void testDeletedReference(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getFruitEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass appleType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Apple").orElseThrow();
        final EClass basketType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Basket").orElseThrow();

        final Payload galaApple = runtimeFixture.getDao().create(appleType, map(
                "variety", "GALA"
        ), DAO.QueryCustomizer.<UUID>builder()
                .mask(Collections.emptyMap())
                .build());
        log.debug("Saved GALA apple: {}", galaApple);
        final UUID galaAppleId = galaApple.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        runtimeFixture.getDao().delete(appleType, galaAppleId);

        try {
            @SuppressWarnings("unused")
            final Payload basket = runtimeFixture.getDao().create(basketType, map(
                    "breakfast", map(runtimeFixture.getIdProvider().getName(), galaAppleId)
            ), null);
            fail();
        } catch (ValidationException ex) {
            final Collection<ValidationResult> validationResults = ex.getValidationResults();
            assertThat(validationResults, hasSize(1));
            final ValidationResult validationResult = validationResults.iterator().next();
            assertThat(validationResult.getCode(), equalTo("ENTITY_NOT_FOUND"));
            assertThat(validationResult.getLevel(), equalTo(ValidationResult.Level.ERROR));
            assertThat(validationResult.getDetails().get(runtimeFixture.getIdProvider().getName()), equalTo(galaAppleId));
        }
    }

    @Test
    public void testRangeOfContainments(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final EntityType wheel = newEntityTypeBuilder()
                .withName("Wheel")
                .withAttributes(newDataMemberBuilder()
                        .withName("produced")
                        .withDataType(integerType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(wheel).withMapping(newMappingBuilder().withTarget(wheel).build()).build();

        final EntityType car = newEntityTypeBuilder()
                .withName("Car")
                .withAttributes(newDataMemberBuilder()
                        .withName("licensePlate")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("color")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(car)
                .withMapping(newMappingBuilder().withTarget(car).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("wheels")
                        .withTarget(wheel)
                        .withLower(4).withUpper(5)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.COMPOSITION)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("spareWheel")
                        .withTarget(wheel)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withRangeType(RangeType.DERIVED)
                        .withRangeExpression("self.wheels")
                        .build())
                .build();

        final ActorType actor = newActorTypeBuilder()
                .withName("Actor")
                .withAccesses(newAccessBuilder()
                        .withName("cars")
                        .withLower(0).withUpper(-1)
                        .withTarget(car)
                        .withCreateable(true).withUpdateable(true).withDeleteable(true)
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(stringType, integerType, booleanType, car, wheel, actor)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass carType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Car").orElseThrow();
        final EReference spareWheelOfCarType = runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".Car#spareWheel").orElseThrow();

        final Payload car1 = runtimeFixture.getDao().create(carType, map(
                "licensePlate", "ABC123",
                "color", "red",
                "wheels", Arrays.asList(
                        map("produced", 2018),
                        map("produced", 2019),
                        map("produced", 2020),
                        map("produced", 2021),
                        map("produced", 2015)
                )
        ), null);
        log.debug("Saved car ABC-123: {}", car1);

        car1.put("color", "green");
        final Collection<Payload> rangeOfShapeWheel1 = runtimeFixture.getDao().getRangeOf(spareWheelOfCarType, car1, null, true);
        log.debug("Range of spare wheel for car ABC-123: {}", rangeOfShapeWheel1);
        assertThat(rangeOfShapeWheel1.stream().map(w -> w.get("produced")).collect(Collectors.toSet()), equalTo(ImmutableSet.of(2018, 2019, 2020, 2021, 2015)));

        final Collection<Payload> rangeOfShapeWheel2 = runtimeFixture.getDao().getRangeOf(spareWheelOfCarType, map(
                "color", "black",
                "wheels", Arrays.asList(
                        map("produced", 2005),
                        map("produced", 2006),
                        map("produced", 2007),
                        map("produced", 2008),
                        map("produced", 1995)
                )
        ), null, true);
        log.debug("Range of spare wheel for new car: {}", rangeOfShapeWheel2);
        assertThat(rangeOfShapeWheel2.stream().map(w -> w.get("produced")).collect(Collectors.toSet()), equalTo(ImmutableSet.of(2005, 2006, 2007, 2008, 1995)));
    }

    @Test
    public void testRangeOnTwoWayRelationExpression(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>();
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        namespaceElements.add(stringType);

        final EntityType planet = EntityTypeBuilder.create()
                .withName("Planet")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("planetNameOverCreature")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.creatures!any().planet.name")
                        .build())
                .build();
        planet.setMapping(MappingBuilder.create().withTarget(planet).build());
        namespaceElements.add(planet);

        final EntityType creature = EntityTypeBuilder.create()
                .withName("Creature")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("planetName")
                        .withDataType(stringType)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.planet.name")
                        .build())
                .build();
        creature.setMapping(MappingBuilder.create().withTarget(creature).build());
        namespaceElements.add(creature);

        final TwoWayRelationMember toPlanet = TwoWayRelationMemberBuilder.create()
                .withName("planet")
                .withTarget(planet)
                .withLower(0)
                .withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();

        final TwoWayRelationMember toCreatures = TwoWayRelationMemberBuilder.create()
                .withName("creatures")
                .withTarget(creature)
                .withLower(0)
                .withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();

        final OneWayRelationMember toVisitors = OneWayRelationMemberBuilder.create()
                .withName("visitors")
                .withTarget(creature)
                .withLower(0)
                .withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .withRangeType(RangeType.DERIVED)
                .withRangeExpression("M::Creature!filter(c | c.planet!isUndefined())")
                .build();

        final OneWayRelationMember availableVisitors = OneWayRelationMemberBuilder.create()
                .withName("availableVisitors")
                .withTarget(creature)
                .withLower(0)
                .withUpper(-1)
                .withMemberType(DERIVED)
                .withRelationKind(AGGREGATION)
                .withGetterExpression("M::Creature!filter(c | c.planet.name == \"Venus\")")
//                .withGetterExpression("M::Creature!filter(c | c.planet!isUndefined())")
                .build();

        toPlanet.setPartner(toCreatures);
        toCreatures.setPartner(toPlanet);

        planet.getRelations().add(toCreatures);
        creature.getRelations().add(toPlanet);
        planet.getRelations().add(toVisitors);
        planet.getRelations().add(availableVisitors);

        final ActorType actor = newActorTypeBuilder()
                .withName("Actor")
                .withAccesses(newAccessBuilder()
                        .withName("planets")
                        .withLower(0).withUpper(-1)
                        .withTarget(planet)
                        .withCreateable(true).withUpdateable(true).withDeleteable(true)
                        .build())
                .build();
        namespaceElements.add(actor);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass planetEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Planet").orElseThrow();
        final EClass creatureEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Creature").orElseThrow();
        @SuppressWarnings("unused")
        final EReference referenceToPlanet =  runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".Creature#planet").orElseThrow();
        final EReference referenceToCreature =  runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".Planet#creatures").orElseThrow();
        final EReference referenceSelectableCreature =  runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".Planet#visitors").orElseThrow();
        @SuppressWarnings("unused")
        final EReference referenceAvailableCreature =  runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".Planet#availableVisitors").orElseThrow();

        final Payload planetPayload = runtimeFixture.getDao().create(
                planetEClass, Payload.map("name", "Venus"), null);
        log.debug("{} created with payload: {}", planetEClass.getName(), planetPayload);

        final Payload creaturePayload = runtimeFixture.getDao().create(
                creatureEClass, Payload.map("name", "Alien"), null);
        log.debug("{} created with payload: {}", creatureEClass.getName(), creaturePayload);

        final Payload creatureWithoutPlanetPayload = runtimeFixture.getDao().create(
                creatureEClass, Payload.map("name", "Visitor"), null);
        log.debug("{} created with payload: {}", creatureEClass.getName(), creatureWithoutPlanetPayload);

        runtimeFixture.getDao().addReferences(referenceToCreature,
                planetPayload.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()),
                ImmutableList.of(creaturePayload.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())));

        @SuppressWarnings("unchecked")
        Collection<Payload> availableCreatures = runtimeFixture.getDao().getByIdentifier(planetEClass,
                planetPayload.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())).orElseThrow().getAs(Collection.class, "availableVisitors");

        Collection<Payload> selectableCreatures = runtimeFixture.getDao().getRangeOf(referenceSelectableCreature, creaturePayload,
                null, true);


        assertThat(selectableCreatures.stream().map(w -> w.get("name")).collect(Collectors.toSet()), equalTo(ImmutableSet.of("Visitor")));
        assertThat(availableCreatures.stream().map(w -> w.get("name")).collect(Collectors.toSet()), equalTo(ImmutableSet.of("Alien")));

    }

    @Test
    public void testRangeWithContainerMethod(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Set<NamespaceElement> namespaceElements = new HashSet<>();

        final EntityType servicePrice = EntityTypeBuilder.create()
                .withName("ServicePrice")
                .build();
        servicePrice.setMapping(MappingBuilder.create().withTarget(servicePrice).build());
        namespaceElements.add(servicePrice);

        final EntityType partner = EntityTypeBuilder.create()
                .withName("Partner")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("servicePrices")
                        .withTarget(servicePrice)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.COMPOSITION)
                        .build())
                .build();
        partner.setMapping(MappingBuilder.create().withTarget(partner).build());
        namespaceElements.add(partner);

        final EntityType additionalService = EntityTypeBuilder.create()
                .withName("AdditionalService")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("servicePrice")
                        .withTarget(servicePrice)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(ASSOCIATION)
                        .withRangeType(RangeType.DERIVED)
                        .withRangeExpression("self!container(M::StockTransaction).client.servicePrices")
                        .build())
                .build();
        additionalService.setMapping(MappingBuilder.create().withTarget(additionalService).build());
        namespaceElements.add(additionalService);

        final EntityType stockTransaction = EntityTypeBuilder.create()
                .withName("StockTransaction")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("client")
                        .withTarget(partner)
                        .withLower(1).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("additionalServices")
                        .withTarget(additionalService)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.COMPOSITION)
                        .build())
                .build();
        stockTransaction.setMapping(MappingBuilder.create().withTarget(stockTransaction).build());
        namespaceElements.add(stockTransaction);

        final EntityType inBoundedStockTransaction = EntityTypeBuilder.create()
                .withName("InBoundedStockTransaction")
                .withGeneralizations(GeneralizationBuilder.create().withTarget(stockTransaction).build())
                .build();
        inBoundedStockTransaction.setMapping(MappingBuilder.create().withTarget(inBoundedStockTransaction).build());
        namespaceElements.add(inBoundedStockTransaction);

        final ActorType actor = newActorTypeBuilder()
                .withName("Actor")
                .withAccesses(newAccessBuilder()
                        .withName("additionalService")
                        .withLower(0).withUpper(-1)
                        .withTarget(additionalService)
                        .withCreateable(true).withUpdateable(true).withDeleteable(true)
                        .build())
                .build();
        namespaceElements.add(actor);

        final Model model = ModelBuilder.create()
                .withName(MODEL_NAME)
                .withElements(namespaceElements)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final EClass servicePriceType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ServicePrice").orElseThrow();
        final EClass partnerType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Partner").orElseThrow();
        final EClass additionalServiceType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".AdditionalService").orElseThrow();
        final EClass inBoundedStockTransactionType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".InBoundedStockTransaction").orElseThrow();

        final EReference referenceToServicePrices = runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".Partner#servicePrices").orElseThrow();
        final EReference referenceToServicePrice = runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".AdditionalService#servicePrice").orElseThrow();
        final EReference referenceToClient = runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".InBoundedStockTransaction#client").orElseThrow();
        final EReference referenceToAdditionalServices = runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".InBoundedStockTransaction#additionalServices").orElseThrow();


        final Payload partnerPayload1 = runtimeFixture.getDao().create(
                partnerType, Payload.map("servicePrices", List.of(Payload.empty())), null);

        final Payload partnerPayload2 = runtimeFixture.getDao().create(
                partnerType, Payload.map("servicePrices", List.of(Payload.empty())), null);

        List<Payload> servicePricesPayload = runtimeFixture.getDao().getNavigationResultAt(getAsID(runtimeFixture, partnerPayload1), referenceToServicePrices);

        assertEquals(1, servicePricesPayload.size());

        final Payload stockTransactionPayload = runtimeFixture.getDao().create(
                inBoundedStockTransactionType, Payload.map("client", partnerPayload1, "additionalServices", List.of(Payload.empty())), null);

        Payload servicePricesOutOfPayload = runtimeFixture.getDao().getNavigationResultAt(getAsID(runtimeFixture, partnerPayload2), referenceToServicePrices).get(0);

        Payload additionalServicePayload = runtimeFixture.getDao().getNavigationResultAt(getAsID(runtimeFixture, stockTransactionPayload), referenceToAdditionalServices).get(0);

        Collection<Payload> rangeOf = runtimeFixture.getDao().getRangeOf(referenceToServicePrice, additionalServicePayload, null, true);

        assertThat(rangeOf.stream().map(l -> getAsID(runtimeFixture, l)).toList(), equalTo(servicePricesPayload.stream().map(l -> getAsID(runtimeFixture, l)).toList()));

        // add payload with not existed id

        runtimeFixture.getDao().createNavigationInstanceAt(getAsID(runtimeFixture, additionalServicePayload), referenceToServicePrice, Payload.empty(),null);
        assertEquals(1, runtimeFixture.getDao().getNavigationResultAt(getAsID(runtimeFixture, additionalServicePayload), referenceToServicePrice).size());



    }

    // Single Relation RangeOfTest
    protected Model getRelationModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final Model model = newModelBuilder().withName(getModelName()).build();

        DataMember name = newDataMemberBuilder()
                .withName("name")
                .withDataType(stringType)
                .withMemberType(STORED)
                .build();

        EntityType itemEntity = EntityTypeBuilder.create()
                .withName("Item")
                .withAttributes(name)
                .build();
        itemEntity.setMapping(newMappingBuilder().withTarget(itemEntity).build());

        final TransferObjectType transferItem = newTransferObjectTypeBuilder()
                .withName("TransferItem")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MAPPED)
                        .withBinding(name)
                        .build())
                .withMappedEntity(itemEntity)
                .build();

        OneWayRelationMember singleCompItem = newOneWayRelationMemberBuilder()
                .withName("singleCompItem")
                .withTarget(itemEntity)
                .withLower(0).withUpper(1)
                .withRelationKind(COMPOSITION)
                .withMemberType(STORED)
                .build();

        OneWayRelationMember singleAssItem = newOneWayRelationMemberBuilder()
                .withName("singleAssItem")
                .withTarget(itemEntity)
                .withLower(0).withUpper(1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();

        OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("items") // used for self-range
                .withTarget(itemEntity)
                .withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();

        EntityType singleRelationEntity = EntityTypeBuilder.create()
                .withName("SingleRelationEntity")
                .withRelations(
                        singleCompItem,
                        singleAssItem,
                        items
                )
                .build();
        singleRelationEntity.setMapping(newMappingBuilder().withTarget(singleRelationEntity).build());

        OneWayRelationMember collectionCompItem = newOneWayRelationMemberBuilder()
                .withName("collectionCompItem")
                .withTarget(itemEntity)
                .withLower(0).withUpper(-1)
                .withRelationKind(COMPOSITION)
                .withMemberType(STORED)
                .build();

        OneWayRelationMember collectionAssItem = newOneWayRelationMemberBuilder()
                .withName("collectionAssItem")
                .withTarget(itemEntity)
                .withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();

        OneWayRelationMember itemsForCollection = newOneWayRelationMemberBuilder()
                .withName("items") // used for self-range
                .withTarget(itemEntity)
                .withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();

        EntityType collectionRelationEntity = EntityTypeBuilder.create()
                .withName("CollectionRelationEntity")
                .withRelations(
                        collectionAssItem,
                        collectionCompItem,
                        itemsForCollection
                )
                .build();
        collectionRelationEntity.setMapping(newMappingBuilder().withTarget(collectionRelationEntity).build());

        // DTO-s
        final TransferObjectType singleAssRelationTransferWithDefaultRange = newTransferObjectTypeBuilder()
                .withName("SingleAssRelationTransferWithDefaultRange")
                .withRelations(
                        getMappedOneWayRelation("singleCompAssItem", transferItem, singleCompItem, ASSOCIATION, 1, null),
                        getMappedOneWayRelation("singleAssAssItem", transferItem, singleAssItem, ASSOCIATION, 1, null)
                )
                .withMappedEntity(singleRelationEntity)
                .build();

        final TransferObjectType singleAggRelationTransferWithDefaultRange = newTransferObjectTypeBuilder()
                .withName("SingleAggRelationTransferWithDefaultRange")
                .withRelations(
                        getMappedOneWayRelation("singleCompAggItem", transferItem, singleCompItem, AGGREGATION, 1, null),
                        getMappedOneWayRelation("singleAssAggItem", transferItem, singleAssItem, AGGREGATION, 1, null)
                )
                .withMappedEntity(singleRelationEntity)
                .build();

        final TransferObjectType singleAssRelationTransferWithDerivedRange = newTransferObjectTypeBuilder()
                .withName("SingleAssRelationTransferWithDerivedRange")
                .withRelations(
                        getMappedOneWayRelation("singleCompAssItem", transferItem, singleCompItem, ASSOCIATION, 1, "M::Item!filter(i | i.name!like(\"A%\"))"),
                        getMappedOneWayRelation("singleAssAssItem", transferItem, singleAssItem, ASSOCIATION, 1, "M::Item!filter(i | i.name!like(\"A%\"))")
                )
                .withMappedEntity(singleRelationEntity)
                .build();

        final TransferObjectType singleAggRelationTransferWithDerivedRange = newTransferObjectTypeBuilder()
                .withName("SingleAggRelationTransferWithDerivedRange")
                .withRelations(
                        getMappedOneWayRelation("singleCompAggItem", transferItem, singleCompItem, AGGREGATION, 1, "M::Item!filter(i | i.name!like(\"A%\"))"),
                        getMappedOneWayRelation("singleAssAggItem", transferItem, singleAssItem, AGGREGATION, 1, "M::Item!filter(i | i.name!like(\"A%\"))")
                )
                .withMappedEntity(singleRelationEntity)
                .build();

        final TransferObjectType singleAssRelationTransferWithSelfRange = newTransferObjectTypeBuilder()
                .withName("SingleAssRelationTransferWithSelfRange")
                .withRelations(
                        getMappedOneWayRelation("singleCompAssItem", transferItem, singleCompItem, ASSOCIATION, 1, "self.items"),
                        getMappedOneWayRelation("singleAssAssItem", transferItem, singleAssItem, ASSOCIATION, 1, "self.items"),
                        getMappedOneWayRelation("items", transferItem, items, ASSOCIATION, -1, null)
                )
                .withMappedEntity(singleRelationEntity)
                .build();

        final TransferObjectType singleAggRelationTransferWithSelfRange = newTransferObjectTypeBuilder()
                .withName("SingleAggRelationTransferWithSelfRange")
                .withRelations(
                        getMappedOneWayRelation("singleCompAggItem", transferItem, singleCompItem, AGGREGATION, 1, "self.items"),
                        getMappedOneWayRelation("singleAssAggItem", transferItem, singleAssItem, AGGREGATION, 1, "self.items"),
                        getMappedOneWayRelation("items", transferItem, items, AGGREGATION, -1, null)
                )
                .withMappedEntity(singleRelationEntity)
                .build();

        // Collections

        final TransferObjectType collectionAssRelationTransferWithDefaultRange = newTransferObjectTypeBuilder()
                .withName("CollectionAssRelationTransferWithDefaultRange")
                .withRelations(
                        getMappedOneWayRelation("collectionCompAssItem", transferItem, collectionCompItem, ASSOCIATION, -1, null),
                        getMappedOneWayRelation("collectionAssAssItem", transferItem, collectionAssItem, ASSOCIATION, -1, null)
                )
                .withMappedEntity(collectionRelationEntity)
                .build();

        final TransferObjectType collectionAggRelationTransferWithDefaultRange = newTransferObjectTypeBuilder()
                .withName("CollectionAggRelationTransferWithDefaultRange")
                .withRelations(
                        getMappedOneWayRelation("collectionCompAggItem", transferItem, collectionCompItem, AGGREGATION, -1, null),
                        getMappedOneWayRelation("collectionAssAggItem", transferItem, collectionAssItem, AGGREGATION, -1, null)
                )
                .withMappedEntity(collectionRelationEntity)
                .build();

        final TransferObjectType collectionAssRelationTransferWithDerivedRange = newTransferObjectTypeBuilder()
                .withName("CollectionAssRelationTransferWithDerivedRange")
                .withRelations(
                        getMappedOneWayRelation("collectionCompAssItem", transferItem, collectionCompItem, ASSOCIATION, -1, "M::Item!filter(i | i.name!like(\"A%\"))"),
                        getMappedOneWayRelation("collectionAssAssItem", transferItem, collectionAssItem, ASSOCIATION, -1, "M::Item!filter(i | i.name!like(\"A%\"))")
                )
                .withMappedEntity(collectionRelationEntity)
                .build();

        final TransferObjectType collectionAggRelationTransferWithDerivedRange = newTransferObjectTypeBuilder()
                .withName("CollectionAggRelationTransferWithDerivedRange")
                .withRelations(
                        getMappedOneWayRelation("collectionCompAggItem", transferItem, collectionCompItem, AGGREGATION, -1, "M::Item!filter(i | i.name!like(\"A%\"))"),
                        getMappedOneWayRelation("collectionAssAggItem", transferItem, collectionAssItem, AGGREGATION, -1, "M::Item!filter(i | i.name!like(\"A%\"))")
                )
                .withMappedEntity(collectionRelationEntity)
                .build();

        final TransferObjectType collectionAssRelationTransferWithSelfRange = newTransferObjectTypeBuilder()
                .withName("CollectionAssRelationTransferWithSelfRange")
                .withRelations(
                        getMappedOneWayRelation("collectionCompAssItem", transferItem, collectionCompItem, ASSOCIATION, -1, "self.items"),
                        getMappedOneWayRelation("collectionAssAssItem", transferItem, collectionAssItem, ASSOCIATION, -1, "self.items"),
                        getMappedOneWayRelation("items", transferItem, itemsForCollection, ASSOCIATION, -1, null)
                )
                .withMappedEntity(collectionRelationEntity)
                .build();

        final TransferObjectType collectionAggRelationTransferWithSelfRange = newTransferObjectTypeBuilder()
                .withName("CollectionAggRelationTransferWithSelfRange")
                .withRelations(
                        getMappedOneWayRelation("collectionCompAggItem", transferItem, collectionCompItem, AGGREGATION, -1, "self.items"),
                        getMappedOneWayRelation("collectionAssAggItem", transferItem, collectionAssItem, AGGREGATION, -1, "self.items"),
                        getMappedOneWayRelation("items", transferItem, itemsForCollection, AGGREGATION, -1, null)
                )
                .withMappedEntity(collectionRelationEntity)
                .build();

        final ActorType actor = newActorTypeBuilder()
                .withName("Actor")
                .withAccesses(
                        accessPoint("singleRelationEntity", singleRelationEntity),
                        accessPoint("collectionRelationEntity", collectionRelationEntity),
                        accessPoint("singleAssRelationTransferWithDefaultRange", singleAssRelationTransferWithDefaultRange),
                        accessPoint("singleAggRelationTransferWithDefaultRange", singleAggRelationTransferWithDefaultRange),
                        accessPoint("singleAssRelationTransferWithDerivedRange", singleAssRelationTransferWithDerivedRange),
                        accessPoint("singleAggRelationTransferWithDerivedRange", singleAggRelationTransferWithDerivedRange),
                        accessPoint("singleAssRelationTransferWithSelfRange", singleAssRelationTransferWithSelfRange),
                        accessPoint("singleAggRelationTransferWithSelfRange", singleAggRelationTransferWithSelfRange),
                        accessPoint("collectionAssRelationTransferWithDefaultRange", collectionAssRelationTransferWithDefaultRange),
                        accessPoint("collectionAggRelationTransferWithDefaultRange", collectionAggRelationTransferWithDefaultRange),
                        accessPoint("collectionAssRelationTransferWithDerivedRange", collectionAssRelationTransferWithDerivedRange),
                        accessPoint("collectionAggRelationTransferWithDerivedRange", collectionAggRelationTransferWithDerivedRange),
                        accessPoint("collectionAssRelationTransferWithSelfRange", collectionAssRelationTransferWithSelfRange),
                        accessPoint("collectionAggRelationTransferWithSelfRange", collectionAggRelationTransferWithSelfRange),
                        accessPoint("items", transferItem)
                )
                .build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType, itemEntity, singleRelationEntity, collectionRelationEntity, itemEntity, transferItem,
                singleAssRelationTransferWithDefaultRange, singleAggRelationTransferWithDefaultRange,
                singleAssRelationTransferWithDerivedRange, singleAggRelationTransferWithDerivedRange,
                singleAggRelationTransferWithSelfRange, singleAssRelationTransferWithSelfRange,
                collectionAssRelationTransferWithDefaultRange, collectionAggRelationTransferWithDefaultRange,
                collectionAssRelationTransferWithDerivedRange, collectionAggRelationTransferWithDerivedRange,
                collectionAggRelationTransferWithSelfRange, collectionAssRelationTransferWithSelfRange,
                actor
        ));

        return model;
    }

    private static Access accessPoint(String accessName, TransferObjectType transferObjectType) {
        return newAccessBuilder()
                .withName(accessName)
                .withLower(0).withUpper(-1)
                .withTarget(transferObjectType)
                .withCreateable(true).withUpdateable(true).withDeleteable(true)
                .build();
    }

    private static OneWayRelationMember getMappedOneWayRelation(String name, TransferObjectType transferObjectType, OneWayRelationMember relationMember, RelationKind relationKind, Integer upper, String rangeExpression) {
        OneWayRelationMemberBuilder builder = newOneWayRelationMemberBuilder()
                .withName(name)
                .withTarget(transferObjectType)
                .withBinding(relationMember)
                .withLower(0).withUpper(upper)
                .withRelationKind(relationKind)
                .withMemberType(MAPPED)
                .withRangeType(RangeType.ANY);
        if (rangeExpression != null) {
            builder.withRangeType(RangeType.DERIVED);
            builder.withRangeExpression(rangeExpression);
        }
        return builder.build();
    }

    @Test
    public void testSingleAssRelationTransferWithDefaultRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass singleAssRelationTransferWithDefaultRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAssRelationTransferWithDefaultRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(singleAssRelationTransferWithDefaultRangeType, map(), null);
        log.debug("Saved SingleAssRelationTransferWithDefaultRange SingleRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference singleCompAssItem = singleAssRelationTransferWithDefaultRangeType.getEAllReferences().stream().filter(r -> "singleCompAssItem".equals(r.getName())).findAny().orElseThrow();
        final EReference singleAssAssItem = singleAssRelationTransferWithDefaultRangeType.getEAllReferences().stream().filter(r -> "singleAssAssItem".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(singleCompAssItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        assertThat(
                rangeOfSingleAssAssItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(runtimeFixture.getDao().getAllOf(itemType).stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        runtimeFixture.getDao().setReference(singleAssAssItem, transferId, aItems.stream().filter(i -> i.getAs(String.class, "name").equals("A1")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList());

        rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfSingleAssAssItem);
        assertEquals(1, selectedItems.size());
        assertEquals("A1", selectedItems.get(0).getAs(String.class, "name"));

        runtimeFixture.getDao().unsetReference(singleAssAssItem, transferId);

        rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfSingleAssAssItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testSingleAggRelationTransferWithDefaultRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass singleAggRelationTransferWithDefaultRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggRelationTransferWithDefaultRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(singleAggRelationTransferWithDefaultRangeType, map(), null);
        log.debug("Saved SingleAggRelationTransferWithDefaultRange SingleRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference singleCompAggItem = singleAggRelationTransferWithDefaultRangeType.getEAllReferences().stream().filter(r -> "singleCompAggItem".equals(r.getName())).findAny().orElseThrow();
        final EReference singleAssAggItem = singleAggRelationTransferWithDefaultRangeType.getEAllReferences().stream().filter(r -> "singleAssAggItem".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(singleCompAggItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        assertThat(
                rangeOfSingleAssAggItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(runtimeFixture.getDao().getAllOf(itemType).stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        runtimeFixture.getDao().setReference(singleAssAggItem, transferId, aItems.stream().filter(i -> i.getAs(String.class, "name").equals("A1")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList());

        rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfSingleAssAggItem);
        assertEquals(1, selectedItems.size());
        assertEquals("A1", selectedItems.get(0).getAs(String.class, "name"));

        runtimeFixture.getDao().unsetReference(singleAssAggItem, transferId);

        rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfSingleAssAggItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testSingleAssRelationTransferWithDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass singleAssRelationTransferWithDerivedRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAssRelationTransferWithDerivedRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(singleAssRelationTransferWithDerivedRangeType, map(), null);
        log.debug("Saved SingleAssRelationTransferWithDerivedRange SingleRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference singleCompAssItem = singleAssRelationTransferWithDerivedRangeType.getEAllReferences().stream().filter(r -> "singleCompAssItem".equals(r.getName())).findAny().orElseThrow();
        final EReference singleAssAssItem = singleAssRelationTransferWithDerivedRangeType.getEAllReferences().stream().filter(r -> "singleAssAssItem".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(singleCompAssItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        assertThat(
                rangeOfSingleAssAssItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        runtimeFixture.getDao().setReference(singleAssAssItem, transferId, aItems.stream().filter(i -> i.getAs(String.class, "name").equals("A1")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList());

        rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfSingleAssAssItem);
        assertEquals(1, selectedItems.size());
        assertEquals("A1", selectedItems.get(0).getAs(String.class, "name"));

        runtimeFixture.getDao().unsetReference(singleAssAssItem, transferId);

        rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfSingleAssAssItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testSingleAggRelationTransferWithDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass singleAggRelationTransferWithDerivedRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggRelationTransferWithDerivedRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(singleAggRelationTransferWithDerivedRangeType, map(), null);
        log.debug("Saved SingleAssRelationTransferWithDerivedRange SingleRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference singleCompAggItem = singleAggRelationTransferWithDerivedRangeType.getEAllReferences().stream().filter(r -> "singleCompAggItem".equals(r.getName())).findAny().orElseThrow();
        final EReference singleAssAggItem = singleAggRelationTransferWithDerivedRangeType.getEAllReferences().stream().filter(r -> "singleAssAggItem".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(singleCompAggItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        assertThat(
                rangeOfSingleAssAggItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        runtimeFixture.getDao().setReference(singleAssAggItem, transferId, aItems.stream().filter(i -> i.getAs(String.class, "name").equals("A1")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList());

        rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfSingleAssAggItem);
        assertEquals(1, selectedItems.size());
        assertEquals("A1", selectedItems.get(0).getAs(String.class, "name"));

        runtimeFixture.getDao().unsetReference(singleAssAggItem, transferId);

        rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfSingleAssAggItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testSingleAssRelationTransferWithSelfRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass singleAssRelationTransferWithSelfRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAssRelationTransferWithSelfRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(singleAssRelationTransferWithSelfRangeType, map(), null);
        log.debug("Saved SingleAssRelationTransferWithSelfRange SingleRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference singleCompAssItem = singleAssRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "singleCompAssItem".equals(r.getName())).findAny().orElseThrow();
        final EReference singleAssAssItem = singleAssRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "singleAssAssItem".equals(r.getName())).findAny().orElseThrow();
        final EReference items = singleAssRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "items".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(singleCompAssItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        assertEquals(0, rangeOfSingleAssAssItem.size());

        runtimeFixture.getDao().setReference(items, transferId, aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()));

        rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        assertThat(
                rangeOfSingleAssAssItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        runtimeFixture.getDao().setReference(singleAssAssItem, transferId, aItems.stream().filter(i -> i.getAs(String.class, "name").equals("A1")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList());

        rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfSingleAssAssItem);
        assertEquals(1, selectedItems.size());
        assertEquals("A1", selectedItems.get(0).getAs(String.class, "name"));

        runtimeFixture.getDao().unsetReference(singleAssAssItem, transferId);

        rangeOfSingleAssAssItem = runtimeFixture.getDao().getRangeOf(singleAssAssItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfSingleAssAssItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testSingleAggRelationTransferWithSelfRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass singleAggRelationTransferWithSelfRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggRelationTransferWithSelfRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(singleAggRelationTransferWithSelfRangeType, map(), null);
        log.debug("Saved SingleAssRelationTransferWithSelfRange SingleRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference singleCompAggItem = singleAggRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "singleCompAggItem".equals(r.getName())).findAny().orElseThrow();
        final EReference singleAssAggItem = singleAggRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "singleAssAggItem".equals(r.getName())).findAny().orElseThrow();
        final EReference items = singleAggRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "items".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(singleCompAggItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        assertEquals(0, rangeOfSingleAssAggItem.size());

        runtimeFixture.getDao().setReference(items, transferId, aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()));

        rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        assertThat(
                rangeOfSingleAssAggItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        runtimeFixture.getDao().setReference(singleAssAggItem, transferId, aItems.stream().filter(i -> i.getAs(String.class, "name").equals("A1")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList());

        rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfSingleAssAggItem);
        assertEquals(1, selectedItems.size());
        assertEquals("A1", selectedItems.get(0).getAs(String.class, "name"));

        runtimeFixture.getDao().unsetReference(singleAssAggItem, transferId);

        rangeOfSingleAssAggItem = runtimeFixture.getDao().getRangeOf(singleAssAggItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfSingleAssAggItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testCollectionAssRelationTransferWithDefaultRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass collectionAssRelationTransferWithDefaultRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectionAssRelationTransferWithDefaultRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(collectionAssRelationTransferWithDefaultRangeType, map(), null);
        log.debug("Saved CollectionAssRelationTransferWithDefaultRange CollectionRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference collectionCompAssItem = collectionAssRelationTransferWithDefaultRangeType.getEAllReferences().stream().filter(r -> "collectionCompAssItem".equals(r.getName())).findAny().orElseThrow();
        final EReference collectionAssAssItem = collectionAssRelationTransferWithDefaultRangeType.getEAllReferences().stream().filter(r -> "collectionAssAssItem".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(collectionCompAssItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        assertThat(
                rangeOfCollectionAssAssItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(runtimeFixture.getDao().getAllOf(itemType).stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        List<UUID> a1AndA2ItemId = aItems.stream().filter(i -> i.getAs(String.class, "name").matches("A1|A2")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList();
        runtimeFixture.getDao().setReference(collectionAssAssItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfCollectionAssAssItem);
        assertEquals(2, selectedItems.size());
        assertEquals(2, selectedItems.stream().filter(s -> s.getAs(String.class, "name").matches("A1|A2")).toList().size());

        runtimeFixture.getDao().removeReferences(collectionAssAssItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfCollectionAssAssItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testCollectionAggRelationTransferWithDefaultRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass collectionAggRelationTransferWithDefaultRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectionAggRelationTransferWithDefaultRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(collectionAggRelationTransferWithDefaultRangeType, map(), null);
        log.debug("Saved CollectionAggRelationTransferWithDefaultRange CollectionRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference collectionCompAggItem = collectionAggRelationTransferWithDefaultRangeType.getEAllReferences().stream().filter(r -> "collectionCompAggItem".equals(r.getName())).findAny().orElseThrow();
        final EReference collectionAssAggItem = collectionAggRelationTransferWithDefaultRangeType.getEAllReferences().stream().filter(r -> "collectionAssAggItem".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(collectionCompAggItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        assertThat(
                rangeOfCollectionAssAggItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(runtimeFixture.getDao().getAllOf(itemType).stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        List<UUID> a1AndA2ItemId = aItems.stream().filter(i -> i.getAs(String.class, "name").matches("A1|A2")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList();
        runtimeFixture.getDao().setReference(collectionAssAggItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfCollectionAssAggItem);
        assertEquals(2, selectedItems.size());
        assertEquals(2, selectedItems.stream().filter(s -> s.getAs(String.class, "name").matches("A1|A2")).toList().size());

        runtimeFixture.getDao().removeReferences(collectionAssAggItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfCollectionAssAggItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testCollectionAssRelationTransferWithDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass collectionAssRelationTransferWithDerivedRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectionAssRelationTransferWithDerivedRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(collectionAssRelationTransferWithDerivedRangeType, map(), null);
        log.debug("Saved CollectionAssRelationTransferWithDerivedRange CollectionRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference collectionCompAssItem = collectionAssRelationTransferWithDerivedRangeType.getEAllReferences().stream().filter(r -> "collectionCompAssItem".equals(r.getName())).findAny().orElseThrow();
        final EReference collectionAssAssItem = collectionAssRelationTransferWithDerivedRangeType.getEAllReferences().stream().filter(r -> "collectionAssAssItem".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(collectionCompAssItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        assertThat(
                rangeOfCollectionAssAssItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        List<UUID> a1AndA2ItemId = aItems.stream().filter(i -> i.getAs(String.class, "name").matches("A1|A2")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList();
        runtimeFixture.getDao().setReference(collectionAssAssItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfCollectionAssAssItem);
        assertEquals(2, selectedItems.size());
        assertEquals(2, selectedItems.stream().filter(s -> s.getAs(String.class, "name").matches("A1|A2")).toList().size());

        runtimeFixture.getDao().removeReferences(collectionAssAssItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfCollectionAssAssItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testCollectionAggRelationTransferWithDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass collectionAggRelationTransferWithDerivedRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectionAggRelationTransferWithDerivedRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(collectionAggRelationTransferWithDerivedRangeType, map(), null);
        log.debug("Saved CollectionAggRelationTransferWithDerivedRange CollectionRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference collectionCompAggItem = collectionAggRelationTransferWithDerivedRangeType.getEAllReferences().stream().filter(r -> "collectionCompAggItem".equals(r.getName())).findAny().orElseThrow();
        final EReference collectionAssAggItem = collectionAggRelationTransferWithDerivedRangeType.getEAllReferences().stream().filter(r -> "collectionAssAggItem".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(collectionCompAggItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        assertThat(
                rangeOfCollectionAssAggItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        // check selected item
        List<UUID> a1AndA2ItemId = aItems.stream().filter(i -> i.getAs(String.class, "name").matches("A1|A2")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList();
        runtimeFixture.getDao().setReference(collectionAssAggItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfCollectionAssAggItem);
        assertEquals(2, selectedItems.size());
        assertEquals(2, selectedItems.stream().filter(s -> s.getAs(String.class, "name").matches("A1|A2")).toList().size());

        runtimeFixture.getDao().removeReferences(collectionAssAggItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfCollectionAssAggItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testCollectionAssRelationTransferWithSelfRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass collectionAssRelationTransferWithSelfRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectionAssRelationTransferWithSelfRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(collectionAssRelationTransferWithSelfRangeType, map(), null);
        log.debug("Saved CollectionAssRelationTransferWithSelfRange CollectionRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference collectionCompAssItem = collectionAssRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "collectionCompAssItem".equals(r.getName())).findAny().orElseThrow();
        final EReference collectionAssAssItem = collectionAssRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "collectionAssAssItem".equals(r.getName())).findAny().orElseThrow();
        final EReference items = collectionAssRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "items".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(collectionCompAssItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        assertEquals(0, rangeOfCollectionAssAssItem.size());

        runtimeFixture.getDao().setReference(items, transferId, aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()));

        rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        assertThat(
                rangeOfCollectionAssAssItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfCollectionAssAssItem);
        assertEquals(0, selectedItems.size());

        // check selected item
        List<UUID> a1AndA2ItemId = aItems.stream().filter(i -> i.getAs(String.class, "name").matches("A1|A2")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList();
        runtimeFixture.getDao().setReference(collectionAssAssItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfCollectionAssAssItem);
        assertEquals(2, selectedItems.size());
        assertEquals(2, selectedItems.stream().filter(s -> s.getAs(String.class, "name").matches("A1|A2")).toList().size());

        runtimeFixture.getDao().removeReferences(collectionAssAssItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAssItem = runtimeFixture.getDao().getRangeOf(collectionAssAssItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfCollectionAssAssItem);
        assertEquals(0, selectedItems.size());

    }

    @Test
    public void testCollectionAggRelationTransferWithSelfRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // enable selected range
        runtimeFixture.setExtraModule(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Boolean.class).annotatedWith(Names.named(RDBMS_DAO_MARK_SELECTED_RANGE_ITEMS)).toInstance(true);
            }
        });
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getRelationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass collectionAggRelationTransferWithSelfRangeType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectionAggRelationTransferWithSelfRange").orElseThrow();

        final Payload transfer = runtimeFixture.getDao().create(collectionAggRelationTransferWithSelfRangeType, map(), null);
        log.debug("Saved CollectionAggRelationTransferWithSelfRange CollectionRelationEntity: {}", transfer);
        final UUID transferId = transfer.getAs(UUID.class, runtimeFixture.getIdProvider().getName());

        final EReference collectionCompAggItem = collectionAggRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "collectionCompAggItem".equals(r.getName())).findAny().orElseThrow();
        final EReference collectionAssAggItem = collectionAggRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "collectionAssAggItem".equals(r.getName())).findAny().orElseThrow();
        final EReference items = collectionAggRelationTransferWithSelfRangeType.getEAllReferences().stream().filter(r -> "items".equals(r.getName())).findAny().orElseThrow();

        List<Payload> aItems = createItemListUpTo(runtimeFixture, itemType, "A", 1, 10);
        List<Payload> bItems = createItemListUpTo(runtimeFixture, itemType, "B", 1, 10);

        // No range for composition
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().getRangeOf(collectionCompAggItem, transfer, null, false), "No range defined");

        Collection<Payload> rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        assertEquals(0, rangeOfCollectionAssAggItem.size());

        runtimeFixture.getDao().setReference(items, transferId, aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()));

        rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        assertThat(
                rangeOfCollectionAssAggItem.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()),
                equalTo(aItems.stream().map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).collect(Collectors.toSet()))
        );

        rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        List<Payload> selectedItems = getSelectedItems(rangeOfCollectionAssAggItem);
        assertEquals(0, selectedItems.size());

        // check selected item
        List<UUID> a1AndA2ItemId = aItems.stream().filter(i -> i.getAs(String.class, "name").matches("A1|A2")).map(i -> i.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).toList();
        runtimeFixture.getDao().setReference(collectionAssAggItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfCollectionAssAggItem);
        assertEquals(2, selectedItems.size());
        assertEquals(2, selectedItems.stream().filter(s -> s.getAs(String.class, "name").matches("A1|A2")).toList().size());

        runtimeFixture.getDao().removeReferences(collectionAssAggItem, transferId, a1AndA2ItemId);

        rangeOfCollectionAssAggItem = runtimeFixture.getDao().getRangeOf(collectionAssAggItem, transfer, null, false);

        selectedItems = getSelectedItems(rangeOfCollectionAssAggItem);
        assertEquals(0, selectedItems.size());

    }

    private static @NotNull List<Payload> getSelectedItems(Collection<Payload> rangeOfItem) {
        return rangeOfItem.stream()
                .filter(i -> i.getOrDefault("__selected", false).equals(true))
                .toList();
    }

    public List<Payload> createItemListUpTo(JudoRuntimeFixture fixture, EClass itemTypeString, String name, int startNumber, int endNumber) {
        return IntStream.rangeClosed(startNumber, endNumber)
                .mapToObj(number ->  fixture.getDao().create(itemTypeString, map("name", name + number), null))
                .collect(Collectors.toList());
    }

    private static UUID getAsID(JudoRuntimeFixture runtimeFixture, Payload stockTransactionPayload) {
        return stockTransactionPayload.getAs(UUID.class, runtimeFixture.getIdProvider().getName());
    }

}
