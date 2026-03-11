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
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.meta.esm.type.DateType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import hu.blackbelt.judo.dao.api.DAO;
import java.time.LocalDate;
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
public class SalesModelTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testSalesDomainModel(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // OrderLine entity
        final DataMember productName = newDataMemberBuilder().withName("productName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember quantity = newDataMemberBuilder().withName("quantity").withDataType(integerType).withMemberType(STORED).build();
        final DataMember unitPrice = newDataMemberBuilder().withName("unitPrice").withDataType(integerType).withMemberType(STORED).build();
        final DataMember lineTotal = newDataMemberBuilder().withName("lineTotal").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.quantity * self.unitPrice").build();
        final EntityType orderLine = newEntityTypeBuilder().withName("OrderLine")
                .withAttributes(productName, quantity, unitPrice, lineTotal).build();
        orderLine.setMapping(newMappingBuilder().withTarget(orderLine).build());

        // Order entity with COMPOSITION lines
        final DataMember orderNumber = newDataMemberBuilder().withName("orderNumber").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember lines = newOneWayRelationMemberBuilder()
                .withName("lines")
                .withTarget(orderLine)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType order = newEntityTypeBuilder()
                .withName("SalesOrder")
                .withAttributes(orderNumber)
                .withRelations(lines)
                .build();
        order.setMapping(newMappingBuilder().withTarget(order).build());

        // Transfer with derived totals
        final TransferObjectType orderTransfer = newTransferObjectTypeBuilder()
                .withName("OrderTransfer")
                .withMappedEntity(order)
                .withAttributes(
                        newDataMemberBuilder().withName("orderNumber").withDataType(stringType).withMemberType(MAPPED).withBinding(orderNumber).build(),
                        newDataMemberBuilder().withName("lineCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.lines!count()").build(),
                        newDataMemberBuilder().withName("totalQuantity").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.lines!sum(l | l.quantity)").build(),
                        newDataMemberBuilder().withName("grandTotal").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.lines!sum(l | l.quantity * l.unitPrice)").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("lines").withTarget(orderLine)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(lines).withRelationKind(COMPOSITION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, orderLine, order, orderTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass orderTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".OrderTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(orderTransferType, map(
                "orderNumber", "ORD-001",
                "lines", List.of(
                        map("productName", "Widget", "quantity", 3, "unitPrice", 10),
                        map("productName", "Gadget", "quantity", 2, "unitPrice", 25),
                        map("productName", "Bolt", "quantity", 100, "unitPrice", 1)
                )
        ), null);

        final Payload read = runtimeFixture.getDao().getByIdentifier(orderTransferType,
                created.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(String.class, "orderNumber"), equalTo("ORD-001"));
        assertThat(read.getAs(Integer.class, "lineCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "totalQuantity"), equalTo(105));
        assertThat(read.getAs(Integer.class, "grandTotal"), equalTo(180)); // 30 + 50 + 100
    }

    @Test
    public void testDefaultValueOnCreation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Lead entity with default value on "value" field
        final DataMember leadName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember leadValue = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED)
                .withDefaultExpression("100000").build();
        final EntityType lead = newEntityTypeBuilder().withName("Lead").withAttributes(leadName, leadValue).build();
        lead.setMapping(newMappingBuilder().withTarget(lead).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("LeadTransfer").withMappedEntity(lead)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(leadName).build(),
                        newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(MAPPED).withBinding(leadValue).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, lead, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".LeadTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create without specifying value — should get default 100000
        Payload created = runtimeFixture.getDao().create(transferType, map("name", "New Lead"), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(Integer.class, "value"), equalTo(100000));
    }

    @Test
    public void testCrossEntityAssociationInSalesModel(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();

        // Contract entity
        final DataMember contractDate = newDataMemberBuilder().withName("creationDate").withDataType(dateType).withMemberType(STORED).build();
        final EntityType contract = newEntityTypeBuilder().withName("Contract").withAttributes(contractDate).build();
        contract.setMapping(newMappingBuilder().withTarget(contract).build());

        // SalesPerson with contracts association
        final DataMember spName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember contracts = newOneWayRelationMemberBuilder()
                .withName("contracts").withTarget(contract).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType salesPerson = newEntityTypeBuilder().withName("SalesPerson")
                .withAttributes(spName).withRelations(contracts).build();
        salesPerson.setMapping(newMappingBuilder().withTarget(salesPerson).build());

        final TransferObjectType spTransfer = newTransferObjectTypeBuilder()
                .withName("SpTransfer").withMappedEntity(salesPerson)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(spName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("contracts").withTarget(contract)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(contracts)
                                .withRelationKind(ASSOCIATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, dateType, contract, salesPerson, spTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass contractType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + "._default_transferobjecttypes.Contract").orElseThrow();
        final EClass spType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SpTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create contract
        Payload c = runtimeFixture.getDao().create(contractType, map("creationDate", LocalDate.of(2022, 7, 21)), null);

        // Create sales person and associate contract
        Payload sp = runtimeFixture.getDao().create(spType, map("name", "Alice"), null);
        var contractsRef = spType.getEAllReferences().stream()
                .filter(r -> "contracts".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().addReferences(contractsRef, sp.getAs(UUID.class, idName),
                List.of(c.getAs(UUID.class, idName)));

        // Verify navigation
        var navResult = runtimeFixture.getDao().getNavigationResultAt(sp.getAs(UUID.class, idName), contractsRef);
        assertThat(navResult.size(), equalTo(1));
        assertThat(navResult.get(0).getAs(LocalDate.class, "creationDate"), equalTo(LocalDate.of(2022, 7, 21)));
    }

    @Test
    public void testDerivedTotalsWithUpdate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Reuse the basic sales model
        final DataMember productName = newDataMemberBuilder().withName("productName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember qty = newDataMemberBuilder().withName("quantity").withDataType(integerType).withMemberType(STORED).build();
        final DataMember price = newDataMemberBuilder().withName("unitPrice").withDataType(integerType).withMemberType(STORED).build();
        final EntityType orderLine = newEntityTypeBuilder().withName("OrderLine")
                .withAttributes(productName, qty, price).build();
        orderLine.setMapping(newMappingBuilder().withTarget(orderLine).build());

        final DataMember orderNum = newDataMemberBuilder().withName("orderNumber").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember lines = newOneWayRelationMemberBuilder()
                .withName("lines").withTarget(orderLine).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType order = newEntityTypeBuilder().withName("SalesOrder")
                .withAttributes(orderNum).withRelations(lines).build();
        order.setMapping(newMappingBuilder().withTarget(order).build());

        final TransferObjectType orderTransfer = newTransferObjectTypeBuilder()
                .withName("OrderTransfer").withMappedEntity(order)
                .withAttributes(
                        newDataMemberBuilder().withName("orderNumber").withDataType(stringType).withMemberType(MAPPED).withBinding(orderNum).build(),
                        newDataMemberBuilder().withName("lineCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.lines!count()").build(),
                        newDataMemberBuilder().withName("grandTotal").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.lines!sum(l | l.quantity * l.unitPrice)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("lines").withTarget(orderLine)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(lines).withRelationKind(COMPOSITION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, orderLine, order, orderTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass orderType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".OrderTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create order with 2 lines
        Payload created = runtimeFixture.getDao().create(orderType, map(
                "orderNumber", "ORD-002",
                "lines", List.of(
                        map("productName", "A", "quantity", 2, "unitPrice", 10),
                        map("productName", "B", "quantity", 3, "unitPrice", 20))), null);
        UUID orderId = created.getAs(UUID.class, idName);

        Payload read = runtimeFixture.getDao().getByIdentifier(orderType, orderId).orElseThrow();
        assertThat(read.getAs(Integer.class, "lineCount"), equalTo(2));
        assertThat(read.getAs(Integer.class, "grandTotal"), equalTo(80)); // 20 + 60

        // Add a line via createNavigationInstanceAt
        var linesRef = orderType.getEAllReferences().stream()
                .filter(r -> "lines".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().createNavigationInstanceAt(orderId, linesRef,
                map("productName", "C", "quantity", 5, "unitPrice", 100), null);

        read = runtimeFixture.getDao().getByIdentifier(orderType, orderId).orElseThrow();
        assertThat(read.getAs(Integer.class, "lineCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "grandTotal"), equalTo(580)); // 20 + 60 + 500
    }

    @Test
    public void testNavigationOnStaticCollection(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();

        // ContractDetail entity
        final DataMember details = newDataMemberBuilder().withName("details").withDataType(stringType).withMemberType(STORED).build();
        final EntityType contractDetail = newEntityTypeBuilder().withName("ContractDetail").withAttributes(details).build();
        contractDetail.setMapping(newMappingBuilder().withTarget(contractDetail).build());

        // Contract entity with optional composition to ContractDetail
        final DataMember creationDate = newDataMemberBuilder().withName("creationDate").withDataType(dateType).withMemberType(STORED).build();
        final OneWayRelationMember detailRel = newOneWayRelationMemberBuilder()
                .withName("detail").withTarget(contractDetail).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType contract = newEntityTypeBuilder().withName("Contract")
                .withAttributes(creationDate).withRelations(detailRel).build();
        contract.setMapping(newMappingBuilder().withTarget(contract).build());

        // ContractsAggregator with derived static navigation relations
        // contracts <= Contract.all()  => MODEL_NAME + "::Contract"
        // contractDetails <= Contract.all().detail  => in ESM: derived relation navigating through static collection
        final OneWayRelationMember allContracts = newOneWayRelationMemberBuilder()
                .withName("contracts").withTarget(contract).withLower(0).withUpper(-1)
                .withMemberType(MemberType.DERIVED).withRelationKind(ASSOCIATION)
                .withGetterExpression(MODEL_NAME + "::Contract").build();
        final OneWayRelationMember allDetails = newOneWayRelationMemberBuilder()
                .withName("contractDetails").withTarget(contractDetail).withLower(0).withUpper(-1)
                .withMemberType(MemberType.DERIVED).withRelationKind(ASSOCIATION)
                .withGetterExpression(MODEL_NAME + "::Contract.detail").build();
        final EntityType aggregator = newEntityTypeBuilder().withName("ContractsAggregator")
                .withRelations(allContracts, allDetails).build();
        aggregator.setMapping(newMappingBuilder().withTarget(aggregator).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, dateType, contractDetail, contract, aggregator).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";
        final EClass contractType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Contract").orElseThrow();
        final EClass aggregatorType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ContractsAggregator").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create contract1 with detail
        Payload c1 = runtimeFixture.getDao().create(contractType, map(
                "creationDate", LocalDate.parse("2022-07-21"),
                "detail", map("details", "Hello")), null);
        // Create contract2 without detail
        Payload c2 = runtimeFixture.getDao().create(contractType, map(
                "creationDate", LocalDate.parse("2022-08-01")), null);

        // Create aggregator
        Payload agg = runtimeFixture.getDao().create(aggregatorType, map(), null);
        UUID aggId = agg.getAs(UUID.class, idName);

        // Navigate to contracts (static collection: all contracts)
        var contractsRef = aggregatorType.getEAllReferences().stream()
                .filter(r -> "contracts".equals(r.getName())).findFirst().orElseThrow();
        var contracts = runtimeFixture.getDao().getNavigationResultAt(aggId, contractsRef);
        assertThat(contracts.size(), equalTo(2));

        // Navigate to contractDetails (static collection navigation: all contracts' details)
        var detailsRef = aggregatorType.getEAllReferences().stream()
                .filter(r -> "contractDetails".equals(r.getName())).findFirst().orElseThrow();
        var contractDetails = runtimeFixture.getDao().getNavigationResultAt(aggId, detailsRef);
        assertThat(contractDetails.size(), equalTo(1));
    }

    @Test
    public void testErrorDefaultValue(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // SKIPPED: JSL error types (error MyExtendedError { field Integer code default:0; ... })
        // are not a concept in ESM. Error types are JSL-specific.
    }

    @Test
    public void testErrorInheritance(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // SKIPPED: JSL error types and error inheritance are not a concept in ESM.
    }

    @Test
    public void testImportedEntityType(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // ALREADY COVERED: testCrossEntityAssociationInSalesModel covers the same pattern
        // (SalesPerson with contracts association to Contract with creationDate).
        // JSL "imported entity type" is just cross-file reference, which doesn't exist in ESM
        // since all entities are in the same programmatic model.
    }

    @Test
    public void testQueryWithFilterOnDerivedTotal(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember productName = newDataMemberBuilder().withName("productName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember qty = newDataMemberBuilder().withName("quantity").withDataType(integerType).withMemberType(STORED).build();
        final DataMember price = newDataMemberBuilder().withName("unitPrice").withDataType(integerType).withMemberType(STORED).build();
        final EntityType orderLine = newEntityTypeBuilder().withName("OrderLine")
                .withAttributes(productName, qty, price).build();
        orderLine.setMapping(newMappingBuilder().withTarget(orderLine).build());

        final DataMember orderNum = newDataMemberBuilder().withName("orderNumber").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember lines = newOneWayRelationMemberBuilder()
                .withName("lines").withTarget(orderLine).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType order = newEntityTypeBuilder().withName("SalesOrder")
                .withAttributes(orderNum).withRelations(lines).build();
        order.setMapping(newMappingBuilder().withTarget(order).build());

        final TransferObjectType orderTransfer = newTransferObjectTypeBuilder()
                .withName("OrderTransfer").withMappedEntity(order)
                .withAttributes(
                        newDataMemberBuilder().withName("orderNumber").withDataType(stringType).withMemberType(MAPPED).withBinding(orderNum).build(),
                        newDataMemberBuilder().withName("grandTotal").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.lines!sum(l | l.quantity * l.unitPrice)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("lines").withTarget(orderLine)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(lines).withRelationKind(COMPOSITION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, orderLine, order, orderTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass orderType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".OrderTransfer").orElseThrow();

        // Create 3 orders with different totals
        runtimeFixture.getDao().create(orderType, map("orderNumber", "O1",
                "lines", List.of(map("productName", "A", "quantity", 1, "unitPrice", 50))), null);  // total=50
        runtimeFixture.getDao().create(orderType, map("orderNumber", "O2",
                "lines", List.of(map("productName", "B", "quantity", 2, "unitPrice", 100))), null); // total=200
        runtimeFixture.getDao().create(orderType, map("orderNumber", "O3",
                "lines", List.of(map("productName", "C", "quantity", 10, "unitPrice", 10))), null); // total=100

        // Filter by grandTotal > 100
        List<Payload> results = runtimeFixture.getDao().search(orderType,
                DAO.QueryCustomizer.builder().filter("this.grandTotal > 100").build());
        assertThat(results.size(), equalTo(1));
        assertThat(results.get(0).getAs(String.class, "orderNumber"), equalTo("O2"));

        // Filter by grandTotal >= 100
        results = runtimeFixture.getDao().search(orderType,
                DAO.QueryCustomizer.builder().filter("this.grandTotal >= 100").build());
        assertThat(results.size(), equalTo(2));
    }
}
