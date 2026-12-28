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
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.DateType;
import hu.blackbelt.judo.meta.esm.type.EnumerationType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.meta.esm.type.TimestampType;
import hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static hu.blackbelt.judo.meta.esm.measure.DurationType.SECOND;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MappedTransferPrimitivesTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testMappedTransferOptionalPrimitivesWithoutValues(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType decimalType = newNumericTypeBuilder().withName("Decimal").withPrecision(9).withScale(2).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(SECOND).build();

        // Entity with optional attributes
        final DataMember stringAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember decimalAttr = newDataMemberBuilder().withName("decimalAttr").withDataType(decimalType).withMemberType(STORED).build();
        final DataMember boolAttr = newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(STORED).build();
        final DataMember dateAttr = newDataMemberBuilder().withName("dateAttr").withDataType(dateType).withMemberType(STORED).build();
        final DataMember timestampAttr = newDataMemberBuilder().withName("timestampAttr").withDataType(timestampType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("MyEntity")
                .withAttributes(stringAttr, integerAttr, decimalAttr, boolAttr, dateAttr, timestampAttr)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        // Transfer object mapped to entity with MAPPED attributes
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("MyTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(stringAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(integerAttr).build(),
                        newDataMemberBuilder().withName("decimalAttr").withDataType(decimalType).withMemberType(MAPPED).withBinding(decimalAttr).build(),
                        newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(MAPPED).withBinding(boolAttr).build(),
                        newDataMemberBuilder().withName("dateAttr").withDataType(dateType).withMemberType(MAPPED).withBinding(dateAttr).build(),
                        newDataMemberBuilder().withName("timestampAttr").withDataType(timestampType).withMemberType(MAPPED).withBinding(timestampAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, decimalType, booleanType, dateType, timestampType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MyTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create with no values
        final Payload created = runtimeFixture.getDao().create(transferType, map(), null);
        assertNotNull(created.getAs(UUID.class, idName));

        // Verify all attributes are null
        assertThat(created.get("stringAttr"), nullValue());
        assertThat(created.get("integerAttr"), nullValue());
        assertThat(created.get("decimalAttr"), nullValue());
        assertThat(created.get("boolAttr"), nullValue());
        assertThat(created.get("dateAttr"), nullValue());
        assertThat(created.get("timestampAttr"), nullValue());

        // Verify via read
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.get("stringAttr"), nullValue());
        assertThat(read.get("integerAttr"), nullValue());
    }

    @Test
    public void testMappedTransferOptionalPrimitivesWithValues(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType decimalType = newNumericTypeBuilder().withName("Decimal").withPrecision(9).withScale(2).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(SECOND).build();

        final DataMember stringAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember decimalAttr = newDataMemberBuilder().withName("decimalAttr").withDataType(decimalType).withMemberType(STORED).build();
        final DataMember boolAttr = newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(STORED).build();
        final DataMember dateAttr = newDataMemberBuilder().withName("dateAttr").withDataType(dateType).withMemberType(STORED).build();
        final DataMember timestampAttr = newDataMemberBuilder().withName("timestampAttr").withDataType(timestampType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("MyEntity")
                .withAttributes(stringAttr, integerAttr, decimalAttr, boolAttr, dateAttr, timestampAttr)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("MyTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(stringAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(integerAttr).build(),
                        newDataMemberBuilder().withName("decimalAttr").withDataType(decimalType).withMemberType(MAPPED).withBinding(decimalAttr).build(),
                        newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(MAPPED).withBinding(boolAttr).build(),
                        newDataMemberBuilder().withName("dateAttr").withDataType(dateType).withMemberType(MAPPED).withBinding(dateAttr).build(),
                        newDataMemberBuilder().withName("timestampAttr").withDataType(timestampType).withMemberType(MAPPED).withBinding(timestampAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, decimalType, booleanType, dateType, timestampType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MyTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final LocalDate testDate = LocalDate.of(2022, 7, 11);
        final LocalDateTime testTimestamp = LocalDateTime.of(2022, 7, 11, 19, 9, 33);

        // Create with all values
        final Payload created = runtimeFixture.getDao().create(transferType, map(
                "stringAttr", "test",
                "integerAttr", 42,
                "decimalAttr", 3.14,
                "boolAttr", true,
                "dateAttr", testDate,
                "timestampAttr", testTimestamp
        ), null);

        assertThat(created.getAs(String.class, "stringAttr"), equalTo("test"));
        assertThat(created.getAs(Integer.class, "integerAttr"), equalTo(42));
        assertThat(created.getAs(Boolean.class, "boolAttr"), equalTo(true));
        assertThat(created.getAs(LocalDate.class, "dateAttr"), equalTo(testDate));
        assertThat(created.getAs(LocalDateTime.class, "timestampAttr"), equalTo(testTimestamp));

        // Verify via read
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "stringAttr"), equalTo("test"));
        assertThat(read.getAs(Integer.class, "integerAttr"), equalTo(42));
        assertThat(read.getAs(Boolean.class, "boolAttr"), equalTo(true));
        assertThat(read.getAs(LocalDate.class, "dateAttr"), equalTo(testDate));

        // Also verify via entity DTO
        final EClass entityDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".MyEntity").orElseThrow();
        final Payload entityPayload = runtimeFixture.getDao().getByIdentifier(entityDtoType, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(entityPayload.getAs(String.class, "stringAttr"), equalTo("test"));
        assertThat(entityPayload.getAs(Integer.class, "integerAttr"), equalTo(42));
    }

    @Test
    public void testMappedTransferUpdate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember stringAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember boolAttr = newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("MyEntity")
                .withAttributes(stringAttr, integerAttr, boolAttr)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("MyTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(stringAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(integerAttr).build(),
                        newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(MAPPED).withBinding(boolAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, booleanType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MyTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create empty
        final Payload created = runtimeFixture.getDao().create(transferType, map(), null);
        final UUID id = created.getAs(UUID.class, idName);

        // Update with values
        final Payload updated = runtimeFixture.getDao().update(transferType, map(
                idName, id,
                "stringAttr", "updated",
                "integerAttr", 99,
                "boolAttr", false
        ), null);

        assertThat(updated.getAs(String.class, "stringAttr"), equalTo("updated"));
        assertThat(updated.getAs(Integer.class, "integerAttr"), equalTo(99));
        assertThat(updated.getAs(Boolean.class, "boolAttr"), equalTo(false));

        // Verify persisted
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType, id).orElseThrow();
        assertThat(read.getAs(String.class, "stringAttr"), equalTo("updated"));
        assertThat(read.getAs(Integer.class, "integerAttr"), equalTo(99));
        assertThat(read.getAs(Boolean.class, "boolAttr"), equalTo(false));

        // Update again with different values
        final Payload updated2 = runtimeFixture.getDao().update(transferType, map(
                idName, id,
                "stringAttr", "changed again",
                "integerAttr", 200
        ), null);

        assertThat(updated2.getAs(String.class, "stringAttr"), equalTo("changed again"));
        assertThat(updated2.getAs(Integer.class, "integerAttr"), equalTo(200));
    }

    @Test
    public void testMappedTransferWithRequiredFields(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember requiredStringAttr = newDataMemberBuilder()
                .withName("requiredString")
                .withDataType(stringType)
                .withMemberType(STORED)
                .withRequired(true)
                .build();
        final DataMember requiredIntegerAttr = newDataMemberBuilder()
                .withName("requiredInteger")
                .withDataType(integerType)
                .withMemberType(STORED)
                .withRequired(true)
                .build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("RequiredEntity")
                .withAttributes(requiredStringAttr, requiredIntegerAttr)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("RequiredTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("requiredString").withDataType(stringType)
                                .withMemberType(MAPPED).withBinding(requiredStringAttr).withRequired(true).build(),
                        newDataMemberBuilder().withName("requiredInteger").withDataType(integerType)
                                .withMemberType(MAPPED).withBinding(requiredIntegerAttr).withRequired(true).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".RequiredTransfer").orElseThrow();

        // Creating without required fields should throw
        assertThrows(Exception.class, () -> runtimeFixture.getDao().create(transferType, map(), null));

        // Creating with required fields should succeed
        final Payload created = runtimeFixture.getDao().create(transferType, map(
                "requiredString", "hello",
                "requiredInteger", 42
        ), null);

        assertThat(created.getAs(String.class, "requiredString"), equalTo("hello"));
        assertThat(created.getAs(Integer.class, "requiredInteger"), equalTo(42));
    }

    @Test
    public void testMappedTransferWithDefaults(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember stringAttr = newDataMemberBuilder()
                .withName("stringAttr")
                .withDataType(stringType)
                .withMemberType(STORED)
                .withDefaultExpression("'default_value'")
                .build();
        final DataMember integerAttr = newDataMemberBuilder()
                .withName("integerAttr")
                .withDataType(integerType)
                .withMemberType(STORED)
                .withDefaultExpression("100")
                .build();
        final DataMember boolAttr = newDataMemberBuilder()
                .withName("boolAttr")
                .withDataType(booleanType)
                .withMemberType(STORED)
                .withDefaultExpression("true")
                .build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("DefaultEntity")
                .withAttributes(stringAttr, integerAttr, boolAttr)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("DefaultTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(stringAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(integerAttr).build(),
                        newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(MAPPED).withBinding(boolAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, booleanType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DefaultTransfer").orElseThrow();

        // Create without providing values — defaults should apply
        final Payload created = runtimeFixture.getDao().create(transferType, map(), null);

        assertThat(created.getAs(String.class, "stringAttr"), equalTo("default_value"));
        assertThat(created.getAs(Integer.class, "integerAttr"), equalTo(100));
        assertThat(created.getAs(Boolean.class, "boolAttr"), equalTo(true));

        // Verify overriding defaults works
        final Payload created2 = runtimeFixture.getDao().create(transferType, map(
                "stringAttr", "custom",
                "integerAttr", 42
        ), null);

        assertThat(created2.getAs(String.class, "stringAttr"), equalTo("custom"));
        assertThat(created2.getAs(Integer.class, "integerAttr"), equalTo(42));
    }

    @Test
    public void testMappedTransferWithEnumeration(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EnumerationType myEnum = newEnumerationTypeBuilder()
                .withName("MyEnum")
                .withMembers(newEnumerationMemberBuilder().withName("VALUE_A").withOrdinal(0).build())
                .withMembers(newEnumerationMemberBuilder().withName("VALUE_B").withOrdinal(1).build())
                .withMembers(newEnumerationMemberBuilder().withName("VALUE_C").withOrdinal(2).build())
                .build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember enumAttr = newDataMemberBuilder().withName("enumAttr").withDataType(myEnum).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("EnumEntity")
                .withAttributes(nameAttr, enumAttr)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("EnumTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("enumAttr").withDataType(myEnum).withMemberType(MAPPED).withBinding(enumAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, myEnum, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".EnumTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create with enum value
        final Payload created = runtimeFixture.getDao().create(transferType, map(
                "name", "test",
                "enumAttr", 0
        ), null);

        assertThat(created.getAs(String.class, "name"), equalTo("test"));
        assertThat(created.getAs(Integer.class, "enumAttr"), equalTo(0));

        // Update enum value
        final UUID id = created.getAs(UUID.class, idName);
        final Payload updated = runtimeFixture.getDao().update(transferType, map(
                idName, id,
                "enumAttr", 1
        ), null);

        assertThat(updated.getAs(Integer.class, "enumAttr"), equalTo(1));

        // Verify persisted
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType, id).orElseThrow();
        assertThat(read.getAs(Integer.class, "enumAttr"), equalTo(1));
    }

    @Test
    public void testMappedTransferDeleteAndQuery(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember valueAttr = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("Item")
                .withAttributes(nameAttr, valueAttr)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ItemTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(MAPPED).withBinding(valueAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create multiple
        final Payload item1 = runtimeFixture.getDao().create(transferType, map("name", "A", "value", 1), null);
        final Payload item2 = runtimeFixture.getDao().create(transferType, map("name", "B", "value", 2), null);
        final Payload item3 = runtimeFixture.getDao().create(transferType, map("name", "C", "value", 3), null);

        // Query all
        List<Payload> all = runtimeFixture.getDao().getAllOf(transferType);
        assertThat(all.size(), equalTo(3));

        // Delete one
        runtimeFixture.getDao().delete(transferType, item2.getAs(UUID.class, idName));

        // Query again
        all = runtimeFixture.getDao().getAllOf(transferType);
        assertThat(all.size(), equalTo(2));

        // Verify deleted item is gone
        assertTrue(runtimeFixture.getDao().getByIdentifier(transferType, item2.getAs(UUID.class, idName)).isEmpty());

        // Remaining items still accessible
        assertTrue(runtimeFixture.getDao().getByIdentifier(transferType, item1.getAs(UUID.class, idName)).isPresent());
        assertTrue(runtimeFixture.getDao().getByIdentifier(transferType, item3.getAs(UUID.class, idName)).isPresent());
    }

    @Test
    public void testTransferFieldsAreNonUnique(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember valueAttr = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("NonUniqueEntity").withAttributes(nameAttr, valueAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("NonUniqueTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(MAPPED).withBinding(valueAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".NonUniqueTransfer").orElseThrow();

        // Non-identifier fields allow duplicate values — both should succeed
        final Payload first = runtimeFixture.getDao().create(transferType, map("name", "same", "value", 1), null);
        final Payload second = runtimeFixture.getDao().create(transferType, map("name", "same", "value", 1), null);

        assertNotNull(first);
        assertNotNull(second);
        assertThat(runtimeFixture.getDao().getAllOf(transferType).size(), equalTo(2));
    }

    @Test
    public void testTransferMapsIdentifierFieldsAreUnique(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember idField = newDataMemberBuilder().withName("code").withDataType(stringType)
                .withMemberType(STORED).withRequired(true).withIdentifier(true).build();
        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("UniqueEntity").withAttributes(idField, nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("UniqueTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("code").withDataType(stringType).withMemberType(MAPPED)
                                .withBinding(idField).withRequired(true).withIdentifier(true).build(),
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".UniqueTransfer").orElseThrow();

        // First create succeeds
        runtimeFixture.getDao().create(transferType, map("code", "ABC", "name", "First"), null);

        // Duplicate identifier should fail
        assertThrows(Exception.class, () ->
                runtimeFixture.getDao().create(transferType, map("code", "ABC", "name", "Second"), null));

        // Different identifier succeeds
        runtimeFixture.getDao().create(transferType, map("code", "DEF", "name", "Second"), null);
        assertThat(runtimeFixture.getDao().getAllOf(transferType).size(), equalTo(2));
    }

    @Test
    public void testMissingRequiredFieldsThrowValidationException(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember reqString = newDataMemberBuilder().withName("reqString").withDataType(stringType)
                .withMemberType(STORED).withRequired(true).build();
        final DataMember reqInteger = newDataMemberBuilder().withName("reqInteger").withDataType(integerType)
                .withMemberType(STORED).withRequired(true).build();
        final DataMember reqBool = newDataMemberBuilder().withName("reqBool").withDataType(booleanType)
                .withMemberType(STORED).withRequired(true).build();

        final EntityType entity = newEntityTypeBuilder().withName("ReqEntity")
                .withAttributes(reqString, reqInteger, reqBool).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ReqTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("reqString").withDataType(stringType).withMemberType(MAPPED)
                                .withBinding(reqString).withRequired(true).build(),
                        newDataMemberBuilder().withName("reqInteger").withDataType(integerType).withMemberType(MAPPED)
                                .withBinding(reqInteger).withRequired(true).build(),
                        newDataMemberBuilder().withName("reqBool").withDataType(booleanType).withMemberType(MAPPED)
                                .withBinding(reqBool).withRequired(true).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, booleanType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ReqTransfer").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        // Validate empty payload — all required fields should fail
        ValidationException thrown = assertThrows(
                ValidationException.class,
                () -> validator.validatePayload(transferType, map(), ctx, true));

        assertThat(thrown.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("MISSING_REQUIRED_ATTRIBUTE")),
                hasProperty("location", equalTo("reqString")))));
        assertThat(thrown.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("MISSING_REQUIRED_ATTRIBUTE")),
                hasProperty("location", equalTo("reqInteger")))));
        assertThat(thrown.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("MISSING_REQUIRED_ATTRIBUTE")),
                hasProperty("location", equalTo("reqBool")))));
    }

    @Test
    public void testMissingRequiredFieldsInEntityButNotInTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Entity has required fields
        final DataMember reqString = newDataMemberBuilder().withName("reqString").withDataType(stringType)
                .withMemberType(STORED).withRequired(true).build();
        final DataMember reqInteger = newDataMemberBuilder().withName("reqInteger").withDataType(integerType)
                .withMemberType(STORED).withRequired(true).build();

        final EntityType entity = newEntityTypeBuilder().withName("ReqEntity")
                .withAttributes(reqString, reqInteger).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        // Transfer does NOT mark fields as required
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("OptTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("reqString").withDataType(stringType).withMemberType(MAPPED)
                                .withBinding(reqString).build(),
                        newDataMemberBuilder().withName("reqInteger").withDataType(integerType).withMemberType(MAPPED)
                                .withBinding(reqInteger).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".OptTransfer").orElseThrow();

        // When transfer does NOT mark fields as required, creation with empty payload succeeds
        // (entity-level required constraints are not propagated through optional transfer fields)
        final Payload emptyCreated = runtimeFixture.getDao().create(transferType, map(), null);
        assertNotNull(emptyCreated);
        assertThat(emptyCreated.get("reqString"), nullValue());

        // Providing the values should also succeed
        final Payload created = runtimeFixture.getDao().create(transferType, map("reqString", "hello", "reqInteger", 42), null);
        assertThat(created.getAs(String.class, "reqString"), equalTo("hello"));
    }

    @Test
    public void testTransferCreationWithPrimitiveDefaultExpressions(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType decimalType = newNumericTypeBuilder().withName("Decimal").withPrecision(9).withScale(2).build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();

        // Entity with expression-based defaults
        final DataMember roundedAttr = newDataMemberBuilder().withName("rounded").withDataType(integerType)
                .withMemberType(STORED).withDefaultExpression("1.23!round()").build();
        final DataMember absAttr = newDataMemberBuilder().withName("absVal").withDataType(decimalType)
                .withMemberType(STORED).withDefaultExpression("(0 - 2.9)!abs()").build();
        final DataMember nowDate = newDataMemberBuilder().withName("nowDate").withDataType(dateType)
                .withMemberType(STORED).withDefaultExpression("M::Date!now()").build();

        final EntityType entity = newEntityTypeBuilder().withName("ExprDefaultEntity")
                .withAttributes(roundedAttr, absAttr, nowDate).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ExprDefaultTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("rounded").withDataType(integerType).withMemberType(MAPPED).withBinding(roundedAttr).build(),
                        newDataMemberBuilder().withName("absVal").withDataType(decimalType).withMemberType(MAPPED).withBinding(absAttr).build(),
                        newDataMemberBuilder().withName("nowDate").withDataType(dateType).withMemberType(MAPPED).withBinding(nowDate).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, decimalType, dateType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ExprDefaultTransfer").orElseThrow();

        final Payload created = runtimeFixture.getDao().create(transferType, map(), null);

        assertThat(created.getAs(Integer.class, "rounded"), equalTo(1));
        assertThat(created.getAs(Double.class, "absVal"), equalTo(2.9));
        assertThat(created.getAs(LocalDate.class, "nowDate"), equalTo(LocalDate.now(ZoneId.of(runtimeFixture.getPlatformZoneId()))));
    }

    @Test
    public void testRegexValidatorFailsForInvalidInput(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType phoneType = newStringTypeBuilder().withName("Phone")
                .withRegExp("^\\+?\\d{1,3}[\\s-]?\\d{3}[\\s-]?\\d{4}$").withMaxLength(32).build();

        final DataMember phoneAttr = newDataMemberBuilder().withName("phone").withDataType(phoneType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("PhoneEntity").withAttributes(phoneAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("PhoneTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("phone").withDataType(phoneType).withMemberType(MAPPED).withBinding(phoneAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(phoneType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PhoneTransfer").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        // Invalid phone number pattern
        ValidationException thrown = assertThrows(
                ValidationException.class,
                () -> validator.validatePayload(transferType, map("phone", "not a phone number"), ctx, true));

        assertThat(thrown.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("PATTERN_VALIDATION_FAILED")),
                hasProperty("location", equalTo("phone")))));
    }

    @Test
    public void testMaxLengthValidatorFailsForInvalidInput(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType smallString = newStringTypeBuilder().withName("SmallString").withMaxLength(10).build();

        final DataMember shortAttr = newDataMemberBuilder().withName("shortField").withDataType(smallString).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("ShortEntity").withAttributes(shortAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ShortTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("shortField").withDataType(smallString).withMemberType(MAPPED).withBinding(shortAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(smallString, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ShortTransfer").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        // String exceeding max length
        ValidationException thrown = assertThrows(
                ValidationException.class,
                () -> validator.validatePayload(transferType, map("shortField", "This string is way too long"), ctx, true));

        assertThat(thrown.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("MAX_LENGTH_VALIDATION_FAILED")),
                hasProperty("location", equalTo("shortField")))));
    }

    // ── 15. Precision enforcement ───────────────────────────────────────────

    @Test
    public void testPrecisionValidation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType intType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember intAttr = newDataMemberBuilder().withName("integerAttr").withDataType(intType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("PrecEntity").withAttributes(intAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("PrecTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("integerAttr").withDataType(intType).withMemberType(MAPPED).withBinding(intAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(intType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PrecTransfer").orElseThrow();

        // 10-digit number exceeds precision:9 — database enforces this
        assertThrows(Exception.class,
                () -> runtimeFixture.getDao().create(transferType, map("integerAttr", 1234567890), null));

        // 9-digit number should succeed
        Payload valid = runtimeFixture.getDao().create(transferType, map("integerAttr", 123456789), null);
        assertThat(valid.getAs(Integer.class, "integerAttr"), equalTo(123456789));
    }

    // ── 16. Max precision on scaled type ─────────────────────────────────────

    @Test
    public void testMaxPrecisionOnScaledType(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ScEntity").withAttributes(scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ScTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scaledAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(scaledType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ScTransfer").orElseThrow();

        // 10-digit total exceeds precision:9 → database enforces
        assertThrows(Exception.class,
                () -> runtimeFixture.getDao().create(transferType, map("scaledAttr", new java.math.BigDecimal("1234567890.0")), null));

        // 7 digits + 2 decimal → 9 total → should succeed
        Payload ok = runtimeFixture.getDao().create(transferType, map("scaledAttr", new java.math.BigDecimal("1234567.12")), null);
        assertNotNull(ok);

        // Verify the value roundtrips correctly
        final String idName = runtimeFixture.getIdProvider().getName();
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, ok.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(Double.class, "scaledAttr"), equalTo(1234567.12));
    }

    // ── 17. Scale rounding ──────────────────────────────────────────────────

    @Test
    public void testScaleValidation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ScaleEntity").withAttributes(scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ScaleTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scaledAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(scaledType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ScaleTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // 2 decimal places → should succeed and store exactly
        Payload ok = runtimeFixture.getDao().create(transferType, map("scaledAttr", new java.math.BigDecimal("123456.78")), null);
        assertNotNull(ok);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, ok.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(Double.class, "scaledAttr"), equalTo(123456.78));

        // Extra decimal places get rounded by database (HSQLDB rounds to scale)
        Payload rounded = runtimeFixture.getDao().create(transferType, map("scaledAttr", new java.math.BigDecimal("100.999")), null);
        Payload roundedRead = runtimeFixture.getDao().getByIdentifier(transferType, rounded.getAs(UUID.class, idName)).orElseThrow();
        // HSQLDB rounds 100.999 to 101.00 (scale:2)
        assertThat(roundedRead.getAs(Double.class, "scaledAttr"), equalTo(101.0));
    }

    // ── 18. Timestamp construction with constant ─────────────────────────────

    @Test
    public void testTimestampConstructionWithConstant(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TimestampType tsType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(SECOND).build();

        // Entity with derived timestamp from constant expression
        final EntityType entity = newEntityTypeBuilder().withName("TsConstEntity")
                .withAttributes(
                        newDataMemberBuilder().withName("tsConst").withDataType(tsType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2023-03-20T11:11:11`").build())
                .build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TsConstTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("tsConst").withDataType(tsType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("`2023-03-20T11:11:11`").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(tsType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TsConstTransfer").orElseThrow();

        Payload created = runtimeFixture.getDao().create(transferType, map(), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType,
                created.getAs(UUID.class, runtimeFixture.getIdProvider().getName())).orElseThrow();

        LocalDateTime expected = LocalDateTime.of(2023, 3, 20, 11, 11, 11);
        assertThat(read.getAs(LocalDateTime.class, "tsConst"), equalTo(expected));
    }
}
