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
public class RelationCreateWithAttachmentTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testInlineCompositionCreation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Child entity
        final DataMember childName = newDataMemberBuilder().withName("childName").withDataType(stringType).withMemberType(STORED).build();
        final DataMember childValue = newDataMemberBuilder().withName("childValue").withDataType(integerType).withMemberType(STORED).build();
        final EntityType child = newEntityTypeBuilder().withName("Child").withAttributes(childName, childValue).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        // Parent entity with composition
        final DataMember parentName = newDataMemberBuilder().withName("parentName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember children = newOneWayRelationMemberBuilder()
                .withName("children")
                .withTarget(child)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType parent = newEntityTypeBuilder()
                .withName("Parent")
                .withAttributes(parentName)
                .withRelations(children)
                .build();
        parent.setMapping(newMappingBuilder().withTarget(parent).build());

        // Transfer maps parent with composition
        final TransferObjectType parentTransfer = newTransferObjectTypeBuilder()
                .withName("ParentTransfer")
                .withMappedEntity(parent)
                .withAttributes(
                        newDataMemberBuilder().withName("parentName").withDataType(stringType).withMemberType(MAPPED).withBinding(parentName).build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("children").withTarget(child)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(children).withRelationKind(COMPOSITION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, child, parent, parentTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass parentTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ParentTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create parent with inline children (attached data)
        final Payload created = runtimeFixture.getDao().create(parentTransferType, map(
                "parentName", "Dad",
                "children", List.of(
                        map("childName", "Alice", "childValue", 10),
                        map("childName", "Bob", "childValue", 20)
                )
        ), null);

        final UUID parentId = created.getAs(UUID.class, idName);
        assertThat(created.getAs(String.class, "parentName"), equalTo("Dad"));

        // Verify children were created along with parent
        final EReference childrenRef = parentTransferType.getEAllReferences().stream()
                .filter(r -> "children".equals(r.getName())).findFirst().orElseThrow();
        final List<Payload> childList = runtimeFixture.getDao().getNavigationResultAt(parentId, childrenRef);
        assertThat(childList.size(), equalTo(2));

        // Add another child after creation via createNavigationInstanceAt
        final Payload newChild = runtimeFixture.getDao().createNavigationInstanceAt(parentId, childrenRef,
                map("childName", "Charlie", "childValue", 30),
                DAO.QueryCustomizer.builder().build());
        assertThat(newChild.getAs(String.class, "childName"), equalTo("Charlie"));

        // Verify total is now 3
        final List<Payload> updatedChildren = runtimeFixture.getDao().getNavigationResultAt(parentId, childrenRef);
        assertThat(updatedChildren.size(), equalTo(3));
    }
}
