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
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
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

import java.util.List;
import java.util.Map;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MappedTransferQueryCustomizerFunctionsTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private EAttribute resolveAttr(EClass eClass, String name) {
        return eClass.getEAllAttributes().stream()
                .filter(a -> name.equals(a.getName())).findFirst().orElseThrow();
    }

    @Test
    public void testFilterAndOrderOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember score = newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("QcEntity").withAttributes(name, score).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("QcTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(name).build(),
                        newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(MAPPED).withBinding(score).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".QcTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, map("name", "Alice", "score", 85), null);
        runtimeFixture.getDao().create(transferType, map("name", "Bob", "score", 92), null);
        runtimeFixture.getDao().create(transferType, map("name", "Charlie", "score", 78), null);
        runtimeFixture.getDao().create(transferType, map("name", "Diana", "score", 92), null);
        runtimeFixture.getDao().create(transferType, map("name", "Eve", "score", 60), null);

        // Filter + order ascending by score
        final List<Payload> highScorers = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .filter("this.score >= 80")
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(transferType, "score")).descending(false).build())
                        .build());
        assertThat(highScorers.size(), equalTo(3));
        assertThat(highScorers.get(0).getAs(String.class, "name"), equalTo("Alice"));

        // Order descending by score
        final List<Payload> descByScore = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(transferType, "score")).descending(true).build())
                        .build());
        assertThat(descByScore.get(0).getAs(Integer.class, "score"), equalTo(92));
        assertThat(descByScore.get(descByScore.size() - 1).getAs(Integer.class, "score"), equalTo(60));

        // Filter + order + limit
        final List<Payload> top2 = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(transferType, "score")).descending(true).build())
                        .seek(DAO.Seek.builder().limit(2).build())
                        .build());
        assertThat(top2.size(), equalTo(2));
        assertThat(top2.get(0).getAs(Integer.class, "score"), equalTo(92));

        // Count with filter
        final long count = runtimeFixture.getDao().count(transferType,
                DAO.QueryCustomizer.builder().filter("this.score > 80").build());
        assertThat(count, equalTo(3L));

        // Order by name ascending
        final List<Payload> byName = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(transferType, "name")).descending(false).build())
                        .build());
        assertThat(byName.get(0).getAs(String.class, "name"), equalTo("Alice"));
        assertThat(byName.get(4).getAs(String.class, "name"), equalTo("Eve"));
    }

    @Test
    public void testTransferOrderByAscending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember strAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember intAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TxEntity")
                .withAttributes(strAttr, intAttr, scAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TxTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(strAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(intAttr).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scAttr).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, scaledType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TxTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("stringAttr", "banana", "integerAttr", 20, "scaledAttr", 2.5), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "apple", "integerAttr", 10, "scaledAttr", 1.5), null);

        // Order by string ascending
        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "stringAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "stringAttr"), equalTo("apple"));

        // Order by integer ascending
        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "integerAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(10));

        // Order by scaled ascending
        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "scaledAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Double.class, "scaledAttr"), equalTo(1.5));
    }

    @Test
    public void testTransferOrderByDescending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember strAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember intAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TxEntity")
                .withAttributes(strAttr, intAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TxTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(strAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(intAttr).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TxTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("stringAttr", "apple", "integerAttr", 10), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "banana", "integerAttr", 20), null);

        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "stringAttr")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "stringAttr"), equalTo("banana"));

        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "integerAttr")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(20));
    }

    @Test
    public void testTransferDerivedOrderByAscending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember storedInt = newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(STORED).build();
        final DataMember derivedInt = newDataMemberBuilder().withName("derivedInt").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedInt").build();
        final DataMember storedStr = newDataMemberBuilder().withName("storedStr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember derivedStr = newDataMemberBuilder().withName("derivedStr").withDataType(stringType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedStr").build();

        final EntityType entity = newEntityTypeBuilder().withName("DrvEntity")
                .withAttributes(storedInt, derivedInt, storedStr, derivedStr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("DrvTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(MAPPED).withBinding(storedInt).build(),
                        newDataMemberBuilder().withName("derivedInt").withDataType(integerType).withMemberType(MAPPED).withBinding(derivedInt).build(),
                        newDataMemberBuilder().withName("storedStr").withDataType(stringType).withMemberType(MAPPED).withBinding(storedStr).build(),
                        newDataMemberBuilder().withName("derivedStr").withDataType(stringType).withMemberType(MAPPED).withBinding(derivedStr).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DrvTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("storedInt", 20, "storedStr", "banana"), null);
        runtimeFixture.getDao().create(txType, map("storedInt", 10, "storedStr", "apple"), null);

        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "derivedInt")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "derivedInt"), equalTo(10));

        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "derivedStr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "derivedStr"), equalTo("apple"));
    }

    @Test
    public void testTransferDerivedOrderByDescending(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember storedInt = newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(STORED).build();
        final DataMember derivedInt = newDataMemberBuilder().withName("derivedInt").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedInt").build();

        final EntityType entity = newEntityTypeBuilder().withName("DrvEntity")
                .withAttributes(storedInt, derivedInt).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("DrvTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(MAPPED).withBinding(storedInt).build(),
                        newDataMemberBuilder().withName("derivedInt").withDataType(integerType).withMemberType(MAPPED).withBinding(derivedInt).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DrvTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("storedInt", 10), null);
        runtimeFixture.getDao().create(txType, map("storedInt", 20), null);

        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "derivedInt")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "derivedInt"), equalTo(20));
        assertThat(result.get(1).getAs(Integer.class, "derivedInt"), equalTo(10));
    }

    @Test
    public void testTransferMultiFieldOrderBy(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember strAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember intAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TxEntity")
                .withAttributes(strAttr, intAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TxTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(strAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(intAttr).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TxTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("stringAttr", "A", "integerAttr", 3), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "A", "integerAttr", 1), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "B", "integerAttr", 2), null);

        // Multi-field: string asc, integer asc
        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "stringAttr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "integerAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(1));  // A, 1
        assertThat(result.get(1).getAs(Integer.class, "integerAttr"), equalTo(3));  // A, 3
        assertThat(result.get(2).getAs(String.class, "stringAttr"), equalTo("B")); // B, 2

        // Multi-field: string asc, integer desc
        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "stringAttr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "integerAttr")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(3));  // A, 3
        assertThat(result.get(1).getAs(Integer.class, "integerAttr"), equalTo(1));  // A, 1

        // All descending
        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "stringAttr")).descending(true).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "integerAttr")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "stringAttr"), equalTo("B")); // B first
        assertThat(result.get(1).getAs(Integer.class, "integerAttr"), equalTo(3)); // A, 3
        assertThat(result.get(2).getAs(Integer.class, "integerAttr"), equalTo(1)); // A, 1
    }

    @Test
    public void testTransferMultiDerivedOrderBy(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember storedStr = newDataMemberBuilder().withName("storedStr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember storedInt = newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(STORED).build();
        final DataMember derivedStr = newDataMemberBuilder().withName("derivedStr").withDataType(stringType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedStr").build();
        final DataMember derivedInt = newDataMemberBuilder().withName("derivedInt").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedInt").build();

        final EntityType entity = newEntityTypeBuilder().withName("DrvEntity")
                .withAttributes(storedStr, storedInt, derivedStr, derivedInt).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("DrvTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("storedStr").withDataType(stringType).withMemberType(MAPPED).withBinding(storedStr).build(),
                        newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(MAPPED).withBinding(storedInt).build(),
                        newDataMemberBuilder().withName("derivedStr").withDataType(stringType).withMemberType(MAPPED).withBinding(derivedStr).build(),
                        newDataMemberBuilder().withName("derivedInt").withDataType(integerType).withMemberType(MAPPED).withBinding(derivedInt).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DrvTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("storedStr", "A", "storedInt", 3), null);
        runtimeFixture.getDao().create(txType, map("storedStr", "A", "storedInt", 1), null);
        runtimeFixture.getDao().create(txType, map("storedStr", "B", "storedInt", 2), null);

        // Multi-derived: derivedStr asc, derivedInt asc
        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "derivedStr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "derivedInt")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "derivedInt"), equalTo(1));  // A, 1
        assertThat(result.get(1).getAs(Integer.class, "derivedInt"), equalTo(3));  // A, 3
        assertThat(result.get(2).getAs(String.class, "derivedStr"), equalTo("B")); // B, 2

        // Multi-derived: all desc
        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "derivedStr")).descending(true).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "derivedInt")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(String.class, "derivedStr"), equalTo("B"));
        assertThat(result.get(1).getAs(Integer.class, "derivedInt"), equalTo(3));
    }

    @Test
    public void testTransferMixedPrimitiveAndDerivedOrderBy(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember storedStr = newDataMemberBuilder().withName("storedStr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember storedInt = newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(STORED).build();
        final DataMember derivedInt = newDataMemberBuilder().withName("derivedInt").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.storedInt").build();

        final EntityType entity = newEntityTypeBuilder().withName("MixEntity")
                .withAttributes(storedStr, storedInt, derivedInt).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("MixTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("storedStr").withDataType(stringType).withMemberType(MAPPED).withBinding(storedStr).build(),
                        newDataMemberBuilder().withName("storedInt").withDataType(integerType).withMemberType(MAPPED).withBinding(storedInt).build(),
                        newDataMemberBuilder().withName("derivedInt").withDataType(integerType).withMemberType(MAPPED).withBinding(derivedInt).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MixTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("storedStr", "A", "storedInt", 10), null);
        runtimeFixture.getDao().create(txType, map("storedStr", "A", "storedInt", 20), null);
        runtimeFixture.getDao().create(txType, map("storedStr", "B", "storedInt", 5), null);

        // Mix: storedStr asc, derivedInt desc
        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "storedStr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "derivedInt")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "derivedInt"), equalTo(20)); // A, 20
        assertThat(result.get(1).getAs(Integer.class, "derivedInt"), equalTo(10)); // A, 10
        assertThat(result.get(2).getAs(String.class, "storedStr"), equalTo("B"));  // B, 5
    }

    @Test
    public void testTransferMultiOrderExecutionOrder(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember strAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember intAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("ExecEntity")
                .withAttributes(strAttr, intAttr, scAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ExecTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(strAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(intAttr).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scAttr).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, scaledType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ExecTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("stringAttr", "A", "integerAttr", 1, "scaledAttr", 1.01), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "A", "integerAttr", 2, "scaledAttr", 2.01), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "A", "integerAttr", 2, "scaledAttr", 2.02), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "A", "integerAttr", 3, "scaledAttr", 1.02), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "B", "integerAttr", 1, "scaledAttr", 3.01), null);
        runtimeFixture.getDao().create(txType, map("stringAttr", "B", "integerAttr", 2, "scaledAttr", 3.02), null);

        // string asc, integer desc → A3, A2(2.02), A2(2.01), A1, B2, B1
        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "stringAttr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "integerAttr")).descending(true).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(3));
        assertThat(result.get(3).getAs(Integer.class, "integerAttr"), equalTo(1));
        assertThat(result.get(3).getAs(String.class, "stringAttr"), equalTo("A"));
        assertThat(result.get(4).getAs(String.class, "stringAttr"), equalTo("B"));

        // string asc, integer asc, scaled asc → A1, A2(2.01), A2(2.02), A3, B1, B2
        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "stringAttr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "integerAttr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "scaledAttr")).descending(false).build())
                        .build());
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(1));
        assertThat(result.get(1).getAs(Double.class, "scaledAttr"), equalTo(2.01));
        assertThat(result.get(2).getAs(Double.class, "scaledAttr"), equalTo(2.02));
        assertThat(result.get(3).getAs(Integer.class, "integerAttr"), equalTo(3));

        // string asc, integer asc, scaled desc → A1, A2(2.02), A2(2.01), A3, B1, B2
        result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "stringAttr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "integerAttr")).descending(false).build())
                        .orderBy(DAO.OrderBy.builder().attribute(resolveAttr(txType, "scaledAttr")).descending(true).build())
                        .build());
        assertThat(result.get(1).getAs(Double.class, "scaledAttr"), equalTo(2.02));
        assertThat(result.get(2).getAs(Double.class, "scaledAttr"), equalTo(2.01));
    }

    @Test
    public void testTransferMask(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember strAttr = newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(STORED).build();
        final DataMember intAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("MaskEntity")
                .withAttributes(strAttr, intAttr, scAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("MaskTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("stringAttr").withDataType(stringType).withMemberType(MAPPED).withBinding(strAttr).build(),
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(intAttr).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scAttr).build()
                ).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, scaledType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass txType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".MaskTransfer").orElseThrow();

        runtimeFixture.getDao().create(txType, map("stringAttr", "test", "integerAttr", 42, "scaledAttr", 3.14), null);

        List<Payload> result = runtimeFixture.getDao().search(txType,
                DAO.QueryCustomizer.builder()
                        .filter("this.stringAttr == 'test'")
                        .mask(Map.of("stringAttr", true, "integerAttr", true))
                        .build());

        assertThat(result.size(), equalTo(1));
        assertThat(result.get(0).getAs(String.class, "stringAttr"), equalTo("test"));
        assertThat(result.get(0).getAs(Integer.class, "integerAttr"), equalTo(42));
        assertNull(result.get(0).get("scaledAttr"));
    }
}
