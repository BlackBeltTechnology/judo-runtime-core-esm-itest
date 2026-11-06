package hu.blackbelt.judo.runtime.core.query;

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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.sameInstance;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The query model mode of the fixture (persisted-query-model, test-fixture spec): build and strict load, the equality
 * of the workflow-built artifact and the boot-time build from the saved files, custom joins added after the
 * construction, and the mode the suite really runs in (TP-28: the strict load run of the surefire execution
 * {@code query-model-load}).
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class PersistedQueryModelFixtureTest {

    private JudoRuntimeFixture fixture;

    @AfterEach
    public void teardown() {
        if (fixture != null) {
            fixture.dropDatabase();
            fixture = null;
        }
    }

    private JudoRuntimeFixture start(final String name, final String mode, final JudoDatasourceFixture datasourceFixture) {
        fixture = new JudoRuntimeFixture(name);
        fixture.setQueryModelMode(mode);
        fixture.init(CarsModel.create(), datasourceFixture);
        assertTrue(fixture.isInitialized(), "DAO initialized");
        return fixture;
    }

    @Test
    void buildModeBuildsTheQueryFactory(final JudoDatasourceFixture datasourceFixture) {
        start("PersistedQueryModelFixtureTest_build", "build", datasourceFixture);
        assertThat(fixture.getQueryFactory().isRestored(), equalTo(false));
    }

    @Test
    void strictLoadRestoresTheQueryFactoryFromTheSavedModel(final JudoDatasourceFixture datasourceFixture) {
        start("PersistedQueryModelFixtureTest_load", "load", datasourceFixture);
        assertThat(fixture.getQueryFactory().isRestored(), equalTo(true));

        CarsModel.populate(fixture);
        assertThat(fixture.getDao().search(CarsModel.type(fixture, CarsModel.MODEL_NAME + ".CarInfo"), DAO.QueryCustomizer.builder().build()), hasSize(3));
    }

    @Test
    void workflowBuiltQueryModelEqualsTheBootBuildInBuildMode(final JudoDatasourceFixture datasourceFixture) {
        start("PersistedQueryModelFixtureTest_equal_build", "build", datasourceFixture);
        fixture.assertQueryModelEqualsBootBuild();
    }

    @Test
    void workflowBuiltQueryModelEqualsTheBootBuildInLoadMode(final JudoDatasourceFixture datasourceFixture) {
        start("PersistedQueryModelFixtureTest_equal_load", "load", datasourceFixture);
        fixture.assertQueryModelEqualsBootBuild();
    }

    @Test
    void equalityCheckFailsWithoutTheSavedModel(final JudoDatasourceFixture datasourceFixture) {
        start("PersistedQueryModelFixtureTest_equal_missing", "build", datasourceFixture);
        final java.io.File query = new java.io.File("target/test-classes/" + fixture.getAsmModel().getName() + "-query.model");
        assertTrue(query.isFile(), "the workflow wrote " + query);
        assertTrue(query.delete());
        assertThrows(AssertionError.class, () -> fixture.assertQueryModelEqualsBootBuild());
    }

    @Test
    void customJoinAddedAfterConstructionHasNoEffectInBuildMode(final JudoDatasourceFixture datasourceFixture) {
        start("PersistedQueryModelFixtureTest_join_build", "build", datasourceFixture);
        assertCustomJoinHasNoEffect();
    }

    @Test
    void customJoinAddedAfterConstructionHasNoEffectInLoadMode(final JudoDatasourceFixture datasourceFixture) {
        start("PersistedQueryModelFixtureTest_join_load", "load", datasourceFixture);
        assertThat(fixture.getQueryFactory().isRestored(), equalTo(true));
        final QueryFactory before = fixture.getQueryFactory();
        assertCustomJoinHasNoEffect();
        assertThat(fixture.getQueryFactory(), sameInstance(before));
        assertThat(fixture.getQueryFactory().isRestored(), equalTo(true));
    }

    private void assertCustomJoinHasNoEffect() {
        CarsModel.populate(fixture);
        final EReference carsInHungary = CarsModel.carsInHungary(fixture);
        final EClass carType = CarsModel.type(fixture, CarsModel.MODEL_NAME + ".CarInfo");
        final java.util.List<Payload> before = fixture.getDao().getAllReferencedInstancesOf(carsInHungary, carType);
        assertThat(before, hasSize(2));

        fixture.addCustomJoinDefinition(carsInHungary, CustomJoinDefinition.builder()
                .sourceIdParameterName("source_id")
                .sourceIdSetParameterName("source_id_set")
                .navigationSql("SELECT 1 AS ID, 1 AS source_id")
                .build());

        final java.util.List<Payload> after = fixture.getDao().getAllReferencedInstancesOf(carsInHungary, carType);
        assertThat(after, equalTo(before));
    }

    /**
     * TP-28: the suite runs in the mode of the surefire execution. In {@code load} (execution {@code query-model-load}) every
     * runtime of the suite, this default one included, is restored from the saved query model; otherwise it is built.
     */
    @Test
    void theSuiteRunsInTheSelectedQueryModelMode(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final String mode = System.getProperty(JudoRuntimeFixture.QUERY_MODEL_MODE_PROPERTY, "build");
        assertThat(runtimeFixture.getQueryModelMode(), equalTo(mode));
        runtimeFixture.init(CarsModel.create(), datasourceFixture);
        try {
            assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
            assertThat(runtimeFixture.getQueryFactory().isRestored(), equalTo("load".equalsIgnoreCase(mode)));
        } finally {
            runtimeFixture.dropDatabase();
        }
    }
}
