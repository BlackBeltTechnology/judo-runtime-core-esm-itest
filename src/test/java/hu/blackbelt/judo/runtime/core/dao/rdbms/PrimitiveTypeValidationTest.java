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
import hu.blackbelt.judo.dao.api.PayloadValidator;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.meta.esm.type.TimestampType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.lang.Class;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class PrimitiveTypeValidationTest {

    public static final String MODEL_NAME = "TypeValidatorModel";

    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testValidationOfIntegerValues(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(5).withScale(0).build();

        EntityType precisionValidatorEntity = newEntityTypeBuilder()
                .withName("PrecisionValidatorEntity")
                .withAttributes(newDataMemberBuilder()
                        .withName("intAtt")
                        .withDataType(integerType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        precisionValidatorEntity.setMappedEntity(precisionValidatorEntity);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(integerType, precisionValidatorEntity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass precisionValidatorEntityEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".PrecisionValidatorEntity").orElseThrow();

        DAO dao = runtimeFixture.getDao();
        PayloadValidator payloadValidator = runtimeFixture.getPayloadValidator();
        Class<? extends Serializable> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        final java.util.Map<String, Object> validationContext = new java.util.TreeMap<>();
        validationContext.put("location", "");
        validationContext.put("validateForCreateOrUpdate", true);

        //INTEGER TEST
        ValidationException thrown1 = assertThrows(
                ValidationException.class,
                () -> payloadValidator.validatePayload(precisionValidatorEntityEClass, Payload.map("intAtt", 100000), validationContext, true));

        assertThat(thrown1.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("PRECISION_VALIDATION_FAILED")),
                hasProperty("location", equalTo("intAtt")))
        ));

        ValidationException thrown2 = assertThrows(
                ValidationException.class,
                () -> payloadValidator.validatePayload(precisionValidatorEntityEClass, Payload.map("intAtt", -100000), validationContext, true));

        assertThat(thrown2.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("PRECISION_VALIDATION_FAILED")),
                hasProperty("location", equalTo("intAtt")))
        ));

        ValidationException thrown3 = assertThrows(
                ValidationException.class,
                () -> payloadValidator.validatePayload(precisionValidatorEntityEClass, Payload.map("intAtt", 123.56), validationContext, true));

        assertThat(thrown3.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("SCALE_VALIDATION_FAILED")),
                hasProperty("location", equalTo("intAtt")))
        ));
    }

    @Test
    public void testValidationOfFloatValues(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {

        NumericType floatType = newNumericTypeBuilder().withName("Float").withPrecision(5).withScale(2).build();

        EntityType precisionValidatorEntity = newEntityTypeBuilder()
                .withName("PrecisionValidatorEntity")
                .withAttributes(newDataMemberBuilder()
                        .withName("floatAtt")
                        .withDataType(floatType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        precisionValidatorEntity.setMappedEntity(precisionValidatorEntity);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(floatType, precisionValidatorEntity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass precisionValidatorEntityEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".PrecisionValidatorEntity").orElseThrow();

        DAO dao = runtimeFixture.getDao();
        PayloadValidator payloadValidator = runtimeFixture.getPayloadValidator();
        Class<? extends Serializable> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        final java.util.Map<String, Object> validationContext = new java.util.TreeMap<>();
        validationContext.put("location", "");
        validationContext.put("validateForCreateOrUpdate", true);

        ValidationException thrown1 = assertThrows(
                ValidationException.class,
                () -> payloadValidator.validatePayload(precisionValidatorEntityEClass, Payload.map("floatAtt", 11111.1), validationContext, true));

        assertThat(thrown1.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("PRECISION_VALIDATION_FAILED")),
                hasProperty("location", equalTo("floatAtt")))
        ));

        ValidationException thrown2 = assertThrows(
                ValidationException.class,
                () -> payloadValidator.validatePayload(precisionValidatorEntityEClass, Payload.map("floatAtt", 1.111), validationContext, true));

        assertThat(thrown2.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("SCALE_VALIDATION_FAILED")),
                hasProperty("location", equalTo("floatAtt")))
        ));

        ValidationException thrown3 = assertThrows(
                ValidationException.class,
                () -> payloadValidator.validatePayload(precisionValidatorEntityEClass, Payload.map("floatAtt", 1111.11), validationContext, true));

        assertThat(thrown3.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("PRECISION_VALIDATION_FAILED")),
                hasProperty("location", equalTo("floatAtt")))
        ));

    }

    @Test
    public void testValidationOfStringValues(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {

        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(10).build();
        StringType stringTypeWithRegex = newStringTypeBuilder().withName("StringRegex").withRegExp("\\w+").withMaxLength(128).build();

        EntityType precisionValidatorEntity = newEntityTypeBuilder()
                .withName("PrecisionValidatorEntity")
                .withAttributes(newDataMemberBuilder()
                        .withName("stringAtt")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("stringRegAtt")
                        .withDataType(stringTypeWithRegex)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        precisionValidatorEntity.setMappedEntity(precisionValidatorEntity);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, stringTypeWithRegex, precisionValidatorEntity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass precisionValidatorEntityEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".PrecisionValidatorEntity").orElseThrow();

        DAO dao = runtimeFixture.getDao();
        PayloadValidator payloadValidator = runtimeFixture.getPayloadValidator();
        Class<? extends Serializable> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        final java.util.Map<String, Object> validationContext = new java.util.TreeMap<>();
        validationContext.put("location", "");
        validationContext.put("validateForCreateOrUpdate", true);

        ValidationException thrown1 = assertThrows(
                ValidationException.class,
                () -> payloadValidator.validatePayload(precisionValidatorEntityEClass, Payload.map("stringRegAtt", "Word one"), validationContext, true));

        assertThat(thrown1.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("PATTERN_VALIDATION_FAILED")),
                hasProperty("location", equalTo("stringRegAtt")))
        ));

        ValidationException thrown2 = assertThrows(
                ValidationException.class,
                () -> payloadValidator.validatePayload(precisionValidatorEntityEClass, Payload.map("stringAtt", "Longerthanten"), validationContext, true));

        assertThat(thrown2.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("MAX_LENGTH_VALIDATION_FAILED")),
                hasProperty("location", equalTo("stringAtt")))
        ));

    }

    @Test
    public void testNotValidDefaultValueValidation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();
        final StringType smallStringType = newStringTypeBuilder().withName("SmallString").withMaxLength(128).build();
        final StringType phoneNumberType = newStringTypeBuilder().withName("PhoneNumber").withMaxLength(32)
                .withRegExp("^(\\+\\d{1,2}\\s)?\\(\\d{2,3}\\)[\\s.-]\\d{3}[\\s.-]\\d{4}$").build();

        // Single entity with all attribute types for validation
        final EntityType validationEntity = newEntityTypeBuilder().withName("ValidationEntity")
                .withAttributes(
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MemberType.STORED).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MemberType.STORED).build(),
                        newDataMemberBuilder().withName("stringAttr").withDataType(smallStringType).withMemberType(MemberType.STORED).build(),
                        newDataMemberBuilder().withName("regexAttr").withDataType(phoneNumberType).withMemberType(MemberType.STORED).build())
                .build();
        validationEntity.setMappedEntity(validationEntity);

        // Transfer mapped to validation entity
        final TransferObjectType mappedTransfer = newTransferObjectTypeBuilder()
                .withName("MappedValidation").withMappedEntity(validationEntity)
                .withAttributes(
                        newDataMemberBuilder().withName("regexAttr").withDataType(phoneNumberType)
                                .withMemberType(MemberType.MAPPED)
                                .withBinding(validationEntity.getAttributes().stream()
                                        .filter(a -> "regexAttr".equals(a.getName())).findFirst().orElseThrow())
                                .build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, scaledType, smallStringType, phoneNumberType,
                        validationEntity, mappedTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ValidationEntity").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final java.util.Map<String, Object> ctx = new java.util.TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        // Integer precision overflow (10 digits > 9 precision)
        ValidationException thrown = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map("integerAttr", 1234567890), ctx, true));
        assertThat(thrown.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("PRECISION_VALIDATION_FAILED")),
                hasProperty("location", equalTo("integerAttr")))));

        // Scaled precision overflow
        ValidationException thrown1 = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map("scaledAttr", 123456789.34), ctx, true));
        assertThat(thrown1.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("PRECISION_VALIDATION_FAILED")),
                hasProperty("location", equalTo("scaledAttr")))));

        // Scaled scale overflow (4 decimals > 2 scale)
        ValidationException thrown2 = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map("scaledAttr", 2.3466), ctx, true));
        assertThat(thrown2.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("SCALE_VALIDATION_FAILED")),
                hasProperty("location", equalTo("scaledAttr")))));

        // String max length overflow
        ValidationException thrown3 = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map("stringAttr",
                        "Too large string literal. Too large string literal. Too large string literal. Too large string literal. Too large string literal. Too large"), ctx, true));
        assertThat(thrown3.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("MAX_LENGTH_VALIDATION_FAILED")),
                hasProperty("location", equalTo("stringAttr")))));

        // Regex pattern failure on entity
        ValidationException thrown4 = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map("regexAttr", "+36-30 123 1234"), ctx, true));
        assertThat(thrown4.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("PATTERN_VALIDATION_FAILED")),
                hasProperty("location", equalTo("regexAttr")))));

        // Regex pattern failure through mapped transfer
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MappedValidation").orElseThrow();
        ValidationException thrown5 = assertThrows(ValidationException.class,
                () -> validator.validatePayload(transferType, Payload.map("regexAttr", "+36-30 123 1234"), ctx, true));
        assertThat(thrown5.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("PATTERN_VALIDATION_FAILED")),
                hasProperty("location", equalTo("regexAttr")))));
    }

    @Test
    public void testValidTimestampFormats(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {

        TimestampType timestampType = newTimestampTypeBuilder().create().withName("Timestamp").build();

        EntityType timesTampValidatorEntity = newEntityTypeBuilder()
                .withName("TimestampValidatorEntity")
                .withAttributes(
                        newDataMemberBuilder()
                                .withName("timestampAttr")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.STORED)
                                .build(),
                        newDataMemberBuilder()
                                .withName("derived1")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2022-12-01T10:11:12Z`")
                                .build(),
                        newDataMemberBuilder()
                                .withName("derived2")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2022-12-01T10:11:00Z`")
                                .build(),
                        newDataMemberBuilder()
                                .withName("derived3")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2022-12-01T10:11Z`")
                                .build(),
                        newDataMemberBuilder()
                                .withName("derived4")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2022-12-01T10:01:02.8709Z`")
                                .build(),
                        newDataMemberBuilder()
                                .withName("derived5")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2022-12-01T10:01:02+14:00`")
                                .build(),
                        newDataMemberBuilder()
                                .withName("derived6")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2022-12-05T10:01:02-12:00`")
                                .build(),
                        newDataMemberBuilder()
                                .withName("derived7")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2022-12-01T10:01:02.432+14:00`")
                                .build(),
                        newDataMemberBuilder()
                                .withName("derived8")
                                .withDataType(timestampType)
                                .withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2022-12-05T10:01:02.432-12:00`")
                                .build()
                )
                .build();
        timesTampValidatorEntity.setMappedEntity(timesTampValidatorEntity);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(timestampType, timesTampValidatorEntity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass timestampValidatorEntityEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".TimestampValidatorEntity").orElseThrow();

        DAO dao = runtimeFixture.getDao();
        Class<? extends Serializable> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        Payload timestampValidatorEntityPayload;
        LocalDateTime simpleDateTime;


        timestampValidatorEntityPayload = assertDoesNotThrow(
                () -> dao.create(timestampValidatorEntityEClass,
                        Payload.map("timestampAttr", "2022-12-01T10:11:12Z"),
                        DAO.QueryCustomizer.builder().build()
                )
        );
        simpleDateTime=LocalDateTime.of(2022, 12, 1, 10, 11, 12, 0);
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "timestampAttr")
        );
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "derived1")
        );

        timestampValidatorEntityPayload = assertDoesNotThrow(
                () -> dao.create(timestampValidatorEntityEClass,
                        Payload.map("timestampAttr", "2022-12-01T10:11:00Z"),
                        DAO.QueryCustomizer.builder().build()
                )
        );
        simpleDateTime=LocalDateTime.of(2022, 12, 1, 10, 11, 0, 0);
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "timestampAttr")
        );
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "derived2")
        );

        timestampValidatorEntityPayload = assertDoesNotThrow(
                () -> dao.create(timestampValidatorEntityEClass,
                        Payload.map("timestampAttr", "2022-12-01T10:11Z"),
                        DAO.QueryCustomizer.builder().build()
                )
        );
        simpleDateTime=LocalDateTime.of(2022, 12, 1, 10, 11, 0, 0);
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "timestampAttr")
        );
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "derived3")
        );

        timestampValidatorEntityPayload = assertDoesNotThrow(
                () -> dao.create(timestampValidatorEntityEClass,
                        Payload.map("timestampAttr", "2022-12-01T10:01:02.8709Z"),
                        DAO.QueryCustomizer.builder().build()
                )
        );
        simpleDateTime=LocalDateTime.of(2022, 12, 1, 10, 1, 2, 870900000);
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "timestampAttr")
        );
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "derived4")
        );

        timestampValidatorEntityPayload = assertDoesNotThrow(
                () -> dao.create(timestampValidatorEntityEClass,
                        Payload.map("timestampAttr", "2022-12-01T10:01:02+14:00"),
                        DAO.QueryCustomizer.builder().build())
        );
        simpleDateTime=OffsetDateTime.of(2022, 12, 1, 10, 1, 2, 0, ZoneOffset.ofHours(14))
                                     .atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "timestampAttr")
        );
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "derived5")
        );

        timestampValidatorEntityPayload = assertDoesNotThrow(
                () -> dao.create(timestampValidatorEntityEClass,
                        Payload.map("timestampAttr", "2022-12-05T10:01:02-12:00"),
                        DAO.QueryCustomizer.builder().build()
                )
        );
        simpleDateTime=OffsetDateTime.of(2022, 12, 5, 10, 1, 2, 0, ZoneOffset.ofHours(-12))
                                     .atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "timestampAttr")
        );
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "derived6")
        );

        timestampValidatorEntityPayload = assertDoesNotThrow(
                () -> dao.create(timestampValidatorEntityEClass,
                        Payload.map("timestampAttr", "2022-12-01T10:01:02.432+14:00"),
                        DAO.QueryCustomizer.builder().build()
                )
        );
        simpleDateTime=OffsetDateTime.of(2022, 12, 1, 10, 1, 2, 432000000, ZoneOffset.ofHours(14))
                                     .atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "timestampAttr")
        );
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "derived7")
        );

        timestampValidatorEntityPayload = assertDoesNotThrow(
                () -> dao.create(timestampValidatorEntityEClass,
                        Payload.map("timestampAttr", "2022-12-05T10:01:02.432-12:00"),
                        DAO.QueryCustomizer.builder().build()
                )
        );
        simpleDateTime=OffsetDateTime.of(2022, 12, 5, 10, 1, 2, 432000000, ZoneOffset.ofHours(-12))
                                     .atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "timestampAttr")
        );
        assertEquals(
                simpleDateTime,
                timestampValidatorEntityPayload.getAs(LocalDateTime.class, "derived8")
        );

    }
}
