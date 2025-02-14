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

import com.google.common.collect.ImmutableMap;
import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.ModelBuilder;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.util.builder.DataMemberBuilder;
import hu.blackbelt.judo.meta.esm.structure.util.builder.EntityTypeBuilder;
import hu.blackbelt.judo.meta.esm.type.util.builder.*;
import hu.blackbelt.judo.meta.psm.data.Attribute;
import hu.blackbelt.judo.meta.psm.data.EntityType;
import hu.blackbelt.judo.meta.psm.derived.DataProperty;
import hu.blackbelt.judo.meta.psm.derived.ExpressionDialect;
import hu.blackbelt.judo.meta.psm.measure.DurationType;
import hu.blackbelt.judo.meta.psm.measure.DurationUnit;
import hu.blackbelt.judo.meta.psm.measure.Measure;
import hu.blackbelt.judo.meta.psm.measure.MeasuredType;
import hu.blackbelt.judo.meta.psm.namespace.Model;
import hu.blackbelt.judo.meta.psm.service.MappedTransferObjectType;
import hu.blackbelt.judo.meta.psm.type.*;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.mapper.impl.DefaultCoercer;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.dao.api.Payload.empty;
import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.measure.DurationType.MILLISECOND;
import static hu.blackbelt.judo.meta.esm.measure.DurationType.SECOND;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newTransferObjectTypeBuilder;
import static hu.blackbelt.judo.meta.psm.data.util.builder.DataBuilders.*;
import static hu.blackbelt.judo.meta.psm.derived.util.builder.DerivedBuilders.newDataExpressionTypeBuilder;
import static hu.blackbelt.judo.meta.psm.derived.util.builder.DerivedBuilders.newDataPropertyBuilder;
import static hu.blackbelt.judo.meta.psm.measure.util.builder.MeasureBuilders.*;
import static hu.blackbelt.judo.meta.psm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.psm.service.util.builder.ServiceBuilders.*;
import static hu.blackbelt.judo.meta.psm.type.util.builder.TypeBuilders.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class TemporalOperationTest {
    public static final String MODEL_NAME = "temporaloperations";
    public static final String TESTER_ENTITY = "Tester";
    public static final String TESTER_DTO = "TesterDTO";

    public static final String DATE = "date";
    public static final String TIMESTAMP = "timestamp";
    public static final String TIME = "time";

    public static final String DATE_CONSTRUCTED = "dateConstructed";
    public static final String TIMESTAMP_CONSTRUCTED = "timestampConstructed";
    public static final String TIME_CONSTRUCTED = "timeConstructed";

    public static final String YEARS_OF_DATE = "yearsOfDate";
    public static final String MONTHS_OF_DATE = "monthsOfDate";
    public static final String DAYS_OF_DATE = "daysOfDate";
    public static final String YEARS_OF_TIMESTAMP = "yearsOfTimestamp";
    public static final String MONTHS_OF_TIMESTAMP = "monthsOfTimestamp";
    public static final String DAYS_OF_TIMESTAMP = "daysOfTimestamp";
    public static final String HOURS_OF_TIMESTAMP = "hoursOfTimestamp";
    public static final String MINUTES_OF_TIMESTAMP = "minutesOfTimestamp";
    public static final String SECONDS_OF_TIMESTAMP = "secondsOfTimestamp";
    public static final String MILLISECONDS_OF_TIMESTAMP = "millisecondsOfTimestamp";

    public static final String HOURS_OF_TIME = "hoursOfTime";
    public static final String MINUTES_OF_TIME = "minutesOfTime";
    public static final String SECONDS_OF_TIME = "secondsOfTime";
    public static final String MILLISECONDS_OF_TIME = "millisecondsOfTime";


    public static final String MILLISECOND_IN_MILLISECONDS = "millisecondInMilliseconds";
    public static final String SECOND_IN_MILLISECONDS = "secondInMilliseconds";
    public static final String MINUTE_IN_MILLISECONDS = "minuteInMilliseconds";
    public static final String HOUR_IN_MILLISECONDS = "hourInMilliseconds";
    public static final String DAY_IN_MILLISECONDS = "dayInMilliseconds";
    public static final String WEEK_IN_MILLISECONDS = "weekInMilliseconds";
    public static final String SECOND_IN_SECONDS = "secondInSeconds";
    public static final String MINUTE_IN_SECONDS = "minuteInSeconds";
    public static final String HOUR_IN_SECONDS = "hourInSeconds";
    public static final String DAY_IN_SECONDS = "dayInSeconds";
    public static final String WEEK_IN_SECONDS = "weekInSeconds";
    public static final String MINUTE_IN_MINUTES = "minuteInMinutes";
    public static final String HOUR_IN_MINUTES = "hourInMinutes";
    public static final String DAY_IN_MINUTES = "dayInMinutes";
    public static final String WEEK_IN_MINUTES = "weekInMinutes";
    public static final String HOUR_IN_HOURS = "hourInHours";
    public static final String DAY_IN_HOURS = "dayInHours";
    public static final String WEEK_IN_HOURS = "weekInHours";
    public static final String DAY_IN_DAYS = "dayInDays";
    public static final String WEEK_IN_DAYS = "weekInDays";
    public static final String WEEK_IN_WEEKS = "weekInWeeks";

    public static final Double DIFFERENCE = 2.0;

    public static final String STORED_DURATION_UNIT_IS_VALID_POSTFIX = "IsValid";

    public static final List<String> DURATIONS = Arrays.asList(
            MILLISECOND_IN_MILLISECONDS, SECOND_IN_MILLISECONDS, MINUTE_IN_MILLISECONDS, HOUR_IN_MILLISECONDS, DAY_IN_MILLISECONDS, WEEK_IN_MILLISECONDS,
            SECOND_IN_SECONDS, MINUTE_IN_SECONDS, HOUR_IN_SECONDS, DAY_IN_SECONDS, WEEK_IN_SECONDS,
            MINUTE_IN_MINUTES, HOUR_IN_MINUTES, DAY_IN_MINUTES, WEEK_IN_MINUTES,
            HOUR_IN_HOURS, DAY_IN_HOURS, WEEK_IN_HOURS,
            DAY_IN_DAYS, WEEK_IN_DAYS,
            WEEK_IN_WEEKS
    );

    public static final String TIMESTAMP_PLUS_MILLISECOND_IN_MILLISECONDS = "timestampPlusMsInMs";
    public static final String TIMESTAMP_PLUS_SECOND_IN_MILLISECONDS = "timestampPlusSInMs";
    public static final String TIMESTAMP_PLUS_MINUTE_IN_MILLISECONDS = "timestampPlusMInMs";
    public static final String TIMESTAMP_PLUS_HOUR_IN_MILLISECONDS = "timestampPlusHInMs";
    public static final String TIMESTAMP_PLUS_DAY_IN_MILLISECONDS = "timestampPlusDInMs";
    public static final String TIMESTAMP_PLUS_WEEK_IN_MILLISECONDS = "timestampPlusWInMs";
    public static final String TIMESTAMP_PLUS_SECOND_IN_SECONDS = "timestampPlusSInS";
    public static final String TIMESTAMP_PLUS_MINUTE_IN_SECONDS = "timestampPlusMInS";
    public static final String TIMESTAMP_PLUS_HOUR_IN_SECONDS = "timestampPlusHInS";
    public static final String TIMESTAMP_PLUS_DAY_IN_SECONDS = "timestampPlusDInS";
    public static final String TIMESTAMP_PLUS_WEEK_IN_SECONDS = "timestampPlusWInS";
    public static final String TIMESTAMP_PLUS_MINUTE_IN_MINUTES = "timestampPlusMInM";
    public static final String TIMESTAMP_PLUS_HOUR_IN_MINUTES = "timestampPlusHInM";
    public static final String TIMESTAMP_PLUS_DAY_IN_MINUTES = "timestampPlusDInM";
    public static final String TIMESTAMP_PLUS_WEEK_IN_MINUTES = "timestampPlusWInM";
    public static final String TIMESTAMP_PLUS_HOUR_IN_HOURS = "timestampPlusHInH";
    public static final String TIMESTAMP_PLUS_DAY_IN_HOURS = "timestampPlusDInH";
    public static final String TIMESTAMP_PLUS_WEEK_IN_HOURS = "timestampPlusWInH";
    public static final String TIMESTAMP_PLUS_DAY_IN_DAYS = "timestampPlusDInD";
    public static final String TIMESTAMP_PLUS_WEEK_IN_DAYS = "timestampPlusWInD";
    public static final String TIMESTAMP_PLUS_WEEK_IN_WEEKS = "timestampPlusWInW";

    public static final String TIME_PLUS_MILLISECOND_IN_MILLISECONDS = "timePlusMsInMs";
    public static final String TIME_PLUS_SECOND_IN_MILLISECONDS = "timePlusSInMs";
    public static final String TIME_PLUS_MINUTE_IN_MILLISECONDS = "timePlusMInMs";
    public static final String TIME_PLUS_HOUR_IN_MILLISECONDS = "timePlusHInMs";
    public static final String TIME_PLUS_SECOND_IN_SECONDS = "timePlusSInS";
    public static final String TIME_PLUS_MINUTE_IN_SECONDS = "timePlusMInS";
    public static final String TIME_PLUS_HOUR_IN_SECONDS = "timePlusHInS";
    public static final String TIME_PLUS_MINUTE_IN_MINUTES = "timePlusMInM";
    public static final String TIME_PLUS_HOUR_IN_MINUTES = "timePlusHInM";
    public static final String TIME_PLUS_HOUR_IN_HOURS = "timePlusHInH";


    public static final Map<String, ChronoUnit> TIMESTAMP_ADDITIONS = ImmutableMap.<String, ChronoUnit>builder()
            .put(TIMESTAMP_PLUS_MILLISECOND_IN_MILLISECONDS, ChronoUnit.MILLIS)
            .put(TIMESTAMP_PLUS_SECOND_IN_MILLISECONDS, ChronoUnit.SECONDS)
            .put(TIMESTAMP_PLUS_SECOND_IN_SECONDS, ChronoUnit.SECONDS)
            .put(TIMESTAMP_PLUS_MINUTE_IN_MILLISECONDS, ChronoUnit.MINUTES)
            .put(TIMESTAMP_PLUS_MINUTE_IN_SECONDS, ChronoUnit.MINUTES)
            .put(TIMESTAMP_PLUS_MINUTE_IN_MINUTES, ChronoUnit.MINUTES)
            .put(TIMESTAMP_PLUS_HOUR_IN_MILLISECONDS, ChronoUnit.HOURS)
            .put(TIMESTAMP_PLUS_HOUR_IN_SECONDS, ChronoUnit.HOURS)
            .put(TIMESTAMP_PLUS_HOUR_IN_MINUTES, ChronoUnit.HOURS)
            .put(TIMESTAMP_PLUS_HOUR_IN_HOURS, ChronoUnit.HOURS)
            .put(TIMESTAMP_PLUS_DAY_IN_MILLISECONDS, ChronoUnit.DAYS)
            .put(TIMESTAMP_PLUS_DAY_IN_SECONDS, ChronoUnit.DAYS)
            .put(TIMESTAMP_PLUS_DAY_IN_MINUTES, ChronoUnit.DAYS)
            .put(TIMESTAMP_PLUS_DAY_IN_HOURS, ChronoUnit.DAYS)
            .put(TIMESTAMP_PLUS_DAY_IN_DAYS, ChronoUnit.DAYS)
            .put(TIMESTAMP_PLUS_WEEK_IN_MILLISECONDS, ChronoUnit.WEEKS)
            .put(TIMESTAMP_PLUS_WEEK_IN_SECONDS, ChronoUnit.WEEKS)
            .put(TIMESTAMP_PLUS_WEEK_IN_MINUTES, ChronoUnit.WEEKS)
            .put(TIMESTAMP_PLUS_WEEK_IN_HOURS, ChronoUnit.WEEKS)
            .put(TIMESTAMP_PLUS_WEEK_IN_DAYS, ChronoUnit.WEEKS)
            .put(TIMESTAMP_PLUS_WEEK_IN_WEEKS, ChronoUnit.WEEKS)
            .build();

    public static final Map<String, ChronoUnit> TIME_ADDITIONS = ImmutableMap.<String, ChronoUnit>builder()
            .put(TIME_PLUS_MILLISECOND_IN_MILLISECONDS, ChronoUnit.MILLIS)
            .put(TIME_PLUS_SECOND_IN_MILLISECONDS, ChronoUnit.SECONDS)
            .put(TIME_PLUS_SECOND_IN_SECONDS, ChronoUnit.SECONDS)
            .put(TIME_PLUS_MINUTE_IN_MILLISECONDS, ChronoUnit.MINUTES)
            .put(TIME_PLUS_MINUTE_IN_SECONDS, ChronoUnit.MINUTES)
            .put(TIME_PLUS_MINUTE_IN_MINUTES, ChronoUnit.MINUTES)
            .put(TIME_PLUS_HOUR_IN_MILLISECONDS, ChronoUnit.HOURS)
            .put(TIME_PLUS_HOUR_IN_SECONDS, ChronoUnit.HOURS)
            .put(TIME_PLUS_HOUR_IN_MINUTES, ChronoUnit.HOURS)
            .put(TIME_PLUS_HOUR_IN_HOURS, ChronoUnit.HOURS)
            .build();


    public static final String DATE_PLUS_DAY_IN_MILLISECONDS = "datePlusDInMs";
    public static final String DATE_PLUS_WEEK_IN_MILLISECONDS = "datePlusWInMs";
    public static final String DATE_PLUS_DAY_IN_SECONDS = "datePlusDInS";
    public static final String DATE_PLUS_WEEK_IN_SECONDS = "datePlusWInS";
    public static final String DATE_PLUS_DAY_IN_MINUTES = "datePlusDInM";
    public static final String DATE_PLUS_WEEK_IN_MINUTES = "datePlusWInM";
    public static final String DATE_PLUS_DAY_IN_HOURS = "datePlusDInH";
    public static final String DATE_PLUS_WEEK_IN_HOURS = "datePlusWInH";
    public static final String DATE_PLUS_DAY_IN_DAYS = "datePlusDInD";
    public static final String DATE_PLUS_WEEK_IN_DAYS = "datePlusWInD";
    public static final String DATE_PLUS_WEEK_IN_WEEKS = "datePlusWInW";

    public static final Map<String, ChronoUnit> DATE_ADDITIONS = ImmutableMap.<String, ChronoUnit>builder()
            .put(DATE_PLUS_DAY_IN_MILLISECONDS, ChronoUnit.DAYS)
            .put(DATE_PLUS_DAY_IN_SECONDS, ChronoUnit.DAYS)
            .put(DATE_PLUS_DAY_IN_MINUTES, ChronoUnit.DAYS)
            .put(DATE_PLUS_DAY_IN_HOURS, ChronoUnit.DAYS)
            .put(DATE_PLUS_DAY_IN_DAYS, ChronoUnit.DAYS)
            .put(DATE_PLUS_WEEK_IN_MILLISECONDS, ChronoUnit.WEEKS)
            .put(DATE_PLUS_WEEK_IN_SECONDS, ChronoUnit.WEEKS)
            .put(DATE_PLUS_WEEK_IN_MINUTES, ChronoUnit.WEEKS)
            .put(DATE_PLUS_WEEK_IN_HOURS, ChronoUnit.WEEKS)
            .put(DATE_PLUS_WEEK_IN_DAYS, ChronoUnit.WEEKS)
            .put(DATE_PLUS_WEEK_IN_WEEKS, ChronoUnit.WEEKS)
            .build();

    public static final String CALCULATED_DURATION_UNIT = "Duration";

    protected String getModelName() {
        return MODEL_NAME;
    }

    @Getter
    @Builder
    static class AttributeDef {

        private String name;

        private Primitive entityAttributeType;

        private Primitive transferAttributeType;
    }

    @Getter
    @Builder
    static class PropertyDef {

        private String name;

        private Primitive entityAttributeType;

        private String expression;

        private Primitive transferAttributeType;
    }

    private void addAttributes(final EntityType entityType, final MappedTransferObjectType transferObjectType, final BooleanType booleanType, final Collection<AttributeDef> attributes) {
        final Map<String, Attribute> createdAttributes = attributes.stream()
                .collect(Collectors.toMap(
                        AttributeDef::getName,
                        e -> newAttributeBuilder()
                                .withName(e.getName())
                                .withDataType(e.getEntityAttributeType())
                                .build()));

        useEntityType(entityType).withAttributes(createdAttributes.values()).build();

        attributes.forEach(attribute ->
                useMappedTransferObjectType(transferObjectType)
                        .withAttributes(newTransferAttributeBuilder()
                                .withName(attribute.getName())
                                .withDataType(attribute.getTransferAttributeType())
                                .withBinding(createdAttributes.get(attribute.getName()))
                                .build())
                        .build());

        final Map<String, DataProperty> createdProperties = attributes.stream()
                .filter(e -> e.getTransferAttributeType() instanceof MeasuredType)
                .collect(Collectors.toMap(
                        AttributeDef::getName,
                        e -> newDataPropertyBuilder()
                                .withName(e.getName() + STORED_DURATION_UNIT_IS_VALID_POSTFIX)
                                .withDataType(booleanType)
                                .withGetterExpression(newDataExpressionTypeBuilder()
                                        .withDialect(ExpressionDialect.JQL).withExpression("self." + e.getName() + " == " + DIFFERENCE + "[" + ((MeasuredType) e.getTransferAttributeType()).getStoreUnit().getSymbol() + "]")
                                        .build())
                                .build()));

        useEntityType(entityType).withDataProperties(createdProperties.values()).build();

        attributes.forEach(attribute ->
                useMappedTransferObjectType(transferObjectType)
                        .withAttributes(newTransferAttributeBuilder()
                                .withName(attribute.getName() + STORED_DURATION_UNIT_IS_VALID_POSTFIX)
                                .withDataType(booleanType)
                                .withBinding(createdProperties.get(attribute.getName()))
                                .build())
                        .build());
    }

    private void addProperties(final EntityType entityType, final MappedTransferObjectType transferObjectType, final Primitive type, final String baseName, final Collection<PropertyDef> properties) {
        final Map<String, DataProperty> createdProperties = properties.stream()
                .collect(Collectors.toMap(
                        PropertyDef::getName,
                        e -> newDataPropertyBuilder()
                                .withName(e.getName())
                                .withDataType(type)
                                .withGetterExpression(newDataExpressionTypeBuilder()
                                        .withDialect(ExpressionDialect.JQL).withExpression(e.getExpression())
                                        .build())
                                .build()));

        useEntityType(entityType).withDataProperties(createdProperties.values()).build();

        final Map<String, DataProperty> createdPropertiesCalculated = properties.stream()
                .collect(Collectors.toMap(
                        PropertyDef::getName,
                        e -> newDataPropertyBuilder()
                                .withName(e.getName() + CALCULATED_DURATION_UNIT)
                                .withDataType(e.getEntityAttributeType())
                                .withGetterExpression(newDataExpressionTypeBuilder()
                                        .withDialect(ExpressionDialect.JQL).withExpression("self." + e.getName() + "!elapsedTimeFrom(self." + baseName + ")")
                                        .build())
                                .build()));

        useEntityType(entityType).withDataProperties(createdPropertiesCalculated.values()).build();

        properties.forEach(attribute ->
                useMappedTransferObjectType(transferObjectType)
                        .withAttributes(newTransferAttributeBuilder()
                                .withName(attribute.getName())
                                .withDataType(type)
                                .withBinding(createdProperties.get(attribute.getName()))
                                .build())
                        .build());

        properties.forEach(attribute ->
                useMappedTransferObjectType(transferObjectType)
                        .withAttributes(newTransferAttributeBuilder()
                                .withName(attribute.getName() + CALCULATED_DURATION_UNIT)
                                .withDataType(attribute.getTransferAttributeType())
                                .withBinding(createdPropertiesCalculated.get(attribute.getName()))
                                .build())
                        .build());
    }

    protected Model getPsmModel() {
        final Measure timeMeasure = newMeasureBuilder().withName("Time").withSymbol("t").build();
        final DurationUnit nanosecond = newDurationUnitBuilder().withName("nanosecond").withSymbol("ns").withRateDividend(0.001).withRateDivisor(1000000).withUnitType(DurationType.NANOSECOND).build();
        final DurationUnit microsecond = newDurationUnitBuilder().withName("microsecond").withSymbol("μs").withRateDividend(1).withRateDivisor(1000000).withUnitType(DurationType.MICROSECOND).build();
        final DurationUnit millisecond = newDurationUnitBuilder().withName("millisecond").withSymbol("ms").withRateDividend(1).withRateDivisor(1000).withUnitType(DurationType.MILLISECOND).build();
        final DurationUnit second = newDurationUnitBuilder().withName("second").withSymbol("s").withRateDividend(1).withRateDivisor(1).withUnitType(DurationType.SECOND).build();
        final DurationUnit minute = newDurationUnitBuilder().withName("minute").withSymbol("m").withRateDividend(60).withRateDivisor(1).withUnitType(DurationType.MINUTE).build();
        final DurationUnit hour = newDurationUnitBuilder().withName("hour").withSymbol("h").withRateDividend(3600).withRateDivisor(1).withUnitType(DurationType.HOUR).build();
        final DurationUnit day = newDurationUnitBuilder().withName("day").withSymbol("d").withRateDividend(86400).withRateDivisor(1).withUnitType(DurationType.DAY).build();
        final DurationUnit week = newDurationUnitBuilder().withName("week").withSymbol("w").withRateDividend(604800).withRateDivisor(1).withUnitType(DurationType.WEEK).build();
        useMeasure(timeMeasure).withUnits(Arrays.asList(nanosecond, microsecond, millisecond, second, minute, hour, day, week)).build();

        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.MICROSECOND).build();
        final TimeType timeType = newTimeTypeBuilder().withName("Time").withBaseUnit(DurationType.MICROSECOND).build();
        final MeasuredType nanosecondType = newMeasuredTypeBuilder().withName("Nanosecond").withPrecision(15).withScale(4).withStoreUnit(nanosecond).build();
        final MeasuredType microsecondType = newMeasuredTypeBuilder().withName("Microsecond").withPrecision(15).withScale(4).withStoreUnit(microsecond).build();
        final MeasuredType millisecondType = newMeasuredTypeBuilder().withName("Millisecond").withPrecision(15).withScale(4).withStoreUnit(millisecond).build();
        final MeasuredType secondType = newMeasuredTypeBuilder().withName("Second").withPrecision(15).withScale(4).withStoreUnit(second).build();
        final MeasuredType minuteType = newMeasuredTypeBuilder().withName("Minute").withPrecision(15).withScale(4).withStoreUnit(minute).build();
        final MeasuredType hourType = newMeasuredTypeBuilder().withName("Hour").withPrecision(15).withScale(4).withStoreUnit(hour).build();
        final MeasuredType dayType = newMeasuredTypeBuilder().withName("Day").withPrecision(15).withScale(4).withStoreUnit(day).build();
        final MeasuredType weekType = newMeasuredTypeBuilder().withName("Week").withPrecision(15).withScale(4).withStoreUnit(week).build();

        Attribute date = newAttributeBuilder()
                .withName(DATE)
                .withDataType(dateType)
                .build();
        Attribute timestamp = newAttributeBuilder()
                .withName(TIMESTAMP)
                .withDataType(timestampType)
                .build();
        Attribute time = newAttributeBuilder()
                .withName(TIME)
                .withDataType(timeType)
                .build();

        DataProperty yearsOfDate = newDataPropertyBuilder()
                .withName(YEARS_OF_DATE)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + DATE + "!year()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty monthOfDate = newDataPropertyBuilder()
                .withName(MONTHS_OF_DATE)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + DATE + "!month()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty daysOfDate = newDataPropertyBuilder()
                .withName(DAYS_OF_DATE)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + DATE + "!day()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty yearsOfTimestamp = newDataPropertyBuilder()
                .withName(YEARS_OF_TIMESTAMP)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIMESTAMP + "!year()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty monthOfTimestamp = newDataPropertyBuilder()
                .withName(MONTHS_OF_TIMESTAMP)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIMESTAMP + "!month()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty daysOfTimestamp = newDataPropertyBuilder()
                .withName(DAYS_OF_TIMESTAMP)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIMESTAMP + "!day()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty hoursOfTimestamp = newDataPropertyBuilder()
                .withName(HOURS_OF_TIMESTAMP)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIMESTAMP + "!hour()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty minutesOfTimestamp = newDataPropertyBuilder()
                .withName(MINUTES_OF_TIMESTAMP)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIMESTAMP + "!minute()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty secondsOfTimestamp = newDataPropertyBuilder()
                .withName(SECONDS_OF_TIMESTAMP)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIMESTAMP + "!second()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty millisecondsOfTimestamp = newDataPropertyBuilder()
                .withName(MILLISECONDS_OF_TIMESTAMP)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIMESTAMP + "!millisecond()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();

        DataProperty hoursOfTime = newDataPropertyBuilder()
                .withName(HOURS_OF_TIME)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIME + "!hour()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty minutesOfTime = newDataPropertyBuilder()
                .withName(MINUTES_OF_TIME)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIME + "!minute()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty secondsOfTime = newDataPropertyBuilder()
                .withName(SECONDS_OF_TIME)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIME + "!second()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty millisecondsOfTime = newDataPropertyBuilder()
                .withName(MILLISECONDS_OF_TIME)
                .withDataType(integerType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression("self." + TIME + "!millisecond()")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();

        DataProperty dateConstructed = newDataPropertyBuilder()
                .withName(DATE_CONSTRUCTED)
                .withDataType(dateType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression(MODEL_NAME + "::Date!of(self." + YEARS_OF_DATE + ", self." + MONTHS_OF_DATE + ", self." + DAYS_OF_DATE + ")")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty timestampConstructed = newDataPropertyBuilder()
                .withName(TIMESTAMP_CONSTRUCTED)
                .withDataType(timestampType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression(MODEL_NAME + "::Timestamp!of(self." + YEARS_OF_TIMESTAMP + ", self." + MONTHS_OF_TIMESTAMP + ", self." + DAYS_OF_TIMESTAMP + ", self." + HOURS_OF_TIMESTAMP + ", self." + MINUTES_OF_TIMESTAMP + ", self." + SECONDS_OF_TIMESTAMP + ")")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();
        DataProperty timeConstructed = newDataPropertyBuilder()
                .withName(TIME_CONSTRUCTED)
                .withDataType(timeType)
                .withGetterExpression(newDataExpressionTypeBuilder()
                        .withExpression(MODEL_NAME + "::Time!of(self." + HOURS_OF_TIME + ", self." + MINUTES_OF_TIME + ", self." + SECONDS_OF_TIME + ")")
                        .withDialect(ExpressionDialect.JQL)
                        .build())
                .build();

        EntityType tester = newEntityTypeBuilder()
                .withName(TESTER_ENTITY)
                .withAttributes(date)
                .withAttributes(timestamp)
                .withAttributes(time)
                .withDataProperties(yearsOfDate, monthOfDate, daysOfDate)
                .withDataProperties(yearsOfTimestamp, monthOfTimestamp, daysOfTimestamp, hoursOfTimestamp, minutesOfTimestamp, secondsOfTimestamp, millisecondsOfTimestamp)
                .withDataProperties(hoursOfTime, minutesOfTime, secondsOfTime, millisecondsOfTime)
                .withDataProperties(dateConstructed, timestampConstructed, timeConstructed)
                .build();

        MappedTransferObjectType testerDTO = newMappedTransferObjectTypeBuilder()
                .withName(TESTER_DTO)
                .withAttributes(newTransferAttributeBuilder()
                        .withName(DATE)
                        .withDataType(dateType)
                        .withBinding(date)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(TIMESTAMP)
                        .withDataType(timestampType)
                        .withBinding(timestamp)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(TIME)
                        .withDataType(timeType)
                        .withBinding(time)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(YEARS_OF_DATE)
                        .withDataType(integerType)
                        .withBinding(yearsOfDate)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(MONTHS_OF_DATE)
                        .withDataType(integerType)
                        .withBinding(monthOfDate)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(DAYS_OF_DATE)
                        .withDataType(integerType)
                        .withBinding(daysOfDate)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(YEARS_OF_TIMESTAMP)
                        .withDataType(integerType)
                        .withBinding(yearsOfTimestamp)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(MONTHS_OF_TIMESTAMP)
                        .withDataType(integerType)
                        .withBinding(monthOfTimestamp)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(DAYS_OF_TIMESTAMP)
                        .withDataType(integerType)
                        .withBinding(daysOfTimestamp)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(HOURS_OF_TIMESTAMP)
                        .withDataType(integerType)
                        .withBinding(hoursOfTimestamp)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(MINUTES_OF_TIMESTAMP)
                        .withDataType(integerType)
                        .withBinding(minutesOfTimestamp)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(SECONDS_OF_TIMESTAMP)
                        .withDataType(integerType)
                        .withBinding(secondsOfTimestamp)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(MILLISECONDS_OF_TIMESTAMP)
                        .withDataType(integerType)
                        .withBinding(millisecondsOfTimestamp)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(HOURS_OF_TIME)
                        .withDataType(integerType)
                        .withBinding(hoursOfTime)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(MINUTES_OF_TIME)
                        .withDataType(integerType)
                        .withBinding(minutesOfTime)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(SECONDS_OF_TIME)
                        .withDataType(integerType)
                        .withBinding(secondsOfTime)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(MILLISECONDS_OF_TIME)
                        .withDataType(integerType)
                        .withBinding(millisecondsOfTime)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(DATE_CONSTRUCTED)
                        .withDataType(dateType)
                        .withBinding(dateConstructed)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(TIMESTAMP_CONSTRUCTED)
                        .withDataType(timestampType)
                        .withBinding(timestampConstructed)
                        .build())
                .withAttributes(newTransferAttributeBuilder()
                        .withName(TIME_CONSTRUCTED)
                        .withDataType(timeType)
                        .withBinding(timeConstructed)
                        .build())
                .withEntityType(tester)
                .build();

        addAttributes(tester, testerDTO, booleanType, Arrays.asList(
                AttributeDef.builder().name(MILLISECOND_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(millisecondType).build(),
                AttributeDef.builder().name(SECOND_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(secondType).build(),
                AttributeDef.builder().name(MINUTE_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(minuteType).build(),
                AttributeDef.builder().name(HOUR_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(hourType).build(),
                AttributeDef.builder().name(DAY_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(dayType).build(),
                AttributeDef.builder().name(WEEK_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(weekType).build(),
                AttributeDef.builder().name(SECOND_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(secondType).build(),
                AttributeDef.builder().name(MINUTE_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(minuteType).build(),
                AttributeDef.builder().name(HOUR_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(hourType).build(),
                AttributeDef.builder().name(DAY_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(dayType).build(),
                AttributeDef.builder().name(WEEK_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(weekType).build(),
                AttributeDef.builder().name(MINUTE_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(minuteType).build(),
                AttributeDef.builder().name(HOUR_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(hourType).build(),
                AttributeDef.builder().name(DAY_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(dayType).build(),
                AttributeDef.builder().name(WEEK_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(weekType).build(),
                AttributeDef.builder().name(HOUR_IN_HOURS).entityAttributeType(hourType).transferAttributeType(hourType).build(),
                AttributeDef.builder().name(DAY_IN_HOURS).entityAttributeType(hourType).transferAttributeType(dayType).build(),
                AttributeDef.builder().name(WEEK_IN_HOURS).entityAttributeType(hourType).transferAttributeType(weekType).build(),
                AttributeDef.builder().name(DAY_IN_DAYS).entityAttributeType(dayType).transferAttributeType(dayType).build(),
                AttributeDef.builder().name(WEEK_IN_DAYS).entityAttributeType(dayType).transferAttributeType(weekType).build(),
                AttributeDef.builder().name(WEEK_IN_WEEKS).entityAttributeType(weekType).transferAttributeType(weekType).build()
        ));
        addProperties(tester, testerDTO, timestampType, TIMESTAMP, Arrays.asList(
                PropertyDef.builder().name(TIMESTAMP_PLUS_MILLISECOND_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(millisecondType).expression("self." + TIMESTAMP + " + 2 * self." + MILLISECOND_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_SECOND_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(secondType).expression("self." + TIMESTAMP + " + 2 * self." + SECOND_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_MINUTE_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(minuteType).expression("self." + TIMESTAMP + " + 2 * self." + MINUTE_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_HOUR_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(hourType).expression("self." + TIMESTAMP + " + 2 * self." + HOUR_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_DAY_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(dayType).expression("self." + TIMESTAMP + " + 2 * self." + DAY_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_WEEK_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(weekType).expression("self." + TIMESTAMP + " + 2 * self." + WEEK_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_SECOND_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(secondType).expression("self." + TIMESTAMP + " + 2 * self." + SECOND_IN_SECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_MINUTE_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(minuteType).expression("self." + TIMESTAMP + " + 2 * self." + MINUTE_IN_SECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_HOUR_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(hourType).expression("self." + TIMESTAMP + " + 2 * self." + HOUR_IN_SECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_DAY_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(dayType).expression("self." + TIMESTAMP + " + 2 * self." + DAY_IN_SECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_WEEK_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(weekType).expression("self." + TIMESTAMP + " + 2 * self." + WEEK_IN_SECONDS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_MINUTE_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(minuteType).expression("self." + TIMESTAMP + " + 2 * self." + MINUTE_IN_MINUTES).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_HOUR_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(hourType).expression("self." + TIMESTAMP + " + 2 * self." + HOUR_IN_MINUTES).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_DAY_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(dayType).expression("self." + TIMESTAMP + " + 2 * self." + DAY_IN_MINUTES).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_WEEK_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(weekType).expression("self." + TIMESTAMP + " + 2 * self." + WEEK_IN_MINUTES).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_HOUR_IN_HOURS).entityAttributeType(hourType).transferAttributeType(hourType).expression("self." + TIMESTAMP + " + 2 * self." + HOUR_IN_HOURS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_DAY_IN_HOURS).entityAttributeType(hourType).transferAttributeType(dayType).expression("self." + TIMESTAMP + " + 2 * self." + DAY_IN_HOURS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_WEEK_IN_HOURS).entityAttributeType(hourType).transferAttributeType(weekType).expression("self." + TIMESTAMP + " + 2 * self." + WEEK_IN_HOURS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_DAY_IN_DAYS).entityAttributeType(dayType).transferAttributeType(dayType).expression("self." + TIMESTAMP + " + 2 * self." + DAY_IN_DAYS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_WEEK_IN_DAYS).entityAttributeType(dayType).transferAttributeType(weekType).expression("self." + TIMESTAMP + " + 2 * self." + WEEK_IN_DAYS).build(),
                PropertyDef.builder().name(TIMESTAMP_PLUS_WEEK_IN_WEEKS).entityAttributeType(weekType).transferAttributeType(weekType).expression("self." + TIMESTAMP + " + 2 * self." + WEEK_IN_WEEKS).build()
        ));
        addProperties(tester, testerDTO, timeType, TIME, Arrays.asList(
                PropertyDef.builder().name(TIME_PLUS_MILLISECOND_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(millisecondType).expression("self." + TIME + " + 2 * self." + MILLISECOND_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIME_PLUS_SECOND_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(secondType).expression("self." + TIME + " + 2 * self." + SECOND_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIME_PLUS_MINUTE_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(minuteType).expression("self." + TIME + " + 2 * self." + MINUTE_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIME_PLUS_HOUR_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(hourType).expression("self." + TIME + " + 2 * self." + HOUR_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(TIME_PLUS_SECOND_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(secondType).expression("self." + TIME + " + 2 * self." + SECOND_IN_SECONDS).build(),
                PropertyDef.builder().name(TIME_PLUS_MINUTE_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(minuteType).expression("self." + TIME + " + 2 * self." + MINUTE_IN_SECONDS).build(),
                PropertyDef.builder().name(TIME_PLUS_HOUR_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(hourType).expression("self." + TIME + " + 2 * self." + HOUR_IN_SECONDS).build(),
                PropertyDef.builder().name(TIME_PLUS_MINUTE_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(minuteType).expression("self." + TIME + " + 2 * self." + MINUTE_IN_MINUTES).build(),
                PropertyDef.builder().name(TIME_PLUS_HOUR_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(hourType).expression("self." + TIME + " + 2 * self." + HOUR_IN_MINUTES).build(),
                PropertyDef.builder().name(TIME_PLUS_HOUR_IN_HOURS).entityAttributeType(hourType).transferAttributeType(hourType).expression("self." + TIME + " + 2 * self." + HOUR_IN_HOURS).build()
        ));
        addProperties(tester, testerDTO, dateType, DATE, Arrays.asList(
                PropertyDef.builder().name(DATE_PLUS_DAY_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(dayType).expression("self." + DATE + " + 2 * self." + DAY_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(DATE_PLUS_WEEK_IN_MILLISECONDS).entityAttributeType(millisecondType).transferAttributeType(weekType).expression("self." + DATE + " + 2 * self." + WEEK_IN_MILLISECONDS).build(),
                PropertyDef.builder().name(DATE_PLUS_DAY_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(dayType).expression("self." + DATE + " + 2 * self." + DAY_IN_SECONDS).build(),
                PropertyDef.builder().name(DATE_PLUS_WEEK_IN_SECONDS).entityAttributeType(secondType).transferAttributeType(weekType).expression("self." + DATE + " + 2 * self." + WEEK_IN_SECONDS).build(),
                PropertyDef.builder().name(DATE_PLUS_DAY_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(dayType).expression("self." + DATE + " + 2 * self." + DAY_IN_MINUTES).build(),
                PropertyDef.builder().name(DATE_PLUS_WEEK_IN_MINUTES).entityAttributeType(minuteType).transferAttributeType(weekType).expression("self." + DATE + " + 2 * self." + WEEK_IN_MINUTES).build(),
                PropertyDef.builder().name(DATE_PLUS_DAY_IN_HOURS).entityAttributeType(hourType).transferAttributeType(dayType).expression("self." + DATE + " + 2 * self." + DAY_IN_HOURS).build(),
                PropertyDef.builder().name(DATE_PLUS_WEEK_IN_HOURS).entityAttributeType(hourType).transferAttributeType(weekType).expression("self." + DATE + " + 2 * self." + WEEK_IN_HOURS).build(),
                PropertyDef.builder().name(DATE_PLUS_DAY_IN_DAYS).entityAttributeType(dayType).transferAttributeType(dayType).expression("self." + DATE + " + 2 * self." + DAY_IN_DAYS).build(),
                PropertyDef.builder().name(DATE_PLUS_WEEK_IN_DAYS).entityAttributeType(dayType).transferAttributeType(weekType).expression("self." + DATE + " + 2 * self." + WEEK_IN_DAYS).build(),
                PropertyDef.builder().name(DATE_PLUS_WEEK_IN_WEEKS).entityAttributeType(weekType).transferAttributeType(weekType).expression("self." + DATE + " + 2 * self." + WEEK_IN_WEEKS).build()
        ));
        log.debug("Data properties:{}", tester.getAllDataProperties().stream().map(p -> "\n  - " + p.getName() + " -> " + p.getGetterExpression().getExpression()).collect(Collectors.joining()));

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(timeMeasure, dateType, timestampType, timeType, nanosecondType, microsecondType, millisecondType, secondType, minuteType, hourType, dayType, weekType,
                        booleanType, integerType, tester, testerDTO).build();

        return model;
    }

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getPsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    void testOperations(JudoRuntimeFixture testFixture) {
        final LocalDate date = LocalDate.of(2019, 2, 3);
        final LocalDateTime timestamp = LocalDateTime.of(2019, 3, 4, 2, 5, 6, 123_000_000);
        final LocalTime time = LocalTime.of(2, 5, 6, 0);
        final Payload payload = map(
                DATE, date,
                TIMESTAMP, timestamp,
                TIME, time);

        payload.putAll(DURATIONS.stream().collect(Collectors.toMap(e -> e, e -> DIFFERENCE)));

        final EClass dto = testFixture.getAsmUtils().getClassByFQName(MODEL_NAME + "." + TESTER_DTO).orElseThrow();

        final Payload saved = testFixture.getDao().create(dto, payload, null);
        final UUID id = saved.getAs(testFixture.getIdProvider().getType(), testFixture.getIdProvider().getName());

        log.debug("Saved entity: {}", saved.entrySet().stream().map(e -> "\n  - " + e.getKey() + ": " + e.getValue()).collect(Collectors.joining()));
        assertEquals(date, saved.getAs(LocalDate.class, DATE));
        assertEquals(timestamp, saved.getAs(LocalDateTime.class, TIMESTAMP));
        assertEquals(time, saved.getAs(LocalTime.class, TIME));
        assertEquals(2019, saved.getAs(Integer.class, YEARS_OF_DATE));
        assertEquals(2, saved.getAs(Integer.class, MONTHS_OF_DATE));
        assertEquals(3, saved.getAs(Integer.class, DAYS_OF_DATE));
        assertEquals(2019, saved.getAs(Integer.class, YEARS_OF_TIMESTAMP));
        assertEquals(3, saved.getAs(Integer.class, MONTHS_OF_TIMESTAMP));
        assertEquals(4, saved.getAs(Integer.class, DAYS_OF_TIMESTAMP));
        assertEquals(timestamp.getHour(), saved.getAs(Integer.class, HOURS_OF_TIMESTAMP));
        assertEquals(5, saved.getAs(Integer.class, MINUTES_OF_TIMESTAMP));
        assertEquals(6, saved.getAs(Integer.class, SECONDS_OF_TIMESTAMP));
        assertEquals(123, saved.getAs(Integer.class, MILLISECONDS_OF_TIMESTAMP));

        assertEquals(2, saved.getAs(Integer.class, HOURS_OF_TIME));
        assertEquals(5, saved.getAs(Integer.class, MINUTES_OF_TIME));
        assertEquals(6, saved.getAs(Integer.class, SECONDS_OF_TIME));

        assertEquals(date, saved.getAs(LocalDate.class, DATE_CONSTRUCTED));
        assertEquals(time, saved.getAs(LocalTime.class, TIME_CONSTRUCTED));

        assertEquals(timestamp.withNano(0), saved.getAs(LocalDateTime.class, TIMESTAMP_CONSTRUCTED));

        DURATIONS.forEach(duration -> {
            log.debug("Checking saved duration {}...", duration);
            if (!MILLISECOND_IN_MILLISECONDS.equals(duration)) {
                assertEquals(DIFFERENCE, saved.getAs(Double.class, duration));
                assertEquals(Boolean.TRUE, saved.getAs(Boolean.class, duration + STORED_DURATION_UNIT_IS_VALID_POSTFIX));
            }
        });

        TIMESTAMP_ADDITIONS.entrySet().stream()
                .filter(e -> !ChronoUnit.MILLIS.equals(e.getValue())) // millisecond assertions are skipped because it is not supported yet
                .forEach(e -> {
                    log.debug("Checking saved timestamp addition {}...", e.getKey());
                    assertEquals(timestamp.plus(2 * DIFFERENCE.longValue(), e.getValue()), saved.getAs(LocalDateTime.class, e.getKey()));
                    log.debug("Checking saved timestamp difference {}...", e.getKey() + CALCULATED_DURATION_UNIT);
                    assertEquals(Double.valueOf(2 * DIFFERENCE), saved.getAs(Double.class, e.getKey() + CALCULATED_DURATION_UNIT));
                });

        TIME_ADDITIONS.entrySet().stream()
                .filter(e -> !ChronoUnit.MILLIS.equals(e.getValue())) // millisecond assertions are skipped because it is not supported yet
                .forEach(e -> {
                    log.debug("Checking saved time addition {}...", e.getKey());
                    assertEquals(time.plus(2 * DIFFERENCE.longValue(), e.getValue()), saved.getAs(LocalTime.class, e.getKey()));
                    log.debug("Checking saved time difference {}...", e.getKey() + CALCULATED_DURATION_UNIT);
                    assertEquals(Double.valueOf(2 * DIFFERENCE), saved.getAs(Double.class, e.getKey() + CALCULATED_DURATION_UNIT));
                });

        DATE_ADDITIONS.entrySet().stream()
                .filter(e -> !ChronoUnit.MILLIS.equals(e.getValue())) // millisecond assertions are skipped because it is not supported yet
                .forEach(e -> {
                    log.debug("Checking saved date addition {}...", e.getKey());
                    assertEquals(date.plus(2 * DIFFERENCE.longValue(), e.getValue()), saved.getAs(LocalDate.class, e.getKey()));
                    log.debug("Checking saved date difference {}...", e.getKey() + CALCULATED_DURATION_UNIT);
                    assertEquals(Double.valueOf(2 * DIFFERENCE), saved.getAs(Double.class, e.getKey() + CALCULATED_DURATION_UNIT));
                });

        testFixture.getDao().delete(dto, id);

        // TODO - check daylight saving (JNG-1586)
    }

    @Test
    public void testTimestampConstructionWithDate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.TimestampType timestamp = TimestampTypeBuilder.create().withName("Timestamp").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.DateType date = DateTypeBuilder.create().withName("Date").build();
        hu.blackbelt.judo.meta.esm.type.TimeType time = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType tester =
                EntityTypeBuilder.create()
                                 .withName("Tester")
                                 .withAttributes(
                                         // stored attributes
                                         createStoredAttribute("undefinedDate", date),
                                         createStoredAttribute("date", date),

                                         // with date
                                         createDerivedAttribute("timestampFromDateWithUndefined", timestamp, "Timestamp!of(self.undefinedDate)"),
                                         createDerivedAttribute("timestampFromDateWithSelf", timestamp, "Timestamp!of(self.date)"),
                                         createDerivedAttribute("timestampFromDateWithConstant", timestamp, "Timestamp!of(`2023-03-20`)"),
                                         createDerivedAttribute("timestampFromDateWithConstructor", timestamp, "Timestamp!of(Date!of(2023, 3, 20))")
                                 )
                                 .build();
        tester.setMappedEntity(tester);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(timestamp, time, date, tester).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass testerEClass = runtimeFixture.getAsmClassOpt("M._default_transferobjecttypes.Tester").orElseThrow();

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();

        Payload result = dao.create(testerEClass, map(
                "date", "2023-03-20"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertContainsAndNull(result, "timestampFromDateWithUndefined");
        LocalDateTime expectedTimestamp = LocalDateTime.parse("2023-03-20T00:00");
        assertEquals(expectedTimestamp, result.get("timestampFromDateWithSelf"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateWithConstant"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateWithConstructor"));

    }

    @Test
    public void testTimestampConstructionWithDateAndTime(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.TimestampType timestamp = TimestampTypeBuilder.create().withName("Timestamp").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.DateType date = DateTypeBuilder.create().withName("Date").build();
        hu.blackbelt.judo.meta.esm.type.TimeType time = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType tester =
                EntityTypeBuilder.create()
                                 .withName("Tester")
                                 .withAttributes(
                                         // stored attributes
                                         createStoredAttribute("undefinedDate", date),
                                         createStoredAttribute("undefinedTime", time),
                                         createStoredAttribute("date", date),
                                         createStoredAttribute("time", time),

                                         // undefined
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateUndefinedTimeUndefined", timestamp, "Timestamp!of(self.undefinedDate, self.undefinedTime)"),

                                         createDerivedAttribute("timestampFromDateAndTimeWithDateUndefinedTimeSelf", timestamp, "Timestamp!of(self.undefinedDate, self.time)"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateUndefinedTimeConstant", timestamp, "Timestamp!of(self.undefinedDate, `11:11`)"),

                                         createDerivedAttribute("timestampFromDateAndTimeWithDateSelfTimeUndefined", timestamp, "Timestamp!of(self.date, self.undefinedTime)"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateConstantTimeUndefined", timestamp, "Timestamp!of(`2023-03-20`, self.undefinedTime)"),

                                         // defined
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateSelfTimeSelf", timestamp, "Timestamp!of(self.date, self.time)"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateSelfTimeConstant", timestamp, "Timestamp!of(self.date, `11:11:11.111`)"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateSelfTimeConstructor", timestamp, "Timestamp!of(self.date, Time!of(11, 11, 11, 111))"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateConstantTimeSelf", timestamp, "Timestamp!of(`2023-03-20`, self.time)"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateConstantTimeConstant", timestamp, "Timestamp!of(`2023-03-20`, `11:11:11.111`)"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateConstantTimeConstructor", timestamp, "Timestamp!of(`2023-03-20`, Time!of(11, 11, 11, 111))"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateConstructorTimeSelf", timestamp, "Timestamp!of(Date!of(2023, 3, 20), self.time)"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateConstructorTimeConstant", timestamp, "Timestamp!of(Date!of(2023, 3, 20), `11:11:11.111`)"),
                                         createDerivedAttribute("timestampFromDateAndTimeWithDateConstructorTimeConstructor", timestamp, "Timestamp!of(Date!of(2023, 3, 20), Time!of(11, 11, 11, 111))")
                                 )
                                 .build();
        tester.setMappedEntity(tester);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(timestamp, time, date, tester).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass testerEClass = runtimeFixture.getAsmClassOpt("M._default_transferobjecttypes.Tester").orElseThrow();

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();

        Payload result = dao.create(testerEClass, map(
                "date", "2023-03-20",
                "time", "11:11:11.111"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertContainsAndNull(result, "timestampFromDateAndTimeWithDateUndefinedTimeUndefined");
        assertContainsAndNull(result, "timestampFromDateAndTimeWithDateUndefinedTimeSelf");
        assertContainsAndNull(result, "timestampFromDateAndTimeWithDateUndefinedTimeConstant");
        assertContainsAndNull(result, "timestampFromDateAndTimeWithDateSelfTimeUndefined");
        assertContainsAndNull(result, "timestampFromDateAndTimeWithDateConstantTimeUndefined");

        LocalDateTime expectedTimestamp = LocalDateTime.parse("2023-03-20T11:11:11.111");
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateSelfTimeSelf"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateSelfTimeConstant"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateSelfTimeConstructor"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateConstantTimeSelf"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateConstantTimeConstant"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateConstantTimeConstructor"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateConstructorTimeSelf"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateConstructorTimeConstant"));
        assertEquals(expectedTimestamp, result.get("timestampFromDateAndTimeWithDateConstructorTimeConstructor"));

    }

    @Test
    public void testTimestampConstructionWithListOfNumbers(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.TimestampType timestamp = TimestampTypeBuilder.create().withName("Timestamp").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.DateType date = DateTypeBuilder.create().withName("Date").build();
        hu.blackbelt.judo.meta.esm.type.TimeType time = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.NumericType integer = NumericTypeBuilder.create().withName("Integer").withPrecision(10).withScale(0).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType tester =
                EntityTypeBuilder.create()
                                 .withName("Tester")
                                 .withAttributes(
                                         createStoredAttribute("undefinedNumber", integer),
                                         createStoredAttribute("number", integer),

                                         createDerivedAttribute("timestampFromConstructorHM", timestamp, "Timestamp!of(2023, 3, 20, 11, 11)"),
                                         createDerivedAttribute("timestampFromConstructorHMS", timestamp, "Timestamp!of(2023, 3, 20, 11, 11, 11)"),
                                         createDerivedAttribute("timestampFromConstructorHMSF", timestamp, "Timestamp!of(2023, 3, 20, 11, 11, 11, 111)"),
                                         createDerivedAttribute("timestampFromConstructorHMSF1", timestamp, "Timestamp!of(2023, 3, 20, self.number, 11, 11, 111)"),
                                         createDerivedAttribute("timestampFromConstructorHMSF2", timestamp, "Timestamp!of(2023, 3, 20, self.undefinedNumber, 11, 11, 111)")
                                 )
                                 .build();
        tester.setMappedEntity(tester);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(timestamp, time, date, integer, tester).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass testerEClass = runtimeFixture.getAsmClassOpt("M._default_transferobjecttypes.Tester").orElseThrow();

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();

        Payload result = dao.create(testerEClass, map(
                "number", 11
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertContainsAndNull(result, "timestampFromConstructorHMSF2");

        assertEquals(LocalDateTime.parse("2023-03-20T11:11"), result.get("timestampFromConstructorHM"));
        assertEquals(LocalDateTime.parse("2023-03-20T11:11:11"), result.get("timestampFromConstructorHMS"));
        assertEquals(LocalDateTime.parse("2023-03-20T11:11:11.111"), result.get("timestampFromConstructorHMSF"));
        assertEquals(LocalDateTime.parse("2023-03-20T11:11:11.111"), result.get("timestampFromConstructorHMSF1"));

    }

    @Test
    public void testTimestampConstructionWithConstant(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.TimestampType timestamp = TimestampTypeBuilder.create().withName("Timestamp").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.DateType date = DateTypeBuilder.create().withName("Date").build();
        hu.blackbelt.judo.meta.esm.type.TimeType time = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType tester =
                EntityTypeBuilder.create()
                                 .withName("Tester")
                                 .withAttributes(
                                         createDerivedAttribute("timestampFromConstantHM", timestamp, "`2023-03-20T11:11`"),
                                         createDerivedAttribute("timestampFromConstantHMZ", timestamp, "`2023-03-20T11:11Z`"),
                                         createDerivedAttribute("timestampFromConstantHMP5", timestamp, "`2023-03-20T11:11+05`"),
                                         createDerivedAttribute("timestampFromConstantHMM5", timestamp, "`2023-03-20T11:11-05`"),
                                         createDerivedAttribute("timestampFromConstantHMP55", timestamp, "`2023-03-20T11:11+05:05`"),
                                         createDerivedAttribute("timestampFromConstantHMM55", timestamp, "`2023-03-20T11:11-05:05`"),
                                         createDerivedAttribute("timestampFromConstantHMS", timestamp, "`2023-03-20T11:11:11`"),
                                         createDerivedAttribute("timestampFromConstantHMSZ", timestamp, "`2023-03-20T11:11:11Z`"),
                                         createDerivedAttribute("timestampFromConstantHMSP5", timestamp, "`2023-03-20T11:11:11+05`"),
                                         createDerivedAttribute("timestampFromConstantHMSM5", timestamp, "`2023-03-20T11:11:11-05`"),
                                         createDerivedAttribute("timestampFromConstantHMSP55", timestamp, "`2023-03-20T11:11:11+05:05`"),
                                         createDerivedAttribute("timestampFromConstantHMSM55", timestamp, "`2023-03-20T11:11:11-05:05`"),
                                         createDerivedAttribute("timestampFromConstantHMSF", timestamp, "`2023-03-20T11:11:11.111`"),
                                         createDerivedAttribute("timestampFromConstantHMSFZ", timestamp, "`2023-03-20T11:11:11.111Z`"),
                                         createDerivedAttribute("timestampFromConstantHMSFP5", timestamp, "`2023-03-20T11:11:11.111+05`"),
                                         createDerivedAttribute("timestampFromConstantHMSFM5", timestamp, "`2023-03-20T11:11:11.111-05`"),
                                         createDerivedAttribute("timestampFromConstantHMSFP55", timestamp, "`2023-03-20T11:11:11.111+05:05`"),
                                         createDerivedAttribute("timestampFromConstantHMSFM55", timestamp, "`2023-03-20T11:11:11.111-05:05`")
                                 )
                                 .build();
        tester.setMappedEntity(tester);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(timestamp, time, date, tester).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass testerEClass = runtimeFixture.getAsmClassOpt("M._default_transferobjecttypes.Tester").orElseThrow();

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();

        Payload result = dao.create(testerEClass, empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        DefaultCoercer coercer = new DefaultCoercer();

        assertEquals(coercer.coerce("2023-03-20T11:11", LocalDateTime.class), result.get("timestampFromConstantHM"));
        assertEquals(coercer.coerce("2023-03-20T11:11Z", LocalDateTime.class), result.get("timestampFromConstantHMZ"));
        assertEquals(coercer.coerce("2023-03-20T11:11+05", LocalDateTime.class), result.get("timestampFromConstantHMP5"));
        assertEquals(coercer.coerce("2023-03-20T11:11-05", LocalDateTime.class), result.get("timestampFromConstantHMM5"));
        assertEquals(coercer.coerce("2023-03-20T11:11+05:05", LocalDateTime.class), result.get("timestampFromConstantHMP55"));
        assertEquals(coercer.coerce("2023-03-20T11:11-05:05", LocalDateTime.class), result.get("timestampFromConstantHMM55"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11", LocalDateTime.class), result.get("timestampFromConstantHMS"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11Z", LocalDateTime.class), result.get("timestampFromConstantHMSZ"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11+05", LocalDateTime.class), result.get("timestampFromConstantHMSP5"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11-05", LocalDateTime.class), result.get("timestampFromConstantHMSM5"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11+05:05", LocalDateTime.class), result.get("timestampFromConstantHMSP55"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11-05:05", LocalDateTime.class), result.get("timestampFromConstantHMSM55"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11.111", LocalDateTime.class), result.get("timestampFromConstantHMSF"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11.111Z", LocalDateTime.class), result.get("timestampFromConstantHMSFZ"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11.111+05", LocalDateTime.class), result.get("timestampFromConstantHMSFP5"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11.111-05", LocalDateTime.class), result.get("timestampFromConstantHMSFM5"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11.111+05:05", LocalDateTime.class), result.get("timestampFromConstantHMSFP55"));
        assertEquals(coercer.coerce("2023-03-20T11:11:11.111-05:05", LocalDateTime.class), result.get("timestampFromConstantHMSFM55"));
    }

    @Test
    public void testDateAndTimeOfTimestamp(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.TimestampType timestamp = TimestampTypeBuilder.create().withName("Timestamp").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.DateType date = DateTypeBuilder.create().withName("Date").build();
        hu.blackbelt.judo.meta.esm.type.TimeType time = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();

        TransferObjectType testTransferObject = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withAttributes(createDerivedAttribute("dateOfTimestamp", date, "M::Timestamp!of(`2022-09-19`)!date()"),
                                createDerivedAttribute("timeOfTimestamp", time, "M::Timestamp!of(`2022-09-19`)!time()"),
                                createDerivedAttribute("timeOfTimestamp1", time, "M::Timestamp!of(`2022-09-19`, `11:11:11`)!time()"),
                                createDerivedAttribute("timeOfTimestamp2", time, "M::Timestamp!of(`2022-09-19`, `11:11:11.111`)!time()"))
                .build();

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(timestamp, time, date, testTransferObject).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass tester = runtimeFixture.getAsmUtils().getClassByFQName("M.Tester").orElseThrow();

        Payload payload = runtimeFixture.getDao().getStaticFeatures(tester);
        assertEquals(LocalDate.of(2022, 9, 19), payload.getAs(LocalDate.class, "dateOfTimestamp"));
        assertEquals(LocalTime.of(0, 0, 0), payload.getAs(LocalTime.class, "timeOfTimestamp"));
        assertEquals(LocalTime.of(11, 11, 11), payload.getAs(LocalTime.class, "timeOfTimestamp1"));
        assertEquals(LocalTime.of(11, 11, 11, 111_000_000), payload.getAs(LocalTime.class, "timeOfTimestamp2"));
    }

    @Test
    public void testTimestampPlus(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.TimestampType timestamp = TimestampTypeBuilder.create().withName("Timestamp").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.NumericType integer = NumericTypeBuilder.create().withName("Integer").withPrecision(9).withScale(0).build();
        hu.blackbelt.judo.meta.esm.type.DateType date = DateTypeBuilder.create().withName("Date").build();
        hu.blackbelt.judo.meta.esm.type.TimeType time = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();

        LocalDateTime dateTime = LocalDateTime.of(2022, 9, 19, 11, 11, 11, 111_000_000);
        long dateTimeEpochMilli = dateTime.toInstant(ZoneOffset.UTC).toEpochMilli();
        String dateTimeOfDateAndTime = "`" + dateTime.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE) + "`, `" + dateTime.toLocalTime().format(DateTimeFormatter.ISO_LOCAL_TIME) + "`";
        hu.blackbelt.judo.meta.esm.structure.EntityType tester =
                EntityTypeBuilder.create()
                                 .withName("Tester")
                                 .withAttributes(
                                         createStoredAttribute("undefinedTimestamp", timestamp),
                                         createStoredAttribute("timestamp", timestamp),
                                         createStoredAttribute("integer", integer),
                                         createStoredAttribute("integerMinus", integer),

                                         // plus
                                         createDerivedAttribute("timestampPlusYears", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusYears(1)"),
                                         createDerivedAttribute("timestampPlusYears1", timestamp, "self.timestamp!plusYears(1)"),
                                         createDerivedAttribute("timestampPlusYears2", timestamp, "self.undefinedTimestamp!plusYears(1)"),
                                         createDerivedAttribute("timestampPlusYears3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusYears(1)"),
                                         createDerivedAttribute("timestampPlusYears4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusYears(self.integer)"),

                                         createDerivedAttribute("timestampPlusMonths", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusMonths(1)"),
                                         createDerivedAttribute("timestampPlusMonths1", timestamp, "self.timestamp!plusMonths(1)"),
                                         createDerivedAttribute("timestampPlusMonths2", timestamp, "self.undefinedTimestamp!plusMonths(1)"),
                                         createDerivedAttribute("timestampPlusMonths3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMonths(1)"),
                                         createDerivedAttribute("timestampPlusMonths4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMonths(self.integer)"),

                                         createDerivedAttribute("timestampPlusDays", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusDays(1)"),
                                         createDerivedAttribute("timestampPlusDays1", timestamp, "self.timestamp!plusDays(1)"),
                                         createDerivedAttribute("timestampPlusDays2", timestamp, "self.undefinedTimestamp!plusDays(1)"),
                                         createDerivedAttribute("timestampPlusDays3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusDays(1)"),
                                         createDerivedAttribute("timestampPlusDays4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusDays(self.integer)"),


                                         createDerivedAttribute("timestampPlusHours", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusHours(1)"),
                                         createDerivedAttribute("timestampPlusHours1", timestamp, "self.timestamp!plusHours(1)"),
                                         createDerivedAttribute("timestampPlusHours2", timestamp, "self.undefinedTimestamp!plusHours(1)"),
                                         createDerivedAttribute("timestampPlusHours3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusHours(1)"),
                                         createDerivedAttribute("timestampPlusHours4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusHours(self.integer)"),


                                         createDerivedAttribute("timestampPlusMinutes", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusMinutes(1)"),
                                         createDerivedAttribute("timestampPlusMinutes1", timestamp, "self.timestamp!plusMinutes(1)"),
                                         createDerivedAttribute("timestampPlusMinutes2", timestamp, "self.undefinedTimestamp!plusMinutes(1)"),
                                         createDerivedAttribute("timestampPlusMinutes3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMinutes(1)"),
                                         createDerivedAttribute("timestampPlusMinutes4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMinutes(self.integer)"),

                                         createDerivedAttribute("timestampPlusSeconds", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusSeconds(1)"),
                                         createDerivedAttribute("timestampPlusSeconds1", timestamp, "self.timestamp!plusSeconds(1)"),
                                         createDerivedAttribute("timestampPlusSeconds2", timestamp, "self.undefinedTimestamp!plusSeconds(1)"),
                                         createDerivedAttribute("timestampPlusSeconds3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusSeconds(1)"),
                                         createDerivedAttribute("timestampPlusSeconds4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusSeconds(self.integer)"),

                                         createDerivedAttribute("timestampPlusMilliseconds", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusMilliseconds(1)"),
                                         createDerivedAttribute("timestampPlusMilliseconds1", timestamp, "self.timestamp!plusMilliseconds(1)"),
                                         createDerivedAttribute("timestampPlusMilliseconds2", timestamp, "self.undefinedTimestamp!plusMilliseconds(1)"),
                                         createDerivedAttribute("timestampPlusMilliseconds3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMilliseconds(1)"),
                                         createDerivedAttribute("timestampPlusMilliseconds4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMilliseconds(self.integer)"),

                                         // minus
                                         createDerivedAttribute("timestampPlusYearsM", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusYears(-1)"),
                                         createDerivedAttribute("timestampPlusYearsM1", timestamp, "self.timestamp!plusYears(-1)"),
                                         createDerivedAttribute("timestampPlusYearsM2", timestamp, "self.undefinedTimestamp!plusYears(-1)"),
                                         createDerivedAttribute("timestampPlusYearsM3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusYears(-1)"),
                                         createDerivedAttribute("timestampPlusYearsM4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusYears(self.integerMinus)"),

                                         createDerivedAttribute("timestampPlusMonthsM", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusMonths(-1)"),
                                         createDerivedAttribute("timestampPlusMonthsM1", timestamp, "self.timestamp!plusMonths(-1)"),
                                         createDerivedAttribute("timestampPlusMonthsM2", timestamp, "self.undefinedTimestamp!plusMonths(-1)"),
                                         createDerivedAttribute("timestampPlusMonthsM3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMonths(-1)"),
                                         createDerivedAttribute("timestampPlusMonthsM4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMonths(self.integerMinus)"),

                                         createDerivedAttribute("timestampPlusDaysM", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusDays(-1)"),
                                         createDerivedAttribute("timestampPlusDaysM1", timestamp, "self.timestamp!plusDays(-1)"),
                                         createDerivedAttribute("timestampPlusDaysM2", timestamp, "self.undefinedTimestamp!plusDays(-1)"),
                                         createDerivedAttribute("timestampPlusDaysM3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusDays(-1)"),
                                         createDerivedAttribute("timestampPlusDaysM4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusDays(self.integerMinus)"),

                                         createDerivedAttribute("timestampPlusHoursM", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusHours(-1)"),
                                         createDerivedAttribute("timestampPlusHoursM1", timestamp, "self.timestamp!plusHours(-1)"),
                                         createDerivedAttribute("timestampPlusHoursM2", timestamp, "self.undefinedTimestamp!plusHours(-1)"),
                                         createDerivedAttribute("timestampPlusHoursM3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusHours(-1)"),
                                         createDerivedAttribute("timestampPlusHoursM4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusHours(self.integerMinus)"),

                                         createDerivedAttribute("timestampPlusMinutesM", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusMinutes(-1)"),
                                         createDerivedAttribute("timestampPlusMinutesM1", timestamp, "self.timestamp!plusMinutes(-1)"),
                                         createDerivedAttribute("timestampPlusMinutesM2", timestamp, "self.undefinedTimestamp!plusMinutes(-1)"),
                                         createDerivedAttribute("timestampPlusMinutesM3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMinutes(-1)"),
                                         createDerivedAttribute("timestampPlusMinutesM4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMinutes(self.integerMinus)"),

                                         createDerivedAttribute("timestampPlusSecondsM", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusSeconds(-1)"),
                                         createDerivedAttribute("timestampPlusSecondsM1", timestamp, "self.timestamp!plusSeconds(-1)"),
                                         createDerivedAttribute("timestampPlusSecondsM2", timestamp, "self.undefinedTimestamp!plusSeconds(-1)"),
                                         createDerivedAttribute("timestampPlusSecondsM3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusSeconds(-1)"),
                                         createDerivedAttribute("timestampPlusSecondsM4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusSeconds(self.integerMinus)"),

                                         createDerivedAttribute("timestampPlusMillisecondsM", timestamp, "M::Timestamp!fromMilliseconds(" + dateTimeEpochMilli + ")!plusMilliseconds(-1)"),
                                         createDerivedAttribute("timestampPlusMillisecondsM1", timestamp, "self.timestamp!plusMilliseconds(-1)"),
                                         createDerivedAttribute("timestampPlusMillisecondsM2", timestamp, "self.undefinedTimestamp!plusMilliseconds(-1)"),
                                         createDerivedAttribute("timestampPlusMillisecondsM3", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMilliseconds(-1)"),
                                         createDerivedAttribute("timestampPlusMillisecondsM4", timestamp, "M::Timestamp!of(" + dateTimeOfDateAndTime + ")!plusMilliseconds(self.integerMinus)")
                                 )
                                 .build();
        tester.setMappedEntity(tester);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(timestamp, time, date, tester, integer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass testerEClass = runtimeFixture.getAsmClassOpt("M._default_transferobjecttypes.Tester").orElseThrow();

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();

        Payload result = dao.create(testerEClass, map(
                "timestamp", dateTime,
                "integer", 1,
                "integerMinus", -1
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertEquals(dateTime.plusYears(1), result.get("timestampPlusYears"));
        assertEquals(dateTime.plusYears(1), result.get("timestampPlusYears1"));
        assertEquals(dateTime.plusYears(1), result.get("timestampPlusYears3"));
        assertEquals(dateTime.plusYears(1), result.get("timestampPlusYears4"));

        assertEquals(dateTime.plusMonths(1), result.get("timestampPlusMonths"));
        assertEquals(dateTime.plusMonths(1), result.get("timestampPlusMonths1"));
        assertEquals(dateTime.plusMonths(1), result.get("timestampPlusMonths3"));
        assertEquals(dateTime.plusMonths(1), result.get("timestampPlusMonths4"));

        assertEquals(dateTime.plusDays(1), result.get("timestampPlusDays"));
        assertEquals(dateTime.plusDays(1), result.get("timestampPlusDays1"));
        assertEquals(dateTime.plusDays(1), result.get("timestampPlusDays3"));
        assertEquals(dateTime.plusDays(1), result.get("timestampPlusDays4"));

        assertEquals(dateTime.plusHours(1), result.get("timestampPlusHours"));
        assertEquals(dateTime.plusHours(1), result.get("timestampPlusHours1"));
        assertEquals(dateTime.plusHours(1), result.get("timestampPlusHours3"));
        assertEquals(dateTime.plusHours(1), result.get("timestampPlusHours4"));

        assertEquals(dateTime.plusMinutes(1), result.get("timestampPlusMinutes"));
        assertEquals(dateTime.plusMinutes(1), result.get("timestampPlusMinutes1"));
        assertEquals(dateTime.plusMinutes(1), result.get("timestampPlusMinutes3"));
        assertEquals(dateTime.plusMinutes(1), result.get("timestampPlusMinutes4"));

        assertEquals(dateTime.plusSeconds(1), result.get("timestampPlusSeconds"));
        assertEquals(dateTime.plusSeconds(1), result.get("timestampPlusSeconds1"));
        assertEquals(dateTime.plusSeconds(1), result.get("timestampPlusSeconds3"));
        assertEquals(dateTime.plusSeconds(1), result.get("timestampPlusSeconds4"));

        assertEquals(dateTimeEpochMilli + 1, result.getAs(LocalDateTime.class, "timestampPlusMilliseconds").toInstant(ZoneOffset.UTC).toEpochMilli());
        assertEquals(dateTimeEpochMilli + 1, result.getAs(LocalDateTime.class, "timestampPlusMilliseconds1").toInstant(ZoneOffset.UTC).toEpochMilli());
        assertEquals(dateTimeEpochMilli + 1, result.getAs(LocalDateTime.class, "timestampPlusMilliseconds3").toInstant(ZoneOffset.UTC).toEpochMilli());
        assertEquals(dateTimeEpochMilli + 1, result.getAs(LocalDateTime.class, "timestampPlusMilliseconds4").toInstant(ZoneOffset.UTC).toEpochMilli());

        assertEquals(dateTime.minusYears(1), result.get("timestampPlusYearsM"));
        assertEquals(dateTime.minusYears(1), result.get("timestampPlusYearsM1"));
        assertEquals(dateTime.minusYears(1), result.get("timestampPlusYearsM3"));
        assertEquals(dateTime.minusYears(1), result.get("timestampPlusYearsM4"));

        assertEquals(dateTime.minusMonths(1), result.get("timestampPlusMonthsM"));
        assertEquals(dateTime.minusMonths(1), result.get("timestampPlusMonthsM1"));
        assertEquals(dateTime.minusMonths(1), result.get("timestampPlusMonthsM3"));
        assertEquals(dateTime.minusMonths(1), result.get("timestampPlusMonthsM4"));

        assertEquals(dateTime.minusDays(1), result.get("timestampPlusDaysM"));
        assertEquals(dateTime.minusDays(1), result.get("timestampPlusDaysM1"));
        assertEquals(dateTime.minusDays(1), result.get("timestampPlusDaysM3"));
        assertEquals(dateTime.minusDays(1), result.get("timestampPlusDaysM4"));

        assertEquals(dateTime.minusHours(1), result.get("timestampPlusHoursM"));
        assertEquals(dateTime.minusHours(1), result.get("timestampPlusHoursM1"));
        assertEquals(dateTime.minusHours(1), result.get("timestampPlusHoursM3"));
        assertEquals(dateTime.minusHours(1), result.get("timestampPlusHoursM4"));

        assertEquals(dateTime.minusMinutes(1), result.get("timestampPlusMinutesM"));
        assertEquals(dateTime.minusMinutes(1), result.get("timestampPlusMinutesM1"));
        assertEquals(dateTime.minusMinutes(1), result.get("timestampPlusMinutesM3"));
        assertEquals(dateTime.minusMinutes(1), result.get("timestampPlusMinutesM4"));

        assertEquals(dateTime.minusSeconds(1), result.get("timestampPlusSecondsM"));
        assertEquals(dateTime.minusSeconds(1), result.get("timestampPlusSecondsM1"));
        assertEquals(dateTime.minusSeconds(1), result.get("timestampPlusSecondsM3"));
        assertEquals(dateTime.minusSeconds(1), result.get("timestampPlusSecondsM4"));

        assertEquals(dateTimeEpochMilli - 1, result.getAs(LocalDateTime.class, "timestampPlusMillisecondsM").toInstant(ZoneOffset.UTC).toEpochMilli());
        assertEquals(dateTimeEpochMilli - 1, result.getAs(LocalDateTime.class, "timestampPlusMillisecondsM1").toInstant(ZoneOffset.UTC).toEpochMilli());
        assertEquals(dateTimeEpochMilli - 1, result.getAs(LocalDateTime.class, "timestampPlusMillisecondsM3").toInstant(ZoneOffset.UTC).toEpochMilli());
        assertEquals(dateTimeEpochMilli - 1, result.getAs(LocalDateTime.class, "timestampPlusMillisecondsM4").toInstant(ZoneOffset.UTC).toEpochMilli());

        assertContainsAndNull(result, "timestampPlusYears2");
        assertContainsAndNull(result, "timestampPlusMonths2");
        assertContainsAndNull(result, "timestampPlusDays2");
        assertContainsAndNull(result, "timestampPlusHours2");
        assertContainsAndNull(result, "timestampPlusMinutes2");
        assertContainsAndNull(result, "timestampPlusSeconds2");
        assertContainsAndNull(result, "timestampPlusMilliseconds2");

        assertContainsAndNull(result, "timestampPlusYearsM2");
        assertContainsAndNull(result, "timestampPlusMonthsM2");
        assertContainsAndNull(result, "timestampPlusDaysM2");
        assertContainsAndNull(result, "timestampPlusHoursM2");
        assertContainsAndNull(result, "timestampPlusMinutesM2");
        assertContainsAndNull(result, "timestampPlusSecondsM2");
        assertContainsAndNull(result, "timestampPlusMillisecondsM2");
    }

    @Test
    public void testTimeConversion(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.TimeType time = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.NumericType integer = NumericTypeBuilder.create().withName("Integer").withScale(0).withPrecision(15).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType testEntity = EntityTypeBuilder.create()
                .withName("Tester")
                .withAttributes(
                        // stored attributes
                        createStoredAttribute("timeHM", time),
                        createStoredAttribute("timeHMS", time),
                        createStoredAttribute("timeHMSF", time),
                        createStoredAttribute("undefinedTime", time),
                        createStoredAttribute("undefinedNumber", integer),

                        // undefined
                        createDerivedAttribute("undefinedAsSeconds", integer, "self.undefinedTime!asMilliseconds()"),
                        createDerivedAttribute("undefinedFromMilliseconds", time, "Time!fromMilliseconds(self.undefinedNumber)"),

                        // asMilliseconds
                        createDerivedAttribute("timeHMAsMilliseconds", integer, "`11:11`!asMilliseconds()"),
                        createDerivedAttribute("timeOfHMAsMilliseconds", integer, "Time!of(11, 11)!asMilliseconds()"),
                        createDerivedAttribute("timeSelfHMAsMilliseconds", integer, "self.timeHM!asMilliseconds()"),

                        createDerivedAttribute("timeHMSAsMilliseconds", integer, "`11:11:11`!asMilliseconds()"),
                        createDerivedAttribute("timeOfHMSAsMilliseconds", integer, "Time!of(11, 11, 11)!asMilliseconds()"),
                        createDerivedAttribute("timeSelfHMSAsMilliseconds", integer, "self.timeHMS!asMilliseconds()"),

                        createDerivedAttribute("timeHMSFAsMilliseconds", integer, "`11:11:11.111`!asMilliseconds()"),
                        createDerivedAttribute("timeOfHMSFAsMilliseconds", integer, "Time!of(11, 11, 11, 111)!asMilliseconds()"),
                        createDerivedAttribute("timeSelfHMSFAsMilliseconds", integer, "self.timeHMSF!asMilliseconds()"),

                        // fromMilliseconds
                        createDerivedAttribute("timeFromMilliseconds", time, "Time!fromMilliseconds(40271111)"),
                        createDerivedAttribute("timeFromMilliseconds1", time, "Time!fromMilliseconds(`11:11:11.111`!asMilliseconds())")
                )
                .build();
        testEntity.setMappedEntity(testEntity);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(time, integer, testEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass tester = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.Tester").orElseThrow();

        LocalTime timeHM = LocalTime.parse("11:11");
        LocalTime timeHMS = LocalTime.parse("11:11:11");
        LocalTime timeHMSF = LocalTime.parse("11:11:11.111");
        Payload payload = runtimeFixture.getDao().create(tester, map(
                "timeHM", timeHM,
                "timeHMS", timeHMS,
                "timeHMSF", timeHMSF
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertEquals(timeHM, payload.get("timeHM"));
        long timeHMMillis = timeHM.toNanoOfDay() / 1_000_000;
        assertEquals(timeHMMillis, payload.get("timeHMAsMilliseconds"));
        assertEquals(timeHMMillis, payload.get("timeOfHMAsMilliseconds"));
        assertEquals(timeHMMillis, payload.get("timeSelfHMAsMilliseconds"));

        assertEquals(timeHMS, payload.get("timeHMS"));
        long timeHMSMillis = timeHMS.toNanoOfDay() / 1_000_000;
        assertEquals(timeHMSMillis, payload.get("timeHMSAsMilliseconds"));
        assertEquals(timeHMSMillis, payload.get("timeOfHMSAsMilliseconds"));
        assertEquals(timeHMSMillis, payload.get("timeSelfHMSAsMilliseconds"));

        assertEquals(timeHMSF, payload.get("timeHMSF"));
        long timeHMSFMillis = timeHMSF.toNanoOfDay() / 1_000_000;
        assertEquals(timeHMSFMillis, payload.get("timeHMSFAsMilliseconds"));
        assertEquals(timeHMSFMillis, payload.get("timeOfHMSFAsMilliseconds"));
        assertEquals(timeHMSFMillis, payload.get("timeSelfHMSFAsMilliseconds"));

        assertEquals(timeHMSF, payload.get("timeFromMilliseconds"));
        assertEquals(timeHMSF, payload.get("timeFromMilliseconds1"));
        assertNull(payload.get("undefinedAsSeconds"));
        assertNull(payload.get("undefinedFromMilliseconds"));
    }

    @Test
    public void testDayExtractionOfDate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.DateType date = DateTypeBuilder.create().withName("Date").build();
        hu.blackbelt.judo.meta.esm.type.NumericType integer = NumericTypeBuilder.create().withName("Integer").withScale(0).withPrecision(15).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType testEntity = EntityTypeBuilder.create()
                .withName("Tester")
                .withAttributes(
                        createStoredAttribute("undefinedDate", date),
                        
                        createStoredAttribute("dateYear", date),
                        createStoredAttribute("dateMonday", date),
                        createStoredAttribute("dateTuesday", date),
                        createStoredAttribute("dateWednesday", date),
                        createStoredAttribute("dateThursday", date),
                        createStoredAttribute("dateFriday", date),
                        createStoredAttribute("dateSaturday", date),
                        createStoredAttribute("dateSunday", date),

                        createDerivedAttribute("undefinedDayOfWeek", integer, "self.undefinedDate!dayOfWeek()"),
                        createDerivedAttribute("undefinedDayOfYear", integer, "self.undefinedDate!dayOfYear()"),
                        
                        createDerivedAttribute("dayOfYear", integer, "`2022-10-07`!dayOfYear()"),
                        createDerivedAttribute("dayOfYear1", integer, "self.dateYear!dayOfYear()"),
                        createDerivedAttribute("dayOfWeekMonday", integer, "`2022-10-03`!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekMonday1", integer, "self.dateMonday!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekTuesday", integer, "`2022-10-04`!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekTuesday1", integer, "self.dateTuesday!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekWednesday", integer, "`2022-10-05`!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekWednesday1", integer, "self.dateWednesday!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekThursday", integer, "`2022-10-06`!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekThursday1", integer, "self.dateThursday!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekFriday", integer, "`2022-10-07`!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekFriday1", integer, "self.dateFriday!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekSaturday", integer, "`2022-10-08`!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekSaturday1", integer, "self.dateSaturday!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekSunday", integer, "`2022-10-09`!dayOfWeek()"),
                        createDerivedAttribute("dayOfWeekSunday1", integer, "self.dateSunday!dayOfWeek()")
                )
                .build();
        testEntity.setMappedEntity(testEntity);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(date, integer, testEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass tester = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.Tester").orElseThrow();

        Payload payload = runtimeFixture.getDao().create(tester, map(
                "dateYear", "2022-10-07",
                "dateMonday", "2022-10-03",
                "dateTuesday", "2022-10-04",
                "dateWednesday", "2022-10-05",
                "dateThursday", "2022-10-06",
                "dateFriday", "2022-10-07",
                "dateSaturday", "2022-10-08",
                "dateSunday", "2022-10-09"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertEquals(280L, payload.get("dayOfYear"));
        assertEquals(280L, payload.get("dayOfYear1"));
        assertEquals(1L, payload.get("dayOfWeekMonday"));
        assertEquals(1L, payload.get("dayOfWeekMonday1"));
        assertEquals(2L, payload.get("dayOfWeekTuesday"));
        assertEquals(2L, payload.get("dayOfWeekTuesday1"));
        assertEquals(3L, payload.get("dayOfWeekWednesday"));
        assertEquals(3L, payload.get("dayOfWeekWednesday1"));
        assertEquals(4L, payload.get("dayOfWeekThursday"));
        assertEquals(4L, payload.get("dayOfWeekThursday1"));
        assertEquals(5L, payload.get("dayOfWeekFriday"));
        assertEquals(5L, payload.get("dayOfWeekFriday1"));
        assertEquals(6L, payload.get("dayOfWeekSaturday"));
        assertEquals(6L, payload.get("dayOfWeekSaturday1"));
        assertEquals(7L, payload.get("dayOfWeekSunday"));
        assertEquals(7L, payload.get("dayOfWeekSunday1"));
    }

    @Test
    public void testDateAndTimeConstruction(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.TimeType timeType = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.DateType dateType = DateTypeBuilder.create().withName("Date").build();

        hu.blackbelt.judo.meta.esm.structure.EntityType testEntity =
                EntityTypeBuilder.create()
                                 .withName("Tester")
                                 .withAttributes(
                                         createDerivedAttribute("timeHM", timeType, "`11:11`"),
                                         createDerivedAttribute("timeHM2", timeType, "Time!of(11, 11)"),

                                         createDerivedAttribute("timeHMS", timeType, "`11:11:11`"),
                                         createDerivedAttribute("timeHMS2", timeType, "Time!of(11, 11, 11)"),

                                         createDerivedAttribute("timeHMSF", timeType, "`11:11:11.111`"),
                                         createDerivedAttribute("timeHMSF2", timeType, "Time!of(11, 11, 11, 111)"),

                                         createDerivedAttribute("date", dateType, "`2022-10-10`"),
                                         createDerivedAttribute("date1", dateType, "Date!of(2022, 10, 10)")
                                 )
                                 .build();
        testEntity.setMappedEntity(testEntity);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(timeType, dateType, testEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass testerEClass = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.Tester").orElseThrow();

        Payload payload = runtimeFixture.getDao().create(testerEClass, empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertEquals(LocalTime.of(11, 11), payload.getAs(LocalTime.class, "timeHM"));
        assertEquals(LocalTime.of(11, 11), payload.getAs(LocalTime.class, "timeHM2"));
        assertEquals(LocalTime.of(11, 11, 11), payload.getAs(LocalTime.class, "timeHMS"));
        assertEquals(LocalTime.of(11, 11, 11), payload.getAs(LocalTime.class, "timeHMS2"));
        assertEquals(LocalTime.of(11, 11, 11, 111_000_000), payload.getAs(LocalTime.class, "timeHMSF"));
        assertEquals(LocalTime.of(11, 11, 11, 111_000_000), payload.getAs(LocalTime.class, "timeHMSF2"));
        assertEquals(LocalDate.of(2022, 10, 10), payload.getAs(LocalDate.class, "date"));
        assertEquals(LocalDate.of(2022, 10, 10), payload.getAs(LocalDate.class, "date1"));

    }

    private static DataMember createStoredAttribute(String name, hu.blackbelt.judo.meta.esm.type.Primitive dataType) {
        return DataMemberBuilder.create()
                                .withName(name)
                                .withDataType(dataType)
                                .withMemberType(MemberType.STORED)
                                .build();
    }

    private static DataMember createDerivedAttribute(String name, hu.blackbelt.judo.meta.esm.type.Primitive dataType, String getterExpression) {
        return DataMemberBuilder.create()
                                .withName(name)
                                .withDataType(dataType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression(getterExpression)
                                .build();
    }

    private static void assertContainsAndNull(Payload payload, Object key) {
        assertTrue(payload.containsKey(key));
        assertNull(payload.get(key));
    }

}
