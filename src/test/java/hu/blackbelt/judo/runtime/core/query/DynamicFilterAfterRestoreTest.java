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

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.runtime.core.dao.rdbms.executors.SelectStatementExecutor;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-21: dynamic filters on a restored query factory. The same data and the same filtered queries run on a runtime in
 * mode {@code build} and on one in strict mode {@code load}: the rows are equal, and the table aliases the filters
 * generate are numbered above the {@code nextSourceIndex} the runtime booted with (the restored one included), so they
 * cannot collide with the aliases of the persisted queries.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class DynamicFilterAfterRestoreTest {

    private static final Pattern TABLE_ALIAS = Pattern.compile("\\b[tj](\\d{2,})\\b");

    /** What one runtime answered. */
    private static final class Outcome {
        boolean restored;
        int bootSourceIndex;
        /** Plates of the cars whose owner lives in Budapest (dynamic filter on an attribute derived through a navigation). */
        List<String> carsInBudapest;
        /** Aliases the Budapest filter added to the SQL of the unfiltered query. */
        Set<String> carsInBudapestNewAliases;
        /** Plates of the Hungarian cars whose owner lives in Debrecen (derived navigation with a dynamic filter). */
        List<String> carsInHungaryOfDebrecen;
        Set<String> carsInHungaryNewAliases;
    }

    @Test
    void dynamicFilterOnTheRestoredFactoryGivesTheRowsOfTheBuiltOne(final JudoRuntimeFixture buildFixture, final JudoDatasourceFixture datasourceFixture) {
        buildFixture.setQueryModelMode("build");
        final Outcome built = run(buildFixture, datasourceFixture);

        final JudoRuntimeFixture loadFixture = new JudoRuntimeFixture("DynamicFilterAfterRestoreTest_load");
        loadFixture.setQueryModelMode("load");
        final Outcome restored = run(loadFixture, datasourceFixture);

        assertThat("built", built.restored, equalTo(false));
        assertThat("restored", restored.restored, equalTo(true));

        // rows equal between modes
        assertThat(built.carsInBudapest, equalTo(List.of("ABC-123")));
        assertThat(restored.carsInBudapest, equalTo(built.carsInBudapest));
        assertThat(built.carsInHungaryOfDebrecen, equalTo(List.of("ABC-124")));
        assertThat(restored.carsInHungaryOfDebrecen, equalTo(built.carsInHungaryOfDebrecen));

        // the restored counter is the one the build ended with
        assertThat(restored.bootSourceIndex, equalTo(built.bootSourceIndex));

        // the generated aliases are above the index the runtime booted with, in both modes
        for (Outcome outcome : List.of(built, restored)) {
            assertThat(outcome.bootSourceIndex, greaterThan(0));
            assertThat(outcome.carsInBudapestNewAliases, not(empty()));
            assertThat(outcome.carsInHungaryNewAliases, not(empty()));
            outcome.carsInBudapestNewAliases.forEach(alias -> assertThat("alias " + alias + " > boot " + outcome.bootSourceIndex, number(alias), greaterThan(outcome.bootSourceIndex)));
            outcome.carsInHungaryNewAliases.forEach(alias -> assertThat("alias " + alias + " > boot " + outcome.bootSourceIndex, number(alias), greaterThan(outcome.bootSourceIndex)));
        }
    }

    private Outcome run(final JudoRuntimeFixture fixture, final JudoDatasourceFixture datasourceFixture) {
        fixture.init(CarsModel.create(), datasourceFixture);
        try {
            assertTrue(fixture.isInitialized(), "DAO initialized");
            final Outcome outcome = new Outcome();
            outcome.restored = fixture.getQueryFactory().isRestored();
            outcome.bootSourceIndex = fixture.getQueryFactory().getNextSourceIndex().get();

            CarsModel.populate(fixture);

            final EClass carType = CarsModel.type(fixture, CarsModel.MODEL_NAME + ".CarInfo");
            final EReference carsInHungary = CarsModel.carsInHungary(fixture);
            final DAO dao = fixture.getDao();

            // plain query, then the same query with a dynamic filter navigating owner and city
            final Set<String> plain = aliases(() -> dao.search(carType, DAO.QueryCustomizer.builder().build()));
            final List<Payload> filtered = new ArrayList<>();
            final Set<String> withFilter = aliases(() -> filtered.addAll(dao.search(carType, DAO.QueryCustomizer.builder()
                    .filter("this.ownerCity == 'Budapest'")
                    .build())));
            outcome.carsInBudapest = plates(filtered);
            outcome.carsInBudapestNewAliases = difference(withFilter, plain);

            // derived navigation (persisted), then the same with a dynamic filter
            final Set<String> plainNavigation = aliases(() -> dao.getAllReferencedInstancesOf(carsInHungary, carType));
            final List<Payload> filteredNavigation = new ArrayList<>();
            final Set<String> filteredNavigationAliases = aliases(() -> filteredNavigation.addAll(dao.searchReferencedInstancesOf(carsInHungary, carType,
                    DAO.QueryCustomizer.builder()
                            .filter("this.ownerCity == 'Debrecen'")
                            .build())));
            outcome.carsInHungaryOfDebrecen = plates(filteredNavigation);
            outcome.carsInHungaryNewAliases = difference(filteredNavigationAliases, plainNavigation);
            log.info("Query model {}: boot nextSourceIndex {}, aliases added by the filters {} and {}", outcome.restored ? "restored" : "built",
                    outcome.bootSourceIndex, outcome.carsInBudapestNewAliases, outcome.carsInHungaryNewAliases);
            return outcome;
        } finally {
            fixture.dropDatabase();
        }
    }

    private static int number(final String alias) {
        return Integer.parseInt(alias.substring(1));
    }

    private static List<String> plates(final List<Payload> payloads) {
        return payloads.stream().map(p -> p.getAs(String.class, "licensePlate")).sorted().collect(Collectors.toList());
    }

    private static Set<String> difference(final Set<String> with, final Set<String> without) {
        final Set<String> result = new TreeSet<>(with);
        result.removeAll(without);
        return result;
    }

    /**
     * Runs the action and returns the table and join aliases ({@code tNN}, {@code jNN}) of the SQL statements it ran.
     */
    private static Set<String> aliases(final Runnable action) {
        final ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(SelectStatementExecutor.class);
        final Level level = logger.getLevel();
        final ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        logger.setLevel(Level.DEBUG);
        try {
            action.run();
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(level);
            appender.stop();
        }
        final Set<String> result = new TreeSet<>();
        for (ILoggingEvent event : new ArrayList<>(appender.list)) {
            final String message = event.getFormattedMessage();
            if (message.startsWith("SQL:")) {
                final Matcher matcher = TABLE_ALIAS.matcher(message);
                while (matcher.find()) {
                    result.add(matcher.group());
                }
            }
        }
        assertThat("SQL statements were logged", result, not(empty()));
        return result;
    }
}
