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
import hu.blackbelt.judo.meta.esm.measure.DurationType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.type.*;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dispatcher.environment.RequestInstant;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Timestamps are stored in UTC, expressions read them in the platform time zone. The expected values are calculated by Java.
 * See change: JNG-6485.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class PlatformTimeZoneTest {

    private static final String MODEL_NAME = "M";

    /** Clock changes of Budapest and New York, days that are different in UTC, and a value with milliseconds. */
    private static final List<LocalDateTime> VALUES = List.of(
            "2026-07-15T12:00:00", "2026-07-15T22:30:00", "2026-01-15T23:30:00", "2026-12-31T23:30:00", "2026-07-15T02:15:45.123",
            "2026-03-29T00:59:59", "2026-03-29T01:00:00", "2026-10-25T00:30:00", "2026-10-25T01:30:00", "2026-02-28T23:00:00",
            "2026-03-08T06:59:59", "2026-03-08T07:00:00", "2026-11-01T05:30:00", "2026-11-01T06:30:00", "2024-01-30T23:30:00",
            "2026-02-28T01:30:00", "2026-09-25T00:30:00"
    ).stream().map(LocalDateTime::parse).collect(Collectors.toUnmodifiableList());

    @AfterEach
    void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
        runtimeFixture.setPlatformZoneId(System.getProperty("platformZoneId", "UTC"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Europe/Budapest", "America/New_York", "Asia/Kolkata", "+02:00", "+00:00:30", "UTC"})
    void expressionsUseThePlatformTimeZone(String zoneId, JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setPlatformZoneId(zoneId);
        runtimeFixture.init(model(), datasourceFixture);
        final ZoneId zone = ZoneId.of(zoneId);
        final DAO dao = runtimeFixture.getDao();
        final EClass type = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + "._default_transferobjecttypes.Event").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final List<Serializable> ids = VALUES.stream()
                .map(value -> (Serializable) dao.create(type, Payload.map("at", value), DAO.QueryCustomizer.builder().build()).get(idName))
                .collect(Collectors.toList());

        for (int i = 0; i < VALUES.size(); i++) {
            final LocalDateTime at = VALUES.get(i);
            final LocalDateTime local = at.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDateTime();
            final Payload read = dao.getByIdentifier(type, ids.get(i)).orElseThrow();

            final Map<String, Object> expected = new LinkedHashMap<>();
            expected.put("at", at);
            expected.put("date", local.toLocalDate());
            expected.put("time", local.toLocalTime());
            expected.put("text", local.format(DateTimeFormatter.ofPattern(local.getNano() > 0 ? "uuuu-MM-dd'T'HH:mm:ss.SSS"
                    : local.getSecond() > 0 ? "uuuu-MM-dd'T'HH:mm:ss" : "uuuu-MM-dd'T'HH:mm")));
            expected.put("year", local.getYear());
            expected.put("month", local.getMonthValue());
            expected.put("day", local.getDayOfMonth());
            expected.put("hour", local.getHour());
            expected.put("minute", local.getMinute());
            expected.put("second", local.getSecond());
            expected.put("dayOfWeek", local.getDayOfWeek().getValue());
            expected.put("dayOfYear", local.getDayOfYear());
            expected.put("rebuilt", utc(local, zone));
            expected.put("midnight", utc(local.toLocalDate().atStartOfDay(), zone));
            // years, months and days follow the calendar of the zone
            expected.put("nextYear", utc(local.plusYears(1), zone));
            expected.put("nextMonth", utc(local.plusMonths(1), zone));
            expected.put("nextDay", utc(local.plusDays(1), zone));
            // hours are elapsed time
            expected.put("in24Hours", at.plusHours(24));
            expected.put("fromMilliseconds", at);

            final Map<String, Object> actual = new LinkedHashMap<>();
            expected.forEach((name, value) -> actual.put(name, value instanceof Integer && read.get(name) != null
                    ? (Object) read.getAs(Number.class, name).intValue() : read.get(name)));
            assertEquals(expected, actual, zoneId + " " + at);
            assertEquals(Boolean.TRUE, read.get("nowDateIsToday"));
            // the current timestamp is UTC in every zone
            for (String name : List.of("created", "now")) {
                final Duration age = Duration.between(read.getAs(LocalDateTime.class, name), LocalDateTime.now(ZoneOffset.UTC));
                assertTrue(age.abs().compareTo(Duration.ofMinutes(5)) < 0, zoneId + " " + name + " " + age);
            }
        }

        // first and last moment of the current day in the zone; the current time is fixed, so the day cannot change meanwhile
        RequestInstant.open();
        try {
            final LocalDate today = dao.getByIdentifier(type, ids.get(0)).orElseThrow().getAs(LocalDateTime.class, "now")
                    .atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDate();
            final LocalDateTime start = utc(today.atStartOfDay(), zone);
            final LocalDateTime end = utc(today.plusDays(1).atStartOfDay(), zone);
            assertEquals(List.of(false, true, true, false), Stream.of(start.minusSeconds(1), start, end.minusSeconds(1), end)
                    .map(at -> dao.create(type, Payload.map("at", at), DAO.QueryCustomizer.builder().build()).get("today"))
                    .collect(Collectors.toList()));
        } finally {
            RequestInstant.close();
        }

        final LocalDate day = LocalDate.of(2026, 7, 16);
        assertEquals(
                VALUES.stream().filter(at -> at.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDate().equals(day)).collect(Collectors.toList()),
                dao.search(type, DAO.QueryCustomizer.builder().filter("this.date == `" + day + "`").build()).stream()
                        .map(p -> p.get("at")).collect(Collectors.toList()));
    }

    /** The second one is used for a repeated local time, a skipped one is moved forward. */
    private static LocalDateTime utc(LocalDateTime local, ZoneId zone) {
        return local.atZone(zone).withLaterOffsetAtOverlap().withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    private static Model model() {
        final TimestampType timestamp = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.MICROSECOND).build();
        final DateType date = newDateTypeBuilder().withName("Date").build();
        final TimeType time = newTimeTypeBuilder().withName("Time").build();
        final StringType string = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integer = newNumericTypeBuilder().withName("Integer").withPrecision(18).withScale(0).build();
        final BooleanType bool = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember created = newDataMemberBuilder().withName("created").withDataType(timestamp).withMemberType(MemberType.STORED)
                .withDefaultExpression("M::Timestamp!now()").build();
        final DataMember at = newDataMemberBuilder().withName("at").withDataType(timestamp).withMemberType(MemberType.STORED).build();
        final EntityType event = newEntityTypeBuilder().withName("Event").withAttributes(at, created)
                .withAttributes(
                        derived("date", date, "self.at!date()"),
                        derived("time", time, "self.at!time()"),
                        derived("text", string, "self.at!asString()"),
                        derived("year", integer, "self.at!year()"),
                        derived("month", integer, "self.at!month()"),
                        derived("day", integer, "self.at!day()"),
                        derived("hour", integer, "self.at!hour()"),
                        derived("minute", integer, "self.at!minute()"),
                        derived("second", integer, "self.at!second()"),
                        derived("dayOfWeek", integer, "self.at!date()!dayOfWeek()"),
                        derived("dayOfYear", integer, "self.at!date()!dayOfYear()"),
                        derived("rebuilt", timestamp, "M::Timestamp!of(self.at!date(), self.at!time())"),
                        derived("midnight", timestamp, "M::Timestamp!of(self.at!date())"),
                        derived("nextYear", timestamp, "self.at!plusYears(1)"),
                        derived("nextMonth", timestamp, "self.at!plusMonths(1)"),
                        derived("nextDay", timestamp, "self.at!plusDays(1)"),
                        derived("in24Hours", timestamp, "self.at!plusHours(24)"),
                        derived("fromMilliseconds", timestamp, "M::Timestamp!fromMilliseconds(self.at!asMilliseconds())"),
                        derived("now", timestamp, "M::Timestamp!now()"),
                        derived("today", bool, "self.at >= M::Timestamp!of(M::Date!now()) and self.at < M::Timestamp!of(M::Date!now())!plusDays(1)"),
                        derived("nowDateIsToday", bool, "M::Timestamp!now()!date() == M::Date!now()"))
                .build();
        useEntityType(event).withMapping(newMappingBuilder().withTarget(event).build()).build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(timestamp, date, time, string, integer, bool, event));
        return model;
    }

    private static DataMember derived(String name, Primitive type, String expression) {
        return newDataMemberBuilder().withName(name).withDataType(type)
                .withMemberType(MemberType.DERIVED).withGetterExpression(expression).build();
    }
}
