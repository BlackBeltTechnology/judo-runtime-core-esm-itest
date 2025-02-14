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
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TwoWayRelationMember;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.empty;
import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class AggregatedFilterTest {
    public static final String MODEL_NAME = "AggregatedFilterTest";

    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected Model getEsmModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(16).withScale(0).build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();

        final EntityType orderDetail = newEntityTypeBuilder()
                .withName("OrderDetail")
                .withAttributes(newDataMemberBuilder()
                        .withName("product")
                        .withMemberType(MemberType.STORED)
                        .withDataType(stringType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("quantity")
                        .withMemberType(MemberType.STORED)
                        .withDataType(integerType)
                        .build())
                .build();
        useEntityType(orderDetail).withMapping(newMappingBuilder().withTarget(orderDetail).build()).build();

        final TwoWayRelationMember customerOfOrder = newTwoWayRelationMemberBuilder()
                .withName("customer")
                .withMemberType(MemberType.STORED)
                .withLower(0).withUpper(1)
                .withRelationKind(RelationKind.ASSOCIATION)
                .build();
        final EntityType order = newEntityTypeBuilder()
                .withName("Order")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("items")
                        .withMemberType(MemberType.STORED)
                        .withTarget(orderDetail)
                        .withRelationKind(RelationKind.COMPOSITION)
                        .withLower(1).withUpper(-1)
                        .build())
                .withRelations(customerOfOrder)
                .build();
        useEntityType(order).withMapping(newMappingBuilder().withTarget(order).build()).build();

        final TwoWayRelationMember ordersOfCustomer = newTwoWayRelationMemberBuilder()
                .withName("orders")
                .withMemberType(MemberType.STORED)
                .withTarget(order)
                .withLower(0).withUpper(-1)
                .withRelationKind(RelationKind.AGGREGATION)
                .withPartner(customerOfOrder)
                .build();
        final EntityType customer = newEntityTypeBuilder()
                .withName("Customer")
                .withRelations(ordersOfCustomer)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("ordersWithMultipleItems")
                        .withMemberType(MemberType.DERIVED)
                        .withTarget(order)
                        .withLower(0).withUpper(-1)
                        .withGetterExpression("self.orders!filter(o | o.items!count() > 1)")
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        useEntityType(customer).withMapping(newMappingBuilder().withTarget(customer).build()).build();
        useTwoWayRelationMember(customerOfOrder)
                .withPartner(ordersOfCustomer)
                .withTarget(customer)
                .build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType,
                customer, order, orderDetail
        ));
        return model;
    }

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testAggregatedFilter(JudoRuntimeFixture runtimeFixture) {
        final EClass customerType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Customer").orElseThrow();
        final EClass orderType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Order").orElseThrow();

        final EReference ordersOfCustomer = customerType.getEAllReferences().stream().filter(r -> "orders".equals(r.getName())).findAny().orElseThrow();
        final EReference ordersWithMultipleItemsOfCustomer = customerType.getEAllReferences().stream().filter(r -> "ordersWithMultipleItems".equals(r.getName())).findAny().orElseThrow();

        final Payload customer = runtimeFixture.getDao().create(customerType, empty(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final UUID customerId = customer.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        final Payload order1 = runtimeFixture.getDao().create(orderType, map(
                "items", Arrays.asList(map(
                        "product", "P1",
                        "quantity", 2
                ), map(
                        "product", "P2",
                        "quantity", 3
                ))
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final UUID order1Id = order1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        final Payload order2 = runtimeFixture.getDao().create(orderType, map(
                "items", Arrays.asList(map(
                        "product", "P3",
                        "quantity", 5
                ))
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());
        final UUID order2Id = order2.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        runtimeFixture.getDao().addReferences(ordersOfCustomer, customerId, Arrays.asList(order1Id, order2Id));

        log.debug("Running query...");

        final List<Payload> result = runtimeFixture.getDao().getNavigationResultAt(customerId, ordersWithMultipleItemsOfCustomer);

        log.debug("Result: {}", result);

        assertEquals(1, result.size());
    }
}
