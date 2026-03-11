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
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.EnumerationType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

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
public class SpecialCasesTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    // ── Existing tests ───────────────────────────────────────────────────────

    @Test
    public void testLongAttributeNames(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember longNameAttr = newDataMemberBuilder()
                .withName("thisIsAVeryLongAttributeNameThatMightCauseIssues")
                .withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("LongNameEntity").withAttributes(longNameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".LongNameEntity").orElseThrow();

        final Payload created = runtimeFixture.getDao().create(entityType,
                map("thisIsAVeryLongAttributeNameThatMightCauseIssues", "works"), null);
        assertThat(created.getAs(String.class, "thisIsAVeryLongAttributeNameThatMightCauseIssues"), equalTo("works"));
    }

    @Test
    public void testEmptyStringVsNull(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("EmptyStringEntity").withAttributes(name).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EmptyStringEntity").orElseThrow();

        final Payload withEmpty = runtimeFixture.getDao().create(entityType, map("name", ""), null);
        assertNotNull(withEmpty);

        final Payload withNull = runtimeFixture.getDao().create(entityType, map(), null);
        assertNotNull(withNull);
    }

    // ── 1. Bulk create instances ─────────────────────────────────────────────

    @Test
    public void testBulkCreateInstances(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember value = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("BulkEntity").withAttributes(name, value).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".BulkEntity").orElseThrow();

        // Create 10 instances
        List<Payload> created = IntStream.rangeClosed(1, 10)
                .mapToObj(i -> runtimeFixture.getDao().create(eClass, map("name", "Item" + i, "value", i * 100), null))
                .collect(Collectors.toList());

        assertThat(created.size(), equalTo(10));
        assertThat(runtimeFixture.getDao().count(eClass, null), equalTo(10L));

        // Verify all created items are retrievable
        List<Payload> all = runtimeFixture.getDao().getAllOf(eClass);
        assertThat(all.size(), equalTo(10));
    }

    // ── 2. Bulk update instances ─────────────────────────────────────────────

    @Test
    public void testBulkUpdateInstances(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember value = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("BulkEntity").withAttributes(name, value).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".BulkEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create 5 instances
        List<Payload> items = IntStream.rangeClosed(1, 5)
                .mapToObj(i -> runtimeFixture.getDao().create(eClass, map("name", "Item" + i, "value", i * 10), null))
                .collect(Collectors.toList());

        // Update each one
        for (Payload item : items) {
            UUID id = item.getAs(UUID.class, idName);
            runtimeFixture.getDao().update(eClass,
                    map(idName, id, "name", item.getAs(String.class, "name") + "-updated"), null);
        }

        // Verify all updates
        List<Payload> updated = runtimeFixture.getDao().getAllOf(eClass);
        for (Payload p : updated) {
            assertTrue(p.getAs(String.class, "name").endsWith("-updated"));
        }
    }

    // ── 3. Bulk delete with instances ────────────────────────────────────────

    @Test
    public void testBulkDeleteWithInstances(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("BulkEntity").withAttributes(name).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".BulkEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create 5 instances
        List<Payload> items = IntStream.rangeClosed(1, 5)
                .mapToObj(i -> runtimeFixture.getDao().create(eClass, map("name", "Item" + i), null))
                .collect(Collectors.toList());
        assertThat(runtimeFixture.getDao().count(eClass, null), equalTo(5L));

        // Delete first 3
        for (int i = 0; i < 3; i++) {
            runtimeFixture.getDao().delete(eClass, items.get(i).getAs(UUID.class, idName));
        }
        assertThat(runtimeFixture.getDao().count(eClass, null), equalTo(2L));

        // Delete remaining 2
        for (int i = 3; i < 5; i++) {
            runtimeFixture.getDao().delete(eClass, items.get(i).getAs(UUID.class, idName));
        }
        assertThat(runtimeFixture.getDao().count(eClass, null), equalTo(0L));
    }

    // ── 4. Bulk delete with UUIDs using deleteAll ────────────────────────────

    @Test
    public void testBulkDeleteAllWithUUIDs(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("BulkEntity").withAttributes(name).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".BulkEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        List<Payload> items = IntStream.rangeClosed(1, 5)
                .mapToObj(i -> runtimeFixture.getDao().create(eClass, map("name", "Item" + i), null))
                .collect(Collectors.toList());
        assertThat(runtimeFixture.getDao().count(eClass, null), equalTo(5L));

        // deleteAll with a set of IDs
        Set<java.io.Serializable> idsToDelete = items.stream()
                .map(p -> p.getAs(runtimeFixture.getIdProvider().getType(), idName))
                .collect(Collectors.toSet());
        runtimeFixture.getDao().deleteAll(eClass, idsToDelete);

        assertThat(runtimeFixture.getDao().count(eClass, null), equalTo(0L));
    }

    // ── 5. Get by identifiers (batch) ────────────────────────────────────────

    @Test
    public void testGetByIdentifiers(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("BatchEntity").withAttributes(name).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".BatchEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p1 = runtimeFixture.getDao().create(eClass, map("name", "First"), null);
        Payload p2 = runtimeFixture.getDao().create(eClass, map("name", "Second"), null);
        Payload p3 = runtimeFixture.getDao().create(eClass, map("name", "Third"), null);

        UUID id1 = p1.getAs(UUID.class, idName);
        UUID id2 = p2.getAs(UUID.class, idName);
        UUID id3 = p3.getAs(UUID.class, idName);

        // Batch lookup
        List<Payload> batch = runtimeFixture.getDao().getByIdentifiers(eClass, Arrays.asList(id1, id2, id3));
        assertThat(batch.size(), equalTo(3));
        Set<String> names = batch.stream().map(p -> p.getAs(String.class, "name")).collect(Collectors.toSet());
        assertThat(names, equalTo(Set.of("First", "Second", "Third")));

        // Partial lookup
        List<Payload> partial = runtimeFixture.getDao().getByIdentifiers(eClass, Arrays.asList(id1, id3));
        assertThat(partial.size(), equalTo(2));
    }

    // ── 6. Safe field names (SQL reserved words) ─────────────────────────────

    @Test
    public void testSafeFieldNames(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Use SQL reserved words as attribute names
        final DataMember selectAttr = newDataMemberBuilder().withName("select").withDataType(stringType).withMemberType(STORED).build();
        final DataMember fromAttr = newDataMemberBuilder().withName("from").withDataType(stringType).withMemberType(STORED).build();
        final DataMember whereAttr = newDataMemberBuilder().withName("where").withDataType(integerType).withMemberType(STORED).build();
        final DataMember orderAttr = newDataMemberBuilder().withName("order").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("ReservedEntity")
                .withAttributes(selectAttr, fromAttr, whereAttr, orderAttr).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ReservedEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(eClass,
                map("select", "val1", "from", "val2", "where", 42, "order", "val3"), null);
        assertThat(created.getAs(String.class, "select"), equalTo("val1"));
        assertThat(created.getAs(String.class, "from"), equalTo("val2"));
        assertThat(created.getAs(Integer.class, "where"), equalTo(42));
        assertThat(created.getAs(String.class, "order"), equalTo("val3"));

        // Verify read-back
        Payload read = runtimeFixture.getDao().getByIdentifier(eClass, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "select"), equalTo("val1"));

        // Verify update
        runtimeFixture.getDao().update(eClass, map(idName, created.getAs(UUID.class, idName), "select", "updated"), null);
        Payload updated = runtimeFixture.getDao().getByIdentifier(eClass, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(updated.getAs(String.class, "select"), equalTo("updated"));
    }

    // ── 7. Upper case field names ────────────────────────────────────────────

    @Test
    public void testUpperFieldNames(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember abc = newDataMemberBuilder().withName("Abc").withDataType(stringType).withMemberType(STORED).build();
        final DataMember aBd = newDataMemberBuilder().withName("ABd").withDataType(stringType).withMemberType(STORED).build();
        final DataMember aBE = newDataMemberBuilder().withName("ABE").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("UpperEntity").withAttributes(abc, aBd, aBE).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".UpperEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(eClass,
                map("Abc", "val1", "ABd", "val2", "ABE", "val3"), null);
        assertThat(created.getAs(String.class, "Abc"), equalTo("val1"));
        assertThat(created.getAs(String.class, "ABd"), equalTo("val2"));
        assertThat(created.getAs(String.class, "ABE"), equalTo("val3"));

        // Update with mixed case
        runtimeFixture.getDao().update(eClass,
                map(idName, created.getAs(UUID.class, idName), "Abc", "updated"), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(eClass, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "Abc"), equalTo("updated"));
    }

    // ── 8. Enum filter ───────────────────────────────────────────────────────

    @Test
    public void testEnumGetByFilter(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EnumerationType colorEnum = newEnumerationTypeBuilder().withName("Color")
                .withMembers(
                        newEnumerationMemberBuilder().withName("RED").withOrdinal(0).build(),
                        newEnumerationMemberBuilder().withName("GREEN").withOrdinal(1).build(),
                        newEnumerationMemberBuilder().withName("BLUE").withOrdinal(2).build())
                .build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember color = newDataMemberBuilder().withName("color").withDataType(colorEnum).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ColoredEntity").withAttributes(name, color).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, colorEnum, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ColoredEntity").orElseThrow();

        runtimeFixture.getDao().create(eClass, map("name", "Rose", "color", 0), null);
        runtimeFixture.getDao().create(eClass, map("name", "Grass", "color", 1), null);
        runtimeFixture.getDao().create(eClass, map("name", "Sky", "color", 2), null);
        runtimeFixture.getDao().create(eClass, map("name", "Fire", "color", 0), null);

        // Filter by enum value using DAO filter
        List<Payload> reds = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder().filter("this.color == M::Color#RED").build());
        assertThat(reds.size(), equalTo(2));
        Set<String> redNames = reds.stream().map(p -> p.getAs(String.class, "name")).collect(Collectors.toSet());
        assertThat(redNames, equalTo(Set.of("Rose", "Fire")));

        List<Payload> greens = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder().filter("this.color == M::Color#GREEN").build());
        assertThat(greens.size(), equalTo(1));
        assertThat(greens.get(0).getAs(String.class, "name"), equalTo("Grass"));
    }

    // ── 9. Attribute resolution by name ──────────────────────────────────────

    @Test
    public void testAttributeResolutionByName(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember score = newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ResolvableEntity").withAttributes(name, score).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        // Resolve attributes by fully-qualified name
        Optional<EAttribute> nameAttr = runtimeFixture.getAsmUtils().resolveAttribute(DTO_PACKAGE + ".ResolvableEntity#name");
        assertTrue(nameAttr.isPresent());
        assertThat(nameAttr.get().getName(), equalTo("name"));

        Optional<EAttribute> scoreAttr = runtimeFixture.getAsmUtils().resolveAttribute(DTO_PACKAGE + ".ResolvableEntity#score");
        assertTrue(scoreAttr.isPresent());
        assertThat(scoreAttr.get().getName(), equalTo("score"));

        // Non-existent attribute
        Optional<EAttribute> missing = runtimeFixture.getAsmUtils().resolveAttribute(DTO_PACKAGE + ".ResolvableEntity#nonExistent");
        assertTrue(missing.isEmpty());
    }

    // ── 10. Reference resolution by name ─────────────────────────────────────

    @Test
    public void testReferenceResolutionByName(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember childName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType child = newEntityTypeBuilder().withName("ChildEntity").withAttributes(childName).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        final DataMember parentName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember childRef = newOneWayRelationMemberBuilder()
                .withName("child").withTarget(child).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final OneWayRelationMember childrenRef = newOneWayRelationMemberBuilder()
                .withName("children").withTarget(child).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parent = newEntityTypeBuilder().withName("ParentEntity")
                .withAttributes(parentName).withRelations(childRef, childrenRef).build();
        parent.setMapping(newMappingBuilder().withTarget(parent).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, child, parent).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        // Resolve references by FQN
        Optional<EReference> childRefResolved = runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".ParentEntity#child");
        assertTrue(childRefResolved.isPresent());
        assertThat(childRefResolved.get().getName(), equalTo("child"));

        Optional<EReference> childrenRefResolved = runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".ParentEntity#children");
        assertTrue(childrenRefResolved.isPresent());
        assertThat(childrenRefResolved.get().getName(), equalTo("children"));

        // Non-existent reference
        Optional<EReference> missing = runtimeFixture.getAsmUtils().resolveReference(DTO_PACKAGE + ".ParentEntity#nonExistent");
        assertTrue(missing.isEmpty());
    }

    // ── 11. Entity with same query name ──────────────────────────────────────

    @Test
    public void testEntityWithSameQueryName(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Reference entity that both A and B point to
        final DataMember refName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType refEntity = newEntityTypeBuilder().withName("ReferenceEntity").withAttributes(refName).build();
        refEntity.setMapping(newMappingBuilder().withTarget(refEntity).build());

        // EntityA with a derived relation to ReferenceEntity
        final DataMember aName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember aRef = newOneWayRelationMemberBuilder()
                .withName("querySameName").withTarget(refEntity).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType entityA = newEntityTypeBuilder().withName("EntityA").withAttributes(aName).withRelations(aRef).build();
        entityA.setMapping(newMappingBuilder().withTarget(entityA).build());

        // EntityB with same-named relation to ReferenceEntity
        final DataMember bName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember bRef = newOneWayRelationMemberBuilder()
                .withName("querySameName").withTarget(refEntity).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType entityB = newEntityTypeBuilder().withName("EntityB").withAttributes(bName).withRelations(bRef).build();
        entityB.setMapping(newMappingBuilder().withTarget(entityB).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, refEntity, entityA, entityB).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass refType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ReferenceEntity").orElseThrow();
        final EClass aType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityA").orElseThrow();
        final EClass bType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityB").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload ref = runtimeFixture.getDao().create(refType, map("name", "Shared"), null);
        final UUID refId = ref.getAs(UUID.class, idName);

        // Both A and B point to the same reference
        Payload a = runtimeFixture.getDao().create(aType, map("name", "A1",
                "querySameName", map(idName, refId)), null);
        Payload b = runtimeFixture.getDao().create(bType, map("name", "B1",
                "querySameName", map(idName, refId)), null);

        // Verify both resolved to same reference
        final EReference aRefERef = aType.getEAllReferences().stream()
                .filter(r -> "querySameName".equals(r.getName())).findFirst().orElseThrow();
        final EReference bRefERef = bType.getEAllReferences().stream()
                .filter(r -> "querySameName".equals(r.getName())).findFirst().orElseThrow();

        List<Payload> aNav = runtimeFixture.getDao().getNavigationResultAt(a.getAs(UUID.class, idName), aRefERef);
        List<Payload> bNav = runtimeFixture.getDao().getNavigationResultAt(b.getAs(UUID.class, idName), bRefERef);
        assertThat(aNav.size(), equalTo(1));
        assertThat(bNav.size(), equalTo(1));
        assertThat(aNav.get(0).getAs(UUID.class, idName), equalTo(refId));
        assertThat(bNav.get(0).getAs(UUID.class, idName), equalTo(refId));
    }

    // ── 12. Primitive expressions (derived attributes) ───────────────────────

    @Test
    public void testPrimitiveExpressions(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember valueA = newDataMemberBuilder().withName("valueA").withDataType(integerType).withMemberType(STORED).build();
        final DataMember valueB = newDataMemberBuilder().withName("valueB").withDataType(integerType).withMemberType(STORED).build();
        final DataMember sum = newDataMemberBuilder().withName("sum").withDataType(integerType)
                .withMemberType(DERIVED).withGetterExpression("self.valueA + self.valueB").build();
        final DataMember isAGreater = newDataMemberBuilder().withName("isAGreater").withDataType(booleanType)
                .withMemberType(DERIVED).withGetterExpression("self.valueA > self.valueB").build();
        final DataMember label = newDataMemberBuilder().withName("label").withDataType(stringType)
                .withMemberType(DERIVED).withGetterExpression("self.valueA!asString() + '+' + self.valueB!asString()").build();

        final EntityType entity = newEntityTypeBuilder().withName("ExprEntity")
                .withAttributes(valueA, valueB, sum, isAGreater, label).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, booleanType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ExprEntity").orElseThrow();

        Payload p = runtimeFixture.getDao().create(eClass, map("valueA", 10, "valueB", 3), null);
        assertThat(p.getAs(Integer.class, "sum"), equalTo(13));
        assertThat(p.getAs(Boolean.class, "isAGreater"), equalTo(true));
        assertThat(p.getAs(String.class, "label"), equalTo("10+3"));
    }

    // ── 13. Java keyword entity name ─────────────────────────────────────────

    @Test
    public void testJavaKeywordEntityName(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Entity named "Abstract" (Java keyword)
        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("Abstract").withAttributes(name).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Abstract").orElseThrow();

        Payload created = runtimeFixture.getDao().create(eClass, map("name", "test"), null);
        assertNotNull(created);
        assertThat(runtimeFixture.getDao().count(eClass, null), equalTo(1L));
    }

    // ── 14. Filter on derived attribute ──────────────────────────────────────

    @Test
    public void testFilterOnDerivedAttribute(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember value = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final DataMember doubled = newDataMemberBuilder().withName("doubled").withDataType(integerType)
                .withMemberType(DERIVED).withGetterExpression("self.value * 2").build();
        final DataMember label = newDataMemberBuilder().withName("label").withDataType(stringType)
                .withMemberType(DERIVED).withGetterExpression("'Item-' + self.value!asString()").build();

        final EntityType entity = newEntityTypeBuilder().withName("DerivedEntity")
                .withAttributes(value, doubled, label).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, integerType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".DerivedEntity").orElseThrow();

        IntStream.rangeClosed(1, 5).forEach(i ->
                runtimeFixture.getDao().create(eClass, map("value", i), null));

        // Filter on derived attribute
        List<Payload> bigDoubled = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder().filter("this.doubled >= 8").build());
        assertThat(bigDoubled.size(), equalTo(2)); // value=4 (doubled=8), value=5 (doubled=10)

        // Filter on derived string
        List<Payload> item3 = runtimeFixture.getDao().search(eClass,
                DAO.QueryCustomizer.builder().filter("this.label == 'Item-3'").build());
        assertThat(item3.size(), equalTo(1));
        assertThat(item3.get(0).getAs(Integer.class, "value"), equalTo(3));
    }

    // ── 15. Bulk create through transfer objects ─────────────────────────────

    @Test
    public void testCreateAllOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Entity D with stringD
        final DataMember stringDAttr = newDataMemberBuilder().withName("stringD").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityD = newEntityTypeBuilder().withName("D").withAttributes(stringDAttr).build();
        entityD.setMappedEntity(entityD);

        // Entity EntityF with stringF (required) and D[] multipleDonF (composition)
        final DataMember stringFAttr = newDataMemberBuilder().withName("stringF").withDataType(stringType).withMemberType(STORED).withRequired(true).build();
        final OneWayRelationMember multipleDonF = newOneWayRelationMemberBuilder()
                .withName("multipleDonF").withTarget(entityD).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType entityF = newEntityTypeBuilder().withName("EntityF").withAttributes(stringFAttr).withRelations(multipleDonF).build();
        entityF.setMappedEntity(entityF);

        // TransferD(D) with stringD mapped
        final TransferObjectType transferD = newTransferObjectTypeBuilder()
                .withName("TransferD").withMappedEntity(entityD)
                .withAttributes(newDataMemberBuilder().withName("stringD").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(stringDAttr).build())
                .build();

        // TransferF(EntityF) with stringF mapped and multipleDonF composition
        final TransferObjectType transferF = newTransferObjectTypeBuilder()
                .withName("TransferF").withMappedEntity(entityF)
                .withAttributes(newDataMemberBuilder().withName("stringF").withDataType(stringType)
                        .withMemberType(MAPPED).withBinding(stringFAttr).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("multipleDonF").withTarget(transferD).withLower(0).withUpper(-1)
                        .withMemberType(MAPPED).withBinding(multipleDonF)
                        .withRelationKind(AGGREGATION).withCreateable(true).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityD, entityF, transferD, transferF).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferFType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferF").orElseThrow();
        final EClass entityFType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityF").orElseThrow();
        final DAO dao = runtimeFixture.getDao();

        // createAll with empty list
        List<Payload> result = dao.createAll(transferFType, new ArrayList<>(), null);
        assertThat(result.size(), equalTo(0));

        // createAll with single item
        result = dao.createAll(transferFType, List.of(map("stringF", "II")), null);
        assertThat(result.size(), equalTo(1));
        assertThat(result.get(0).getAs(String.class, "stringF"), equalTo("II"));

        // createAll with multiple items including compositions
        List<Payload> items = dao.createAll(transferFType, List.of(
                map("stringF", "F1", "multipleDonF", List.of(map("stringD", "D1"))),
                map("stringF", "F2", "multipleDonF", List.of(map("stringD", "D2"), map("stringD", "D3"))),
                map("stringF", "F3", "multipleDonF", List.of(map("stringD", "D4"), map("stringD", "D5")))
        ), null);

        assertThat(items.size(), equalTo(3));

        // Verify F1 with 1 child
        Payload f1 = items.stream().filter(p -> "F1".equals(p.getAs(String.class, "stringF"))).findFirst().orElseThrow();
        @SuppressWarnings("unchecked")
        Collection<Payload> f1Children = (Collection<Payload>) f1.get("multipleDonF");
        assertThat(f1Children.size(), equalTo(1));
        assertThat(f1Children.iterator().next().getAs(String.class, "stringD"), equalTo("D1"));

        // Verify F2 with 2 children
        Payload f2 = items.stream().filter(p -> "F2".equals(p.getAs(String.class, "stringF"))).findFirst().orElseThrow();
        @SuppressWarnings("unchecked")
        Collection<Payload> f2Children = (Collection<Payload>) f2.get("multipleDonF");
        assertThat(f2Children.size(), equalTo(2));

        // Verify F3 with 2 children
        Payload f3 = items.stream().filter(p -> "F3".equals(p.getAs(String.class, "stringF"))).findFirst().orElseThrow();
        @SuppressWarnings("unchecked")
        Collection<Payload> f3Children = (Collection<Payload>) f3.get("multipleDonF");
        assertThat(f3Children.size(), equalTo(2));

        // Verify entity-level count (1 from single + 3 from bulk = 4)
        assertThat(dao.count(entityFType, null), equalTo(4L));
    }

    // ── 16. Bulk update through transfer objects ──────────────────────────────

    @Test
    public void testUpdateAllOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("UpdEntity").withAttributes(nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("UpdTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".UpdTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();
        final DAO dao = runtimeFixture.getDao();

        // Create 3 instances through transfer
        Payload t1 = dao.create(transferType, map("name", "T1"), null);
        Payload t2 = dao.create(transferType, map("name", "T2"), null);
        Payload t3 = dao.create(transferType, map("name", "T3"), null);

        // Update all 3 at once
        List<Payload> updated = dao.updateAll(transferType, List.of(
                map(idName, t1.getAs(UUID.class, idName), "name", "T1-updated"),
                map(idName, t2.getAs(UUID.class, idName), "name", "T2-updated"),
                map(idName, t3.getAs(UUID.class, idName), "name", "T3-updated")
        ), null);

        assertThat(updated.size(), equalTo(3));
        Set<String> names = updated.stream().map(p -> p.getAs(String.class, "name")).collect(Collectors.toSet());
        assertThat(names, equalTo(Set.of("T1-updated", "T2-updated", "T3-updated")));

        // Verify underlying entities were updated
        List<Payload> all = dao.getAllOf(transferType);
        for (Payload p : all) {
            assertTrue(p.getAs(String.class, "name").endsWith("-updated"));
        }

        // updateAll with empty list
        List<Payload> emptyResult = dao.updateAll(transferType, new ArrayList<>(), null);
        assertThat(emptyResult.size(), equalTo(0));
    }

    // ── 17. Bulk delete with instances through transfer objects ────────────────

    @Test
    public void testDeleteAllWithInstancesOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("DelInstEntity").withAttributes(nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("DelInstTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DelInstTransfer").orElseThrow();
        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".DelInstEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();
        final DAO dao = runtimeFixture.getDao();

        // Create 3 instances through transfer
        Payload t1 = dao.create(transferType, map("name", "F1"), null);
        Payload t2 = dao.create(transferType, map("name", "F2"), null);
        Payload t3 = dao.create(transferType, map("name", "F3"), null);
        assertThat(dao.count(transferType, null), equalTo(3L));
        assertThat(dao.count(entityType, null), equalTo(3L));

        // deleteAll with empty set — no effect
        dao.deleteAll(transferType, Set.of());
        assertThat(dao.count(transferType, null), equalTo(3L));

        // Delete one instance
        dao.deleteAll(transferType, Set.of(t2.getAs(runtimeFixture.getIdProvider().getType(), idName)));
        assertThat(dao.count(transferType, null), equalTo(2L));
        assertThat(dao.count(entityType, null), equalTo(2L));

        // Delete remaining
        Set<java.io.Serializable> remaining = Set.of(
                t1.getAs(runtimeFixture.getIdProvider().getType(), idName),
                t3.getAs(runtimeFixture.getIdProvider().getType(), idName));
        dao.deleteAll(transferType, remaining);
        assertThat(dao.count(transferType, null), equalTo(0L));
        assertThat(dao.count(entityType, null), equalTo(0L));
    }

    // ── 18. Bulk delete through transfer objects ────────────────────────────

    @Test
    public void testDeleteAllWithIdentifierOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("DelEntity").withAttributes(nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("DelTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DelTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create 5 instances through transfer
        List<Payload> items = IntStream.rangeClosed(1, 5)
                .mapToObj(i -> runtimeFixture.getDao().create(transferType, map("name", "Item" + i), null))
                .collect(Collectors.toList());
        assertThat(runtimeFixture.getDao().count(transferType, null), equalTo(5L));

        // Delete all via identifiers through transfer type
        Set<java.io.Serializable> idsToDelete = items.stream()
                .map(p -> p.getAs(runtimeFixture.getIdProvider().getType(), idName))
                .collect(Collectors.toSet());
        runtimeFixture.getDao().deleteAll(transferType, idsToDelete);

        assertThat(runtimeFixture.getDao().count(transferType, null), equalTo(0L));
    }
}
