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
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.DateType;
import hu.blackbelt.judo.meta.esm.measure.DurationType;
import hu.blackbelt.judo.meta.esm.type.EnumerationType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.meta.esm.type.TimeType;
import hu.blackbelt.judo.meta.esm.type.TimestampType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MappedTransferFunctionsTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testStringFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("StringEntity").withAttributes(nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("StringTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("lowerName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.name!lowerCase()").build(),
                        newDataMemberBuilder().withName("upperName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.name!upperCase()").build(),
                        newDataMemberBuilder().withName("nameLength").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.name!length()").build(),
                        newDataMemberBuilder().withName("trimmedName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.name!trim()").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".StringTransfer").orElseThrow();

        final Payload created = runtimeFixture.getDao().create(transferType, map("name", "  Hello World  "), null);

        assertThat(created.getAs(String.class, "lowerName"), equalTo("  hello world  "));
        assertThat(created.getAs(String.class, "upperName"), equalTo("  HELLO WORLD  "));
        assertThat(created.getAs(Integer.class, "nameLength"), equalTo(15));
        assertThat(created.getAs(String.class, "trimmedName"), equalTo("Hello World"));
    }

    @Test
    public void testNumericFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType decimalType = newNumericTypeBuilder().withName("Decimal").withPrecision(15).withScale(4).build();

        final DataMember valueAttr = newDataMemberBuilder().withName("value").withDataType(decimalType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("NumEntity").withAttributes(valueAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("NumTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("value").withDataType(decimalType).withMemberType(MAPPED).withBinding(valueAttr).build(),
                        newDataMemberBuilder().withName("rounded").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.value!round()").build(),
                        newDataMemberBuilder().withName("absValue").withDataType(decimalType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.value!abs()").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, decimalType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".NumTransfer").orElseThrow();

        final Payload created = runtimeFixture.getDao().create(transferType, map("value", -3.7), null);
        assertThat(created.getAs(Integer.class, "rounded"), equalTo(-4));

        // Verify absolute value
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType,
                created.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).orElseThrow();
        assertNotNull(read.get("absValue"));
    }

    @Test
    public void testCollectionFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember itemName = newDataMemberBuilder().withName("itemName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember points = newDataMemberBuilder().withName("points").withDataType(integerType).withMemberType(STORED).build();

        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(itemName, points).build();
        itemEntity.setMapping(newMappingBuilder().withTarget(itemEntity).build());

        final DataMember collectorName = newDataMemberBuilder().withName("collectorName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("items")
                .withTarget(itemEntity)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();

        final EntityType collectorEntity = newEntityTypeBuilder()
                .withName("Collector")
                .withAttributes(collectorName)
                .withRelations(items)
                .build();
        collectorEntity.setMapping(newMappingBuilder().withTarget(collectorEntity).build());

        // Transfer with collection aggregation functions
        final TransferObjectType collectorTransfer = newTransferObjectTypeBuilder()
                .withName("CollectorTransfer")
                .withMappedEntity(collectorEntity)
                .withAttributes(
                        newDataMemberBuilder().withName("collectorName").withDataType(stringType).withMemberType(MAPPED).withBinding(collectorName).build(),
                        newDataMemberBuilder().withName("itemCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!count()").build(),
                        newDataMemberBuilder().withName("totalPoints").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!sum(i | i.points)").build(),
                        newDataMemberBuilder().withName("minPoints").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!min(i | i.points)").build(),
                        newDataMemberBuilder().withName("maxPoints").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!max(i | i.points)").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("items").withTarget(itemEntity)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(items).withRelationKind(COMPOSITION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, itemEntity, collectorEntity, collectorTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass collectorTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(collectorTransferType, map(
                "collectorName", "C1",
                "items", List.of(
                        map("itemName", "I1", "points", 10),
                        map("itemName", "I2", "points", 20),
                        map("itemName", "I3", "points", 30)
                )
        ), null);

        final Payload read = runtimeFixture.getDao().getByIdentifier(collectorTransferType, created.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(Integer.class, "itemCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "totalPoints"), equalTo(60));
        assertThat(read.getAs(Integer.class, "minPoints"), equalTo(10));
        assertThat(read.getAs(Integer.class, "maxPoints"), equalTo(30));
    }

    // ── 4. Boolean functions ──────────────────────────────────────────────────

    @Test
    public void testBooleanFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember flag = newDataMemberBuilder().withName("flag").withDataType(booleanType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("BoolEntity").withAttributes(flag).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("BoolTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("flag").withDataType(booleanType).withMemberType(MAPPED).withBinding(flag).build(),
                        newDataMemberBuilder().withName("flagAsString").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.flag!asString()").build(),
                        newDataMemberBuilder().withName("notFlag").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("not self.flag").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".BoolTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p = runtimeFixture.getDao().create(transferType, map("flag", true), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, p.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "flagAsString"), equalTo("true"));
        assertThat(read.getAs(Boolean.class, "notFlag"), equalTo(false));

        Payload p2 = runtimeFixture.getDao().create(transferType, map("flag", false), null);
        Payload read2 = runtimeFixture.getDao().getByIdentifier(transferType, p2.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read2.getAs(String.class, "flagAsString"), equalTo("false"));
        assertThat(read2.getAs(Boolean.class, "notFlag"), equalTo(true));
    }

    // ── 5. Kleene logic ──────────────────────────────────────────────────────

    @Test
    public void testKleeneLogicOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final EntityType entity = newEntityTypeBuilder().withName("KleeneEntity").build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("KleeneTransfer").withMappedEntity(entity)
                .withAttributes(
                        // true or false = true
                        newDataMemberBuilder().withName("trueOrFalse").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("true or false").build(),
                        // false or false = false
                        newDataMemberBuilder().withName("falseOrFalse").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("false or false").build(),
                        // true and false = false
                        newDataMemberBuilder().withName("trueAndFalse").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("true and false").build(),
                        // true and true = true
                        newDataMemberBuilder().withName("trueAndTrue").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("true and true").build(),
                        // true xor false = true
                        newDataMemberBuilder().withName("trueXorFalse").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("true xor false").build(),
                        // true xor true = false
                        newDataMemberBuilder().withName("trueXorTrue").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("true xor true").build(),
                        // true implies false = false
                        newDataMemberBuilder().withName("trueImpliesFalse").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("true implies false").build(),
                        // false implies false = true
                        newDataMemberBuilder().withName("falseImpliesFalse").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("false implies false").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(booleanType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".KleeneTransfer").orElseThrow();
        Payload p = runtimeFixture.getDao().create(transferType, map(), null);
        final String idName = runtimeFixture.getIdProvider().getName();
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, p.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(Boolean.class, "trueOrFalse"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "falseOrFalse"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "trueAndFalse"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "trueAndTrue"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "trueXorFalse"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "trueXorTrue"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "trueImpliesFalse"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "falseImpliesFalse"), equalTo(true));
    }

    // ── 6. Date functions ─────────────────────────────────────────────────────

    @Test
    public void testDateFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();

        final DataMember dateAttr = newDataMemberBuilder().withName("d").withDataType(dateType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("DateEntity").withAttributes(dateAttr).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("DateTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("d").withDataType(dateType).withMemberType(MAPPED).withBinding(dateAttr).build(),
                        newDataMemberBuilder().withName("dateAsString").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.d!asString()").build(),
                        newDataMemberBuilder().withName("year").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.d!year()").build(),
                        newDataMemberBuilder().withName("month").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.d!month()").build(),
                        newDataMemberBuilder().withName("day").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.d!day()").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, dateType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DateTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p = runtimeFixture.getDao().create(transferType, map("d", LocalDate.of(2023, 3, 15)), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, p.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(String.class, "dateAsString"), equalTo("2023-03-15"));
        assertThat(read.getAs(Integer.class, "year"), equalTo(2023));
        assertThat(read.getAs(Integer.class, "month"), equalTo(3));
        assertThat(read.getAs(Integer.class, "day"), equalTo(15));
    }

    // ── 7. Time functions ─────────────────────────────────────────────────────

    @Test
    public void testTimeFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final TimeType timeType = newTimeTypeBuilder().withName("Time").withBaseUnit(DurationType.SECOND).build();

        final DataMember timeAttr = newDataMemberBuilder().withName("t").withDataType(timeType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("TimeEntity").withAttributes(timeAttr).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TimeTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("t").withDataType(timeType).withMemberType(MAPPED).withBinding(timeAttr).build(),
                        newDataMemberBuilder().withName("timeAsString").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.t!asString()").build(),
                        newDataMemberBuilder().withName("hour").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.t!hour()").build(),
                        newDataMemberBuilder().withName("minute").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.t!minute()").build(),
                        newDataMemberBuilder().withName("second").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.t!second()").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, timeType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TimeTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p = runtimeFixture.getDao().create(transferType, map("t", LocalTime.of(14, 30, 45)), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, p.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(String.class, "timeAsString"), equalTo("14:30:45"));
        assertThat(read.getAs(Integer.class, "hour"), equalTo(14));
        assertThat(read.getAs(Integer.class, "minute"), equalTo(30));
        assertThat(read.getAs(Integer.class, "second"), equalTo(45));
    }

    // ── 8. Timestamp functions ────────────────────────────────────────────────

    @Test
    public void testTimestampFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.SECOND).build();

        final DataMember tsAttr = newDataMemberBuilder().withName("ts").withDataType(timestampType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("TsEntity").withAttributes(tsAttr).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TsTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("ts").withDataType(timestampType).withMemberType(MAPPED).withBinding(tsAttr).build(),
                        newDataMemberBuilder().withName("year").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.ts!year()").build(),
                        newDataMemberBuilder().withName("month").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.ts!month()").build(),
                        newDataMemberBuilder().withName("day").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.ts!day()").build(),
                        newDataMemberBuilder().withName("hour").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.ts!hour()").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, timestampType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TsTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p = runtimeFixture.getDao().create(transferType, map("ts", LocalDateTime.of(2023, 7, 20, 15, 30, 0)), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, p.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(Integer.class, "year"), equalTo(2023));
        assertThat(read.getAs(Integer.class, "month"), equalTo(7));
        assertThat(read.getAs(Integer.class, "day"), equalTo(20));
        assertThat(read.getAs(Integer.class, "hour"), equalTo(15));
    }

    // ── 9. Timestamp as string ────────────────────────────────────────────────

    @Test
    public void testTimestampAsStringOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.SECOND).build();

        final DataMember tsAttr = newDataMemberBuilder().withName("ts").withDataType(timestampType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("TsStrEntity").withAttributes(tsAttr).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TsStrTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("ts").withDataType(timestampType).withMemberType(MAPPED).withBinding(tsAttr).build(),
                        newDataMemberBuilder().withName("tsAsString").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.ts!asString()").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, timestampType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TsStrTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p = runtimeFixture.getDao().create(transferType, map("ts", LocalDateTime.of(2023, 7, 20, 15, 30, 0)), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, p.getAs(UUID.class, idName)).orElseThrow();

        String tsStr = read.getAs(String.class, "tsAsString");
        assertNotNull(tsStr);
        assertTrue(tsStr.contains("2023"));
        assertTrue(tsStr.contains("07"));
        assertTrue(tsStr.contains("20"));
    }

    // ── 10. Enum functions ────────────────────────────────────────────────────

    @Test
    public void testEnumFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EnumerationType colorType = newEnumerationTypeBuilder().withName("Color")
                .withMembers(
                        newEnumerationMemberBuilder().withName("RED").withOrdinal(0).build(),
                        newEnumerationMemberBuilder().withName("GREEN").withOrdinal(1).build(),
                        newEnumerationMemberBuilder().withName("BLUE").withOrdinal(2).build())
                .build();

        final DataMember color = newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ColorEntity").withAttributes(color).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ColorTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(MAPPED).withBinding(color).build(),
                        newDataMemberBuilder().withName("colorAsString").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.color!asString()").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, colorType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ColorTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p = runtimeFixture.getDao().create(transferType, map("color", 0), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, p.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(String.class, "colorAsString"), equalTo("RED"));
    }

    // ── 11. Instance functions (typeOf/kindOf) ────────────────────────────────

    @Test
    public void testInstanceFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Parent entity
        final DataMember parentName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType parent = newEntityTypeBuilder().withName("Parent").withAttributes(parentName).build();
        parent.setMapping(newMappingBuilder().withTarget(parent).build());

        // Child extends Parent
        final EntityType child = newEntityTypeBuilder().withName("Child")
                .withGeneralizations(newGeneralizationBuilder().withTarget(parent).build()).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        // Test entity with reference to Parent
        final OneWayRelationMember ref = newOneWayRelationMemberBuilder()
                .withName("item").withTarget(parent).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final EntityType tester = newEntityTypeBuilder().withName("Tester").withRelations(ref).build();
        tester.setMapping(newMappingBuilder().withTarget(tester).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TesterTransfer").withMappedEntity(tester)
                .withAttributes(
                        newDataMemberBuilder().withName("isChild").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.item!kindOf(M::Child)").build(),
                        newDataMemberBuilder().withName("isParentType").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.item!typeOf(M::Parent)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("item").withTarget(parent)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(ref).withRelationKind(RelationKind.ASSOCIATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, parent, child, tester, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TesterTransfer").orElseThrow();
        final EClass parentDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Parent").orElseThrow();
        final EClass childDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Child").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create a Child instance and set it as the item
        Payload childPayload = runtimeFixture.getDao().create(childDto, map("name", "ChildInst"), null);
        UUID childId = childPayload.getAs(UUID.class, idName);

        Payload t = runtimeFixture.getDao().create(transferType, map(), null);
        UUID tId = t.getAs(UUID.class, idName);
        runtimeFixture.getDao().setReference(
                transferType.getEAllReferences().stream().filter(r -> "item".equals(r.getName())).findFirst().orElseThrow(),
                tId, List.of(childId));

        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, tId).orElseThrow();
        assertThat(read.getAs(Boolean.class, "isChild"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "isParentType"), equalTo(false)); // typeOf is exact match, Child != Parent
    }

    // ── 12. Boolean aggregator functions ──────────────────────────────────────

    @Test
    public void testBooleanAggregatorFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember bAttr = newDataMemberBuilder().withName("b").withDataType(booleanType).withMemberType(STORED).build();
        final EntityType booler = newEntityTypeBuilder().withName("Booler").withAttributes(bAttr).build();
        booler.setMapping(newMappingBuilder().withTarget(booler).build());

        // Tester with derived boolean aggregations over all Booler instances
        final EntityType tester = newEntityTypeBuilder().withName("BoolTester").build();
        tester.setMapping(newMappingBuilder().withTarget(tester).build());

        final TransferObjectType testerTransfer = newTransferObjectTypeBuilder()
                .withName("BoolTesterTransfer").withMappedEntity(tester)
                .withAttributes(
                        newDataMemberBuilder().withName("anyTrue").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("M::Booler!anyTrue(b | b.b)").build(),
                        newDataMemberBuilder().withName("allTrue").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("M::Booler!allTrue(b | b.b)").build(),
                        newDataMemberBuilder().withName("anyFalse").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("M::Booler!anyFalse(b | b.b)").build(),
                        newDataMemberBuilder().withName("allFalse").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("M::Booler!allFalse(b | b.b)").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(booleanType, booler, tester, testerTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass boolerDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Booler").orElseThrow();
        final EClass testerType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".BoolTesterTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload t = runtimeFixture.getDao().create(testerType, map(), null);
        UUID tId = t.getAs(UUID.class, idName);

        // No boolers: anyTrue=F, allTrue=T, anyFalse=F, allFalse=T
        Payload read = runtimeFixture.getDao().getByIdentifier(testerType, tId).orElseThrow();
        assertThat(read.getAs(Boolean.class, "anyTrue"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "allTrue"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "anyFalse"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "allFalse"), equalTo(true));

        // Add one true booler: anyTrue=T, allTrue=T, anyFalse=F, allFalse=F
        runtimeFixture.getDao().create(boolerDto, map("b", true), null);
        read = runtimeFixture.getDao().getByIdentifier(testerType, tId).orElseThrow();
        assertThat(read.getAs(Boolean.class, "anyTrue"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "allTrue"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "anyFalse"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "allFalse"), equalTo(false));

        // Add one false booler: anyTrue=T, allTrue=F, anyFalse=T, allFalse=F
        runtimeFixture.getDao().create(boolerDto, map("b", false), null);
        read = runtimeFixture.getDao().getByIdentifier(testerType, tId).orElseThrow();
        assertThat(read.getAs(Boolean.class, "anyTrue"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "allTrue"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "anyFalse"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "allFalse"), equalTo(false));
    }

    // ── 13. Member function ───────────────────────────────────────────────────

    @Test
    public void testMemberFunctionOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(name).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        // Tester: has a single item and a collection of items
        final OneWayRelationMember member = newOneWayRelationMemberBuilder()
                .withName("member").withTarget(item).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final OneWayRelationMember members = newOneWayRelationMemberBuilder()
                .withName("members").withTarget(item).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final EntityType tester = newEntityTypeBuilder().withName("MemberTester")
                .withRelations(member, members).build();
        tester.setMapping(newMappingBuilder().withTarget(tester).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("MemberTesterTransfer").withMappedEntity(tester)
                .withAttributes(
                        newDataMemberBuilder().withName("isMember").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.member!memberOf(self.members)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("member").withTarget(item)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(member).withRelationKind(RelationKind.ASSOCIATION).build(),
                        newOneWayRelationMemberBuilder().withName("members").withTarget(item)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(members).withRelationKind(RelationKind.ASSOCIATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, item, tester, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MemberTesterTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload i1 = runtimeFixture.getDao().create(itemDto, map("name", "I1"), null);
        Payload i2 = runtimeFixture.getDao().create(itemDto, map("name", "I2"), null);
        UUID i1Id = i1.getAs(UUID.class, idName);
        UUID i2Id = i2.getAs(UUID.class, idName);

        Payload t = runtimeFixture.getDao().create(transferType, map(), null);
        UUID tId = t.getAs(UUID.class, idName);

        // Set member to i1, members to [i1, i2]
        runtimeFixture.getDao().setReference(
                transferType.getEAllReferences().stream().filter(r -> "member".equals(r.getName())).findFirst().orElseThrow(),
                tId, List.of(i1Id));
        runtimeFixture.getDao().addReferences(
                transferType.getEAllReferences().stream().filter(r -> "members".equals(r.getName())).findFirst().orElseThrow(),
                tId, List.of(i1Id, i2Id));

        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, tId).orElseThrow();
        assertThat(read.getAs(Boolean.class, "isMember"), equalTo(true));
    }

    // ── 14. First function ────────────────────────────────────────────────────

    @Test
    public void testFirstFunctionOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember childName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember age = newDataMemberBuilder().withName("age").withDataType(integerType).withMemberType(STORED).build();
        final EntityType child = newEntityTypeBuilder().withName("Child").withAttributes(childName, age).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        // Container with children and a derived "first" relation (items with min age)
        final OneWayRelationMember childrenField = newOneWayRelationMemberBuilder()
                .withName("childrenField").withTarget(child).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(RelationKind.COMPOSITION).build();
        final OneWayRelationMember firstChildren = newOneWayRelationMemberBuilder()
                .withName("firstChildren").withTarget(child).withLower(0).withUpper(-1)
                .withMemberType(MemberType.DERIVED).withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression("self.childrenField!heads(f | f.age)").build();
        final EntityType container = newEntityTypeBuilder().withName("Container")
                .withRelations(childrenField, firstChildren).build();
        container.setMapping(newMappingBuilder().withTarget(container).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ContainerTransfer").withMappedEntity(container)
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("childrenField").withTarget(child)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(childrenField)
                                .withRelationKind(RelationKind.COMPOSITION).build(),
                        newOneWayRelationMemberBuilder().withName("firstChildren").withTarget(child)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(firstChildren)
                                .withRelationKind(RelationKind.ASSOCIATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, child, container, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ContainerTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create container with 5 children: ages 33, 23, 23, 46, 46
        Payload p = runtimeFixture.getDao().create(transferType, map(
                "childrenField", List.of(
                        map("name", "A", "age", 33),
                        map("name", "B", "age", 23),
                        map("name", "C", "age", 23),
                        map("name", "D", "age", 46),
                        map("name", "E", "age", 46))), null);

        // first(f | f.age) returns all children with min age (23) → 2 items
        var firstRef = transferType.getEAllReferences().stream()
                .filter(r -> "firstChildren".equals(r.getName())).findFirst().orElseThrow();
        var firstItems = runtimeFixture.getDao().getNavigationResultAt(
                p.getAs(UUID.class, idName), firstRef);
        assertThat(firstItems.size(), equalTo(2));
    }

    // ── 15. Collection advanced functions ─────────────────────────────────────

    @Test
    public void testCollectionAdvancedFunctionsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType decimalType = newNumericTypeBuilder().withName("Decimal").withPrecision(15).withScale(4).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember age = newDataMemberBuilder().withName("age").withDataType(integerType).withMemberType(STORED).build();
        final EntityType person = newEntityTypeBuilder().withName("Person").withAttributes(name, age).build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        final OneWayRelationMember people = newOneWayRelationMemberBuilder()
                .withName("people").withTarget(person).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(RelationKind.COMPOSITION).build();
        final EntityType group = newEntityTypeBuilder().withName("PGroup").withRelations(people).build();
        group.setMapping(newMappingBuilder().withTarget(group).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("GroupTransfer").withMappedEntity(group)
                .withAttributes(
                        newDataMemberBuilder().withName("count").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.people!count()").build(),
                        newDataMemberBuilder().withName("minAge").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.people!min(p | p.age)").build(),
                        newDataMemberBuilder().withName("maxAge").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.people!max(p | p.age)").build(),
                        newDataMemberBuilder().withName("sumAge").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.people!sum(p | p.age)").build(),
                        newDataMemberBuilder().withName("avgAge").withDataType(decimalType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.people!avg(p | p.age)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("people").withTarget(person)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(people).withRelationKind(RelationKind.COMPOSITION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, decimalType, person, group, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".GroupTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p = runtimeFixture.getDao().create(transferType, map(
                "people", List.of(
                        map("name", "A", "age", 20),
                        map("name", "B", "age", 30),
                        map("name", "C", "age", 40),
                        map("name", "D", "age", 50))), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, p.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(Integer.class, "count"), equalTo(4));
        assertThat(read.getAs(Integer.class, "minAge"), equalTo(20));
        assertThat(read.getAs(Integer.class, "maxAge"), equalTo(50));
        assertThat(read.getAs(Integer.class, "sumAge"), equalTo(140));
        assertNotNull(read.get("avgAge")); // should be 35.0
    }

    @Test
    public void testAnyType(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Entity with optional attributes (no defaults — will be null)
        final DataMember emptyInt = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember emptyStr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember emptyBool = newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(STORED).build();
        final EntityType emptyEntity = newEntityTypeBuilder().withName("EmptyEntity")
                .withAttributes(emptyInt, emptyStr, emptyBool).build();
        emptyEntity.setMappedEntity(emptyEntity);

        // Entity with defaults (will have values)
        final DataMember filledInt = newDataMemberBuilder().withName("integerAttr").withDataType(integerType)
                .withMemberType(STORED).withDefaultExpression("2").build();
        final DataMember filledStr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType)
                .withMemberType(STORED).withDefaultExpression("'hello'").build();
        final DataMember filledBool = newDataMemberBuilder().withName("boolAttr").withDataType(booleanType)
                .withMemberType(STORED).withDefaultExpression("true").build();
        final EntityType filledEntity = newEntityTypeBuilder().withName("FilledEntity")
                .withAttributes(filledInt, filledStr, filledBool).build();
        filledEntity.setMappedEntity(filledEntity);

        // Checker entity with relations to both + derived isDefined/isUndefined attributes
        final OneWayRelationMember emptyRel = newOneWayRelationMemberBuilder()
                .withName("empty").withTarget(emptyEntity).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final OneWayRelationMember filledRel = newOneWayRelationMemberBuilder()
                .withName("filled").withTarget(filledEntity).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();

        // isDefined / isUndefined on integer
        final DataMember intIsDefinedFalse = newDataMemberBuilder().withName("intIsDefinedFalse").withDataType(booleanType)
                .withMemberType(DERIVED).withGetterExpression("self.empty.integerAttr!isDefined()").build();
        final DataMember intIsDefinedTrue = newDataMemberBuilder().withName("intIsDefinedTrue").withDataType(booleanType)
                .withMemberType(DERIVED).withGetterExpression("self.filled.integerAttr!isDefined()").build();
        final DataMember intIsUndefinedTrue = newDataMemberBuilder().withName("intIsUndefinedTrue").withDataType(booleanType)
                .withMemberType(DERIVED).withGetterExpression("self.empty.integerAttr!isUndefined()").build();
        final DataMember intIsUndefinedFalse = newDataMemberBuilder().withName("intIsUndefinedFalse").withDataType(booleanType)
                .withMemberType(DERIVED).withGetterExpression("self.filled.integerAttr!isUndefined()").build();

        // isDefined / isUndefined on string
        final DataMember strIsDefinedFalse = newDataMemberBuilder().withName("strIsDefinedFalse").withDataType(booleanType)
                .withMemberType(DERIVED).withGetterExpression("self.empty.stringAttr!isDefined()").build();
        final DataMember strIsDefinedTrue = newDataMemberBuilder().withName("strIsDefinedTrue").withDataType(booleanType)
                .withMemberType(DERIVED).withGetterExpression("self.filled.stringAttr!isDefined()").build();

        // orElse equivalent using ternary (orElse is JSL sugar, JQL uses ternary)
        final DataMember stringOrElse = newDataMemberBuilder().withName("stringOrElse").withDataType(stringType)
                .withMemberType(DERIVED).withGetterExpression("('apple'!isDefined() ? 'apple' : 'grape')").build();
        final DataMember numberOrElse = newDataMemberBuilder().withName("numberOrElse").withDataType(integerType)
                .withMemberType(DERIVED).withGetterExpression("(self.empty.integerAttr!isDefined() ? self.empty.integerAttr : 2)").build();

        final EntityType checker = newEntityTypeBuilder().withName("Checker")
                .withRelations(emptyRel, filledRel)
                .withAttributes(intIsDefinedFalse, intIsDefinedTrue, intIsUndefinedTrue, intIsUndefinedFalse,
                        strIsDefinedFalse, strIsDefinedTrue, stringOrElse, numberOrElse).build();
        checker.setMappedEntity(checker);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, booleanType, emptyEntity, filledEntity, checker).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";
        final EClass checkerType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Checker").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create checker with empty entity (no attr values) and filled entity (with defaults)
        final Payload p = runtimeFixture.getDao().create(checkerType,
                map("empty", map(), "filled", map()), null);
        final Payload read = runtimeFixture.getDao().getByIdentifier(checkerType,
                p.getAs(UUID.class, idName)).orElseThrow();

        // isDefined checks
        assertThat(read.getAs(Boolean.class, "intIsDefinedFalse"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "intIsDefinedTrue"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "intIsUndefinedTrue"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "intIsUndefinedFalse"), equalTo(false));

        assertThat(read.getAs(Boolean.class, "strIsDefinedFalse"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "strIsDefinedTrue"), equalTo(true));

        // orElse checks
        assertThat(read.getAs(String.class, "stringOrElse"), equalTo("apple"));
        assertThat(read.getAs(Integer.class, "numberOrElse"), equalTo(2));
    }
}
