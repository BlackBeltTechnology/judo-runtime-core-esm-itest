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
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.UUID;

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
public class MappedTransferOperatorsTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testComparisonOperatorsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember valueA = newDataMemberBuilder().withName("valueA").withDataType(integerType).withMemberType(STORED).build();
        final DataMember valueB = newDataMemberBuilder().withName("valueB").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("CompEntity").withAttributes(valueA, valueB).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CompTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("valueA").withDataType(integerType).withMemberType(MAPPED).withBinding(valueA).build(),
                        newDataMemberBuilder().withName("valueB").withDataType(integerType).withMemberType(MAPPED).withBinding(valueB).build(),
                        newDataMemberBuilder().withName("aLessThanB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA < self.valueB").build(),
                        newDataMemberBuilder().withName("aGreaterThanB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA > self.valueB").build(),
                        newDataMemberBuilder().withName("aEqualsB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA == self.valueB").build(),
                        newDataMemberBuilder().withName("aNotEqualsB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA != self.valueB").build(),
                        newDataMemberBuilder().withName("aLessOrEqualB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA <= self.valueB").build(),
                        newDataMemberBuilder().withName("aGreaterOrEqualB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA >= self.valueB").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, booleanType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CompTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // a < b
        final Payload c1 = runtimeFixture.getDao().create(transferType, map("valueA", 3, "valueB", 5), null);
        final Payload r1 = runtimeFixture.getDao().getByIdentifier(transferType, c1.getAs(UUID.class, idName)).orElseThrow();
        assertThat(r1.getAs(Boolean.class, "aLessThanB"), equalTo(true));
        assertThat(r1.getAs(Boolean.class, "aGreaterThanB"), equalTo(false));
        assertThat(r1.getAs(Boolean.class, "aEqualsB"), equalTo(false));
        assertThat(r1.getAs(Boolean.class, "aNotEqualsB"), equalTo(true));
        assertThat(r1.getAs(Boolean.class, "aLessOrEqualB"), equalTo(true));
        assertThat(r1.getAs(Boolean.class, "aGreaterOrEqualB"), equalTo(false));

        // a == b
        final Payload c2 = runtimeFixture.getDao().create(transferType, map("valueA", 5, "valueB", 5), null);
        final Payload r2 = runtimeFixture.getDao().getByIdentifier(transferType, c2.getAs(UUID.class, idName)).orElseThrow();
        assertThat(r2.getAs(Boolean.class, "aLessThanB"), equalTo(false));
        assertThat(r2.getAs(Boolean.class, "aGreaterThanB"), equalTo(false));
        assertThat(r2.getAs(Boolean.class, "aEqualsB"), equalTo(true));
        assertThat(r2.getAs(Boolean.class, "aNotEqualsB"), equalTo(false));
        assertThat(r2.getAs(Boolean.class, "aLessOrEqualB"), equalTo(true));
        assertThat(r2.getAs(Boolean.class, "aGreaterOrEqualB"), equalTo(true));
    }

    @Test
    public void testLogicalOperatorsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final DataMember flagA = newDataMemberBuilder().withName("flagA").withDataType(booleanType).withMemberType(STORED).build();
        final DataMember flagB = newDataMemberBuilder().withName("flagB").withDataType(booleanType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("LogicEntity").withAttributes(flagA, flagB).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("LogicTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("flagA").withDataType(booleanType).withMemberType(MAPPED).withBinding(flagA).build(),
                        newDataMemberBuilder().withName("flagB").withDataType(booleanType).withMemberType(MAPPED).withBinding(flagB).build(),
                        newDataMemberBuilder().withName("aAndB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.flagA and self.flagB").build(),
                        newDataMemberBuilder().withName("aOrB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.flagA or self.flagB").build(),
                        newDataMemberBuilder().withName("notA").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("not self.flagA").build(),
                        newDataMemberBuilder().withName("aXorB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.flagA xor self.flagB").build(),
                        newDataMemberBuilder().withName("aImpliesB").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.flagA implies self.flagB").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(booleanType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".LogicTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // true, true
        final Payload c1 = runtimeFixture.getDao().create(transferType, map("flagA", true, "flagB", true), null);
        final Payload r1 = runtimeFixture.getDao().getByIdentifier(transferType, c1.getAs(UUID.class, idName)).orElseThrow();
        assertThat(r1.getAs(Boolean.class, "aAndB"), equalTo(true));
        assertThat(r1.getAs(Boolean.class, "aOrB"), equalTo(true));
        assertThat(r1.getAs(Boolean.class, "notA"), equalTo(false));
        assertThat(r1.getAs(Boolean.class, "aXorB"), equalTo(false));
        assertThat(r1.getAs(Boolean.class, "aImpliesB"), equalTo(true));

        // true, false
        final Payload c2 = runtimeFixture.getDao().create(transferType, map("flagA", true, "flagB", false), null);
        final Payload r2 = runtimeFixture.getDao().getByIdentifier(transferType, c2.getAs(UUID.class, idName)).orElseThrow();
        assertThat(r2.getAs(Boolean.class, "aAndB"), equalTo(false));
        assertThat(r2.getAs(Boolean.class, "aOrB"), equalTo(true));
        assertThat(r2.getAs(Boolean.class, "notA"), equalTo(false));
        assertThat(r2.getAs(Boolean.class, "aXorB"), equalTo(true));
        assertThat(r2.getAs(Boolean.class, "aImpliesB"), equalTo(false));

        // false, true
        final Payload c3 = runtimeFixture.getDao().create(transferType, map("flagA", false, "flagB", true), null);
        final Payload r3 = runtimeFixture.getDao().getByIdentifier(transferType, c3.getAs(UUID.class, idName)).orElseThrow();
        assertThat(r3.getAs(Boolean.class, "aAndB"), equalTo(false));
        assertThat(r3.getAs(Boolean.class, "aOrB"), equalTo(true));
        assertThat(r3.getAs(Boolean.class, "notA"), equalTo(true));
        assertThat(r3.getAs(Boolean.class, "aXorB"), equalTo(true));
        assertThat(r3.getAs(Boolean.class, "aImpliesB"), equalTo(true));
    }

    @Test
    public void testArithmeticOperatorsOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember valueA = newDataMemberBuilder().withName("valueA").withDataType(integerType).withMemberType(STORED).build();
        final DataMember valueB = newDataMemberBuilder().withName("valueB").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("ArithEntity").withAttributes(valueA, valueB).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ArithTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("valueA").withDataType(integerType).withMemberType(MAPPED).withBinding(valueA).build(),
                        newDataMemberBuilder().withName("valueB").withDataType(integerType).withMemberType(MAPPED).withBinding(valueB).build(),
                        newDataMemberBuilder().withName("sum").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA + self.valueB").build(),
                        newDataMemberBuilder().withName("diff").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA - self.valueB").build(),
                        newDataMemberBuilder().withName("product").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA * self.valueB").build(),
                        newDataMemberBuilder().withName("quotient").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA div self.valueB").build(),
                        newDataMemberBuilder().withName("remainder").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.valueA mod self.valueB").build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ArithTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(transferType, map("valueA", 17, "valueB", 5), null);
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType, created.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(Integer.class, "sum"), equalTo(22));
        assertThat(read.getAs(Integer.class, "diff"), equalTo(12));
        assertThat(read.getAs(Integer.class, "product"), equalTo(85));
        assertThat(read.getAs(Integer.class, "quotient"), equalTo(3));
        assertThat(read.getAs(Integer.class, "remainder"), equalTo(2));
    }
}
