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
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.executors.StatementExecutor;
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
public class MappedTransferOptimisticLockTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testOptimisticLockOnMappedTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("LockEntity").withAttributes(nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("LockTransfer")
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

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".LockTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create
        final Payload created = runtimeFixture.getDao().create(transferType, map("name", "Original"), null);
        final UUID id = created.getAs(UUID.class, idName);
        assertThat(created.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(1));

        // Update without version — should succeed and increment version
        final Payload updated1 = runtimeFixture.getDao().update(transferType, map(
                idName, id,
                "name", "Updated1"
        ), null);
        assertThat(updated1.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));
        assertThat(updated1.getAs(String.class, "name"), equalTo("Updated1"));

        // Update with correct version — should succeed
        final Payload updated2 = runtimeFixture.getDao().update(transferType, map(
                idName, id,
                "name", "Updated2",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 2
        ), null);
        assertThat(updated2.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(3));
        assertThat(updated2.getAs(String.class, "name"), equalTo("Updated2"));

        // Update with stale version — should fail
        assertThrows(IllegalArgumentException.class, () -> runtimeFixture.getDao().update(transferType, map(
                idName, id,
                "name", "ShouldFail",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 2
        ), null));

        // Verify entity was not modified
        final Payload afterFail = runtimeFixture.getDao().getByIdentifier(transferType, id).orElseThrow();
        assertThat(afterFail.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(3));
        assertThat(afterFail.getAs(String.class, "name"), equalTo("Updated2"));
    }

    @Test
    public void testOptimisticLockWithInheritance(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Base entity
        final DataMember baseName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType base = newEntityTypeBuilder().withName("Base").withAttributes(baseName).build();
        base.setMapping(newMappingBuilder().withTarget(base).build());

        // Derived entity extends Base
        final DataMember extra = newDataMemberBuilder().withName("extra").withDataType(stringType).withMemberType(STORED).build();
        final EntityType derived = newEntityTypeBuilder().withName("Derived")
                .withGeneralizations(newGeneralizationBuilder().withTarget(base).build())
                .withAttributes(extra).build();
        derived.setMapping(newMappingBuilder().withTarget(derived).build());

        final TransferObjectType derivedTransfer = newTransferObjectTypeBuilder()
                .withName("DerivedTransfer").withMappedEntity(derived)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(baseName).build(),
                        newDataMemberBuilder().withName("extra").withDataType(stringType).withMemberType(MAPPED).withBinding(extra).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, base, derived, derivedTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".DerivedTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create
        Payload created = runtimeFixture.getDao().create(transferType, map("name", "Base", "extra", "Ext"), null);
        UUID id = created.getAs(UUID.class, idName);
        assertThat(created.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(1));

        // Update inherited field
        Payload updated = runtimeFixture.getDao().update(transferType, map(
                idName, id, "name", "BaseUpdated",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 1), null);
        assertThat(updated.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(2));

        // Update own field
        updated = runtimeFixture.getDao().update(transferType, map(
                idName, id, "extra", "ExtUpdated",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 2), null);
        assertThat(updated.getAs(Integer.class, StatementExecutor.ENTITY_VERSION_MAP_KEY), equalTo(3));

        // Stale version on derived entity should fail
        assertThrows(IllegalArgumentException.class, () -> runtimeFixture.getDao().update(transferType, map(
                idName, id, "extra", "Fail",
                StatementExecutor.ENTITY_VERSION_MAP_KEY, 1), null));

        // Verify unchanged
        Payload check = runtimeFixture.getDao().getByIdentifier(transferType, id).orElseThrow();
        assertThat(check.getAs(String.class, "extra"), equalTo("ExtUpdated"));
    }
}
