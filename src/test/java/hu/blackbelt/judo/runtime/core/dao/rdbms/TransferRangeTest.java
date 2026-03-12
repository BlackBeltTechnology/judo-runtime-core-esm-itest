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
import hu.blackbelt.judo.dao.api.ValidationResult;
import hu.blackbelt.judo.meta.esm.accesspoint.Access;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.util.builder.*;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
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
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class TransferRangeTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";
    public static final String SELECTED = "__selected";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private EReference resolveRef(EClass eClass, String name) {
        return eClass.getEAllReferences().stream()
                .filter(r -> name.equals(r.getName())).findFirst().orElseThrow();
    }

    private List<Payload> createItems(JudoRuntimeFixture fix, EClass itemType, String prefix, int from, int to) {
        return IntStream.rangeClosed(from, to)
                .mapToObj(i -> fix.getDao().create(itemType, map("name", prefix + i), null))
                .collect(Collectors.toList());
    }

    private Set<UUID> ids(JudoRuntimeFixture fix, Collection<Payload> payloads) {
        return payloads.stream()
                .map(p -> p.getAs(UUID.class, fix.getIdProvider().getName()))
                .collect(Collectors.toSet());
    }

    private List<Payload> getSelectedItems(Collection<Payload> range) {
        return range.stream()
                .filter(p -> Boolean.TRUE.equals(p.get(SELECTED)))
                .collect(Collectors.toList());
    }

    private static Access accessPoint(String name, TransferObjectType target) {
        return newAccessBuilder().withName(name).withTarget(target)
                .withLower(0).withUpper(-1)
                .withCreateable(true).withUpdateable(true).withDeleteable(true).build();
    }

    private static OneWayRelationMember mappedRelation(String name, TransferObjectType target,
            OneWayRelationMember binding, RelationKind kind, int upper, String rangeExpr) {
        OneWayRelationMemberBuilder b = newOneWayRelationMemberBuilder()
                .withName(name).withTarget(target).withBinding(binding)
                .withLower(0).withUpper(upper).withRelationKind(kind).withMemberType(MAPPED)
                .withRangeType(RangeType.ANY);
        if (rangeExpr != null) {
            b.withRangeType(RangeType.DERIVED).withRangeExpression(rangeExpr);
        }
        return b.build();
    }

    // ── Shared transfer-range model ──────────────────────────────────────────

    /**
     * Builds a model with Item entity, SingleRelationEntity, CollectionRelationEntity
     * and multiple TransferObjectType variants for testing different range types.
     */
    private Model buildTransferRangeModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Item entity
        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(name).build();
        itemEntity.setMapping(newMappingBuilder().withTarget(itemEntity).build());

        // TransferItem mapped to Item
        final TransferObjectType transferItem = newTransferObjectTypeBuilder()
                .withName("TransferItem")
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(name).build())
                .withMappedEntity(itemEntity).build();

        // Single-relation entity with composition, association, and items (for self-range)
        final OneWayRelationMember singleComp = newOneWayRelationMemberBuilder()
                .withName("singleCompItem").withTarget(itemEntity).withLower(0).withUpper(1)
                .withRelationKind(COMPOSITION).withMemberType(STORED).build();
        final OneWayRelationMember singleAss = newOneWayRelationMemberBuilder()
                .withName("singleAssItem").withTarget(itemEntity).withLower(0).withUpper(1)
                .withRelationKind(ASSOCIATION).withMemberType(STORED).build();
        final OneWayRelationMember singleItems = newOneWayRelationMemberBuilder()
                .withName("items").withTarget(itemEntity).withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION).withMemberType(STORED).build();
        final EntityType singleEntity = newEntityTypeBuilder().withName("SingleRelationEntity")
                .withRelations(singleComp, singleAss, singleItems).build();
        singleEntity.setMapping(newMappingBuilder().withTarget(singleEntity).build());

        // Collection-relation entity
        final OneWayRelationMember collComp = newOneWayRelationMemberBuilder()
                .withName("collectionCompItem").withTarget(itemEntity).withLower(0).withUpper(-1)
                .withRelationKind(COMPOSITION).withMemberType(STORED).build();
        final OneWayRelationMember collAss = newOneWayRelationMemberBuilder()
                .withName("collectionAssItem").withTarget(itemEntity).withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION).withMemberType(STORED).build();
        final OneWayRelationMember collItems = newOneWayRelationMemberBuilder()
                .withName("items").withTarget(itemEntity).withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION).withMemberType(STORED).build();
        final EntityType collectionEntity = newEntityTypeBuilder().withName("CollectionRelationEntity")
                .withRelations(collComp, collAss, collItems).build();
        collectionEntity.setMapping(newMappingBuilder().withTarget(collectionEntity).build());

        // ── Transfer variants (single) ──

        final String derivedExpr = "M::Item!filter(i | i.name!like(\"A%\"))";

        final TransferObjectType singleAssDefault = newTransferObjectTypeBuilder()
                .withName("SingleAssDefault")
                .withRelations(mappedRelation("singleAssAssItem", transferItem, singleAss, ASSOCIATION, 1, null))
                .withMappedEntity(singleEntity).build();

        final TransferObjectType singleAssDerived = newTransferObjectTypeBuilder()
                .withName("SingleAssDerived")
                .withRelations(mappedRelation("singleAssAssItem", transferItem, singleAss, ASSOCIATION, 1, derivedExpr))
                .withMappedEntity(singleEntity).build();

        final TransferObjectType singleAggDerived = newTransferObjectTypeBuilder()
                .withName("SingleAggDerived")
                .withRelations(mappedRelation("singleAssAggItem", transferItem, singleAss, AGGREGATION, 1, derivedExpr))
                .withMappedEntity(singleEntity).build();

        final TransferObjectType singleAssSelf = newTransferObjectTypeBuilder()
                .withName("SingleAssSelf")
                .withRelations(
                        mappedRelation("singleAssAssItem", transferItem, singleAss, ASSOCIATION, 1, "self.items"),
                        mappedRelation("items", transferItem, singleItems, ASSOCIATION, -1, null))
                .withMappedEntity(singleEntity).build();

        final TransferObjectType singleAggSelf = newTransferObjectTypeBuilder()
                .withName("SingleAggSelf")
                .withRelations(
                        mappedRelation("singleAssAggItem", transferItem, singleAss, AGGREGATION, 1, "self.items"),
                        mappedRelation("items", transferItem, singleItems, AGGREGATION, -1, null))
                .withMappedEntity(singleEntity).build();

        // ── Transfer variants (collection) ──

        final TransferObjectType collAssDerived = newTransferObjectTypeBuilder()
                .withName("CollAssDerived")
                .withRelations(mappedRelation("collAssAssItem", transferItem, collAss, ASSOCIATION, -1, derivedExpr))
                .withMappedEntity(collectionEntity).build();

        final TransferObjectType collAggDerived = newTransferObjectTypeBuilder()
                .withName("CollAggDerived")
                .withRelations(mappedRelation("collAssAggItem", transferItem, collAss, AGGREGATION, -1, derivedExpr))
                .withMappedEntity(collectionEntity).build();

        final TransferObjectType collAssSelf = newTransferObjectTypeBuilder()
                .withName("CollAssSelf")
                .withRelations(
                        mappedRelation("collAssAssItem", transferItem, collAss, ASSOCIATION, -1, "self.items"),
                        mappedRelation("items", transferItem, collItems, ASSOCIATION, -1, null))
                .withMappedEntity(collectionEntity).build();

        final TransferObjectType collAggSelf = newTransferObjectTypeBuilder()
                .withName("CollAggSelf")
                .withRelations(
                        mappedRelation("collAssAggItem", transferItem, collAss, AGGREGATION, -1, "self.items"),
                        mappedRelation("items", transferItem, collItems, AGGREGATION, -1, null))
                .withMappedEntity(collectionEntity).build();

        final var actor = newActorTypeBuilder().withName("Actor").withAccesses(
                accessPoint("items", transferItem),
                accessPoint("singleAssDefault", singleAssDefault),
                accessPoint("singleAssDerived", singleAssDerived),
                accessPoint("singleAggDerived", singleAggDerived),
                accessPoint("singleAssSelf", singleAssSelf),
                accessPoint("singleAggSelf", singleAggSelf),
                accessPoint("collAssDerived", collAssDerived),
                accessPoint("collAggDerived", collAggDerived),
                accessPoint("collAssSelf", collAssSelf),
                accessPoint("collAggSelf", collAggSelf)
        ).build();

        return newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, itemEntity, transferItem,
                        singleEntity, collectionEntity,
                        singleAssDefault, singleAssDerived, singleAggDerived,
                        singleAssSelf, singleAggSelf,
                        collAssDerived, collAggDerived, collAssSelf, collAggSelf,
                        actor)
                .build();
    }

    // ── Existing test ────────────────────────────────────────────────────────

    @Test
    public void testRangeConstraintOnTransferRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember categoryName = newDataMemberBuilder().withName("categoryName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType category = newEntityTypeBuilder().withName("Category").withAttributes(categoryName).build();
        category.setMapping(newMappingBuilder().withTarget(category).build());

        final DataMember itemName = newDataMemberBuilder().withName("itemName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember itemCategory = newOneWayRelationMemberBuilder()
                .withName("category").withTarget(category).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName).withRelations(itemCategory).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        final DataMember catalogName = newDataMemberBuilder().withName("catalogName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("items").withTarget(item).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType catalog = newEntityTypeBuilder().withName("Catalog").withAttributes(catalogName).withRelations(items).build();
        catalog.setMapping(newMappingBuilder().withTarget(catalog).build());

        final TransferObjectType catalogTransfer = newTransferObjectTypeBuilder()
                .withName("CatalogTransfer").withMappedEntity(catalog)
                .withAttributes(newDataMemberBuilder().withName("catalogName").withDataType(stringType).withMemberType(MAPPED).withBinding(catalogName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("items").withTarget(item)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(items).withRelationKind(COMPOSITION).build(),
                        newOneWayRelationMemberBuilder().withName("categorizedItems").withTarget(item)
                                .withLower(0).withUpper(-1).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!filter(i | i.category!isDefined())")
                                .withRelationKind(ASSOCIATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, category, item, catalog, catalogTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass categoryDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Category").orElseThrow();
        final EClass catalogTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CatalogTransfer").orElseThrow();
        final EClass itemDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload cat = runtimeFixture.getDao().create(categoryDtoType, map("categoryName", "Electronics"), null);
        final Payload catalog1 = runtimeFixture.getDao().create(catalogTransferType, map(
                "catalogName", "MainCatalog",
                "items", List.of(map("itemName", "Laptop"), map("itemName", "Book"), map("itemName", "Tablet"))), null);
        final UUID catalogId = catalog1.getAs(UUID.class, idName);

        final EReference itemsRef = resolveRef(catalogTransferType, "items");
        final List<Payload> allItems = runtimeFixture.getDao().getNavigationResultAt(catalogId, itemsRef);
        assertThat(allItems.size(), equalTo(3));

        final Payload laptop = allItems.stream().filter(i -> "Laptop".equals(i.getAs(String.class, "itemName"))).findFirst().orElseThrow();
        final EReference categoryRef = resolveRef(itemDtoType, "category");
        runtimeFixture.getDao().setReference(categoryRef, laptop.getAs(UUID.class, idName), List.of(cat.getAs(UUID.class, idName)));

        final EReference categorizedRef = resolveRef(catalogTransferType, "categorizedItems");
        final List<Payload> categorized = runtimeFixture.getDao().getNavigationResultAt(catalogId, categorizedRef);
        assertThat(categorized.size(), equalTo(1));
        assertThat(categorized.get(0).getAs(String.class, "itemName"), equalTo("Laptop"));
    }

    // ── 1. Single association with derived range ─────────────────────────────

    @Test
    public void testSingleAssociationDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAssDerived").orElseThrow();
        final EReference ref = resolveRef(transferType, "singleAssAssItem");

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 10);
        createItems(runtimeFixture, itemType, "B", 1, 10);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 2. Single aggregation with derived range ─────────────────────────────

    @Test
    public void testSingleAggregationDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggDerived").orElseThrow();
        final EReference ref = resolveRef(transferType, "singleAssAggItem");

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 10);
        createItems(runtimeFixture, itemType, "B", 1, 10);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 3. Single association with self-related range ────────────────────────

    @Test
    public void testSingleAssociationSelfRelatedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAssSelf").orElseThrow();
        final EReference ref = resolveRef(transferType, "singleAssAssItem");
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        final UUID transferId = transfer.getAs(UUID.class, idName);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 3);
        createItems(runtimeFixture, itemType, "B", 1, 5);

        // Before setting items, self-range is empty
        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertEquals(0, range.size());

        // Set items on transfer, now range should include them
        runtimeFixture.getDao().setReference(itemsRef, transferId,
                aItems.stream().map(i -> i.getAs(UUID.class, idName)).collect(Collectors.toSet()));
        range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 4. Single aggregation with self-related range ────────────────────────

    @Test
    public void testSingleAggregationSelfRelatedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAggSelf").orElseThrow();
        final EReference ref = resolveRef(transferType, "singleAssAggItem");
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        final UUID transferId = transfer.getAs(UUID.class, idName);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 3);
        createItems(runtimeFixture, itemType, "B", 1, 5);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertEquals(0, range.size());

        runtimeFixture.getDao().setReference(itemsRef, transferId,
                aItems.stream().map(i -> i.getAs(UUID.class, idName)).collect(Collectors.toSet()));
        range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 5. Collection association with derived range ─────────────────────────

    @Test
    public void testCollectionAssociationDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollAssDerived").orElseThrow();
        final EReference ref = resolveRef(transferType, "collAssAssItem");

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 10);
        createItems(runtimeFixture, itemType, "B", 1, 10);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 6. Collection aggregation with derived range ─────────────────────────

    @Test
    public void testCollectionAggregationDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollAggDerived").orElseThrow();
        final EReference ref = resolveRef(transferType, "collAssAggItem");

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 10);
        createItems(runtimeFixture, itemType, "B", 1, 10);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 7. Collection association with self-related range ────────────────────

    @Test
    public void testCollectionAssociationSelfRelatedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollAssSelf").orElseThrow();
        final EReference ref = resolveRef(transferType, "collAssAssItem");
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        final UUID transferId = transfer.getAs(UUID.class, idName);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 3);
        createItems(runtimeFixture, itemType, "B", 1, 5);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertEquals(0, range.size());

        runtimeFixture.getDao().setReference(itemsRef, transferId,
                aItems.stream().map(i -> i.getAs(UUID.class, idName)).collect(Collectors.toSet()));
        range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 8. Collection aggregation with self-related range ────────────────────

    @Test
    public void testCollectionAggregationSelfRelatedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollAggSelf").orElseThrow();
        final EReference ref = resolveRef(transferType, "collAssAggItem");
        final EReference itemsRef = resolveRef(transferType, "items");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        final UUID transferId = transfer.getAs(UUID.class, idName);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 3);
        createItems(runtimeFixture, itemType, "B", 1, 5);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertEquals(0, range.size());

        runtimeFixture.getDao().setReference(itemsRef, transferId,
                aItems.stream().map(i -> i.getAs(UUID.class, idName)).collect(Collectors.toSet()));
        range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 9. Default range returns all instances ───────────────────────────────

    @Test
    public void testDefaultRangeReturnsAllInstances(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAssDefault").orElseThrow();
        final EReference ref = resolveRef(transferType, "singleAssAssItem");

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 5);
        List<Payload> bItems = createItems(runtimeFixture, itemType, "B", 1, 5);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, false);
        Set<UUID> allItemIds = new HashSet<>();
        allItemIds.addAll(ids(runtimeFixture, aItems));
        allItemIds.addAll(ids(runtimeFixture, bItems));
        assertThat(ids(runtimeFixture, range), equalTo(allItemIds));
    }

    // ── 10. Selected flag on range ───────────────────────────────────────────

    @Test
    public void testRangeSelectedFlag(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTransferRangeModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SingleAssDerived").orElseThrow();
        final EReference ref = resolveRef(transferType, "singleAssAssItem");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload transfer = runtimeFixture.getDao().create(transferType, map(), null);
        final UUID transferId = transfer.getAs(UUID.class, idName);
        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 5);
        createItems(runtimeFixture, itemType, "B", 1, 5);

        // No item selected initially
        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, true);
        assertEquals(0, getSelectedItems(range).size());

        // Set A1 as selected
        runtimeFixture.getDao().setReference(ref, transferId,
                aItems.stream().filter(i -> "A1".equals(i.getAs(String.class, "name")))
                        .map(i -> i.getAs(Serializable.class, idName)).collect(Collectors.toList()));

        range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, true);
        List<Payload> selected = getSelectedItems(range);
        assertEquals(1, selected.size());
        assertEquals("A1", selected.get(0).getAs(String.class, "name"));

        // Unset
        runtimeFixture.getDao().unsetReference(ref, transferId);
        range = runtimeFixture.getDao().getRangeOf(ref, transfer, null, false, true);
        assertEquals(0, getSelectedItems(range).size());
    }

    // ── 11. Transient single with ANY range ──────────────────────────────────

    @Test
    public void testSingleTransientAnyRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(name).build();
        itemEntity.setMapping(newMappingBuilder().withTarget(itemEntity).build());

        final TransferObjectType transferItem = newTransferObjectTypeBuilder()
                .withName("TransferItem").withMappedEntity(itemEntity)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(name).build())
                .build();

        final EntityType holderEntity = newEntityTypeBuilder().withName("Holder").build();
        holderEntity.setMapping(newMappingBuilder().withTarget(holderEntity).build());

        final TransferObjectType holder = newTransferObjectTypeBuilder()
                .withName("TransientHolder").withMappedEntity(holderEntity)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("anyItem").withTarget(transferItem)
                        .withLower(0).withUpper(1).withRelationKind(AGGREGATION)
                        .withMemberType(TRANSIENT).withRangeType(RangeType.ANY).build())
                .build();

        final var actor = newActorTypeBuilder().withName("Actor").withAccesses(
                accessPoint("items", transferItem), accessPoint("holders", holder)).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, itemEntity, transferItem, holderEntity, holder, actor).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass holderType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransientHolder").orElseThrow();
        final EReference anyRef = resolveRef(holderType, "anyItem");

        createItems(runtimeFixture, itemType, "X", 1, 5);

        // ANY range without owner returns all items
        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(anyRef, null, null, true, true);
        assertEquals(5, range.size());
        range.forEach(p -> assertFalse(p.containsKey(SELECTED)));

        // ANY range with owner returns all items
        final Payload holderPayload = runtimeFixture.getDao().create(holderType, map(), null);
        range = runtimeFixture.getDao().getRangeOf(anyRef, holderPayload, null, true, true);
        assertEquals(5, range.size());
    }

    // ── 12. Transient single with DERIVED range ──────────────────────────────

    @Test
    public void testSingleTransientDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(name).build();
        itemEntity.setMapping(newMappingBuilder().withTarget(itemEntity).build());

        final TransferObjectType transferItem = newTransferObjectTypeBuilder()
                .withName("TransferItem").withMappedEntity(itemEntity)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(name).build())
                .build();

        final EntityType holderEntity = newEntityTypeBuilder().withName("Holder").build();
        holderEntity.setMapping(newMappingBuilder().withTarget(holderEntity).build());

        final TransferObjectType holder = newTransferObjectTypeBuilder()
                .withName("TransientHolder").withMappedEntity(holderEntity)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("derivedItem").withTarget(transferItem)
                        .withLower(0).withUpper(1).withRelationKind(AGGREGATION)
                        .withMemberType(TRANSIENT)
                        .withRangeType(RangeType.DERIVED)
                        .withRangeExpression("M::Item!filter(i | i.name!like(\"A%\"))").build())
                .build();

        final var actor = newActorTypeBuilder().withName("Actor").withAccesses(
                accessPoint("items", transferItem), accessPoint("holders", holder)).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, itemEntity, transferItem, holderEntity, holder, actor).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass holderType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransientHolder").orElseThrow();
        final EReference derivedRef = resolveRef(holderType, "derivedItem");

        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 5);
        createItems(runtimeFixture, itemType, "B", 1, 5);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(derivedRef, null, null, true, true);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 13. Collection transient with ANY range ──────────────────────────────

    @Test
    public void testCollectionTransientAnyRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(name).build();
        itemEntity.setMapping(newMappingBuilder().withTarget(itemEntity).build());

        final TransferObjectType transferItem = newTransferObjectTypeBuilder()
                .withName("TransferItem").withMappedEntity(itemEntity)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(name).build())
                .build();

        final EntityType holderEntity = newEntityTypeBuilder().withName("Holder").build();
        holderEntity.setMapping(newMappingBuilder().withTarget(holderEntity).build());

        final TransferObjectType holder = newTransferObjectTypeBuilder()
                .withName("TransientHolder").withMappedEntity(holderEntity)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("anyItems").withTarget(transferItem)
                        .withLower(0).withUpper(-1).withRelationKind(AGGREGATION)
                        .withMemberType(TRANSIENT).withRangeType(RangeType.ANY).build())
                .build();

        final var actor = newActorTypeBuilder().withName("Actor").withAccesses(
                accessPoint("items", transferItem), accessPoint("holders", holder)).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, itemEntity, transferItem, holderEntity, holder, actor).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass holderType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransientHolder").orElseThrow();
        final EReference anyRef = resolveRef(holderType, "anyItems");

        createItems(runtimeFixture, itemType, "X", 1, 8);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(anyRef, null, null, true, true);
        assertEquals(8, range.size());
        range.forEach(p -> assertFalse(p.containsKey(SELECTED)));
    }

    // ── 14. Collection transient with DERIVED range ──────────────────────────

    @Test
    public void testCollectionTransientDerivedRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(name).build();
        itemEntity.setMapping(newMappingBuilder().withTarget(itemEntity).build());

        final TransferObjectType transferItem = newTransferObjectTypeBuilder()
                .withName("TransferItem").withMappedEntity(itemEntity)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(name).build())
                .build();

        final EntityType holderEntity = newEntityTypeBuilder().withName("Holder").build();
        holderEntity.setMapping(newMappingBuilder().withTarget(holderEntity).build());

        final TransferObjectType holder = newTransferObjectTypeBuilder()
                .withName("TransientHolder").withMappedEntity(holderEntity)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("derivedItems").withTarget(transferItem)
                        .withLower(0).withUpper(-1).withRelationKind(AGGREGATION)
                        .withMemberType(TRANSIENT)
                        .withRangeType(RangeType.DERIVED)
                        .withRangeExpression("M::Item!filter(i | i.name!like(\"A%\"))").build())
                .build();

        final var actor = newActorTypeBuilder().withName("Actor").withAccesses(
                accessPoint("items", transferItem), accessPoint("holders", holder)).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, itemEntity, transferItem, holderEntity, holder, actor).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass holderType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransientHolder").orElseThrow();
        final EReference derivedRef = resolveRef(holderType, "derivedItems");

        List<Payload> aItems = createItems(runtimeFixture, itemType, "A", 1, 5);
        createItems(runtimeFixture, itemType, "B", 1, 5);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(derivedRef, null, null, true, true);
        assertThat(ids(runtimeFixture, range), equalTo(ids(runtimeFixture, aItems)));
    }

    // ── 15. Containment range (car/wheel model) ─────────────────────────────

    @Test
    public void testContainmentRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember produced = newDataMemberBuilder().withName("produced").withDataType(integerType)
                .withRequired(true).withMemberType(STORED).build();
        final EntityType wheel = newEntityTypeBuilder().withName("Wheel").withAttributes(produced).build();
        wheel.setMapping(newMappingBuilder().withTarget(wheel).build());

        final TransferObjectType transferWheel = newTransferObjectTypeBuilder()
                .withName("TransferWheel").withMappedEntity(wheel)
                .withAttributes(newDataMemberBuilder().withName("produced").withDataType(integerType)
                        .withMemberType(MAPPED).withBinding(produced).build())
                .build();

        final DataMember licensePlate = newDataMemberBuilder().withName("licensePlate").withDataType(stringType)
                .withRequired(true).withMemberType(STORED).build();
        final OneWayRelationMember wheels = newOneWayRelationMemberBuilder()
                .withName("wheels").withTarget(wheel).withLower(4).withUpper(5)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final OneWayRelationMember spareWheel = newOneWayRelationMemberBuilder()
                .withName("spareWheel").withTarget(wheel).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION)
                .withRangeType(RangeType.DERIVED).withRangeExpression("self.wheels").build();
        final EntityType car = newEntityTypeBuilder().withName("Car")
                .withAttributes(licensePlate).withRelations(wheels, spareWheel).build();
        car.setMapping(newMappingBuilder().withTarget(car).build());

        final TransferObjectType transferCar = newTransferObjectTypeBuilder()
                .withName("TransferCar").withMappedEntity(car)
                .withAttributes(newDataMemberBuilder().withName("licensePlate").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(licensePlate).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("wheels").withTarget(transferWheel)
                                .withLower(4).withUpper(5).withMemberType(MAPPED).withBinding(wheels)
                                .withRelationKind(COMPOSITION).build(),
                        newOneWayRelationMemberBuilder().withName("spareWheel").withTarget(transferWheel)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(spareWheel)
                                .withRelationKind(ASSOCIATION)
                                .withRangeType(RangeType.DERIVED).withRangeExpression("self.wheels").build())
                .build();

        final var actor = newActorTypeBuilder().withName("Actor").withAccesses(
                accessPoint("cars", transferCar)).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, wheel, car, transferWheel, transferCar, actor).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass carType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferCar").orElseThrow();
        final EReference spareRef = resolveRef(carType, "spareWheel");

        final Payload car1 = runtimeFixture.getDao().create(carType, map(
                "licensePlate", "ABC-123",
                "wheels", List.of(
                        map("produced", 2018), map("produced", 2019),
                        map("produced", 2020), map("produced", 2021))), null);

        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(spareRef, car1, null, true, false);
        assertThat(range.stream().map(w -> w.get("produced")).collect(Collectors.toSet()),
                equalTo(Set.of(2018, 2019, 2020, 2021)));
    }

    // ── 16. Two-way relation expression range ────────────────────────────────

    @Test
    public void testTwoWayRelationExpressionRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember planetName = newDataMemberBuilder().withName("name").withDataType(stringType)
                .withRequired(true).withMemberType(STORED).build();
        final EntityType planet = newEntityTypeBuilder().withName("Planet").withAttributes(planetName).build();
        planet.setMapping(newMappingBuilder().withTarget(planet).build());

        final DataMember creatureName = newDataMemberBuilder().withName("name").withDataType(stringType)
                .withRequired(true).withMemberType(STORED).build();
        final EntityType creature = newEntityTypeBuilder().withName("Creature").withAttributes(creatureName).build();
        creature.setMapping(newMappingBuilder().withTarget(creature).build());

        final TwoWayRelationMember toPlanet = TwoWayRelationMemberBuilder.create()
                .withName("planet").withTarget(planet).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final TwoWayRelationMember toCreatures = TwoWayRelationMemberBuilder.create()
                .withName("creatures").withTarget(creature).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        toPlanet.setPartner(toCreatures);
        toCreatures.setPartner(toPlanet);
        creature.getRelations().add(toPlanet);
        planet.getRelations().add(toCreatures);

        // Visitors: creatures without a planet
        final OneWayRelationMember visitors = newOneWayRelationMemberBuilder()
                .withName("visitors").withTarget(creature).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION)
                .withRangeType(RangeType.DERIVED)
                .withRangeExpression("M::Creature!filter(c | c.planet!isUndefined())").build();
        planet.getRelations().add(visitors);

        // Transfer types
        final TransferObjectType transferPlanet = newTransferObjectTypeBuilder()
                .withName("TransferPlanet").withMappedEntity(planet)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(planetName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("creatures").withTarget(creature)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(toCreatures)
                                .withRelationKind(ASSOCIATION).build(),
                        newOneWayRelationMemberBuilder().withName("visitors").withTarget(creature)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(visitors)
                                .withRelationKind(ASSOCIATION)
                                .withRangeType(RangeType.DERIVED)
                                .withRangeExpression("M::Creature!filter(c | c.planet!isUndefined())").build())
                .build();

        final var actor = newActorTypeBuilder().withName("Actor").withAccesses(
                accessPoint("planets", transferPlanet)).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, planet, creature, transferPlanet, actor).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass creatureType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Creature").orElseThrow();
        final EClass planetType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferPlanet").orElseThrow();
        final EReference creaturesRef = resolveRef(planetType, "creatures");
        final EReference visitorsRef = resolveRef(planetType, "visitors");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload venus = runtimeFixture.getDao().create(planetType, map("name", "Venus"), null);
        final UUID venusId = venus.getAs(UUID.class, idName);

        final Payload alien = runtimeFixture.getDao().create(creatureType, map("name", "Alien"), null);
        final Payload visitor = runtimeFixture.getDao().create(creatureType, map("name", "Visitor"), null);

        // Add alien to Venus
        runtimeFixture.getDao().addReferences(creaturesRef, venusId,
                List.of(alien.getAs(UUID.class, idName)));

        // Range of visitors should be creatures without a planet (= Visitor)
        Collection<Payload> rangeOfVisitors = runtimeFixture.getDao().getRangeOf(visitorsRef, venus, null, true, false);
        assertThat(rangeOfVisitors.stream().map(w -> w.get("name")).collect(Collectors.toSet()),
                equalTo(Set.of("Visitor")));
    }

    // ── 17. Fruit inheritance range ──────────────────────────────────────────

    @Test
    public void testRangeOnInheritanceModel(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember variety = newDataMemberBuilder().withName("variety").withDataType(stringType)
                .withRequired(true).withMemberType(STORED).build();
        final EntityType fruit = newEntityTypeBuilder().withName("Fruit").withAbstract_(true)
                .withAttributes(variety).build();
        fruit.setMapping(newMappingBuilder().withTarget(fruit).build());

        final EntityType apple = newEntityTypeBuilder().withName("Apple")
                .withGeneralizations(newGeneralizationBuilder().withTarget(fruit).build()).build();
        apple.setMapping(newMappingBuilder().withTarget(apple).build());

        final EntityType pear = newEntityTypeBuilder().withName("Pear")
                .withGeneralizations(newGeneralizationBuilder().withTarget(fruit).build()).build();
        pear.setMapping(newMappingBuilder().withTarget(pear).build());

        final EntityType basketEntity = newEntityTypeBuilder().withName("BasketEntity").build();
        basketEntity.setMapping(newMappingBuilder().withTarget(basketEntity).build());

        final OneWayRelationMember breakfast = newOneWayRelationMemberBuilder()
                .withName("breakfast").withTarget(fruit).withLower(0).withUpper(1)
                .withRelationKind(AGGREGATION).withMemberType(STORED)
                .withRangeType(RangeType.DERIVED).withRangeExpression("M::Apple").build();
        basketEntity.getRelations().add(breakfast);

        final TransferObjectType transferBasket = newTransferObjectTypeBuilder()
                .withName("TransferBasket").withMappedEntity(basketEntity)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("breakfast").withTarget(fruit).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(breakfast).withRelationKind(AGGREGATION)
                        .withRangeType(RangeType.DERIVED).withRangeExpression("M::Apple").build())
                .build();

        final var actor = newActorTypeBuilder().withName("Actor").withAccesses(
                accessPoint("baskets", transferBasket)).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, fruit, apple, pear, basketEntity, transferBasket, actor).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass appleType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Apple").orElseThrow();
        final EClass pearType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Pear").orElseThrow();
        final EClass basketType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferBasket").orElseThrow();
        final EReference breakfastRef = resolveRef(basketType, "breakfast");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload gala = runtimeFixture.getDao().create(appleType, map("variety", "GALA"), null);
        final Payload pinkLady = runtimeFixture.getDao().create(appleType, map("variety", "PINK_LADY"), null);
        runtimeFixture.getDao().create(pearType, map("variety", "WILLIAMS"), null);

        // Range should include only apples
        Collection<Payload> range = runtimeFixture.getDao().getRangeOf(breakfastRef, null,
                DAO.QueryCustomizer.builder().withoutFeatures(true).build(), true, true);
        Set<UUID> rangeIds = ids(runtimeFixture, range);
        assertThat(rangeIds, equalTo(Set.of(
                gala.getAs(UUID.class, idName), pinkLady.getAs(UUID.class, idName))));
    }
}
