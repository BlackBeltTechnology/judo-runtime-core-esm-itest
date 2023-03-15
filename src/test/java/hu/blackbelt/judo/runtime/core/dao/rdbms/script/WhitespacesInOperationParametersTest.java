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

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;
import java.util.function.Function;

import static hu.blackbelt.judo.meta.psm.PsmTestModelBuilder.Cardinality.cardinality;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class WhitespacesInOperationParametersTest {

    public static final String OUTPUT = "output";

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

        builder.addEntity("Tester")
               .withAttribute("String", "name");

        builder.addBoundOperation("Tester", "operation")
               .withInput("Tester", "input", cardinality(1, 1))
               .withBody("return mutable input")
               .withOutput("Tester", cardinality(1, 1));

        Map<String, String> operationDescriptors = Map.of(
                "btb", "(t)",
                "btsb", "(t )",
                "bstb", "( t)",
                "btssb", "(t  )",
                "bstsb", "( t )",
                "bsstb", "(  t)"
        );
        operationDescriptors.forEach((operationName, operationParameter) -> {
            String operationBody = "var demo::entities::Tester t = new demo::entities::Tester(name = 't')\n" +
                                   "return t.operation" + operationParameter;
            builder.addUnboundOperation(operationName)
                   .withBody(operationBody)
                   .withOutput("Tester", cardinality(1, 1));
            log.debug(String.format("Testing operation:\n%s", operationBody));
        });

        runtimeFixture.init(builder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        operationDescriptors.forEach((operationName, operationParameter) -> {
            Payload operationResult = run(runtimeFixture, operationName, Payload.empty());
            assertNotNull(operationResult);
            Payload output = operationResult.getAsPayload(OUTPUT);
            assertNotNull(output);
            assertEquals("t", output.getAs(String.class, "name"));
        });

    }
}
