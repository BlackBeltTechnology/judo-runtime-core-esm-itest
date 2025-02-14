package hu.blackbelt.judo.runtime.core.dao.rdbms.script;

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
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.psm.PsmTestModelBuilder.Cardinality.cardinality;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class ReturnedUnmappedTOTest {

    private static final String DTO = "demo._default_transferobjecttypes.entities.";
    public static final String OUTPUT = "output";
    public static final String ID_KEY = "__identifier";

    public static Payload run(JudoRuntimeFixture fixture, String operationName, Payload exchange) {
        Function<Payload, Payload> operationImplementation =
                operationName != null ? fixture.getOperationImplementations().get(operationName) :
                        fixture.getOperationImplementations().values().iterator().next();
        Payload result;
        try {
            result = operationImplementation.apply(exchange);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return result;
    }

    public static Payload run(JudoRuntimeFixture fixture) {
        return run(fixture, null, null);
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        if (runtimeFixture.isInitialized()) {
            runtimeFixture.dropDatabase();
        }
    }


    @Test
    public void test(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder builder = new PsmTestModelBuilder();

        builder.addEntity("Target")
                .withAttribute("String", "name");

        builder.addUnmappedTransferObject("Tester")
                .withStaticNavigation("Target", "t", "demo::entities::Target", cardinality(0, -1));

        builder.addUnboundOperation("operation")
                .withBody("var demo::services::Tester t = new demo::services::Tester()\n" +
                          "var demo::entities::Target t1 = new demo::entities::Target(name = 't1')\n" +
                          "var demo::entities::Target t2 = new demo::entities::Target(name = 't2')\n" +
                          "return t")
                .withOutput("Tester", cardinality(1, 1));

        runtimeFixture.init(builder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass targetEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO + "Target").orElseThrow();

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();

        testData(targetEClass, dao, run(runtimeFixture, "operation", Payload.empty()).getAsPayload(OUTPUT), 2);

        dao.create(targetEClass, Payload.map("name", "target"), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        dao.create(targetEClass, Payload.map("name", "target1"), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        testData(targetEClass, dao, run(runtimeFixture, "operation", Payload.empty()).getAsPayload(OUTPUT), 6);
    }

    private void testData(EClass targetEClass, DAO<java.io.Serializable> dao, Payload result, int size) {
        Set<UUID> targetSet = dao.getAllOf(targetEClass).stream()
                .map(p -> p.getAs(UUID.class, ID_KEY))
                .collect(Collectors.toSet());
        assertThat(targetSet.size(), equalTo(size));
        Set<UUID> resultIDSet = result.getAsCollectionPayload("t").stream()
                .map(p -> p.getAs(UUID.class, ID_KEY))
                .collect(Collectors.toSet());
        assertThat(resultIDSet, equalTo(targetSet));
    }
}
