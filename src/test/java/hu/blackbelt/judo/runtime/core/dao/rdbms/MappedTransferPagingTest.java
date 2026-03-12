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
public class MappedTransferPagingTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testLimitAndOffsetOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember orderNum = newDataMemberBuilder().withName("orderNum").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("PageEntity").withAttributes(nameAttr, orderNum).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("PageTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("orderNum").withDataType(integerType).withMemberType(MAPPED).withBinding(orderNum).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PageTransfer").orElseThrow();
        final EAttribute orderNumAttr = transferType.getEAllAttributes().stream()
                .filter(a -> "orderNum".equals(a.getName())).findFirst().orElseThrow();

        // Create 10 items
        for (int i = 1; i <= 10; i++) {
            runtimeFixture.getDao().create(transferType, map("name", "Item" + i, "orderNum", i), null);
        }

        // Query all — should return 10
        final List<Payload> all = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(orderNumAttr).descending(false).build())
                        .build());
        assertThat(all.size(), equalTo(10));

        // Query with limit 3
        final List<Payload> firstPage = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(orderNumAttr).descending(false).build())
                        .seek(DAO.Seek.builder().limit(3).build())
                        .build());
        assertThat(firstPage.size(), equalTo(3));
        assertThat(firstPage.get(0).getAs(Integer.class, "orderNum"), equalTo(1));
        assertThat(firstPage.get(2).getAs(Integer.class, "orderNum"), equalTo(3));

        // Query with limit 3, offset 3
        final List<Payload> secondPage = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(orderNumAttr).descending(false).build())
                        .seek(DAO.Seek.builder().limit(3).offset(3).build())
                        .build());
        assertThat(secondPage.size(), equalTo(3));
        assertThat(secondPage.get(0).getAs(Integer.class, "orderNum"), equalTo(4));
        assertThat(secondPage.get(2).getAs(Integer.class, "orderNum"), equalTo(6));

        // Query with limit 3, offset 9 — should return only 1 item
        final List<Payload> lastPage = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .orderBy(DAO.OrderBy.builder().attribute(orderNumAttr).descending(false).build())
                        .seek(DAO.Seek.builder().limit(3).offset(9).build())
                        .build());
        assertThat(lastPage.size(), equalTo(1));
        assertThat(lastPage.get(0).getAs(Integer.class, "orderNum"), equalTo(10));
    }

    @Test
    public void testCountWithPagination(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("CountEntity").withAttributes(nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CountTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CountTransfer").orElseThrow();

        // Create 5 items
        for (int i = 1; i <= 5; i++) {
            runtimeFixture.getDao().create(transferType, map("name", "Item" + i), null);
        }

        // Count should reflect total, not page size
        final long count = runtimeFixture.getDao().count(transferType, DAO.QueryCustomizer.builder().build());
        assertThat(count, equalTo(5L));

        // Search with limit should return fewer items but count stays the same
        final List<Payload> page = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .seek(DAO.Seek.builder().limit(2).build())
                        .build());
        assertThat(page.size(), equalTo(2));
        assertThat(runtimeFixture.getDao().count(transferType, DAO.QueryCustomizer.builder().build()), equalTo(5L));
    }

    @Test
    public void testPaginationWithFilter(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember scoreAttr = newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("Player").withAttributes(nameAttr, scoreAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("PlayerTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(nameAttr).build(),
                        newDataMemberBuilder().withName("score").withDataType(integerType).withMemberType(MAPPED).withBinding(scoreAttr).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PlayerTransfer").orElseThrow();
        final EAttribute scoreEAttr = transferType.getEAllAttributes().stream()
                .filter(a -> "score".equals(a.getName())).findFirst().orElseThrow();

        // Create 8 players with various scores
        for (int i = 1; i <= 8; i++) {
            runtimeFixture.getDao().create(transferType, map("name", "P" + i, "score", i * 10), null);
        }

        // Filter score >= 30 (P3-P8 = 6 items), paginate with limit 2 offset 2, ordered by score
        List<Payload> page = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder()
                        .filter("this.score >= 30")
                        .orderBy(DAO.OrderBy.builder().attribute(scoreEAttr).descending(false).build())
                        .seek(DAO.Seek.builder().limit(2).offset(2).build())
                        .build());
        assertThat(page.size(), equalTo(2));
        assertThat(page.get(0).getAs(Integer.class, "score"), equalTo(50));
        assertThat(page.get(1).getAs(Integer.class, "score"), equalTo(60));

        // Count with same filter should return total matching, not page size
        long count = runtimeFixture.getDao().count(transferType,
                DAO.QueryCustomizer.builder().filter("this.score >= 30").build());
        assertThat(count, equalTo(6L));
    }
}
