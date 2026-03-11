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
import org.springframework.transaction.TransactionStatus;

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
public class TransactionManagementTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testManualCommitPersistsChanges(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TxEntity").withAttributes(name).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".TxEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create within a manual transaction and commit
        TransactionStatus tx = runtimeFixture.beginTransaction();
        final Payload created = runtimeFixture.getDao().create(entityType, map("name", "committed"), null);
        final UUID id = created.getAs(UUID.class, idName);
        runtimeFixture.commitTransaction(tx);

        // Verify data is persisted after commit
        tx = runtimeFixture.beginTransaction();
        final Payload read = runtimeFixture.getDao().getByIdentifier(entityType, id).orElseThrow();
        assertThat(read.getAs(String.class, "name"), equalTo("committed"));
        runtimeFixture.commitTransaction(tx);
    }

    @Test
    public void testManualRollbackDiscardsChanges(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TxEntity").withAttributes(name).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".TxEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create and commit first entity
        TransactionStatus tx = runtimeFixture.beginTransaction();
        final Payload first = runtimeFixture.getDao().create(entityType, map("name", "first"), null);
        runtimeFixture.commitTransaction(tx);

        // Create second entity but rollback
        tx = runtimeFixture.beginTransaction();
        runtimeFixture.getDao().create(entityType, map("name", "rolled-back"), null);
        runtimeFixture.rollbackTransaction(tx);

        // Verify only the committed entity exists
        tx = runtimeFixture.beginTransaction();
        final Payload readFirst = runtimeFixture.getDao().getByIdentifier(entityType,
                first.getAs(UUID.class, idName)).orElseThrow();
        assertThat(readFirst.getAs(String.class, "name"), equalTo("first"));

        // Search should return only 1 entity
        final long count = runtimeFixture.getDao().count(entityType, null);
        assertThat(count, equalTo(1L));
        runtimeFixture.commitTransaction(tx);
    }

    @Test
    public void testRollbackUpdateDiscardsModification(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TxEntity").withAttributes(name).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".TxEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create and commit
        TransactionStatus tx = runtimeFixture.beginTransaction();
        final Payload created = runtimeFixture.getDao().create(entityType, map("name", "original"), null);
        final UUID id = created.getAs(UUID.class, idName);
        runtimeFixture.commitTransaction(tx);

        // Update then rollback
        tx = runtimeFixture.beginTransaction();
        runtimeFixture.getDao().update(entityType, map(idName, id, "name", "modified"), null);
        runtimeFixture.rollbackTransaction(tx);

        // Verify original value is preserved
        tx = runtimeFixture.beginTransaction();
        final Payload read = runtimeFixture.getDao().getByIdentifier(entityType, id).orElseThrow();
        assertThat(read.getAs(String.class, "name"), equalTo("original"));
        runtimeFixture.commitTransaction(tx);
    }
}
