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
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.util.builder.*;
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

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MappedTransferAssociationAggregationTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private EReference resolveRef(EClass eClass, String name) {
        return eClass.getEAllReferences().stream()
                .filter(r -> name.equals(r.getName())).findFirst().orElseThrow();
    }

    // ── Existing test ────────────────────────────────────────────────────────

    @Test
    public void testAggregationOnAssociationRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember productName = newDataMemberBuilder().withName("productName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember price = newDataMemberBuilder().withName("price").withDataType(integerType).withMemberType(STORED).build();
        final EntityType product = newEntityTypeBuilder().withName("Product").withAttributes(productName, price).build();
        product.setMapping(newMappingBuilder().withTarget(product).build());

        final DataMember storeName = newDataMemberBuilder().withName("storeName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember products = newOneWayRelationMemberBuilder()
                .withName("products").withTarget(product).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType store = newEntityTypeBuilder().withName("Store").withAttributes(storeName).withRelations(products).build();
        store.setMapping(newMappingBuilder().withTarget(store).build());

        final TransferObjectType storeTransfer = newTransferObjectTypeBuilder()
                .withName("StoreTransfer").withMappedEntity(store)
                .withAttributes(
                        newDataMemberBuilder().withName("storeName").withDataType(stringType).withMemberType(MAPPED).withBinding(storeName).build(),
                        newDataMemberBuilder().withName("productCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.products!count()").build(),
                        newDataMemberBuilder().withName("totalPrice").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.products!sum(p | p.price)").build(),
                        newDataMemberBuilder().withName("minPrice").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.products!min(p | p.price)").build(),
                        newDataMemberBuilder().withName("maxPrice").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.products!max(p | p.price)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("products").withTarget(product)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(products).withRelationKind(ASSOCIATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, product, store, storeTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass productDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Product").orElseThrow();
        final EClass storeTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".StoreTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload p1 = runtimeFixture.getDao().create(productDtoType, map("productName", "Widget", "price", 10), null);
        final Payload p2 = runtimeFixture.getDao().create(productDtoType, map("productName", "Gadget", "price", 25), null);
        final Payload p3 = runtimeFixture.getDao().create(productDtoType, map("productName", "Doohickey", "price", 50), null);

        final Payload storePayload = runtimeFixture.getDao().create(storeTransferType, map("storeName", "MyStore"), null);
        final UUID storeId = storePayload.getAs(UUID.class, idName);

        final EReference productsRef = resolveRef(storeTransferType, "products");
        runtimeFixture.getDao().addReferences(productsRef, storeId, List.of(
                p1.getAs(UUID.class, idName), p2.getAs(UUID.class, idName), p3.getAs(UUID.class, idName)));

        final Payload read = runtimeFixture.getDao().getByIdentifier(storeTransferType, storeId).orElseThrow();
        assertThat(read.getAs(Integer.class, "productCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "totalPrice"), equalTo(85));
        assertThat(read.getAs(Integer.class, "minPrice"), equalTo(10));
        assertThat(read.getAs(Integer.class, "maxPrice"), equalTo(50));

        final Payload emptyStore = runtimeFixture.getDao().create(storeTransferType, map("storeName", "EmptyStore"), null);
        final Payload emptyRead = runtimeFixture.getDao().getByIdentifier(storeTransferType,
                emptyStore.getAs(UUID.class, idName)).orElseThrow();
        assertThat(emptyRead.getAs(Integer.class, "productCount"), equalTo(0));
    }

    // ── Shared model for aggregation tests ───────────────────────────────────

    private Model buildAggregationModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Item entity (target of aggregation)
        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember itemValue = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName, itemValue).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        // TransferItem
        final TransferObjectType transferItem = newTransferObjectTypeBuilder()
                .withName("TransferItem").withMappedEntity(item)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(itemName).build(),
                        newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(MAPPED).withBinding(itemValue).build())
                .build();

        // Single container (optional single association)
        final OneWayRelationMember singleAss = newOneWayRelationMemberBuilder()
                .withName("singleItem").withTarget(item).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final DataMember singleName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType singleContainer = newEntityTypeBuilder().withName("SingleContainer")
                .withAttributes(singleName).withRelations(singleAss).build();
        singleContainer.setMapping(newMappingBuilder().withTarget(singleContainer).build());

        final TransferObjectType singleAggTransfer = newTransferObjectTypeBuilder()
                .withName("SingleAggTransfer").withMappedEntity(singleContainer)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(singleName).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("singleItem").withTarget(transferItem).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(singleAss).withRelationKind(AGGREGATION).build())
                .build();

        // Required container (required single association)
        final OneWayRelationMember requiredAss = newOneWayRelationMemberBuilder()
                .withName("requiredItem").withTarget(item).withLower(1).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final DataMember reqName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType requiredContainer = newEntityTypeBuilder().withName("RequiredContainer")
                .withAttributes(reqName).withRelations(requiredAss).build();
        requiredContainer.setMapping(newMappingBuilder().withTarget(requiredContainer).build());

        final TransferObjectType requiredAggTransfer = newTransferObjectTypeBuilder()
                .withName("RequiredAggTransfer").withMappedEntity(requiredContainer)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(reqName).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("requiredItem").withTarget(transferItem).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(requiredAss).withRelationKind(AGGREGATION).build())
                .build();

        // Multi container (collection association)
        final OneWayRelationMember multiAss = newOneWayRelationMemberBuilder()
                .withName("items").withTarget(item).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final DataMember multiName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType multiContainer = newEntityTypeBuilder().withName("MultiContainer")
                .withAttributes(multiName).withRelations(multiAss).build();
        multiContainer.setMapping(newMappingBuilder().withTarget(multiContainer).build());

        final TransferObjectType multiAggTransfer = newTransferObjectTypeBuilder()
                .withName("MultiAggTransfer").withMappedEntity(multiContainer)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(multiName).build(),
                        newDataMemberBuilder().withName("itemCount").withDataType(integerType).withMemberType(DERIVED)
                                .withGetterExpression("self.items!count()").build(),
                        newDataMemberBuilder().withName("totalValue").withDataType(integerType).withMemberType(DERIVED)
                                .withGetterExpression("self.items!sum(i | i.value)").build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("items").withTarget(transferItem).withLower(0).withUpper(-1)
                        .withMemberType(MAPPED).withBinding(multiAss).withRelationKind(AGGREGATION).build())
                .build();

        return newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, item, transferItem,
                        singleContainer, requiredContainer, multiContainer,
                        singleAggTransfer, requiredAggTransfer, multiAggTransfer)
                .build();
    }

    // ── 1. Single aggregation ────────────────────────────────────────────────

    @Test
    public void testSingleAggregationRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggTransfer").orElseThrow();
        final EReference singleRef = resolveRef(transferType, "singleItem");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload item = runtimeFixture.getDao().create(itemType, map("name", "Widget", "value", 42), null);
        final Payload container = runtimeFixture.getDao().create(transferType, map("name", "C1"), null);
        final UUID containerId = container.getAs(UUID.class, idName);

        // Set single aggregation
        runtimeFixture.getDao().setReference(singleRef, containerId,
                List.of(item.getAs(UUID.class, idName)));

        // Navigate to verify
        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(containerId, singleRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("Widget"));
    }

    // ── 2. Required aggregation ──────────────────────────────────────────────

    @Test
    public void testRequiredAggregationRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".RequiredAggTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload item = runtimeFixture.getDao().create(itemType, map("name", "Req", "value", 1), null);

        // Create with required aggregation inline
        final Payload container = runtimeFixture.getDao().create(transferType,
                map("name", "C1", "requiredItem", map(idName, item.getAs(UUID.class, idName))), null);
        assertNotNull(container);

        final EReference reqRef = resolveRef(transferType, "requiredItem");
        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(container.getAs(UUID.class, idName), reqRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("Req"));
    }

    // ── 3. Multi aggregation ─────────────────────────────────────────────────

    @Test
    public void testMultiAggregationRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MultiAggTransfer").orElseThrow();
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload i1 = runtimeFixture.getDao().create(itemType, map("name", "A", "value", 10), null);
        final Payload i2 = runtimeFixture.getDao().create(itemType, map("name", "B", "value", 20), null);
        final Payload i3 = runtimeFixture.getDao().create(itemType, map("name", "C", "value", 30), null);

        final Payload container = runtimeFixture.getDao().create(transferType, map("name", "C1"), null);
        final UUID containerId = container.getAs(UUID.class, idName);

        runtimeFixture.getDao().addReferences(itemsRef, containerId, List.of(
                i1.getAs(UUID.class, idName), i2.getAs(UUID.class, idName), i3.getAs(UUID.class, idName)));

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(containerId, itemsRef);
        assertThat(nav.size(), equalTo(3));

        // Verify derived aggregation attributes
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, containerId).orElseThrow();
        assertThat(read.getAs(Integer.class, "itemCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "totalValue"), equalTo(60));
    }

    // ── 4. Navigation through aggregation ────────────────────────────────────

    @Test
    public void testNavigateAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MultiAggTransfer").orElseThrow();
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload i1 = runtimeFixture.getDao().create(itemType, map("name", "X", "value", 5), null);
        final Payload i2 = runtimeFixture.getDao().create(itemType, map("name", "Y", "value", 15), null);

        final Payload container = runtimeFixture.getDao().create(transferType, map("name", "Nav"), null);
        final UUID cId = container.getAs(UUID.class, idName);

        // Empty navigation
        List<Payload> emptyNav = runtimeFixture.getDao().getNavigationResultAt(cId, itemsRef);
        assertThat(emptyNav.size(), equalTo(0));

        // Add and navigate
        runtimeFixture.getDao().addReferences(itemsRef, cId,
                List.of(i1.getAs(UUID.class, idName), i2.getAs(UUID.class, idName)));

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(cId, itemsRef);
        assertThat(nav.size(), equalTo(2));
        Set<String> names = nav.stream().map(p -> p.getAs(String.class, "name")).collect(Collectors.toSet());
        assertThat(names, equalTo(Set.of("X", "Y")));
    }

    // ── 5. Set and unset single aggregation ──────────────────────────────────

    @Test
    public void testSetAndUnsetSingleAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggTransfer").orElseThrow();
        final EReference singleRef = resolveRef(transferType, "singleItem");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload i1 = runtimeFixture.getDao().create(itemType, map("name", "First", "value", 1), null);
        final Payload i2 = runtimeFixture.getDao().create(itemType, map("name", "Second", "value", 2), null);

        final Payload container = runtimeFixture.getDao().create(transferType, map("name", "C1"), null);
        final UUID cId = container.getAs(UUID.class, idName);

        // Set to first
        runtimeFixture.getDao().setReference(singleRef, cId, List.of(i1.getAs(UUID.class, idName)));
        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(cId, singleRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("First"));

        // Replace with second
        runtimeFixture.getDao().setReference(singleRef, cId, List.of(i2.getAs(UUID.class, idName)));
        nav = runtimeFixture.getDao().getNavigationResultAt(cId, singleRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("Second"));

        // Unset
        runtimeFixture.getDao().unsetReference(singleRef, cId);
        nav = runtimeFixture.getDao().getNavigationResultAt(cId, singleRef);
        assertThat(nav.size(), equalTo(0));
    }

    // ── 6. Add and remove from multi aggregation ─────────────────────────────

    @Test
    public void testAddAndRemoveMultiAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MultiAggTransfer").orElseThrow();
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload i1 = runtimeFixture.getDao().create(itemType, map("name", "A", "value", 10), null);
        final Payload i2 = runtimeFixture.getDao().create(itemType, map("name", "B", "value", 20), null);
        final Payload i3 = runtimeFixture.getDao().create(itemType, map("name", "C", "value", 30), null);

        final Payload container = runtimeFixture.getDao().create(transferType, map("name", "C1"), null);
        final UUID cId = container.getAs(UUID.class, idName);

        // Add A and B
        runtimeFixture.getDao().addReferences(itemsRef, cId,
                List.of(i1.getAs(UUID.class, idName), i2.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(cId, itemsRef).size(), equalTo(2));

        // Add C
        runtimeFixture.getDao().addReferences(itemsRef, cId, List.of(i3.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(cId, itemsRef).size(), equalTo(3));

        // Remove B
        runtimeFixture.getDao().removeReferences(itemsRef, cId, List.of(i2.getAs(UUID.class, idName)));
        List<Payload> remaining = runtimeFixture.getDao().getNavigationResultAt(cId, itemsRef);
        assertThat(remaining.size(), equalTo(2));
        Set<String> names = remaining.stream().map(p -> p.getAs(String.class, "name")).collect(Collectors.toSet());
        assertThat(names, equalTo(Set.of("A", "C")));
    }

    // ── 7. Implicit create single aggregation ────────────────────────────────

    @Test
    public void testImplicitCreateSingleAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggTransfer").orElseThrow();
        final EReference singleRef = resolveRef(transferType, "singleItem");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create item first, then reference it inline
        final Payload item = runtimeFixture.getDao().create(itemType, map("name", "Inline", "value", 99), null);

        final Payload container = runtimeFixture.getDao().create(transferType,
                map("name", "ImplicitC", "singleItem", map(idName, item.getAs(UUID.class, idName))), null);
        assertNotNull(container);

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(container.getAs(UUID.class, idName), singleRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("Inline"));
    }

    // ── 8. Implicit create multi aggregation ─────────────────────────────────

    @Test
    public void testImplicitCreateMultiAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MultiAggTransfer").orElseThrow();
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create items then reference them inline
        final Payload i1 = runtimeFixture.getDao().create(itemType, map("name", "P1", "value", 10), null);
        final Payload i2 = runtimeFixture.getDao().create(itemType, map("name", "P2", "value", 20), null);

        final Payload container = runtimeFixture.getDao().create(transferType,
                map("name", "ImplicitMulti", "items", List.of(
                        map(idName, i1.getAs(UUID.class, idName)),
                        map(idName, i2.getAs(UUID.class, idName)))), null);

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(container.getAs(UUID.class, idName), itemsRef);
        assertThat(nav.size(), equalTo(2));
    }

    // ── 9. Aggregation count after removal ───────────────────────────────────

    @Test
    public void testAggregationCountAfterRemoval(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MultiAggTransfer").orElseThrow();
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload i1 = runtimeFixture.getDao().create(itemType, map("name", "A", "value", 10), null);
        final Payload i2 = runtimeFixture.getDao().create(itemType, map("name", "B", "value", 20), null);

        final Payload container = runtimeFixture.getDao().create(transferType, map("name", "CountC"), null);
        final UUID cId = container.getAs(UUID.class, idName);

        runtimeFixture.getDao().addReferences(itemsRef, cId,
                List.of(i1.getAs(UUID.class, idName), i2.getAs(UUID.class, idName)));

        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, cId).orElseThrow();
        assertThat(read.getAs(Integer.class, "itemCount"), equalTo(2));
        assertThat(read.getAs(Integer.class, "totalValue"), equalTo(30));

        // Remove one and verify derived values update
        runtimeFixture.getDao().removeReferences(itemsRef, cId, List.of(i2.getAs(UUID.class, idName)));
        read = runtimeFixture.getDao().getByIdentifier(transferType, cId).orElseThrow();
        assertThat(read.getAs(Integer.class, "itemCount"), equalTo(1));
        assertThat(read.getAs(Integer.class, "totalValue"), equalTo(10));
    }

    // ── 10. Multiple containers share same aggregated items ──────────────────

    @Test
    public void testMultipleContainersShareAggregatedItems(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MultiAggTransfer").orElseThrow();
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Aggregation (unlike composition) allows sharing
        final Payload shared = runtimeFixture.getDao().create(itemType, map("name", "Shared", "value", 100), null);
        final UUID sharedId = shared.getAs(UUID.class, idName);

        final Payload c1 = runtimeFixture.getDao().create(transferType, map("name", "C1"), null);
        final Payload c2 = runtimeFixture.getDao().create(transferType, map("name", "C2"), null);

        runtimeFixture.getDao().addReferences(itemsRef, c1.getAs(UUID.class, idName), List.of(sharedId));
        runtimeFixture.getDao().addReferences(itemsRef, c2.getAs(UUID.class, idName), List.of(sharedId));

        // Both containers see the same item
        List<Payload> nav1 = runtimeFixture.getDao().getNavigationResultAt(c1.getAs(UUID.class, idName), itemsRef);
        List<Payload> nav2 = runtimeFixture.getDao().getNavigationResultAt(c2.getAs(UUID.class, idName), itemsRef);
        assertThat(nav1.size(), equalTo(1));
        assertThat(nav2.size(), equalTo(1));
        assertThat(nav1.get(0).getAs(UUID.class, idName), equalTo(sharedId));
        assertThat(nav2.get(0).getAs(UUID.class, idName), equalTo(sharedId));
    }

    // ── 11. Aggregation with derived filter ──────────────────────────────────

    @Test
    public void testAggregationWithDerivedFilter(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember itemValue = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName, itemValue).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        final OneWayRelationMember allItems = newOneWayRelationMemberBuilder()
                .withName("allItems").withTarget(item).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final OneWayRelationMember highValueItems = newOneWayRelationMemberBuilder()
                .withName("highValueItems").withTarget(item).withLower(0).withUpper(-1)
                .withMemberType(DERIVED).withRelationKind(ASSOCIATION)
                .withGetterExpression("self.allItems!filter(i | i.value > 50)").build();

        final EntityType container = newEntityTypeBuilder().withName("Container")
                .withRelations(allItems, highValueItems).build();
        container.setMapping(newMappingBuilder().withTarget(container).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("FilterTransfer").withMappedEntity(container)
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("allItems").withTarget(item)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(allItems).withRelationKind(ASSOCIATION).build(),
                        newOneWayRelationMemberBuilder().withName("highValueItems").withTarget(item)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(highValueItems).withRelationKind(AGGREGATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, item, container, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".FilterTransfer").orElseThrow();
        final EReference allRef = resolveRef(transferType, "allItems");
        final EReference highRef = resolveRef(transferType, "highValueItems");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload low = runtimeFixture.getDao().create(itemDtoType, map("name", "Low", "value", 20), null);
        final Payload mid = runtimeFixture.getDao().create(itemDtoType, map("name", "Mid", "value", 50), null);
        final Payload high = runtimeFixture.getDao().create(itemDtoType, map("name", "High", "value", 100), null);

        final Payload c = runtimeFixture.getDao().create(transferType, map(), null);
        final UUID cId = c.getAs(UUID.class, idName);

        runtimeFixture.getDao().addReferences(allRef, cId, List.of(
                low.getAs(UUID.class, idName), mid.getAs(UUID.class, idName), high.getAs(UUID.class, idName)));

        List<Payload> highNav = runtimeFixture.getDao().getNavigationResultAt(cId, highRef);
        assertThat(highNav.size(), equalTo(1));
        assertThat(highNav.get(0).getAs(String.class, "name"), equalTo("High"));
    }

    // ── 12. Aggregation empty collection ─────────────────────────────────────

    @Test
    public void testEmptyAggregationCollection(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MultiAggTransfer").orElseThrow();
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload container = runtimeFixture.getDao().create(transferType, map("name", "Empty"), null);
        final UUID cId = container.getAs(UUID.class, idName);

        // Empty aggregation
        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(cId, itemsRef);
        assertThat(nav.size(), equalTo(0));

        // Derived count on empty
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, cId).orElseThrow();
        assertThat(read.getAs(Integer.class, "itemCount"), equalTo(0));
    }

    // ── 13. Single aggregation inline on create ──────────────────────────────

    @Test
    public void testSingleAggregationInlineOnCreate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildAggregationModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggTransfer").orElseThrow();
        final EReference singleRef = resolveRef(transferType, "singleItem");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create two items
        final Payload i1 = runtimeFixture.getDao().create(itemType, map("name", "A", "value", 1), null);
        final Payload i2 = runtimeFixture.getDao().create(itemType, map("name", "B", "value", 2), null);

        // Create container pointing to i1
        final Payload c = runtimeFixture.getDao().create(transferType,
                map("name", "InlineC", "singleItem", map(idName, i1.getAs(UUID.class, idName))), null);
        final UUID cId = c.getAs(UUID.class, idName);

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(cId, singleRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("A"));

        // Reassign to i2 via update
        runtimeFixture.getDao().setReference(singleRef, cId, List.of(i2.getAs(UUID.class, idName)));
        nav = runtimeFixture.getDao().getNavigationResultAt(cId, singleRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("B"));

        // Original item still exists (aggregation doesn't delete)
        assertTrue(runtimeFixture.getDao().getByIdentifier(itemType, i1.getAs(UUID.class, idName)).isPresent());
    }
}
