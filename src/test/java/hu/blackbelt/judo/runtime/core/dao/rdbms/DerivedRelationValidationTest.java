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
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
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

import java.util.List;
import java.util.UUID;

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
public class DerivedRelationValidationTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testDerivedRelationOnTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Item entity
        final DataMember itemName = newDataMemberBuilder().withName("itemName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember weight = newDataMemberBuilder().withName("weight").withDataType(integerType).withMemberType(STORED).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName, weight).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        // Container entity with COMPOSITION items
        final DataMember containerName = newDataMemberBuilder().withName("containerName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("items")
                .withTarget(item)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType container = newEntityTypeBuilder()
                .withName("Container")
                .withAttributes(containerName)
                .withRelations(items)
                .build();
        container.setMapping(newMappingBuilder().withTarget(container).build());

        // Transfer with derived (filtered) relation
        final TransferObjectType containerTransfer = newTransferObjectTypeBuilder()
                .withName("ContainerTransfer")
                .withMappedEntity(container)
                .withAttributes(
                        newDataMemberBuilder().withName("containerName").withDataType(stringType).withMemberType(MAPPED).withBinding(containerName).build(),
                        newDataMemberBuilder().withName("heavyCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!filter(i | i.weight > 5)!count()").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("items").withTarget(item)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(items).withRelationKind(COMPOSITION).build(),
                        newOneWayRelationMemberBuilder().withName("heavyItems").withTarget(item)
                                .withLower(0).withUpper(-1).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.items!filter(i | i.weight > 5)")
                                .withRelationKind(ASSOCIATION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, item, container, containerTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass containerTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ContainerTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create with items of varying weight
        final Payload created = runtimeFixture.getDao().create(containerTransferType, map(
                "containerName", "Box",
                "items", List.of(
                        map("itemName", "Light", "weight", 2),
                        map("itemName", "Medium", "weight", 5),
                        map("itemName", "Heavy1", "weight", 10),
                        map("itemName", "Heavy2", "weight", 15)
                )
        ), null);

        final UUID containerId = created.getAs(UUID.class, idName);
        final Payload read = runtimeFixture.getDao().getByIdentifier(containerTransferType, containerId).orElseThrow();

        // heavyCount should be 2 (weight > 5)
        assertThat(read.getAs(Integer.class, "heavyCount"), equalTo(2));

        // Navigate derived relation
        final EReference heavyItemsRef = containerTransferType.getEAllReferences().stream()
                .filter(r -> "heavyItems".equals(r.getName())).findFirst().orElseThrow();
        final List<Payload> heavyItems = runtimeFixture.getDao().getNavigationResultAt(containerId, heavyItemsRef);
        assertThat(heavyItems.size(), equalTo(2));
    }
}
