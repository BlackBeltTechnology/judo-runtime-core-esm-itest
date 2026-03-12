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
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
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
public class MappedTransferContainerTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testContainerFunctionOnMappedTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Child entity
        final DataMember childName = newDataMemberBuilder().withName("childName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType child = newEntityTypeBuilder().withName("Child").withAttributes(childName).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        // Parent A — contains children via composition
        final DataMember parentAName = newDataMemberBuilder().withName("parentAName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember childrenOfA = newOneWayRelationMemberBuilder()
                .withName("children")
                .withTarget(child)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType parentA = newEntityTypeBuilder()
                .withName("ParentA")
                .withAttributes(parentAName)
                .withRelations(childrenOfA)
                .build();
        parentA.setMapping(newMappingBuilder().withTarget(parentA).build());

        // Parent B — contains children via composition
        final DataMember parentBName = newDataMemberBuilder().withName("parentBName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember childrenOfB = newOneWayRelationMemberBuilder()
                .withName("children")
                .withTarget(child)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType parentB = newEntityTypeBuilder()
                .withName("ParentB")
                .withAttributes(parentBName)
                .withRelations(childrenOfB)
                .build();
        parentB.setMapping(newMappingBuilder().withTarget(parentB).build());

        // Add container() derived relation to Child
        child.getRelations().add(newOneWayRelationMemberBuilder()
                .withName("containerA")
                .withTarget(parentA)
                .withLower(0).withUpper(1)
                .withMemberType(DERIVED)
                .withRelationKind(ASSOCIATION)
                .withGetterExpression("self!container(" + MODEL_NAME + "::ParentA)")
                .build());
        child.getRelations().add(newOneWayRelationMemberBuilder()
                .withName("containerB")
                .withTarget(parentB)
                .withLower(0).withUpper(1)
                .withMemberType(DERIVED)
                .withRelationKind(ASSOCIATION)
                .withGetterExpression("self!container(" + MODEL_NAME + "::ParentB)")
                .build());

        // Transfer for Child with mapped container navigation
        final TransferObjectType childTransfer = newTransferObjectTypeBuilder()
                .withName("ChildTransfer")
                .withMappedEntity(child)
                .withAttributes(
                        newDataMemberBuilder().withName("childName").withDataType(stringType).withMemberType(MAPPED).withBinding(childName).build(),
                        newDataMemberBuilder().withName("containerAName").withDataType(stringType).withMemberType(DERIVED)
                                .withGetterExpression("self!container(" + MODEL_NAME + "::ParentA).parentAName").build(),
                        newDataMemberBuilder().withName("containerBName").withDataType(stringType).withMemberType(DERIVED)
                                .withGetterExpression("self!container(" + MODEL_NAME + "::ParentB).parentBName").build()
                )
                .build();

        // Transfer for ParentA
        final TransferObjectType parentATransfer = newTransferObjectTypeBuilder()
                .withName("ParentATransfer")
                .withMappedEntity(parentA)
                .withAttributes(
                        newDataMemberBuilder().withName("parentAName").withDataType(stringType).withMemberType(MAPPED).withBinding(parentAName).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, child, parentA, parentB, childTransfer, parentATransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass parentADtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ParentA").orElseThrow();
        final EClass parentBDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ParentB").orElseThrow();
        final EClass childTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ChildTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create ParentA with children
        final Payload pa = runtimeFixture.getDao().create(parentADtoType, map(
                "parentAName", "PA1",
                "children", List.of(map("childName", "C1"), map("childName", "C2"))
        ), null);

        // Create ParentB with a child
        final Payload pb = runtimeFixture.getDao().create(parentBDtoType, map(
                "parentBName", "PB1",
                "children", List.of(map("childName", "C3"))
        ), null);

        // Get all children via transfer and verify container navigation
        final List<Payload> allChildren = runtimeFixture.getDao().getAllOf(childTransferType);
        assertThat(allChildren.size(), equalTo(3));

        // Find C1 (child of ParentA)
        final Payload c1 = allChildren.stream()
                .filter(c -> "C1".equals(c.getAs(String.class, "childName")))
                .findFirst().orElseThrow();
        assertThat(c1.getAs(String.class, "containerAName"), equalTo("PA1"));
        assertNull(c1.get("containerBName"));

        // Find C3 (child of ParentB)
        final Payload c3 = allChildren.stream()
                .filter(c -> "C3".equals(c.getAs(String.class, "childName")))
                .findFirst().orElseThrow();
        assertNull(c3.get("containerAName"));
        assertThat(c3.getAs(String.class, "containerBName"), equalTo("PB1"));
    }

    @Test
    public void testContainerNavigationWithDerivedRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Grandchild entity
        final DataMember gcName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType grandchild = newEntityTypeBuilder().withName("Grandchild").withAttributes(gcName).build();
        grandchild.setMapping(newMappingBuilder().withTarget(grandchild).build());

        // Child entity with composition to Grandchild
        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember gcRel = newOneWayRelationMemberBuilder()
                .withName("grandchildren").withTarget(grandchild).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType child = newEntityTypeBuilder().withName("Child").withAttributes(cName).withRelations(gcRel).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        // Parent entity with composition to Child
        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember childRel = newOneWayRelationMemberBuilder()
                .withName("children").withTarget(child).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parent = newEntityTypeBuilder().withName("Parent").withAttributes(pName).withRelations(childRel).build();
        parent.setMapping(newMappingBuilder().withTarget(parent).build());

        // Add container() derived to grandchild
        grandchild.getRelations().add(newOneWayRelationMemberBuilder()
                .withName("myChild").withTarget(child).withLower(0).withUpper(1)
                .withMemberType(MemberType.DERIVED).withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression("self!container(" + MODEL_NAME + "::Child)").build());

        // Transfer for Grandchild
        final TransferObjectType gcTransfer = newTransferObjectTypeBuilder()
                .withName("GcTransfer").withMappedEntity(grandchild)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(gcName).build(),
                        newDataMemberBuilder().withName("parentChildName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self!container(" + MODEL_NAME + "::Child).name").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, grandchild, child, parent, gcTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Parent").orElseThrow();
        final EClass gcTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".GcTransfer").orElseThrow();

        // Create parent with child with grandchildren
        runtimeFixture.getDao().create(parentDtoType, map("name", "P1",
                "children", List.of(map("name", "C1",
                        "grandchildren", List.of(map("name", "GC1"), map("name", "GC2"))))), null);

        // Verify grandchild can navigate to its container child
        List<Payload> gcs = runtimeFixture.getDao().getAllOf(gcTransferType);
        assertThat(gcs.size(), equalTo(2));
        for (Payload gc : gcs) {
            assertThat(gc.getAs(String.class, "parentChildName"), equalTo("C1"));
        }
    }
}
