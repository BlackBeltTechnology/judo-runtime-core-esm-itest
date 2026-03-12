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
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MappedTransferCompositionAssociationTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testCompositionWithAssociationOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Category entity (standalone, referenced via association)
        final DataMember categoryName = newDataMemberBuilder().withName("categoryName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType category = newEntityTypeBuilder().withName("Category").withAttributes(categoryName).build();
        category.setMapping(newMappingBuilder().withTarget(category).build());

        // LineItem entity (owned via composition, has association to category)
        final DataMember itemName = newDataMemberBuilder().withName("itemName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember qty = newDataMemberBuilder().withName("qty").withDataType(integerType).withMemberType(STORED).build();
        final OneWayRelationMember itemCategory = newOneWayRelationMemberBuilder()
                .withName("category")
                .withTarget(category)
                .withLower(0).withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final EntityType lineItem = newEntityTypeBuilder()
                .withName("LineItem")
                .withAttributes(itemName, qty)
                .withRelations(itemCategory)
                .build();
        lineItem.setMapping(newMappingBuilder().withTarget(lineItem).build());

        // Invoice entity with COMPOSITION of line items
        final DataMember invoiceNum = newDataMemberBuilder().withName("invoiceNum").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember lineItems = newOneWayRelationMemberBuilder()
                .withName("lineItems")
                .withTarget(lineItem)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType invoice = newEntityTypeBuilder()
                .withName("Invoice")
                .withAttributes(invoiceNum)
                .withRelations(lineItems)
                .build();
        invoice.setMapping(newMappingBuilder().withTarget(invoice).build());

        // Transfer maps composition + inner association
        final TransferObjectType invoiceTransfer = newTransferObjectTypeBuilder()
                .withName("InvoiceTransfer")
                .withMappedEntity(invoice)
                .withAttributes(
                        newDataMemberBuilder().withName("invoiceNum").withDataType(stringType).withMemberType(MAPPED).withBinding(invoiceNum).build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("lineItems").withTarget(lineItem)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(lineItems).withRelationKind(COMPOSITION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, category, lineItem, invoice, invoiceTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass categoryDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Category").orElseThrow();
        final EClass lineItemDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".LineItem").orElseThrow();
        final EClass invoiceTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".InvoiceTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create categories
        final Payload cat1 = runtimeFixture.getDao().create(categoryDtoType, map("categoryName", "Electronics"), null);
        final Payload cat2 = runtimeFixture.getDao().create(categoryDtoType, map("categoryName", "Books"), null);

        // Create invoice with line items (inline composition)
        final Payload invoicePayload = runtimeFixture.getDao().create(invoiceTransferType, map(
                "invoiceNum", "INV-001",
                "lineItems", List.of(
                        map("itemName", "Laptop", "qty", 1),
                        map("itemName", "Novel", "qty", 3)
                )
        ), null);
        final UUID invoiceId = invoicePayload.getAs(UUID.class, idName);

        // Navigate to line items
        final EReference lineItemsRef = invoiceTransferType.getEAllReferences().stream()
                .filter(r -> "lineItems".equals(r.getName())).findFirst().orElseThrow();
        final List<Payload> items = runtimeFixture.getDao().getNavigationResultAt(invoiceId, lineItemsRef);
        assertThat(items.size(), equalTo(2));

        // Set association on line items (category)
        final EReference categoryRef = lineItemDtoType.getEAllReferences().stream()
                .filter(r -> "category".equals(r.getName())).findFirst().orElseThrow();

        final Payload laptop = items.stream().filter(i -> "Laptop".equals(i.getAs(String.class, "itemName"))).findFirst().orElseThrow();
        final Payload novel = items.stream().filter(i -> "Novel".equals(i.getAs(String.class, "itemName"))).findFirst().orElseThrow();

        runtimeFixture.getDao().setReference(categoryRef, laptop.getAs(UUID.class, idName),
                Collections.singletonList(cat1.getAs(UUID.class, idName)));
        runtimeFixture.getDao().setReference(categoryRef, novel.getAs(UUID.class, idName),
                Collections.singletonList(cat2.getAs(UUID.class, idName)));

        // Verify category associations on line items
        final List<Payload> laptopCategory = runtimeFixture.getDao().getNavigationResultAt(
                laptop.getAs(UUID.class, idName), categoryRef);
        assertThat(laptopCategory.size(), equalTo(1));
        assertThat(laptopCategory.get(0).getAs(String.class, "categoryName"), equalTo("Electronics"));
    }

    // ── Shared model for composition tests ────────────────────────────────────

    private EReference resolveRef(EClass eClass, String name) {
        return eClass.getEAllReferences().stream()
                .filter(r -> name.equals(r.getName())).findFirst().orElseThrow();
    }

    private Model buildCompositionModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Child entity
        final DataMember childName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType child = newEntityTypeBuilder().withName("Child").withAttributes(childName).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        // Parent with single (0..1) and multi (0..*) composition to Child
        final DataMember parentName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember singleChild = newOneWayRelationMemberBuilder()
                .withName("singleChild").withTarget(child).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final OneWayRelationMember multiChild = newOneWayRelationMemberBuilder()
                .withName("multiChild").withTarget(child).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parent = newEntityTypeBuilder().withName("Parent")
                .withAttributes(parentName).withRelations(singleChild, multiChild).build();
        parent.setMapping(newMappingBuilder().withTarget(parent).build());

        // Transfers
        final TransferObjectType transferChild = newTransferObjectTypeBuilder()
                .withName("TransferChild").withMappedEntity(child)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(childName).build())
                .build();
        final TransferObjectType transferParent = newTransferObjectTypeBuilder()
                .withName("TransferParent").withMappedEntity(parent)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(parentName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("singleChild").withTarget(transferChild)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(singleChild).withRelationKind(COMPOSITION).build(),
                        newOneWayRelationMemberBuilder().withName("multiChild").withTarget(transferChild)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(multiChild).withRelationKind(COMPOSITION).build())
                .build();

        // RequiredChild entity
        final DataMember reqChildName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType reqChild = newEntityTypeBuilder().withName("ReqChild").withAttributes(reqChildName).build();
        reqChild.setMapping(newMappingBuilder().withTarget(reqChild).build());

        // RequiredParent with required (1..1) composition
        final DataMember reqParentName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember requiredChild = newOneWayRelationMemberBuilder()
                .withName("requiredChild").withTarget(reqChild).withLower(1).withUpper(1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType reqParent = newEntityTypeBuilder().withName("ReqParent")
                .withAttributes(reqParentName).withRelations(requiredChild).build();
        reqParent.setMapping(newMappingBuilder().withTarget(reqParent).build());

        final TransferObjectType transferReqChild = newTransferObjectTypeBuilder()
                .withName("TransferReqChild").withMappedEntity(reqChild)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(reqChildName).build())
                .build();
        final TransferObjectType transferReqParent = newTransferObjectTypeBuilder()
                .withName("TransferReqParent").withMappedEntity(reqParent)
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(reqParentName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("requiredChild").withTarget(transferReqChild)
                                .withLower(1).withUpper(1).withMemberType(MAPPED).withBinding(requiredChild).withRelationKind(COMPOSITION).build())
                .build();

        return newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, child, parent, transferChild, transferParent,
                        reqChild, reqParent, transferReqChild, transferReqParent)
                .build();
    }

    // ── 1. Single composition on transfer ─────────────────────────────────────

    @Test
    public void testSingleCompositionAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EReference singleRef = resolveRef(parentType, "singleChild");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create parent with single child inline
        Payload p = runtimeFixture.getDao().create(parentType,
                map("name", "P1", "singleChild", map("name", "C1")), null);
        UUID pId = p.getAs(UUID.class, idName);

        // Verify child exists
        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(pId, singleRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("C1"));

        // Delete the child
        UUID childId = nav.get(0).getAs(UUID.class, idName);
        runtimeFixture.getDao().deleteNavigationInstanceAt(pId, singleRef, map(idName, childId));

        // Verify child is gone
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(pId, singleRef).isEmpty());

        // Parent still exists
        assertTrue(runtimeFixture.getDao().getByIdentifier(parentType, pId).isPresent());
    }

    // ── 2. Multi composition collection on transfer ───────────────────────────

    @Test
    public void testMultiCompositionAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EReference multiRef = resolveRef(parentType, "multiChild");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create parent with 3 children
        Payload p = runtimeFixture.getDao().create(parentType, map(
                "name", "P1",
                "multiChild", List.of(
                        map("name", "C1"),
                        map("name", "C2"),
                        map("name", "C3"))), null);
        UUID pId = p.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getNavigationResultAt(pId, multiRef).size(), equalTo(3));

        // Delete one
        List<Payload> kids = runtimeFixture.getDao().getNavigationResultAt(pId, multiRef);
        Payload c3 = kids.stream().filter(k -> "C3".equals(k.getAs(String.class, "name"))).findFirst().orElseThrow();
        runtimeFixture.getDao().deleteNavigationInstanceAt(pId, multiRef, map(idName, c3.getAs(UUID.class, idName)));

        assertThat(runtimeFixture.getDao().getNavigationResultAt(pId, multiRef).size(), equalTo(2));

        // Add new child
        runtimeFixture.getDao().createNavigationInstanceAt(pId, multiRef, map("name", "C4"), null);
        assertThat(runtimeFixture.getDao().getNavigationResultAt(pId, multiRef).size(), equalTo(3));
    }

    // ── 3. Required composition on transfer ───────────────────────────────────

    @Test
    public void testRequiredCompositionAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass reqParentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferReqParent").orElseThrow();
        final EReference reqChildRef = resolveRef(reqParentType, "requiredChild");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create with required child
        Payload p = runtimeFixture.getDao().create(reqParentType,
                map("name", "RP1", "requiredChild", map("name", "RC1")), null);
        UUID pId = p.getAs(UUID.class, idName);

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(pId, reqChildRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("RC1"));

        // Create without required should fail
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(reqParentType, map("name", "RP2"), null));
    }
}
