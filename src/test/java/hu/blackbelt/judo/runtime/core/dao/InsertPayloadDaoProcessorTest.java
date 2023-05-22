package hu.blackbelt.judo.runtime.core.dao;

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
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.asm.runtime.AsmModel;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.psm.runtime.PsmModel;
import hu.blackbelt.judo.runtime.core.UUIDIdentifierProvider;
import hu.blackbelt.judo.runtime.core.dao.core.collectors.EmptyMapIntstanceCollector;
import hu.blackbelt.judo.runtime.core.dao.core.processors.InsertPayloadDaoProcessor;
import hu.blackbelt.judo.runtime.core.dao.core.statements.InsertStatement;
import hu.blackbelt.judo.runtime.core.dao.core.statements.Statement;
import hu.blackbelt.judo.runtime.core.dao.core.values.Metadata;
import hu.blackbelt.judo.runtime.core.query.QueryFactory;
import hu.blackbelt.judo.tatami.core.workflow.work.WorkReport;
import hu.blackbelt.judo.tatami.core.workflow.work.WorkStatus;
import hu.blackbelt.judo.tatami.workflow.DefaultWorkflowSetupParameters;
import hu.blackbelt.judo.tatami.workflow.PsmDefaultWorkflow;
import hu.blackbelt.mapper.impl.DefaultCoercer;
import hu.blackbelt.model.northwind.Demo;
import hu.blackbelt.structured.map.proxy.MapHolder;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import hu.blackbelt.judo.runtime.api.demo.services.categoryinfo.CategoryInfo;
import hu.blackbelt.judo.runtime.api.demo.services.orderinfo.OrderInfo;
import hu.blackbelt.judo.runtime.api.demo.services.orderitem.OrderItem;
import hu.blackbelt.judo.runtime.api.demo.services.productinfo.ProductInfo;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.asPayload;
import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.beans.HasPropertyWithValue.hasProperty;
import static org.hamcrest.collection.IsCollectionWithSize.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
@Disabled
public class InsertPayloadDaoProcessorTest {

    InsertPayloadDaoProcessor<UUID> insertPayloadProcessor;

    private AsmModel asmModel;
    private AsmUtils asmUtils;

    @BeforeEach
    public void setUp() throws Exception {
        final PsmModel psmModel = new Demo().fullDemo();

        final PsmDefaultWorkflow defaultWorkflow = new PsmDefaultWorkflow(
                    DefaultWorkflowSetupParameters.defaultWorkflowSetupParameters()
                        .psmModel(psmModel)
                        .ignoreAsm2Rdbms(true)
                        .ignoreAsm2jaxrsapi(true)
                        .ignoreAsm2Openapi(true)
                        .ignoreAsm2Keycloak(true)
                        .dialectList(Collections.singletonList("hsqldb")));
        final WorkReport workReport = defaultWorkflow.startDefaultWorkflow();
        assertEquals(WorkStatus.COMPLETED, workReport.getStatus());

        asmModel = defaultWorkflow.getTransformationContext().getByClass(AsmModel.class).get();

        asmUtils = new AsmUtils(asmModel.getResourceSet());

        insertPayloadProcessor = new InsertPayloadDaoProcessor<UUID>(asmModel.getResourceSet(),
                new UUIDIdentifierProvider(),
                new QueryFactory(asmModel.getResourceSet(), new ResourceSetImpl(), new DefaultCoercer()),
                new EmptyMapIntstanceCollector<UUID>(),
                (clazz) -> Payload.empty(),
                Metadata.<UUID>buildMetadata()
                        .timestamp(LocalDateTime.now())
                        .build());
    }

    @Test
    public void testOK() {

        Optional<EClass> orderInfoClass = asmUtils.getClassByFQName("demo.services.OrderInfo");

        OrderInfo orderInfo = OrderInfo.builder()
                .withItems(ImmutableList.of(
                        OrderItem.builder()
                                .withProduct(ProductInfo.builder()
                                        //.identifier(UUID.randomUUID())
                                        .withProductName("Product")
                                        .withUnitPrice(Double.valueOf(10.0))
                                        .withCategory(CategoryInfo.builder().withCategoryName("ddd").build())
                                        .build())
                                .withUnitPrice(Double.valueOf(12.0))
                                .withQuantity(11)
                                .withDiscount(Double.valueOf(0))
                                .build()
                        )
                )
                .withOrderDate(LocalDateTime.now())
                .build();

        Collection<Statement<UUID>> statements = insertPayloadProcessor.insert(orderInfoClass.get(), asPayload(((MapHolder) orderInfo).toMap()), true);

        assertThat("Statements must not be empty", statements, hasSize(7));

        assertThat("", statements,
                hasItems(
                        allOf(
                                instanceOf(InsertStatement.class),
                                hasProperty("instance",
                                        hasProperty("type",
                                                hasProperty("name", equalTo("Order"))))
                        ),
                        allOf(
                                instanceOf(InsertStatement.class),
                                hasProperty("instance",
                                        hasProperty("type",
                                                hasProperty("name", equalTo("OrderDetail"))))
                        ),
                        allOf(
                                instanceOf(InsertStatement.class),
                                hasProperty("instance",
                                        hasProperty("type",
                                                hasProperty("name", equalTo("Category"))))
                        ),
                        allOf(
                                instanceOf(InsertStatement.class),
                                hasProperty("instance",
                                        hasProperty("type",
                                                hasProperty("name", equalTo("Product"))))
                        )
                )
        );

    }
}
