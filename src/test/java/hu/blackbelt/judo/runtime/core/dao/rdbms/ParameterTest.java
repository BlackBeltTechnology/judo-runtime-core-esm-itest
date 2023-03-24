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
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.meta.psm.namespace.Model;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.*;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class ParameterTest {

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void systemAndEnvironmentPropertiesWithOperation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();

        modelBuilder.addUnmappedTransferObject("TransferObject")
                .withStaticData("Integer", "integer", "demo::types::Integer!getVariable('ENVIRONMENT', 'integer') + 1")
                .withStaticData("Boolean", "boolean1", "not demo::types::Boolean!getVariable('ENVIRONMENT', 'boolean1')")
                .withStaticData("Boolean", "boolean2", "not demo::types::Boolean!getVariable('ENVIRONMENT', 'boolean2')")
                .withStaticData("String", "string", "demo::types::String!getVariable('ENVIRONMENT', 'string') + 'postfix'")
                .withStaticData("String", "stringUndefined", "demo::types::String!getVariable('ENVIRONMENT', 'stringUndefined') + 'postfix'")
                .withStaticData("Double", "double", "demo::types::Double!getVariable('ENVIRONMENT', 'double') + 1.0")
                .withStaticData("Long", "long", "demo::types::Long!getVariable('ENVIRONMENT', 'long') + 1")
                .withStaticData("MassStoredInKilograms", "mass", "demo::types::measured::MassStoredInKilograms!getVariable('ENVIRONMENT', 'mass') + 1[kg]")
                .withStaticData("Date", "date", "demo::types::Date!getVariable('ENVIRONMENT', 'date') + 1[day]")
                .withStaticData("Timestamp", "timestamp", "demo::types::TimeStamp!getVariable('ENVIRONMENT', 'timestamp') + 720[minute]")
                .withStaticData("Timestamp", "timestampWithOffset", "demo::types::TimeStamp!getVariable('ENVIRONMENT', 'timestampWithOffset') + 720[minute]")
                .withStaticData("Timestamp", "timestampWithoutOffset", "demo::types::TimeStamp!getVariable('ENVIRONMENT', 'timestampWithoutOffset') + 720[minute]")
                .withStaticData("Time", "time", "demo::types::Time!getVariable('ENVIRONMENT', 'time') + 60[minute]")
        ;

        System.setProperty("integer", "1");
        System.setProperty("boolean1", "true");
        System.setProperty("boolean2", "TRUE");
        System.setProperty("string", "foo");
        System.setProperty("double", "3.1415926535");
        System.setProperty("long", "123456789012345678");
        System.setProperty("mass", "42");
        System.setProperty("date", "2020-11-19");
        System.setProperty("timestamp", "2020-11-19T16:38:00+00:00");
        System.setProperty("timestampWithOffset", "2020-11-19T16:38:00+15:00");
        System.setProperty("timestampWithoutOffset", "2020-11-19T16:38:00");
        System.setProperty("time", "16:38:01");

        Model model = modelBuilder
                .build();
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName("demo.services.TransferObject").orElseThrow();
        assertData(runtimeFixture, eClass, Integer.class, "integer", 2);
        assertData(runtimeFixture, eClass, Boolean.class, "boolean1", false);
        assertData(runtimeFixture, eClass, Boolean.class, "boolean2", false);
        assertData(runtimeFixture, eClass, String.class, "string", "foopostfix");
        assertData(runtimeFixture, eClass, Double.class, "double", 4.1415926535);
        assertData(runtimeFixture, eClass, Long.class, "long", 123456789012345679L);
        assertData(runtimeFixture, eClass, Double.class, "mass", 43.0);
        assertData(runtimeFixture, eClass, String.class, "stringUndefined", nullValue());

        LocalDateTime timestampPlusMinutes = OffsetDateTime.parse("2020-11-19T16:38:00+00:00").atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime().plusMinutes(720);
        assertData(runtimeFixture, eClass, LocalDateTime.class, "timestamp", timestampPlusMinutes);

        LocalDateTime timestampWithOffsetPlusMinutes = OffsetDateTime.parse("2020-11-19T16:38:00+15:00").atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime().plusMinutes(720);
        assertData(runtimeFixture, eClass, LocalDateTime.class, "timestampWithOffset", timestampWithOffsetPlusMinutes);

        assertData(runtimeFixture, eClass, LocalDateTime.class, "timestampWithoutOffset", LocalDateTime.parse("2020-11-19T16:38:00").plusMinutes(720));
        assertData(runtimeFixture, eClass, LocalDate.class, "date", LocalDate.of(2020, 11, 20));
        assertData(runtimeFixture, eClass, LocalTime.class, "time", LocalTime.of(17, 38, 1));
    }

    private void assertData(JudoRuntimeFixture runtimeFixture, EClass eClass, Class<?> resultClass, String attribute, Object expectedValue) {
        assertData(runtimeFixture, eClass, resultClass, attribute, is(expectedValue));
    }

    private void assertData(JudoRuntimeFixture runtimeFixture, EClass eClass, Class<?> resultClass, String attribute, Matcher<Object> matcher) {
        Payload payload = runtimeFixture.getDao().getStaticData(getAttribute(eClass, attribute));
        assertThat(payload.getAs(resultClass, attribute), matcher);
    }

    private EAttribute getAttribute(EClass eClass, String currentDate) {
        return eClass.getEAttributes().stream().filter(a -> a.getName().equals(currentDate)).findAny().orElseThrow();
    }

}
