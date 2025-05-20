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

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.DateType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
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

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newMappingBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newTransferObjectTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.useEntityType;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newDateTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class DefaultsTest {

    public static final String MODEL_NAME = "M";

    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testDefaultValues(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(16).withScale(0).build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();

        final DataMember numberOfTester = newDataMemberBuilder()
                .withName("number")
                .withMemberType(MemberType.STORED)
                .withDataType(integerType)
                .withDefaultExpression("M::Tester!count()")
                .build();
        final DataMember stringOfTester = newDataMemberBuilder()
                .withName("string")
                .withMemberType(MemberType.STORED)
                .withDataType(stringType)
                .withDefaultExpression("'text'")
                .build();
        final EntityType tester = newEntityTypeBuilder()
                .withName("Tester")
                .withAttributes(numberOfTester)
                .withAttributes(stringOfTester)
                .build();
        final OneWayRelationMember selectedOfTester = newOneWayRelationMemberBuilder()
                .withName("selected")
                .withMemberType(MemberType.STORED)
                .withTarget(tester)
                .withLower(0).withUpper(1)
                .withRelationKind(RelationKind.AGGREGATION)
                .withDefaultExpression("M::Tester!head(t | t.number)")
                .build();
        useEntityType(tester)
                .withMapping(newMappingBuilder().withTarget(tester).build())
                .withRelations(selectedOfTester)
                .build();

        final TransferObjectType testerDTO1 = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(tester).build())
                .withName("TesterDTO1")
                .withAttributes(newDataMemberBuilder()
                        .withName("n")
                        .withMemberType(MemberType.MAPPED)
                        .withDataType(integerType)
                        .withBinding(numberOfTester)
                        .withDefaultExpression("M::Tester!min(t | t.number) - 1")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("selected")
                        .withMemberType(MemberType.MAPPED)
                        .withTarget(tester)
                        .withLower(0).withUpper(1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withBinding(selectedOfTester)
                        .build())
                .build();

        final TransferObjectType testerDTO2 = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(tester).build())
                .withName("TesterDTO2")
                .build();

        final TransferObjectType testerDTO3 = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(tester).build())
                .withName("TesterDTO3")
                .withAttributes(newDataMemberBuilder()
                        .withName("stringOnDTO")
                        .withMemberType(MemberType.MAPPED)
                        .withDataType(stringType)
                        .withBinding(stringOfTester)
                        .build())
                .build();

        final TransferObjectType testerDTO4 = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(tester).build())
                .withName("TesterDTO4")
                .withAttributes(newDataMemberBuilder()
                        .withName("stringOnDTO")
                        .withMemberType(MemberType.MAPPED)
                        .withDataType(stringType)
                        .withBinding(stringOfTester)
                        .withRequired(true)
                        .build())
                .build();

        final TransferObjectType testerDTO3WithSameMappingFieldName = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(tester).build())
                .withName("TesterDTO3WithSameMappingFieldName")
                .withAttributes(newDataMemberBuilder()
                        .withName("string")
                        .withMemberType(MemberType.MAPPED)
                        .withDataType(stringType)
                        .withBinding(stringOfTester)
                        .build())
                .build();

        final TransferObjectType testerDTO4WithSameMappingFieldName = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(tester).build())
                .withName("TesterDTO4WithSameMappingFieldName")
                .withAttributes(newDataMemberBuilder()
                        .withName("string")
                        .withMemberType(MemberType.MAPPED)
                        .withDataType(stringType)
                        .withBinding(stringOfTester)
                        .withRequired(true)
                        .build())
                .build();

        final TransferObjectType mapsAnAttributeTwice = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(tester).build())
                .withName("MapsAnAttributeTwice")
                .withAttributes(newDataMemberBuilder()
                        .withName("string")
                        .withMemberType(MemberType.MAPPED)
                        .withDataType(stringType)
                        .withBinding(stringOfTester)
                        .withRequired(true)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("string2")
                        .withMemberType(MemberType.MAPPED)
                        .withDataType(stringType)
                        .withBinding(stringOfTester)
                        .build())
                .build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType,
                tester, testerDTO1, testerDTO2, testerDTO3, testerDTO4,
                testerDTO3WithSameMappingFieldName, testerDTO4WithSameMappingFieldName,
                mapsAnAttributeTwice
        ));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass testerType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Tester").orElseThrow();
        final EClass testerDTO1Type = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TesterDTO1").orElseThrow();
        final EClass testerDTO2Type = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TesterDTO2").orElseThrow();
        final EClass testerDTO3Type = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TesterDTO3").orElseThrow();
        final EClass testerDTO4Type = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TesterDTO4").orElseThrow();
        final EClass testerDTO3WithSameMappingFieldNameType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TesterDTO3WithSameMappingFieldName").orElseThrow();
        final EClass testerDTO4WithSameMappingFieldNameType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TesterDTO4WithSameMappingFieldName").orElseThrow();
        final EClass mapsAnAttributeTwiceType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MapsAnAttributeTwice").orElseThrow();

        final Payload tester10 = runtimeFixture.getDao().create(testerType, Payload.map("number", 10L), null);
        log.debug("Tester 10: {}", tester10);
        assertThat(tester10.get("string"), equalTo("text"));
        assertFalse(tester10.containsKey("_number_default_M_Tester"));
        assertFalse(tester10.containsKey("_string_default_M_Tester"));
        assertFalse(tester10.containsKey("_selected_default_M_Tester"));
        final Payload tester5 = runtimeFixture.getDao().create(testerType, Payload.map("number", 5L), null);
        log.debug("Tester 5: {}", tester5);
        final Payload testerDefaults = runtimeFixture.getDao().create(testerType, Payload.empty(), null);
        log.debug("Tester defaults: {}", testerDefaults);
        assertThat(testerDefaults.get("string"), equalTo("text"));
        assertThat(testerDefaults.get("number"), equalTo(2L));
        assertFalse(testerDefaults.containsKey("_number_default_M_Tester"));
        assertFalse(testerDefaults.containsKey("_string_default_M_Tester"));
        assertFalse(testerDefaults.containsKey("_selected_default_M_Tester"));
        assertThat(testerDefaults.getAsPayload("selected").getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()), equalTo(tester5.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())));

        final Payload defaults = runtimeFixture.getDao().getDefaultsOf(testerType);
        log.debug("Defaults: {}", defaults);

        final Payload expectedDefaults = Payload.map(
                "number", 3L,
                "string", "text",
                "selected", testerDefaults
        );

        assertThat(defaults, equalTo(expectedDefaults));

        final Payload dto1Defaults = runtimeFixture.getDao().getDefaultsOf(testerDTO1Type);
        log.debug("DTO1 defaults: {}", dto1Defaults);

        final Payload expectedDTO1Defaults = Payload.map(
                "n", 1L,
                "selected", testerDefaults
        );

        assertThat(dto1Defaults, equalTo(expectedDTO1Defaults));

        final Payload testerDto1Defaults = runtimeFixture.getDao().create(testerDTO1Type, Payload.empty(), null);
        log.debug("Tester DTO1: {}", testerDto1Defaults);

        assertThat(testerDto1Defaults.get("n"), equalTo(1L));
        assertThat(testerDto1Defaults.get("selected"), notNullValue());
        assertFalse(testerDto1Defaults.containsKey("_n_default_M_TesterDTO1"));
        assertThat(testerDto1Defaults.getAsPayload("selected").getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()), equalTo(testerDefaults.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())));

        final Payload testerDto1DefaultsEntity = runtimeFixture.getDao().getByIdentifier(testerType, testerDto1Defaults.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())).orElseThrow();
        log.debug("Tester DTO1 entity: {}", testerDto1DefaultsEntity);

        assertThat(testerDto1DefaultsEntity.get("number"), equalTo(1L));
        assertThat(testerDto1DefaultsEntity.get("string"), equalTo("text"));
        assertThat(testerDto1DefaultsEntity.get("selected"), notNullValue());
        assertFalse(testerDto1DefaultsEntity.containsKey("_number_default_M_Tester"));
        assertFalse(testerDto1DefaultsEntity.containsKey("_string_default_M_Tester"));
        assertFalse(testerDto1DefaultsEntity.containsKey("_selected_default_M_Tester"));
        assertThat(testerDto1DefaultsEntity.getAsPayload("selected").getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()), equalTo(testerDefaults.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())));

        final Payload dto2Defaults = runtimeFixture.getDao().getDefaultsOf(testerDTO2Type);
        log.debug("DTO2 defaults: {}", dto2Defaults);

        final Payload expectedDTO2Defaults = Payload.empty();

        assertThat(dto2Defaults, equalTo(expectedDTO2Defaults));

        final Payload testerDto2Defaults = runtimeFixture.getDao().create(testerDTO2Type, Payload.empty(), null);
        log.debug("Tester DTO2: {}", testerDto2Defaults);
        assertFalse(testerDto2Defaults.containsKey("_number_default_M_Tester"));
        assertFalse(testerDto2Defaults.containsKey("_string_default_M_Tester"));
        assertFalse(testerDto2Defaults.containsKey("_selected_default_M_Tester"));

        final Payload testerDto2DefaultsEntity = runtimeFixture.getDao().getByIdentifier(testerType, testerDto2Defaults.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())).orElseThrow();
        log.debug("Tester DTO2 entity: {}", testerDto2DefaultsEntity);

        assertThat(testerDto2DefaultsEntity.get("number"), equalTo(4L));
        assertThat(testerDto2DefaultsEntity.get("string"), equalTo("text"));
        assertThat(testerDto2DefaultsEntity.get("selected"), notNullValue());
        assertThat(testerDto2DefaultsEntity.getAsPayload("selected").getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()), equalTo(testerDto1DefaultsEntity.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())));

        final Payload testDefaultValueMappingWithOptionalFields = runtimeFixture.getDao().create(testerDTO3Type, Payload.empty(), null);
        assertEquals("text", testDefaultValueMappingWithOptionalFields.get("stringOnDTO"));

        final Payload testDefaultValueMappingWithRequiredFields = runtimeFixture.getDao().create(testerDTO4Type, Payload.empty(), null);
        assertEquals("text", testDefaultValueMappingWithRequiredFields.get("stringOnDTO"));

        final Payload testDefaultValueMappingWithOptionalFieldsWithSameFieldname = runtimeFixture.getDao().create(testerDTO3WithSameMappingFieldNameType, Payload.empty(), null);
        assertEquals("text", testDefaultValueMappingWithOptionalFieldsWithSameFieldname.get("string"));

        final Payload testDefaultValueMappingWithRequiredFieldsWithSameFieldname = runtimeFixture.getDao().create(testerDTO4WithSameMappingFieldNameType, Payload.empty(), null);
        assertEquals("text", testDefaultValueMappingWithRequiredFieldsWithSameFieldname.get("string"));

        final Payload mapsAnAttributeTwiceTypeTest = runtimeFixture.getDao().create(mapsAnAttributeTwiceType, Payload.empty(), null);
        assertEquals("text", mapsAnAttributeTwiceTypeTest.get("string"));
        assertEquals("text", mapsAnAttributeTwiceTypeTest.get("string2"));
    }

    @Test
    public void testDefaultsOfNonExposedRequired(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(16).withScale(0).build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();

        final EntityType category = newEntityTypeBuilder()
                .withName("Category")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(category).withMapping(newMappingBuilder().withTarget(category).build()).build();

        final DataMember quantityOfOrderItem = newDataMemberBuilder()
                .withName("quantityquantityquantityquantityquantityquantityquantityquantityquantityquantity")
                .withMemberType(MemberType.STORED)
                .withDataType(integerType)
                .withRequired(true)
                .withDefaultExpression("1")
                .build();
        final OneWayRelationMember categoryOfOrderItem = newOneWayRelationMemberBuilder()
                .withName("category")
                .withMemberType(MemberType.STORED)
                .withTarget(category)
                .withLower(1).withUpper(1)
                .withRelationKind(RelationKind.AGGREGATION)
                .withDefaultExpression("M::Category!head(c | c.name)")
                .build();
        final EntityType orderItem = newEntityTypeBuilder()
                .withName("OrderItem")
                .withAttributes(quantityOfOrderItem)
                .withRelations(categoryOfOrderItem)
                .build();
        useEntityType(orderItem)
                .withMapping(newMappingBuilder().withTarget(orderItem).build())
                .build();

        final TransferObjectType orderItemDTO = newTransferObjectTypeBuilder()
                .withMapping(newMappingBuilder().withTarget(orderItem).build())
                .withName("OrderItemDTO")
                .build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType,
                orderItem, category, orderItemDTO
        ));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass categoryType = (EClass) runtimeFixture.getAsmUtils().resolve(DTO_PACKAGE + ".Category").orElseThrow();
        final EClass orderItemType = (EClass) runtimeFixture.getAsmUtils().resolve(DTO_PACKAGE + ".OrderItem").orElseThrow();
        final EClass orderItemDTOType = (EClass) runtimeFixture.getAsmUtils().resolve(MODEL_NAME + ".OrderItemDTO").orElseThrow();

        runtimeFixture.getDao().create(categoryType, Payload.map(
                "name", "Category"
        ), null);
        final Payload orderItem1 = runtimeFixture.getDao().create(orderItemDTOType, Payload.empty(), null);
        final Payload orderItem1Loaded = runtimeFixture.getDao().getByIdentifier(orderItemType, orderItem1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())).orElseThrow();

        assertThat(orderItem1Loaded.get("quantityquantityquantityquantityquantityquantityquantityquantityquantityquantity"), equalTo(1L));
        assertThat(orderItem1Loaded.getAsPayload("category").get("name"), equalTo("Category"));
    }

    @Test
    public void testDefaultsOfUnmappedTransferObjectType(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(16).withScale(0).build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();

        final EntityType ball = newEntityTypeBuilder()
                .withName("Ball")
                .build();
        useEntityType(ball).withMapping(newMappingBuilder().withTarget(ball).build()).build();

        final TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withAttributes(newDataMemberBuilder()
                        .withName("constantDefault")
                        .withDataType(integerType)
                        .withMemberType(MemberType.TRANSIENT)
                        .withDefaultExpression("1")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("additionDefault")
                        .withDataType(integerType)
                        .withMemberType(MemberType.TRANSIENT)
                        .withDefaultExpression("1 + 2")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("selectedBall")
                        .withLower(0).withUpper(1)
                        .withTarget(ball)
                        .withMemberType(MemberType.TRANSIENT)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression(MODEL_NAME + "::Ball!any()")
                        .build())
                .build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType, ball, tester
        ));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass ballType = (EClass) runtimeFixture.getAsmUtils().resolve(DTO_PACKAGE + ".Ball").orElseThrow();
        final EClass testerType = (EClass) runtimeFixture.getAsmUtils().resolve(MODEL_NAME + ".Tester").orElseThrow();

        final Payload ball1 = runtimeFixture.getDao().create(ballType, Payload.empty(), null);
        final Payload testerDefaults = runtimeFixture.getDao().getDefaultsOf(testerType);

        assertThat(testerDefaults.getAs(Long.class, "constantDefault"), equalTo(1L));
        assertThat(testerDefaults.getAs(Long.class, "additionDefault"), equalTo(3L));
        assertThat(testerDefaults.getAsPayload("selectedBall"), equalTo(ball1));
    }

    @Test
    public void testDefaultRequiredValue(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        DateType dateType = newDateTypeBuilder().withName("Date").build();

        EntityType referenceEntity = newEntityTypeBuilder()
                .withName("ReferenceEntity")
                .withAttributes(newDataMemberBuilder()
                                        .withName("intAtt")
                                        .withDataType(integerType)
                                        .withDefaultExpression("3")
                                        .withMemberType(MemberType.STORED)
                                        .build())
                .build();
        referenceEntity.setMappedEntity(referenceEntity);

        EntityType defaultRequiredEntity = newEntityTypeBuilder()
                .withName("DefaultRequiredEntity")
                .withAttributes(newDataMemberBuilder()
                                        .withName("createDate")
                                        .withRequired(true)
                                        .withIdentifier(true)
                                        .withDataType(dateType)
                                        .withMemberType(MemberType.STORED)
                                        .withDefaultExpression("Date!of(2022, 11, 4)")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("sumEntitiesIntegerValue")
                                        .withRequired(true)
                                        .withDataType(integerType)
                                        .withMemberType(MemberType.STORED)
                                        .withDefaultExpression("ReferenceEntity!sum(e | e.intAtt)")
                                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("referenceEntity")
                                       .withLower(1).withUpper(1)
                                       .withTarget(referenceEntity)
                                       .withMemberType(MemberType.STORED)
                                       .withRelationKind(RelationKind.ASSOCIATION)
                                       .withDefaultExpression("ReferenceEntity!filter(e | e.intAtt == 3)!any()")
                                       .build())
                .build();
        defaultRequiredEntity.setMappedEntity(defaultRequiredEntity);

        Model model = newModelBuilder()
                .withName("DefaultRequiredValue")
                .withElements(integerType, dateType, referenceEntity, defaultRequiredEntity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass referenceEntityEClass = runtimeFixture.getAsmUtils().getClassByFQName("DefaultRequiredValue._default_transferobjecttypes.ReferenceEntity").orElseThrow();
        EClass defaultRequiredEntityEClass = runtimeFixture.getAsmUtils().getClassByFQName("DefaultRequiredValue._default_transferobjecttypes.DefaultRequiredEntity").orElseThrow();
        EReference referenceEntityEReference = defaultRequiredEntityEClass.getEAllReferences().stream().filter(r -> r.getName().equals("referenceEntity")).findAny().orElseThrow();

        DAO dao = runtimeFixture.getDao();
        Class<? extends Serializable> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        dao.create(referenceEntityEClass, Payload.map("intAtt", 1), DAO.QueryCustomizer.builder().build());

        // #1
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> dao.create(defaultRequiredEntityEClass, Payload.empty(), DAO.QueryCustomizer.builder().build()));
        assertTrue(exception.getMessage().startsWith("There is missing mandatory attribute/reference on: org.eclipse.emf.ecore.impl.EReferenceImpl@"));
        assertTrue(exception.getMessage().contains("(name: referenceEntity)"));

        // #2
        Serializable refId1 = dao.create(referenceEntityEClass, Payload.map("intAtt", 2), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);
        Serializable refId2 = dao.create(referenceEntityEClass, Payload.map("intAtt", 3), DAO.QueryCustomizer.builder().build()).getAs(idType, idName);

        Payload defaultRequiredEntityResult = dao.create(defaultRequiredEntityEClass, Payload.empty(), DAO.QueryCustomizer.builder().build());
        assertEquals(LocalDate.of(2022, 11, 4), defaultRequiredEntityResult.getAs(LocalDate.class, "createDate"));
        assertEquals(6, defaultRequiredEntityResult.getAs(Integer.class, "sumEntitiesIntegerValue"));

        List<Payload> referenceEntityRelationResult = dao.getNavigationResultAt(defaultRequiredEntityResult.getAs(idType, idName), referenceEntityEReference);
        assertEquals(1, referenceEntityRelationResult.size());
        assertEquals(refId2, referenceEntityRelationResult.get(0).getAs(idType, idName));

        // #3
        IllegalStateException exception1 = assertThrows(IllegalStateException.class, () ->
                dao.create(defaultRequiredEntityEClass, Payload.empty(), DAO.QueryCustomizer.builder().build()));
        assertTrue(exception1.getMessage().contains("Identifier uniqueness violation"));
        IllegalStateException exception2 = assertThrows(IllegalStateException.class, () ->
                dao.create(defaultRequiredEntityEClass, Payload.map("createDate", LocalDate.of(2022, 11, 4)), DAO.QueryCustomizer.builder().build()));
        assertTrue(exception2.getMessage().contains("Identifier uniqueness violation"));

        // #4
        Payload defaultRequiredEntityResult1 = dao.create(defaultRequiredEntityEClass, Payload.map(
                "createDate", LocalDate.of(2022, 11, 5),
                "sumEntitiesIntegerValue", 5,
                "referenceEntity", Payload.map(idName, refId1)
        ), DAO.QueryCustomizer.builder().build());
        assertEquals(LocalDate.of(2022, 11, 5), defaultRequiredEntityResult1.getAs(LocalDate.class, "createDate"));
        assertEquals(5, defaultRequiredEntityResult1.getAs(Integer.class, "sumEntitiesIntegerValue"));

        List<Payload> referenceEntityRelationResult1 = dao.getNavigationResultAt(defaultRequiredEntityResult1.getAs(idType, idName), referenceEntityEReference);
        assertEquals(1, referenceEntityRelationResult1.size());
        assertEquals(refId1, referenceEntityRelationResult1.get(0).getAs(idType, idName));
    }

    @Test
    public void testDefaultValuesOnImplicitCompositionCreate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // C
        DataMember attributeStrC = newDataMemberBuilder()
                .withName("str")
                .withRequired(true)
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();

        EntityType entityC = newEntityTypeBuilder()
                .withName("C")
                .withAttributes(attributeStrC)
                .build();
        entityC.setMappedEntity(entityC);

        TransferObjectType transferC = newTransferObjectTypeBuilder()
                .withName("CT")
                .withAttributes(newDataMemberBuilder()
                                        .withName("transferStr")
                                        .withRequired(true)
                                        .withDataType(stringType)
                                        .withBinding(attributeStrC)
                                        .withMemberType(MemberType.MAPPED)
                                        .build())
                .withMappedEntity(entityC)
                .build();

        // B
        DataMember attributeStrB = newDataMemberBuilder()
                .withName("str")
                .withRequired(true)
                .withDataType(stringType)
                .withDefaultExpression("'apple'")
                .withMemberType(MemberType.STORED)
                .build();

        OneWayRelationMember relationC1 = newOneWayRelationMemberBuilder()
                .withName("c1")
                .withTarget(entityC)
                .withLower(1).withUpper(1)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withDefaultExpression(MODEL_NAME + "::C!filter(c | c.str == 'defaultTarget1')!any()")
                .build();
        OneWayRelationMember relationC2 = newOneWayRelationMemberBuilder()
                .withName("c2")
                .withTarget(entityC)
                .withLower(1).withUpper(1)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withDefaultExpression(MODEL_NAME + "::C!filter(c | c.str == 'defaultTarget2')!any()")
                .build();

        EntityType entityB = newEntityTypeBuilder()
                .withName("B")
                .withAttributes(attributeStrB)
                .withRelations(relationC1, relationC2)
                .build();
        entityB.setMappedEntity(entityB);

        TransferObjectType transferB = newTransferObjectTypeBuilder()
                .withName("BT")
                .withAttributes(newDataMemberBuilder()
                                        .withName("transferStr")
                                        .withRequired(true)
                                        .withDataType(stringType)
                                        .withBinding(attributeStrB)
                                        .withMemberType(MemberType.MAPPED)
                                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("transferC1")
                                       .withTarget(transferC)
                                       .withBinding(relationC1)
                                       .withLower(1).withUpper(1)
                                       .withMemberType(MemberType.MAPPED)
                                       .withRelationKind(RelationKind.AGGREGATION)
                                       .build(),
                               newOneWayRelationMemberBuilder()
                                       .withName("transferC2")
                                       .withTarget(transferC)
                                       .withBinding(relationC2)
                                       .withLower(1).withUpper(1)
                                       .withMemberType(MemberType.MAPPED)
                                       .withRelationKind(RelationKind.AGGREGATION)
                                       .build())
                .withMappedEntity(entityB)
                .build();

        // A
        OneWayRelationMember relationB = newOneWayRelationMemberBuilder()
                .withName("b")
                .withTarget(entityB)
                .withCreateable(true)
                .withUpdateable(true)
                .withDeleteable(true)
                .withLower(1).withUpper(1)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.COMPOSITION)
                .build();

        EntityType entityA = newEntityTypeBuilder().withName("A").withRelations(relationB).build();
        entityA.setMappedEntity(entityA);

        TransferObjectType transferA = newTransferObjectTypeBuilder()
                .withName("AT")
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("transferB")
                                       .withCreateable(true)
                                       .withUpdateable(true)
                                       .withDeleteable(true)
                                       .withTarget(transferB)
                                       .withBinding(relationB)
                                       .withLower(1).withUpper(1)
                                       .withMemberType(MemberType.MAPPED)
                                       .withRelationKind(RelationKind.AGGREGATION)
                                       .build())
                .withMappedEntity(entityA)
                .build();

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, entityA, entityB, entityC, transferA, transferB, transferC)
                .build();

        //runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        Class<? extends Serializable> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();
        EReference c1Reference = runtimeFixture.getAsmReferenceOf(bEClass, "c1").orElseThrow();
        EReference c2Reference = runtimeFixture.getAsmReferenceOf(bEClass, "c2").orElseThrow();
        EClass cEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".C").orElseThrow();
        EClass aTEClass = runtimeFixture.getAsmClassOpt(MODEL_NAME + ".AT").orElseThrow();

        // entity
        dao.create(cEClass, Payload.map(
                "str", "defaultTarget1"
        ), DAO.QueryCustomizer.builder().build());
        dao.create(cEClass, Payload.map(
                "str", "defaultTarget2"
        ), DAO.QueryCustomizer.builder().build());
        dao.create(cEClass, Payload.map(
                "str", "other"
        ), DAO.QueryCustomizer.builder().build());

        Payload instanceOfA = dao.create(aEClass, Payload.map(
                "b", Payload.empty()
        ), DAO.QueryCustomizer.builder().build());

        Payload instanceOfB = instanceOfA.getAsPayload("b");
        assertEquals("apple", instanceOfB.getAs(String.class, "str"));
        List<Payload> instanceOfRC1 = dao.getNavigationResultAt(instanceOfB.getAs(idType, idName), c1Reference);
        assertEquals("defaultTarget1", instanceOfRC1.get(0).getAs(String.class, "str"));
        List<Payload> instanceOfRC2 = dao.getNavigationResultAt(instanceOfB.getAs(idType, idName), c2Reference);
        assertEquals("defaultTarget2", instanceOfRC2.get(0).getAs(String.class, "str"));

        // transfer
        Payload instanceOfAT = dao.create(aTEClass, Payload.map(
                "transferB", Payload.empty()
        ), DAO.QueryCustomizer.builder().build());

        Payload instanceOfBT = instanceOfAT.getAsPayload("transferB");
        assertEquals("apple", instanceOfBT.getAs(String.class, "transferStr"));
        Payload instanceOfRTC1 = instanceOfBT.getAsPayload("transferC1");
        assertEquals("defaultTarget1", instanceOfRTC1.getAs(String.class, "transferStr"));
        Payload instanceOfRTC2 = instanceOfBT.getAsPayload("transferC2");
        assertEquals("defaultTarget2", instanceOfRTC2.getAs(String.class, "transferStr"));
    }

    @Test
    public void testDefaultOfFunction(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // C
        DataMember strAttrC = newDataMemberBuilder()
                .withName("strAttr")
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();

        EntityType entityC = newEntityTypeBuilder()
                .withName("C")
                .withAttributes(strAttrC)
                .build();
        entityC.setMappedEntity(entityC);

        TransferObjectType transferC = newTransferObjectTypeBuilder()
                .withName("CT")
                .withAttributes(newDataMemberBuilder()
                        .withName("strAttr")
                        .withDataType(stringType)
                        .withBinding(strAttrC)
                        .withMemberType(MemberType.MAPPED)
                        .build())
                .withMappedEntity(entityC)
                .build();

        // B
        DataMember strAttrB = newDataMemberBuilder()
                .withName("strAttr")
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();

        EntityType entityB = newEntityTypeBuilder()
                .withName("B")
                .withAttributes(strAttrB)
                .build();
        entityB.setMappedEntity(entityB);

        TransferObjectType transferB = newTransferObjectTypeBuilder()
                .withName("BT")
                .withAttributes(newDataMemberBuilder()
                        .withName("strAttr")
                        .withDataType(stringType)
                        .withBinding(strAttrB)
                        .withMemberType(MemberType.MAPPED)
                        .build())
                .withMappedEntity(entityB)
                .build();

        // A
        OneWayRelationMember relationC = newOneWayRelationMemberBuilder()
                .withName("c")
                .withTarget(entityC)
                .withCreateable(true)
                .withUpdateable(true)
                .withDeleteable(true)
                .withLower(0).withUpper(1)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withDefaultExpression(MODEL_NAME + "::C!filter(c | c.strAttr == 'C')!any()")
                .build();

        OneWayRelationMember relationB = newOneWayRelationMemberBuilder()
                .withName("b")
                .withTarget(entityB)
                .withCreateable(true)
                .withUpdateable(true)
                .withDeleteable(true)
                .withLower(0).withUpper(1)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withDefaultExpression(MODEL_NAME + "::B!filter(b | b.strAttr == 'B')!any()")
                .build();

        EntityType entityA = newEntityTypeBuilder().withName("A").withRelations(relationB, relationC).build();
        entityA.setMappedEntity(entityA);

        TransferObjectType transferAWithEntityDefaults = newTransferObjectTypeBuilder()
                .withName("ATWithEntityDefaults")
                .withRelations(newOneWayRelationMemberBuilder()
                            .withName("b")
                            .withCreateable(true)
                            .withUpdateable(true)
                            .withDeleteable(true)
                            .withTarget(transferB)
                            .withBinding(relationB)
                            .withLower(0).withUpper(1)
                            .withMemberType(MemberType.MAPPED)
                            .withRelationKind(RelationKind.ASSOCIATION)
                            .build(),
                        newOneWayRelationMemberBuilder()
                                .withName("c")
                                .withCreateable(true)
                                . withUpdateable(true)
                                .withDeleteable(true)
                                .withTarget(transferC)
                                .withBinding(relationC)
                                .withLower(0).withUpper(1)
                                .withMemberType(MemberType.MAPPED)
                                .withRelationKind(RelationKind.AGGREGATION)
                                .build())
                .withMappedEntity(entityA)
                .build();

        TransferObjectType transferAWithTransferDefaults = newTransferObjectTypeBuilder()
                .withName("ATWithTransferDefaults")
                .withRelations(newOneWayRelationMemberBuilder()
                                .withName("b")
                                .withCreateable(true)
                                .withUpdateable(true)
                                .withDeleteable(true)
                                .withTarget(transferB)
                                .withBinding(relationB)
                                .withLower(0).withUpper(1)
                                .withMemberType(MemberType.MAPPED)
                                .withRelationKind(RelationKind.ASSOCIATION)
                                .withDefaultExpression(MODEL_NAME + "::B!filter(b | b.strAttr == 'B1')!any()")
                                .build(),
                        newOneWayRelationMemberBuilder()
                                .withName("c")
                                .withCreateable(true)
                                . withUpdateable(true)
                                .withDeleteable(true)
                                .withTarget(transferC)
                                .withBinding(relationC)
                                .withLower(0).withUpper(1)
                                .withMemberType(MemberType.MAPPED)
                                .withRelationKind(RelationKind.AGGREGATION)
                                .withDefaultExpression(MODEL_NAME + "::C!filter(c | c.strAttr == 'C1')!any()")
                                .build())
                .withMappedEntity(entityA)
                .build();

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, entityA, entityB, entityC, transferAWithEntityDefaults, transferAWithTransferDefaults, transferB, transferC)
                .build();

        //runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        Class<? extends Serializable> idType = runtimeFixture.getIdProvider().getType();
        String idName = runtimeFixture.getIdProvider().getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();
        EClass cEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".C").orElseThrow();
        EReference cReference = runtimeFixture.getAsmReferenceOf(aEClass, "c").orElseThrow();
        EReference bReference = runtimeFixture.getAsmReferenceOf(aEClass, "b").orElseThrow();
        EClass transferAWithEntityDefaultsEClass = runtimeFixture.getAsmClassOpt(MODEL_NAME + ".ATWithEntityDefaults").orElseThrow();
        EClass transferAWithTransferDefaultsEClass = runtimeFixture.getAsmClassOpt(MODEL_NAME + ".ATWithTransferDefaults").orElseThrow();

        Payload b = dao.create(bEClass, Payload.map(
                "strAttr", "B"
        ), DAO.QueryCustomizer.builder().build());
        Payload c = dao.create(cEClass, Payload.map(
                "strAttr", "C"
        ), DAO.QueryCustomizer.builder().build());

        // Check transfer defaults
        Payload defaultsOfATWithAssociations = dao.getDefaultsOf(transferAWithEntityDefaultsEClass);

        assertEquals(b.getAs(idType, idName), defaultsOfATWithAssociations.getAsPayload("b").getAs(idType, idName));
        assertEquals(c.getAs(idType, idName), defaultsOfATWithAssociations.getAsPayload("c").getAs(idType, idName));

        Payload defaultsOfATWithoutAssociations = dao.getDefaultsOf(transferAWithEntityDefaultsEClass, false);

        assertNull(defaultsOfATWithoutAssociations.getAsPayload("b"));
        assertEquals(c.getAs(idType, idName), defaultsOfATWithoutAssociations.getAsPayload("c").getAs(idType, idName));

        // Check transfer defaults
        Payload b1 = dao.create(bEClass, Payload.map(
                "strAttr", "B1"
        ), DAO.QueryCustomizer.builder().build());
        Payload c1 = dao.create(cEClass, Payload.map(
                "strAttr", "C1"
        ), DAO.QueryCustomizer.builder().build());

        Payload defaultsOfATWithAssociationsInTransfer = dao.getDefaultsOf(transferAWithTransferDefaultsEClass);

        assertEquals(b1.getAs(idType, idName), defaultsOfATWithAssociationsInTransfer.getAsPayload("b").getAs(idType, idName));
        assertEquals(c1.getAs(idType, idName), defaultsOfATWithAssociationsInTransfer.getAsPayload("c").getAs(idType, idName));

        Payload defaultsOfATWithoutAssociationsInTransfer = dao.getDefaultsOf(transferAWithTransferDefaultsEClass, false);

        assertNull(defaultsOfATWithoutAssociationsInTransfer.getAsPayload("b"));
        assertEquals(c1.getAs(idType, idName), defaultsOfATWithoutAssociationsInTransfer.getAsPayload("c").getAs(idType, idName));

    }

}
