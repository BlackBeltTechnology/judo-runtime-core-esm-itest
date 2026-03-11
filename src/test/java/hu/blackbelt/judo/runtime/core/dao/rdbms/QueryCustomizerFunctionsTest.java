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
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.DateType;
import hu.blackbelt.judo.meta.esm.type.EnumerationType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.meta.esm.type.TimestampType;
import hu.blackbelt.judo.meta.esm.type.TimeType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static hu.blackbelt.judo.meta.esm.measure.DurationType.SECOND;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class QueryCustomizerFunctionsTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private EAttribute resolveAttr(EClass eClass, String name) {
        return eClass.getEAllAttributes().stream()
                .filter(a -> name.equals(a.getName())).findFirst().orElseThrow();
    }

    // ---- Ordering by stored attributes ----

    @Test
    public void testOrderByAscending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember stringAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("OrdEntity")
                .withAttributes(stringAttr, integerAttr, scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, scaledType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".OrdEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("stringAttr", "banana", "integerAttr", 20, "scaledAttr", 2.5), null);
        runtimeFixture.getDao().create(eClass, map("stringAttr", "apple", "integerAttr", 10, "scaledAttr", 1.5), null);

        // Order by string ascending
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "stringAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "stringAttr"), equalTo("apple"));
        assertThat(result.get(1).getAs(String.class, "stringAttr"), equalTo("banana"));

        // Order by integer ascending
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "integerAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(10));

        // Order by scaled ascending
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "scaledAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Double.class, "scaledAttr"), equalTo(1.5));
    }

    @Test
    public void testOrderByDescending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember stringAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("OrdEntity")
                .withAttributes(stringAttr, integerAttr, scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, scaledType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".OrdEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("stringAttr", "apple", "integerAttr", 10, "scaledAttr", 1.5), null);
        runtimeFixture.getDao().create(eClass, map("stringAttr", "banana", "integerAttr", 20, "scaledAttr", 2.5), null);

        // Order by string descending
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "stringAttr")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "stringAttr"), equalTo("banana"));
        assertThat(result.get(1).getAs(String.class, "stringAttr"), equalTo("apple"));

        // Order by integer descending
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "integerAttr")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(20));
    }

    @Test
    public void testOrderByBooleanDateTimeEnum(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(SECOND).build();
        final TimeType timeType = newTimeTypeBuilder().withName("Time").withBaseUnit(SECOND).build();
        final EnumerationType enumType = newEnumerationTypeBuilder().withName("Priority")
                .withMembers(
                        newEnumerationMemberBuilder().withName("LOW").withOrdinal(0).build(),
                        newEnumerationMemberBuilder().withName("HIGH").withOrdinal(1).build()
                ).build();

        final DataMember boolAttr = newDataMemberBuilder().withName("boolAttr").withDataType(booleanType).withMemberType(STORED).build();
        final DataMember dateAttr = newDataMemberBuilder().withName("dateAttr").withDataType(dateType).withMemberType(STORED).build();
        final DataMember tsAttr = newDataMemberBuilder().withName("tsAttr").withDataType(timestampType).withMemberType(STORED).build();
        final DataMember timeAttr = newDataMemberBuilder().withName("timeAttr").withDataType(timeType).withMemberType(STORED).build();
        final DataMember enumAttr = newDataMemberBuilder().withName("enumAttr").withDataType(enumType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TypedEntity")
                .withAttributes(boolAttr, dateAttr, tsAttr, timeAttr, enumAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(booleanType, dateType, timestampType, timeType, enumType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".TypedEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map(
                "boolAttr", true,
                "dateAttr", LocalDate.of(2025, 1, 1),
                "tsAttr", OffsetDateTime.of(2025, 1, 1, 10, 0, 0, 0, ZoneOffset.UTC),
                "timeAttr", LocalTime.of(10, 0),
                "enumAttr", 1
        ), null);
        runtimeFixture.getDao().create(eClass, map(
                "boolAttr", false,
                "dateAttr", LocalDate.of(2024, 1, 1),
                "tsAttr", OffsetDateTime.of(2024, 1, 1, 10, 0, 0, 0, ZoneOffset.UTC),
                "timeAttr", LocalTime.of(8, 0),
                "enumAttr", 0
        ), null);

        // Order by date ascending
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "dateAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(LocalDate.class, "dateAttr"), equalTo(LocalDate.of(2024, 1, 1)));

        // Order by date descending
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "dateAttr")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(LocalDate.class, "dateAttr"), equalTo(LocalDate.of(2025, 1, 1)));

        // Order by time ascending
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "timeAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(LocalTime.class, "timeAttr"), equalTo(LocalTime.of(8, 0)));

        // Order by enum ascending
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "enumAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "enumAttr"), equalTo(0));
    }

    // ---- Ordering by derived attributes ----

    @Test
    public void testDerivedOrderByAscending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember storedInt = newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(STORED).build();
        final DataMember storedStr = newDataMemberBuilder().withName("storedStr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember derivedInt = newDataMemberBuilder().withName("derivedInt").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedInt").build();
        final DataMember derivedStr = newDataMemberBuilder().withName("derivedStr").withDataType(stringType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedStr").build();

        final EntityType entity = newEntityTypeBuilder().withName("DrvEntity")
                .withAttributes(storedInt, storedStr, derivedInt, derivedStr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".DrvEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("storedInt", 20, "storedStr", "banana"), null);
        runtimeFixture.getDao().create(eClass, map("storedInt", 10, "storedStr", "apple"), null);

        // Order by derived integer ascending
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedInt")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "derivedInt"), equalTo(10));
        assertThat(result.get(1).getAs(Integer.class, "derivedInt"), equalTo(20));

        // Order by derived string ascending
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedStr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "derivedStr"), equalTo("apple"));
    }

    @Test
    public void testDerivedOrderByDescending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember storedInt = newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(STORED).build();
        final DataMember derivedInt = newDataMemberBuilder().withName("derivedInt").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedInt").build();

        final EntityType entity = newEntityTypeBuilder().withName("DrvEntity")
                .withAttributes(storedInt, derivedInt).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".DrvEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("storedInt", 10), null);
        runtimeFixture.getDao().create(eClass, map("storedInt", 20), null);

        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedInt")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "derivedInt"), equalTo(20));
        assertThat(result.get(1).getAs(Integer.class, "derivedInt"), equalTo(10));
    }

    // ---- Ordering by aggregated-derived attributes ----

    @Test
    public void testAggregatedDerivedOrderByAscending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember itemNumber = newDataMemberBuilder().withName("number").withDataType(integerType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(itemNumber).build();
        useEntityType(itemEntity).withMapping(newMappingBuilder().withTarget(itemEntity).build()).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember sumOfItems = newDataMemberBuilder().withName("sumOfItems").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.items!sum(i | i.number)").build();
        final DataMember countOfItems = newDataMemberBuilder().withName("countOfItems").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.items!count()").build();
        final DataMember minOfItems = newDataMemberBuilder().withName("minOfItems").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.items!min(i | i.number)").build();
        final DataMember maxOfItems = newDataMemberBuilder().withName("maxOfItems").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.items!max(i | i.number)").build();

        final EntityType parentEntity = newEntityTypeBuilder().withName("Parent")
                .withAttributes(name, sumOfItems, countOfItems, minOfItems, maxOfItems)
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("items").withTarget(itemEntity)
                                .withLower(0).withUpper(-1).withMemberType(STORED)
                                .withRelationKind(RelationKind.COMPOSITION).build()
                ).build();
        useEntityType(parentEntity).withMapping(newMappingBuilder().withTarget(parentEntity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, scaledType, stringType, itemEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Parent").orElseThrow();
        final EClass itemClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();

        // Parent1: items with numbers 1, 2 → sum=3, count=2, min=1, max=2
        runtimeFixture.getDao().create(parentClass, map("name", "P1",
                "items", List.of(map("number", 1), map("number", 2))), null);
        // Parent2: items with numbers 10, 20 → sum=30, count=2, min=10, max=20
        runtimeFixture.getDao().create(parentClass, map("name", "P2",
                "items", List.of(map("number", 10), map("number", 20))), null);

        // Order by sum ascending
        List<Payload> result = runtimeFixture.getDao().search(parentClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(parentClass, "sumOfItems")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("P1"));
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("P2"));

        // Order by min ascending
        result = runtimeFixture.getDao().search(parentClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(parentClass, "minOfItems")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("P1"));

        // Order by max ascending
        result = runtimeFixture.getDao().search(parentClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(parentClass, "maxOfItems")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("P1"));
    }

    @Test
    public void testAggregatedDerivedOrderByDescending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember itemNumber = newDataMemberBuilder().withName("number").withDataType(integerType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(itemNumber).build();
        useEntityType(itemEntity).withMapping(newMappingBuilder().withTarget(itemEntity).build()).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember sumOfItems = newDataMemberBuilder().withName("sumOfItems").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.items!sum(i | i.number)").build();

        final EntityType parentEntity = newEntityTypeBuilder().withName("Parent")
                .withAttributes(name, sumOfItems)
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("items").withTarget(itemEntity)
                                .withLower(0).withUpper(-1).withMemberType(STORED)
                                .withRelationKind(RelationKind.COMPOSITION).build()
                ).build();
        useEntityType(parentEntity).withMapping(newMappingBuilder().withTarget(parentEntity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, stringType, itemEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Parent").orElseThrow();

        runtimeFixture.getDao().create(parentClass, map("name", "P1",
                "items", List.of(map("number", 1), map("number", 2))), null);
        runtimeFixture.getDao().create(parentClass, map("name", "P2",
                "items", List.of(map("number", 10), map("number", 20))), null);

        List<Payload> result = runtimeFixture.getDao().search(parentClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(parentClass, "sumOfItems")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("P2"));
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("P1"));
    }

    // ---- Multi-field ordering ----

    @Test
    public void testMultiFieldOrderingOnEntity(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember department = newDataMemberBuilder().withName("department").withDataType(stringType).withMemberType(STORED).build();
        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember salary = newDataMemberBuilder().withName("salary").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("Employee")
                .withAttributes(department, name, salary).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Employee").orElseThrow();

        runtimeFixture.getDao().create(entityType, map("department", "Eng", "name", "Alice", "salary", 100), null);
        runtimeFixture.getDao().create(entityType, map("department", "Eng", "name", "Bob", "salary", 90), null);
        runtimeFixture.getDao().create(entityType, map("department", "HR", "name", "Charlie", "salary", 80), null);
        runtimeFixture.getDao().create(entityType, map("department", "HR", "name", "Diana", "salary", 95), null);

        // Order by department ASC, then salary DESC
        final List<Payload> ordered = runtimeFixture.getDao().search(entityType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(entityType, "department")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(entityType, "salary")).descending(true).build())
                        .build());

        assertThat(ordered.size(), equalTo(4));
        assertThat(ordered.get(0).getAs(String.class, "name"), equalTo("Alice"));
        assertThat(ordered.get(1).getAs(String.class, "name"), equalTo("Bob"));
        assertThat(ordered.get(2).getAs(String.class, "name"), equalTo("Diana"));
        assertThat(ordered.get(3).getAs(String.class, "name"), equalTo("Charlie"));

        // String filter
        final List<Payload> engOnly = runtimeFixture.getDao().search(entityType,
                DAO.QueryCustomizer.builder()
                        .filter("this.department == 'Eng'")
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(entityType, "name")).descending(false).build())
                        .build());
        assertThat(engOnly.size(), equalTo(2));
        assertThat(engOnly.get(0).getAs(String.class, "name"), equalTo("Alice"));
        assertThat(engOnly.get(1).getAs(String.class, "name"), equalTo("Bob"));
    }

    @Test
    public void testMultiFieldOrderByDescending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember age = newDataMemberBuilder().withName("age").withDataType(integerType).withMemberType(STORED).build();
        final DataMember score = newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("Person")
                .withAttributes(name, age, score).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "Alice", "age", 30, "score", 90), null);
        runtimeFixture.getDao().create(eClass, map("name", "Bob", "age", 30, "score", 80), null);
        runtimeFixture.getDao().create(eClass, map("name", "Charlie", "age", 25, "score", 95), null);

        // All fields descending: age desc, then score desc
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "age")).descending(true).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "score")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("Alice"));   // age 30, score 90
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("Bob"));     // age 30, score 80
        assertThat(result.get(2).getAs(String.class, "name"), equalTo("Charlie")); // age 25
    }

    @Test
    public void testMultiDerivedOrderBy(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember storedA = newDataMemberBuilder().withName("storedA").withDataType(integerType).withMemberType(STORED).build();
        final DataMember storedB = newDataMemberBuilder().withName("storedB").withDataType(integerType).withMemberType(STORED).build();
        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember derivedA = newDataMemberBuilder().withName("derivedA").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedA").build();
        final DataMember derivedB = newDataMemberBuilder().withName("derivedB").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedB").build();

        final EntityType entity = newEntityTypeBuilder().withName("DrvMulti")
                .withAttributes(storedA, storedB, name, derivedA, derivedB).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".DrvMulti").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "X", "storedA", 1, "storedB", 20), null);
        runtimeFixture.getDao().create(eClass, map("name", "Y", "storedA", 1, "storedB", 10), null);
        runtimeFixture.getDao().create(eClass, map("name", "Z", "storedA", 2, "storedB", 5), null);

        // Order by derivedA asc, derivedB asc
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedA")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedB")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("Y")); // A=1, B=10
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("X")); // A=1, B=20
        assertThat(result.get(2).getAs(String.class, "name"), equalTo("Z")); // A=2, B=5

        // Order by derivedA desc, derivedB desc
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedA")).descending(true).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedB")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("Z")); // A=2
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("X")); // A=1, B=20
        assertThat(result.get(2).getAs(String.class, "name"), equalTo("Y")); // A=1, B=10
    }

    @Test
    public void testMultiAggregatedDerivedOrderBy(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember itemNumber = newDataMemberBuilder().withName("number").withDataType(integerType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(itemNumber).build();
        useEntityType(itemEntity).withMapping(newMappingBuilder().withTarget(itemEntity).build()).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember sumOfItems = newDataMemberBuilder().withName("sumOfItems").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.items!sum(i | i.number)").build();
        final DataMember minOfItems = newDataMemberBuilder().withName("minOfItems").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.items!min(i | i.number)").build();

        final EntityType parentEntity = newEntityTypeBuilder().withName("Parent")
                .withAttributes(name, sumOfItems, minOfItems)
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("items").withTarget(itemEntity)
                                .withLower(0).withUpper(-1).withMemberType(STORED)
                                .withRelationKind(RelationKind.COMPOSITION).build()
                ).build();
        useEntityType(parentEntity).withMapping(newMappingBuilder().withTarget(parentEntity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, stringType, itemEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Parent").orElseThrow();

        runtimeFixture.getDao().create(parentClass, map("name", "P1",
                "items", List.of(map("number", 5), map("number", 15))), null); // sum=20, min=5
        runtimeFixture.getDao().create(parentClass, map("name", "P2",
                "items", List.of(map("number", 1), map("number", 30))), null); // sum=31, min=1
        runtimeFixture.getDao().create(parentClass, map("name", "P3",
                "items", List.of(map("number", 10), map("number", 10))), null); // sum=20, min=10

        // Order by sum asc, then min asc
        List<Payload> result = runtimeFixture.getDao().search(parentClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(parentClass, "sumOfItems")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(parentClass, "minOfItems")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("P1")); // sum=20, min=5
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("P3")); // sum=20, min=10
        assertThat(result.get(2).getAs(String.class, "name"), equalTo("P2")); // sum=31

        // Order by sum desc, min desc
        result = runtimeFixture.getDao().search(parentClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(parentClass, "sumOfItems")).descending(true).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(parentClass, "minOfItems")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("P2")); // sum=31
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("P3")); // sum=20, min=10
        assertThat(result.get(2).getAs(String.class, "name"), equalTo("P1")); // sum=20, min=5
    }

    @Test
    public void testMultiMixedPrimitiveAndDerivedOrderBy(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember storedVal = newDataMemberBuilder().withName("storedVal").withDataType(integerType).withMemberType(STORED).build();
        final DataMember derivedVal = newDataMemberBuilder().withName("derivedVal").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedVal").build();

        final EntityType entity = newEntityTypeBuilder().withName("MixedEntity")
                .withAttributes(name, storedVal, derivedVal).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".MixedEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "A", "storedVal", 10), null);
        runtimeFixture.getDao().create(eClass, map("name", "B", "storedVal", 10), null);
        runtimeFixture.getDao().create(eClass, map("name", "C", "storedVal", 20), null);

        // Order by derived asc, then stored name asc
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedVal")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "name")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("A")); // val=10, name=A
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("B")); // val=10, name=B
        assertThat(result.get(2).getAs(String.class, "name"), equalTo("C")); // val=20

        // Mixed descending
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "derivedVal")).descending(true).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "name")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("C")); // val=20
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("B")); // val=10, name=B
        assertThat(result.get(2).getAs(String.class, "name"), equalTo("A")); // val=10, name=A
    }

    // ---- Mask tests ----

    @Test
    public void testMask(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember age = newDataMemberBuilder().withName("age").withDataType(integerType).withMemberType(STORED).build();
        final DataMember score = newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("Masked")
                .withAttributes(name, age, score).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Masked").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "test", "age", 25, "score", 90), null);

        // Search with mask: only name and age
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .mask(Map.of("name", true, "age", true))
                        .filter("this.name == 'test'")
                        .build());

        assertThat(result.size(), equalTo(1));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("test"));
        assertThat(result.get(0).getAs(Integer.class, "age"), equalTo(25));
        assertNull(result.get(0).get("score"));
    }

    // ---- Filter tests ----

    @Test
    public void testFilterWithCount(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember age = newDataMemberBuilder().withName("age").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("FilterEntity")
                .withAttributes(name, age).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".FilterEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "Alice", "age", 30), null);
        runtimeFixture.getDao().create(eClass, map("name", "Bob", "age", 25), null);
        runtimeFixture.getDao().create(eClass, map("name", "Charlie", "age", 35), null);

        // Filter with count
        long count = runtimeFixture.getDao().count(eClass,
                DAO.QueryCustomizer.builder().filter("this.age >= 30").build());
        assertThat(count, equalTo(2L));

        // Filter with search
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder().filter("this.age >= 30")
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "age")).descending(false).build())
                        .build());
        assertThat(result.size(), equalTo(2));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("Alice"));
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("Charlie"));
    }

    @Test
    public void testFilterWithOrExpression(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("OrEntity")
                .withAttributes(name).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".OrEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "Alice"), null);
        runtimeFixture.getDao().create(eClass, map("name", "Bob"), null);
        runtimeFixture.getDao().create(eClass, map("name", "Charlie"), null);

        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .filter("this.name == 'Alice' or this.name == 'Charlie'")
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "name")).descending(false).build())
                        .build());
        assertThat(result.size(), equalTo(2));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("Alice"));
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("Charlie"));
    }

    @Test
    public void testFilterWithPatternMatching(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("PatternEntity")
                .withAttributes(name).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".PatternEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "test_value"), null);
        runtimeFixture.getDao().create(eClass, map("name", "another"), null);
        runtimeFixture.getDao().create(eClass, map("name", "test_other"), null);

        // Like pattern
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .filter("this.name!like('test%')")
                        .build());
        assertThat(result.size(), equalTo(2));

        // Combined like patterns
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .filter("this.name!like('test%') and this.name!like('%value')")
                        .build());
        assertThat(result.size(), equalTo(1));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("test_value"));
    }

    @Test
    public void testFilterAndMaskCombined(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember value = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final DataMember extra = newDataMemberBuilder().withName("extra").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("Combined")
                .withAttributes(name, value, extra).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Combined").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "A", "value", 10, "extra", "x"), null);
        runtimeFixture.getDao().create(eClass, map("name", "B", "value", 20, "extra", "y"), null);

        // Filter + mask + order
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .filter("this.value >= 10")
                        .mask(Map.of("name", true, "value", true))
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "name")).descending(false).build())
                        .build());

        assertThat(result.size(), equalTo(2));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("A"));
        assertNull(result.get(0).get("extra"));
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("B"));
        assertNull(result.get(1).get("extra"));
    }

    @Test
    public void testSeekPagination(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("PageEntity")
                .withAttributes(name).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".PageEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "A"), null);
        runtimeFixture.getDao().create(eClass, map("name", "B"), null);
        runtimeFixture.getDao().create(eClass, map("name", "C"), null);
        runtimeFixture.getDao().create(eClass, map("name", "D"), null);

        // Seek with limit
        List<Payload> result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "name")).descending(false).build())
                        .seek(DAO.Seek.builder().limit(2).build())
                        .build());
        assertThat(result.size(), equalTo(2));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("A"));
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("B"));

        // Seek with offset and limit
        result = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(eClass, "name")).descending(false).build())
                        .seek(DAO.Seek.builder().offset(2).limit(2).build())
                        .build());
        assertThat(result.size(), equalTo(2));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("C"));
        assertThat(result.get(1).getAs(String.class, "name"), equalTo("D"));
    }
}
