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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.function.Function;
import java.util.stream.Stream;

import static hu.blackbelt.judo.meta.psm.PsmTestModelBuilder.Cardinality.cardinality;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class EscapedCharactersTest {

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

    private static Stream<String> testEscapeCharacterSource() {
        return Stream.of("\\b", "\\t", "\\n", "\\f", "\\r", "\\\"", "\\'", "\\\\");
    }

    @ParameterizedTest
    @MethodSource("testEscapeCharacterSource")
    public void testEscapeCharacter(String string, JudoRuntimeFixture fixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder builder = new PsmTestModelBuilder();

        builder.addEntity("Tester")
                .withAttribute("String", "s");
        builder.addUnboundOperation("init")
                .withBody(String.format("return new demo::entities::Tester(s = \"%s\")", string))
                .withOutput("Tester", cardinality(1, 1));

        fixture.init(builder.build(), datasourceFixture);
        assertTrue(fixture.isInitialized(), "DAO initialized");
        run(fixture, "init", Payload.empty());
    }
}
