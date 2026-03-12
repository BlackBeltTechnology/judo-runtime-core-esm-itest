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
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.measure.DurationType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.DateType;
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
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsCollectionWithSize.hasSize;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MappedTransferFiltersTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testStringFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember valueAttr = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("Item").withAttributes(nameAttr, valueAttr).build();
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

        // Create test data
        runtimeFixture.getDao().create(transferType, map("name", "Apple", "value", 10), null);
        runtimeFixture.getDao().create(transferType, map("name", "Banana", "value", 20), null);
        runtimeFixture.getDao().create(transferType, map("name", "Cherry", "value", 30), null);

        // String equality filter
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.name == 'Apple'")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("Apple"));

        // String not-equal filter
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.name != 'Apple'")
                .build());
        assertThat(results, hasSize(2));

        // String regex match
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.name!matches('.*an.*')")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("Banana"));

        // String comparison (lexicographic)
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.name < 'Banana'")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("Apple"));

        // Count
        long count = runtimeFixture.getDao().count(transferType, DAO.QueryCustomizer.builder()
                .filter("this.name >= 'Banana'")
                .build());
        assertThat(count, equalTo(2L));
    }

    @Test
    public void testNumericFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType decimalType = newNumericTypeBuilder().withName("Decimal").withPrecision(9).withScale(2).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember intAttr = newDataMemberBuilder().withName("intAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember decAttr = newDataMemberBuilder().withName("decAttr").withDataType(decimalType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("NumEntity").withAttributes(nameAttr, intAttr, decAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("NumTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("intAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(intAttr).build(),
                        newDataMemberBuilder().withName("decAttr").withDataType(decimalType).withMemberType(MAPPED).withBinding(decAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, decimalType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".NumTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "A", "intAttr", 1, "decAttr", 1.23), null);
        runtimeFixture.getDao().create(transferType, map("name", "B", "intAttr", 2, "decAttr", 2.34), null);
        runtimeFixture.getDao().create(transferType, map("name", "C", "intAttr", 3, "decAttr", 3.45), null);

        // Integer equality
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.intAttr == 2")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("B"));

        // Integer range
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.intAttr >= 1 and this.intAttr < 3")
                .build());
        assertThat(results, hasSize(2));

        // Decimal filter
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.decAttr > 2.0")
                .build());
        assertThat(results, hasSize(2));

        // Integer not-equal
        long count = runtimeFixture.getDao().count(transferType, DAO.QueryCustomizer.builder()
                .filter("this.intAttr != 2")
                .build());
        assertThat(count, equalTo(2L));
    }

    @Test
    public void testBooleanFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember activeAttr = newDataMemberBuilder().withName("active").withDataType(booleanType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("BoolEntity").withAttributes(nameAttr, activeAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("BoolTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("active").withDataType(booleanType).withMemberType(MAPPED).withBinding(activeAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".BoolTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "Active1", "active", true), null);
        runtimeFixture.getDao().create(transferType, map("name", "Active2", "active", true), null);
        runtimeFixture.getDao().create(transferType, map("name", "Inactive", "active", false), null);

        // Filter true
        List<Payload> activeItems = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.active == true")
                .build());
        assertThat(activeItems, hasSize(2));

        // Filter false
        List<Payload> inactiveItems = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.active == false")
                .build());
        assertThat(inactiveItems, hasSize(1));
        assertThat(inactiveItems.get(0).getAs(String.class, "name"), equalTo("Inactive"));
    }

    @Test
    public void testDateFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember dateAttr = newDataMemberBuilder().withName("dateAttr").withDataType(dateType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("DateEntity").withAttributes(nameAttr, dateAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("DateTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("dateAttr").withDataType(dateType).withMemberType(MAPPED).withBinding(dateAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, dateType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DateTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "Old", "dateAttr", LocalDate.of(1999, 9, 19)), null);
        runtimeFixture.getDao().create(transferType, map("name", "Mid", "dateAttr", LocalDate.of(2010, 6, 15)), null);
        runtimeFixture.getDao().create(transferType, map("name", "New", "dateAttr", LocalDate.of(2022, 7, 11)), null);

        // Date equality
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.dateAttr == `2010-06-15`")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("Mid"));

        // Date range
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.dateAttr >= `2000-01-01` and this.dateAttr < `2020-01-01`")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("Mid"));

        // Date greater-than
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.dateAttr > `2020-01-01`")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("New"));

        // Count with date filter
        long count = runtimeFixture.getDao().count(transferType, DAO.QueryCustomizer.builder()
                .filter("this.dateAttr < `2015-01-01`")
                .build());
        assertThat(count, equalTo(2L));
    }

    @Test
    public void testDerivedAttributeFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember firstName = newDataMemberBuilder().withName("firstName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember lastName = newDataMemberBuilder().withName("lastName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember age = newDataMemberBuilder().withName("age").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(firstName, lastName, age)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        // Transfer with a derived fullName
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("PersonTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("firstName").withDataType(stringType).withMemberType(MAPPED).withBinding(firstName).build(),
                        newDataMemberBuilder().withName("lastName").withDataType(stringType).withMemberType(MAPPED).withBinding(lastName).build(),
                        newDataMemberBuilder().withName("age").withDataType(integerType).withMemberType(MAPPED).withBinding(age).build(),
                        newDataMemberBuilder().withName("fullName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.firstName + ' ' + self.lastName").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PersonTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("firstName", "John", "lastName", "Doe", "age", 30), null);
        runtimeFixture.getDao().create(transferType, map("firstName", "Jane", "lastName", "Smith", "age", 25), null);
        runtimeFixture.getDao().create(transferType, map("firstName", "Bob", "lastName", "Doe", "age", 40), null);

        // Filter on derived attribute
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.fullName == 'John Doe'")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "firstName"), equalTo("John"));

        // Filter combining stored and derived
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.fullName!matches('.*Doe') and this.age > 35")
                .build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "firstName"), equalTo("Bob"));
    }

    @Test
    public void testMultipleFiltersOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember scoreAttr = newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(STORED).build();
        final DataMember activeAttr = newDataMemberBuilder().withName("active").withDataType(booleanType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("Player").withAttributes(nameAttr, scoreAttr, activeAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("PlayerTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(MAPPED).withBinding(scoreAttr).build(),
                        newDataMemberBuilder().withName("active").withDataType(booleanType).withMemberType(MAPPED).withBinding(activeAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, booleanType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PlayerTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "Alice", "score", 100, "active", true), null);
        runtimeFixture.getDao().create(transferType, map("name", "Bob", "score", 200, "active", true), null);
        runtimeFixture.getDao().create(transferType, map("name", "Charlie", "score", 150, "active", false), null);
        runtimeFixture.getDao().create(transferType, map("name", "Diana", "score", 50, "active", true), null);

        // Combined filter: active AND score >= 100
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.active == true and this.score >= 100")
                .build());
        assertThat(results, hasSize(2));

        // Combined filter with OR
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.name == 'Alice' or this.name == 'Diana'")
                .build());
        assertThat(results, hasSize(2));

        // isDefined check with filter
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.name!isDefined()")
                .build());
        assertThat(results, hasSize(4));
    }

    // ── 7. Scaled number filter ──────────────────────────────────────────────

    @Test
    public void testScaledNumberFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("ScaledEntity").withAttributes(nameAttr, scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ScaledTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scaledAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, scaledType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ScaledTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "A", "scaledAttr", 1.23), null);
        runtimeFixture.getDao().create(transferType, map("name", "B", "scaledAttr", 2.34), null);
        runtimeFixture.getDao().create(transferType, map("name", "C"), null); // undefined

        // Equality
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr == 1.23").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Range
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr >= 1 and this.scaledAttr <= 2").build());
        assertThat(results, hasSize(1));

        // Inequality
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr != 1.23").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("B"));

        // isDefined / isUndefined
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr!isUndefined()").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("C"));

        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr!isDefined()").build());
        assertThat(results, hasSize(2));
    }

    // ── 8. Timestamp filter ──────────────────────────────────────────────────

    @Test
    public void testTimestampFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.SECOND).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember tsAttr = newDataMemberBuilder().withName("tsAttr").withDataType(timestampType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TsEntity").withAttributes(nameAttr, tsAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TsTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("tsAttr").withDataType(timestampType).withMemberType(MAPPED).withBinding(tsAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, timestampType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TsTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "A", "tsAttr", LocalDateTime.of(2022, 7, 11, 19, 9, 33)), null);
        runtimeFixture.getDao().create(transferType, map("name", "B", "tsAttr", LocalDateTime.of(1999, 9, 19, 9, 9, 9)), null);
        runtimeFixture.getDao().create(transferType, map("name", "C"), null); // undefined

        // Equality
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr == `2022-07-11T19:09:33`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Range
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr >= `2000-01-01T00:00:00` and this.tsAttr < `2023-01-01T00:00:00`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Greater than
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr > `2020-01-01T00:00:00`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // isDefined / isUndefined
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr!isUndefined()").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("C"));
    }

    // ── 9. Time filter ───────────────────────────────────────────────────────

    @Test
    public void testTimeFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final TimeType timeType = newTimeTypeBuilder().withName("Time").withBaseUnit(DurationType.SECOND).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember timeAttr = newDataMemberBuilder().withName("timeAttr").withDataType(timeType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TimeEntity").withAttributes(nameAttr, timeAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TimeTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("timeAttr").withDataType(timeType).withMemberType(MAPPED).withBinding(timeAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, timeType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TimeTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "A", "timeAttr", LocalTime.of(23, 59, 59)), null);
        runtimeFixture.getDao().create(transferType, map("name", "B", "timeAttr", LocalTime.of(12, 34, 56)), null);
        runtimeFixture.getDao().create(transferType, map("name", "C"), null); // undefined

        // Equality
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr == `23:59:59`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Range
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr >= `12:34:56`").build());
        assertThat(results, hasSize(2));

        // Greater than
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr > `12:34:56`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // isDefined / isUndefined
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr!isUndefined()").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("C"));
    }

    // ── 10. Enum filter ──────────────────────────────────────────────────────

    @Test
    public void testEnumFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final EnumerationType colorEnum = newEnumerationTypeBuilder().withName("Color")
                .withMembers(
                        newEnumerationMemberBuilder().withName("RED").withOrdinal(0).build(),
                        newEnumerationMemberBuilder().withName("GREEN").withOrdinal(1).build(),
                        newEnumerationMemberBuilder().withName("BLUE").withOrdinal(2).build())
                .build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember colorAttr = newDataMemberBuilder().withName("color").withDataType(colorEnum).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("ColorEntity").withAttributes(nameAttr, colorAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ColorTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("color").withDataType(colorEnum).withMemberType(MAPPED).withBinding(colorAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, colorEnum, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ColorTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "A", "color", 0), null); // RED
        runtimeFixture.getDao().create(transferType, map("name", "B", "color", 1), null); // GREEN
        runtimeFixture.getDao().create(transferType, map("name", "C"), null); // undefined

        // Equality (enum ordinal)
        List<Payload> results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.color == M::Color#RED").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Not equal
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.color != M::Color#RED").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("B"));

        // isDefined / isUndefined
        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.color!isUndefined()").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("C"));

        results = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.color!isDefined()").build());
        assertThat(results, hasSize(2));
    }

    // ── 11. Filter by non-existent name ──────────────────────────────────────

    @Test
    public void testFilterByNonExistentAttributeOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("SimpleEntity").withAttributes(nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("SimpleTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SimpleTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "Test"), null);

        // Filtering by a non-existent attribute should throw
        assertThrows(Exception.class, () ->
                runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                        .filter("this.nonExistent == 'foo'").build()));
    }

    // ── 12. Navigation filter via derived attributes ────────────────────────

    @Test
    public void testNavigationFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Country entity
        final DataMember countryName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType country = newEntityTypeBuilder().withName("Country").withAttributes(countryName).build();
        country.setMapping(newMappingBuilder().withTarget(country).build());

        // City entity with reference to Country
        final DataMember cityName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember cityCountry = newOneWayRelationMemberBuilder()
                .withName("country").withTarget(country).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final EntityType city = newEntityTypeBuilder().withName("City").withAttributes(cityName).withRelations(cityCountry).build();
        city.setMapping(newMappingBuilder().withTarget(city).build());

        // Person entity with reference to City — derived attribute for city name
        final DataMember personName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember personCity = newOneWayRelationMemberBuilder()
                .withName("city").withTarget(city).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final EntityType person = newEntityTypeBuilder().withName("Person").withAttributes(personName).withRelations(personCity).build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        // Car entity with reference to Person (owner) — derived attributes for navigation
        final DataMember plate = newDataMemberBuilder().withName("plate").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember carOwner = newOneWayRelationMemberBuilder()
                .withName("owner").withTarget(person).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final EntityType car = newEntityTypeBuilder().withName("Car").withAttributes(plate).withRelations(carOwner).build();
        car.setMapping(newMappingBuilder().withTarget(car).build());

        // Transfer types with derived navigation attributes
        final TransferObjectType countryTransfer = newTransferObjectTypeBuilder()
                .withName("CountryTransfer").withMappedEntity(country)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(countryName).build())
                .build();

        final TransferObjectType cityTransfer = newTransferObjectTypeBuilder()
                .withName("CityTransfer").withMappedEntity(city)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(cityName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("country").withTarget(country)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(cityCountry)
                                .withRelationKind(RelationKind.ASSOCIATION).build())
                .build();

        final TransferObjectType personTransfer = newTransferObjectTypeBuilder()
                .withName("PersonTransfer").withMappedEntity(person)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(personName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("city").withTarget(city)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(personCity)
                                .withRelationKind(RelationKind.ASSOCIATION).build())
                .build();

        final TransferObjectType carTransfer = newTransferObjectTypeBuilder()
                .withName("CarTransfer").withMappedEntity(car)
                .withAttributes(
                        newDataMemberBuilder().withName("plate").withDataType(stringType).withMemberType(MAPPED).withBinding(plate).build(),
                        newDataMemberBuilder().withName("ownerName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.owner.name").build(),
                        newDataMemberBuilder().withName("ownerCityName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.owner.city.name").build(),
                        newDataMemberBuilder().withName("ownerCountryName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.owner.city.country.name").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("owner").withTarget(person)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(carOwner)
                                .withRelationKind(RelationKind.ASSOCIATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, country, city, person, car, countryTransfer, cityTransfer, personTransfer, carTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass countryType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CountryTransfer").orElseThrow();
        final EClass cityType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CityTransfer").orElseThrow();
        final EClass personType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PersonTransfer").orElseThrow();
        final EClass carType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CarTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create countries
        Payload hu = runtimeFixture.getDao().create(countryType, map("name", "Hungary"), null);
        Payload de = runtimeFixture.getDao().create(countryType, map("name", "Germany"), null);

        // Create cities
        Payload bp = runtimeFixture.getDao().create(cityType, map("name", "Budapest"), null);
        Payload be = runtimeFixture.getDao().create(cityType, map("name", "Berlin"), null);

        // Set city → country
        var countryRef = cityType.getEAllReferences().stream().filter(r -> "country".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(countryRef, bp.getAs(UUID.class, idName), List.of(hu.getAs(UUID.class, idName)));
        runtimeFixture.getDao().setReference(countryRef, be.getAs(UUID.class, idName), List.of(de.getAs(UUID.class, idName)));

        // Create persons
        Payload p1 = runtimeFixture.getDao().create(personType, map("name", "Teszt Elek"), null);
        Payload p2 = runtimeFixture.getDao().create(personType, map("name", "Max Müller"), null);

        // Set person → city
        var cityRef = personType.getEAllReferences().stream().filter(r -> "city".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(cityRef, p1.getAs(UUID.class, idName), List.of(bp.getAs(UUID.class, idName)));
        runtimeFixture.getDao().setReference(cityRef, p2.getAs(UUID.class, idName), List.of(be.getAs(UUID.class, idName)));

        // Create cars — one without owner
        runtimeFixture.getDao().create(carType, map("plate", "ABC-123"), null);
        Payload car2 = runtimeFixture.getDao().create(carType, map("plate", "DEF-456"), null);
        Payload car3 = runtimeFixture.getDao().create(carType, map("plate", "GHI-789"), null);

        // Set car → owner
        var ownerRef = carType.getEAllReferences().stream().filter(r -> "owner".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(ownerRef, car2.getAs(UUID.class, idName), List.of(p1.getAs(UUID.class, idName)));
        runtimeFixture.getDao().setReference(ownerRef, car3.getAs(UUID.class, idName), List.of(p2.getAs(UUID.class, idName)));

        // Filter by derived ownerName (navigated via self.owner.name)
        List<Payload> results = runtimeFixture.getDao().search(carType, DAO.QueryCustomizer.builder()
                .filter("this.ownerName == 'Teszt Elek'").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "plate"), equalTo("DEF-456"));

        // Filter by derived ownerCityName (deep navigation)
        results = runtimeFixture.getDao().search(carType, DAO.QueryCustomizer.builder()
                .filter("this.ownerCityName == 'Budapest'").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "plate"), equalTo("DEF-456"));

        // Filter by derived ownerCountryName (3-level navigation)
        results = runtimeFixture.getDao().search(carType, DAO.QueryCustomizer.builder()
                .filter("this.ownerCountryName == 'Hungary'").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "plate"), equalTo("DEF-456"));

        // Filter with isDefined on derived navigation attribute
        results = runtimeFixture.getDao().search(carType, DAO.QueryCustomizer.builder()
                .filter("this.ownerName!isDefined()").build());
        assertThat(results, hasSize(2));
    }

    // ── 13. Aggregated filter ────────────────────────────────────────────────

    @Test
    public void testAggregatedFilterOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // OrderDetail entity
        final DataMember detailName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType orderDetail = newEntityTypeBuilder().withName("OrderDetail").withAttributes(detailName).build();
        orderDetail.setMapping(newMappingBuilder().withTarget(orderDetail).build());

        // Order entity with composition to OrderDetail
        final DataMember orderName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember orderItems = newOneWayRelationMemberBuilder()
                .withName("items").withTarget(orderDetail).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(RelationKind.COMPOSITION).build();
        final EntityType order = newEntityTypeBuilder().withName("MyOrder").withAttributes(orderName).withRelations(orderItems).build();
        order.setMapping(newMappingBuilder().withTarget(order).build());

        // Customer entity with composition to Order
        final DataMember custName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember custOrders = newOneWayRelationMemberBuilder()
                .withName("orders").withTarget(order).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(RelationKind.COMPOSITION).build();
        // Derived: orders with more than 1 item
        final OneWayRelationMember bigOrders = newOneWayRelationMemberBuilder()
                .withName("bigOrders").withTarget(order).withLower(0).withUpper(-1)
                .withMemberType(MemberType.DERIVED).withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression("self.orders!filter(o | o.items!count() > 1)").build();
        final EntityType customer = newEntityTypeBuilder().withName("Customer")
                .withAttributes(custName).withRelations(custOrders, bigOrders).build();
        customer.setMapping(newMappingBuilder().withTarget(customer).build());

        // Transfer types
        final TransferObjectType detailTransfer = newTransferObjectTypeBuilder()
                .withName("DetailTransfer").withMappedEntity(orderDetail)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(detailName).build())
                .build();

        final TransferObjectType orderTransfer = newTransferObjectTypeBuilder()
                .withName("OrderTransfer").withMappedEntity(order)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(orderName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("items").withTarget(orderDetail)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(orderItems)
                                .withRelationKind(RelationKind.COMPOSITION).build())
                .build();

        final TransferObjectType custTransfer = newTransferObjectTypeBuilder()
                .withName("CustomerTransfer").withMappedEntity(customer)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(custName).build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("orders").withTarget(order)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(custOrders)
                                .withRelationKind(RelationKind.COMPOSITION).build(),
                        newOneWayRelationMemberBuilder().withName("bigOrders").withTarget(order)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(bigOrders)
                                .withRelationKind(RelationKind.ASSOCIATION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, orderDetail, order, customer,
                        detailTransfer, orderTransfer, custTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass custType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CustomerTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create customer with 2 orders: one with 2 items, one with 1 item
        Payload cust = runtimeFixture.getDao().create(custType, map(
                "name", "TestCustomer",
                "orders", List.of(
                        map("name", "Order1", "items", List.of(
                                map("name", "ItemA"),
                                map("name", "ItemB"))),
                        map("name", "Order2", "items", List.of(
                                map("name", "ItemC"))))), null);

        // bigOrders should contain only Order1 (has 2 items > 1)
        var bigOrdersRef = custType.getEAllReferences().stream()
                .filter(r -> "bigOrders".equals(r.getName())).findFirst().orElseThrow();
        var bigOrdersList = runtimeFixture.getDao().getNavigationResultAt(
                cust.getAs(UUID.class, idName), bigOrdersRef);
        assertThat(bigOrdersList, hasSize(1));
        assertThat(bigOrdersList.get(0).getAs(String.class, "name"), equalTo("Order1"));
    }
}
