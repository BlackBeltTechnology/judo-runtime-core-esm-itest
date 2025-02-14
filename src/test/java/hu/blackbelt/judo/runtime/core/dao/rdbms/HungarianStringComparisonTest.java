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
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.text.*;
import java.util.*;
import java.util.stream.Stream;

import static hu.blackbelt.judo.dao.api.Payload.empty;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@TestInstance(PER_CLASS)
@EnabledIfSystemProperty(named = "dialect", matches = "postgresql")
public class HungarianStringComparisonTest {

    public static final String MODEL_NAME = "demo";

    public static final String DTO_PACKAGE = MODEL_NAME + "." + "_default_transferobjecttypes";
    public static final String TESTER_NAME = "Tester";
    public static final String TESTER_FQNAME = DTO_PACKAGE + ".entities." + TESTER_NAME;

    private static List<TestParameterHolder> testParameterHolders;
    private Payload result;

    private static class TestParameterHolder {

        String expression;
        String name;
        Boolean expectedResult;

        public TestParameterHolder(String expression, String name, Boolean expectedResult) {
            this.expression = expression;
            this.name = name;
            this.expectedResult = expectedResult;
        }

        @Override
        public String toString() {
            return String.format("Expression %s with name %s is %s", expression, name, expectedResult);
        }

    }

    static Stream<TestParameterHolder> parameterSource() throws ParseException {
        if (testParameterHolders == null || testParameterHolders.isEmpty()) {
            collectParameters();
        }
        return testParameterHolders.stream();
    }

    private static void collectParameters() throws ParseException {
        String rules = "< a < A < á < Á < b < B < c < C < cs < cS < Cs < CS < d < D < dz < dZ < Dz < DZ < dzs < dzS < dZs < Dzs " +
                       "< DzS < DZs < DZS < e < E < é < É < f < F < g < G < gy < gY < Gy < GY < h < H < i < I < í < Í < j < J < k " +
                       "< K < l < L < ly < lY < Ly < LY < m < M < n < N < ny < nY < Ny < NY < o < O < ó < Ó < ö < Ö < ő < Ő < p " +
                       "< P < q < Q < r < R < s < S < sz < sZ < Sz < SZ < t < T < ty < tY < Ty < TY < u < U < ú < Ú < ü < Ü < ű " +
                       "< Ű < v < V < w < W < x < X < y < Y < z < Z < zs < zS < Zs < ZS";

        RuleBasedCollator collator = new RuleBasedCollator(rules);
        collator.setStrength(Collator.PRIMARY);
        collator.setDecomposition(Collator.CANONICAL_DECOMPOSITION);

        List<String> letters = List.of(rules.replaceAll(" ", "").replaceFirst("<", "").split("<"));
        List<String> operators = List.of("<", ">", "<=", ">=", "==", "!=");

        testParameterHolders = new ArrayList<>();
        int counter = 1;
        for (int i = 0; i < letters.size() - 1; i++) {
            String left = letters.get(i);
            String right = letters.get(i + 1);
            for (String operator : operators) {
                String expression = String.format("'%s' %s '%s'", left, operator, right);
                boolean expectedResult;
                switch (operator) {
                    case "<":
                        expectedResult = collator.compare(left, right) < 0;
                        break;
                    case ">":
                        expectedResult = collator.compare(left, right) > 0;
                        break;
                    case "<=":
                        expectedResult = collator.compare(left, right) <= 0;
                        break;
                    case ">=":
                        expectedResult = collator.compare(left, right) >= 0;
                        break;
                    case "==":
                        expectedResult = collator.compare(left, right) == 0;
                        break;
                    case "!=":
                        expectedResult = collator.compare(left, right) != 0;
                        break;
                    default:
                        throw new IllegalArgumentException();
                }
                String name = "expr" + (counter++);

                testParameterHolders.add(new TestParameterHolder(expression, name, expectedResult));
            }
        }
    }

    @BeforeAll
    void setupModel(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) throws ParseException {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        PsmTestModelBuilder.ScriptTestEntityBuilder tester = modelBuilder.addEntity(TESTER_NAME);
        collectParameters();
        for (TestParameterHolder parameter : testParameterHolders) {
            tester.withProperty("Boolean", parameter.name, parameter.expression);
        }

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        result = runtimeFixture.getDao().create(runtimeFixture.getAsmClassOpt(TESTER_FQNAME).orElseThrow(), empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
    }

    @ParameterizedTest
    @MethodSource("parameterSource")
    void testLowerAndUpperStringComparison(TestParameterHolder testParameterHolder) {
        assertThat(result.getAs(Boolean.class, testParameterHolder.name), equalTo(testParameterHolder.expectedResult));
    }

    @AfterAll
    void purgeDatabase(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

}
