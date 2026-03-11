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
import hu.blackbelt.judo.dao.api.IdentifierProvider;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.TwoWayRelationMember;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.lang.Class;
import java.util.List;
import java.util.Map;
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
public class CompositionRelationshipsTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private EReference resolveRef(EClass eClass, String name) {
        return eClass.getEAllReferences().stream()
                .filter(r -> name.equals(r.getName())).findFirst().orElseThrow();
    }

    // ---- Basic composition lifecycle ----

    @Test
    public void testInlineCompositionCreation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember partName = newDataMemberBuilder().withName("partName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType part = newEntityTypeBuilder().withName("Part").withAttributes(partName).build();
        part.setMapping(newMappingBuilder().withTarget(part).build());

        final DataMember machineName = newDataMemberBuilder().withName("machineName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember parts = newOneWayRelationMemberBuilder()
                .withName("parts").withTarget(part)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType machine = newEntityTypeBuilder().withName("Machine")
                .withAttributes(machineName).withRelations(parts).build();
        machine.setMapping(newMappingBuilder().withTarget(machine).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, part, machine).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass machineType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Machine").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(machineType, map(
                "machineName", "Lathe",
                "parts", List.of(map("partName", "Motor"), map("partName", "Gear"))
        ), null);
        final UUID machineId = created.getAs(UUID.class, idName);

        List<Payload> partsList = runtimeFixture.getDao().getNavigationResultAt(machineId, resolveRef(machineType, "parts"));
        assertThat(partsList.size(), equalTo(2));
    }

    @Test
    public void testCascadeDeleteOnComposition(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember childName = newDataMemberBuilder().withName("childName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType child = newEntityTypeBuilder().withName("Child").withAttributes(childName).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        final DataMember parentName = newDataMemberBuilder().withName("parentName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember children = newOneWayRelationMemberBuilder()
                .withName("children").withTarget(child)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parent = newEntityTypeBuilder().withName("Parent")
                .withAttributes(parentName).withRelations(children).build();
        parent.setMapping(newMappingBuilder().withTarget(parent).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, child, parent).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Parent").orElseThrow();
        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Child").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "parentName", "P1",
                "children", List.of(map("childName", "C1"), map("childName", "C2"))
        ), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(2));

        runtimeFixture.getDao().delete(parentType, parentId);

        assertThat(runtimeFixture.getDao().getAllOf(parentType).size(), equalTo(0));
        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(0));
    }

    // ---- Required/optional relation enforcement ----

    @Test
    public void testMissingRequiredCompositionThrowsException(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("ReqChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember reqChild = newOneWayRelationMemberBuilder()
                .withName("reqChild").withTarget(childEntity)
                .withLower(1).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("ReqParent")
                .withAttributes(pName).withRelations(reqChild).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ReqParent").orElseThrow();

        // Create without required composition should throw
        assertThrows(Exception.class,
                () -> runtimeFixture.getDao().create(parentType, map("name", "P1"), null));
    }

    @Test
    public void testNullOutOptionalCompositionRemovesNested(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("OptChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember optChild = newOneWayRelationMemberBuilder()
                .withName("optChild").withTarget(childEntity)
                .withLower(0).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("OptParent")
                .withAttributes(pName).withRelations(optChild).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".OptParent").orElseThrow();
        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".OptChild").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create with optional child
        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "name", "P1", "optChild", map("name", "C1")), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(1));

        // Null out the optional child
        runtimeFixture.getDao().update(parentType, map(idName, parentId, "name", "P1", "optChild", null), null);

        // Nested child should be deleted
        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(0));
    }

    @Test
    public void testDeleteOptionalComposition(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("DelChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember optChild = newOneWayRelationMemberBuilder()
                .withName("optChild").withTarget(childEntity)
                .withLower(0).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("DelParent")
                .withAttributes(pName).withRelations(optChild).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".DelParent").orElseThrow();
        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".DelChild").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "name", "P1", "optChild", map("name", "C1")), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        // Get child ID and delete it directly
        final EReference optChildRef = resolveRef(parentType, "optChild");
        List<Payload> childResult = runtimeFixture.getDao().getNavigationResultAt(parentId, optChildRef);
        assertThat(childResult.size(), equalTo(1));
        final UUID childId = childResult.get(0).getAs(UUID.class, idName);

        runtimeFixture.getDao().delete(childType, childId);

        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(0));
        // Parent still exists
        assertTrue(runtimeFixture.getDao().getByIdentifier(parentType, parentId).isPresent());
    }

    @Test
    public void testDeleteRequiredCompositionThrowsException(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("MandChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember reqChild = newOneWayRelationMemberBuilder()
                .withName("reqChild").withTarget(childEntity)
                .withLower(1).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("MandParent")
                .withAttributes(pName).withRelations(reqChild).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".MandParent").orElseThrow();
        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".MandChild").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create parent with required child
        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "name", "P1", "reqChild", map("name", "C1")), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        // Get child ID
        List<Payload> childResult = runtimeFixture.getDao().getNavigationResultAt(parentId, resolveRef(parentType, "reqChild"));
        final UUID childId = childResult.get(0).getAs(UUID.class, idName);

        // Deleting required composition should throw
        assertThrows(Exception.class, () -> runtimeFixture.getDao().delete(childType, childId));
    }

    // ---- Navigation/traversal ----

    @Test
    public void testTraverseCompositionStructure(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember leafName = newDataMemberBuilder().withName("leafName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType leafEntity = newEntityTypeBuilder().withName("Leaf").withAttributes(leafName).build();
        leafEntity.setMapping(newMappingBuilder().withTarget(leafEntity).build());

        final DataMember midName = newDataMemberBuilder().withName("midName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember leaves = newOneWayRelationMemberBuilder()
                .withName("leaves").withTarget(leafEntity)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType midEntity = newEntityTypeBuilder().withName("Mid")
                .withAttributes(midName).withRelations(leaves).build();
        midEntity.setMapping(newMappingBuilder().withTarget(midEntity).build());

        final DataMember rootName = newDataMemberBuilder().withName("rootName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember mid = newOneWayRelationMemberBuilder()
                .withName("mid").withTarget(midEntity)
                .withLower(1).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType rootEntity = newEntityTypeBuilder().withName("Root")
                .withAttributes(rootName).withRelations(mid).build();
        rootEntity.setMapping(newMappingBuilder().withTarget(rootEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, leafEntity, midEntity, rootEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass rootType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Root").orElseThrow();
        final EClass midType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Mid").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(rootType, map(
                "rootName", "R1",
                "mid", map("midName", "M1",
                        "leaves", List.of(map("leafName", "L1"), map("leafName", "L2")))
        ), null);
        final UUID rootId = created.getAs(UUID.class, idName);

        // Traverse: root → mid
        List<Payload> midResult = runtimeFixture.getDao().getNavigationResultAt(rootId, resolveRef(rootType, "mid"));
        assertThat(midResult.size(), equalTo(1));
        assertThat(midResult.get(0).getAs(String.class, "midName"), equalTo("M1"));

        // Traverse: mid → leaves
        final UUID midId = midResult.get(0).getAs(UUID.class, idName);
        List<Payload> leafResult = runtimeFixture.getDao().getNavigationResultAt(midId, resolveRef(midType, "leaves"));
        assertThat(leafResult.size(), equalTo(2));
    }

    // ---- Masks on compositions ----

    @Test
    public void testMaskOnComposition(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember cValue = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("MaskChild")
                .withAttributes(cName, cValue).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember child = newOneWayRelationMemberBuilder()
                .withName("child").withTarget(childEntity)
                .withLower(0).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("MaskParent")
                .withAttributes(pName).withRelations(child).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".MaskParent").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        runtimeFixture.getDao().create(parentType, map(
                "name", "P1", "child", map("name", "C1", "value", 42)), null);

        // Search with mask: only parent name and child name (not child value)
        List<Payload> result = runtimeFixture.getDao().search(parentType,
                DAO.QueryCustomizer.builder()
                        .mask(Map.of("name", true, "child", Map.of("name", true)))
                        .build());
        assertThat(result.size(), equalTo(1));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("P1"));

        @SuppressWarnings("unchecked")
        Map<String, Object> childMap = (Map<String, Object>) result.get(0).get("child");
        assertNotNull(childMap);
        assertThat(childMap.get("name"), equalTo("C1"));
        assertNull(childMap.get("value"));
    }

    // ---- Update nested composition through parent ----

    @Test
    public void testUpdateNestedCompositionThroughParent(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("UpdChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember child = newOneWayRelationMemberBuilder()
                .withName("child").withTarget(childEntity)
                .withLower(1).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("UpdParent")
                .withAttributes(pName).withRelations(child).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".UpdParent").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "name", "P1", "child", map("name", "C1")), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        // Get child ID for nested update
        List<Payload> childResult = runtimeFixture.getDao().getNavigationResultAt(parentId, resolveRef(parentType, "child"));
        final UUID childId = childResult.get(0).getAs(UUID.class, idName);

        // Update child through parent update
        runtimeFixture.getDao().update(parentType, map(
                idName, parentId, "name", "P1-updated",
                "child", map(idName, childId, "name", "C1-updated")), null);

        // Verify both updated
        Payload readParent = runtimeFixture.getDao().getByIdentifier(parentType, parentId).orElseThrow();
        assertThat(readParent.getAs(String.class, "name"), equalTo("P1-updated"));

        childResult = runtimeFixture.getDao().getNavigationResultAt(parentId, resolveRef(parentType, "child"));
        assertThat(childResult.get(0).getAs(String.class, "name"), equalTo("C1-updated"));
    }

    // ---- Multiple composition types on same parent ----

    @Test
    public void testDeleteParentWithMultipleCompositionTypes(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember c1Name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType containment1 = newEntityTypeBuilder().withName("Containment1").withAttributes(c1Name).build();
        containment1.setMapping(newMappingBuilder().withTarget(containment1).build());

        final DataMember c2Name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType containment2 = newEntityTypeBuilder().withName("Containment2").withAttributes(c2Name).build();
        containment2.setMapping(newMappingBuilder().withTarget(containment2).build());

        final DataMember containerName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember containerToC1 = newOneWayRelationMemberBuilder()
                .withName("c1").withTarget(containment1)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final OneWayRelationMember containerToC2 = newOneWayRelationMemberBuilder()
                .withName("c2").withTarget(containment2)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType container = newEntityTypeBuilder().withName("Container")
                .withAttributes(containerName).withRelations(containerToC1, containerToC2).build();
        container.setMapping(newMappingBuilder().withTarget(container).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, containment1, containment2, container).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass containerType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Container").orElseThrow();
        final EClass c1Type = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Containment1").orElseThrow();
        final EClass c2Type = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Containment2").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(containerType, map(
                "name", "CTR",
                "c1", List.of(map("name", "C1a"), map("name", "C1b")),
                "c2", List.of(map("name", "C2a"))
        ), null);
        final UUID containerId = created.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getAllOf(c1Type).size(), equalTo(2));
        assertThat(runtimeFixture.getDao().getAllOf(c2Type).size(), equalTo(1));

        // Delete container — all compositions should cascade
        runtimeFixture.getDao().delete(containerType, containerId);

        assertThat(runtimeFixture.getDao().getAllOf(containerType).size(), equalTo(0));
        assertThat(runtimeFixture.getDao().getAllOf(c1Type).size(), equalTo(0));
        assertThat(runtimeFixture.getDao().getAllOf(c2Type).size(), equalTo(0));
    }

    // ---- Composition chain cascade ----

    @Test
    public void testDeleteCompositionChainCascade(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember oName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityO = newEntityTypeBuilder().withName("EntityO").withAttributes(oName).build();
        entityO.setMapping(newMappingBuilder().withTarget(entityO).build());

        final DataMember nName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember nToO = newOneWayRelationMemberBuilder()
                .withName("compO").withTarget(entityO)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType entityN = newEntityTypeBuilder().withName("EntityN")
                .withAttributes(nName).withRelations(nToO).build();
        entityN.setMapping(newMappingBuilder().withTarget(entityN).build());

        final DataMember mName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember mToN = newOneWayRelationMemberBuilder()
                .withName("compN").withTarget(entityN)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType entityM = newEntityTypeBuilder().withName("EntityM")
                .withAttributes(mName).withRelations(mToN).build();
        entityM.setMapping(newMappingBuilder().withTarget(entityM).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityO, entityN, entityM).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass mType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityM").orElseThrow();
        final EClass nType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityN").orElseThrow();
        final EClass oType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityO").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // M → N → O chain
        final Payload created = runtimeFixture.getDao().create(mType, map(
                "name", "M1",
                "compN", List.of(
                        map("name", "N1", "compO", List.of(map("name", "O1"), map("name", "O2"))),
                        map("name", "N2", "compO", List.of(map("name", "O3")))
                )
        ), null);
        final UUID mId = created.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getAllOf(nType).size(), equalTo(2));
        assertThat(runtimeFixture.getDao().getAllOf(oType).size(), equalTo(3));

        // Delete M — entire chain cascades
        runtimeFixture.getDao().delete(mType, mId);

        assertThat(runtimeFixture.getDao().getAllOf(mType).size(), equalTo(0));
        assertThat(runtimeFixture.getDao().getAllOf(nType).size(), equalTo(0));
        assertThat(runtimeFixture.getDao().getAllOf(oType).size(), equalTo(0));
    }

    // ---- Composition with collection operations ----

    @Test
    public void testAddToCompositionCollection(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("ColChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember children = newOneWayRelationMemberBuilder()
                .withName("children").withTarget(childEntity)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("ColParent")
                .withAttributes(pName).withRelations(children).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ColParent").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create parent with 1 child
        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "name", "P1", "children", List.of(map("name", "C1"))), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        EReference childrenRef = resolveRef(parentType, "children");
        assertThat(runtimeFixture.getDao().getNavigationResultAt(parentId, childrenRef).size(), equalTo(1));

        // Get existing children and add more
        List<Payload> existingChildren = runtimeFixture.getDao().getNavigationResultAt(parentId, childrenRef);

        // Update with existing + new children
        runtimeFixture.getDao().update(parentType, map(
                idName, parentId, "name", "P1",
                "children", List.of(
                        map(idName, existingChildren.get(0).getAs(UUID.class, idName), "name", "C1"),
                        map("name", "C2"),
                        map("name", "C3")
                )), null);

        assertThat(runtimeFixture.getDao().getNavigationResultAt(parentId, childrenRef).size(), equalTo(3));
    }

    @Test
    public void testRemoveFromCompositionCollection(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("RmChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember children = newOneWayRelationMemberBuilder()
                .withName("children").withTarget(childEntity)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("RmParent")
                .withAttributes(pName).withRelations(children).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".RmParent").orElseThrow();
        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".RmChild").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create parent with 3 children
        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "name", "P1",
                "children", List.of(map("name", "C1"), map("name", "C2"), map("name", "C3"))
        ), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        EReference childrenRef = resolveRef(parentType, "children");
        List<Payload> existingChildren = runtimeFixture.getDao().getNavigationResultAt(parentId, childrenRef);
        assertThat(existingChildren.size(), equalTo(3));

        // Keep only C1 — remove C2 and C3 by only including C1 in update
        Payload c1 = existingChildren.stream()
                .filter(p -> "C1".equals(p.getAs(String.class, "name")))
                .findFirst().orElseThrow();

        runtimeFixture.getDao().update(parentType, map(
                idName, parentId, "name", "P1",
                "children", List.of(map(idName, c1.getAs(UUID.class, idName), "name", "C1"))
        ), null);

        // C2 and C3 should be removed (cascade-deleted since they're compositions)
        assertThat(runtimeFixture.getDao().getNavigationResultAt(parentId, childrenRef).size(), equalTo(1));
        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(1));
    }

    // ---- Single-valued composition replace ----

    @Test
    public void testReplaceSingleComposition(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("RepChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember child = newOneWayRelationMemberBuilder()
                .withName("child").withTarget(childEntity)
                .withLower(1).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("RepParent")
                .withAttributes(pName).withRelations(child).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".RepParent").orElseThrow();
        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".RepChild").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "name", "P1", "child", map("name", "OLD")), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        // Replace composition with new child (without ID = new entity)
        runtimeFixture.getDao().update(parentType, map(
                idName, parentId, "name", "P1",
                "child", map("name", "NEW")), null);

        // Old child should be gone, new one created
        List<Payload> childResult = runtimeFixture.getDao().getNavigationResultAt(parentId, resolveRef(parentType, "child"));
        assertThat(childResult.get(0).getAs(String.class, "name"), equalTo("NEW"));
        // Only 1 child should exist (old was cascade-deleted)
        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(1));
    }

    // ---- Derived composition count ----

    @Test
    public void testDerivedCompositionCount(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("CntItem").withAttributes(itemName).build();
        itemEntity.setMapping(newMappingBuilder().withTarget(itemEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("items").withTarget(itemEntity)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final DataMember itemCount = newDataMemberBuilder().withName("itemCount").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.items!count()").build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("CntParent")
                .withAttributes(pName, itemCount).withRelations(items).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, itemEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".CntParent").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(parentType, map(
                "name", "P1",
                "items", List.of(map("name", "I1"), map("name", "I2"), map("name", "I3"))
        ), null);
        final UUID parentId = created.getAs(UUID.class, idName);

        Payload read = runtimeFixture.getDao().getByIdentifier(parentType, parentId).orElseThrow();
        assertThat(read.getAs(Integer.class, "itemCount"), equalTo(3));
    }

    // ---- Multiple parents with independent compositions ----

    @Test
    public void testMultipleParentsIndependentCompositions(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("IndChild").withAttributes(cName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember pName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember children = newOneWayRelationMemberBuilder()
                .withName("children").withTarget(childEntity)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("IndParent")
                .withAttributes(pName).withRelations(children).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".IndParent").orElseThrow();
        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".IndChild").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload p1 = runtimeFixture.getDao().create(parentType, map(
                "name", "P1", "children", List.of(map("name", "C1"), map("name", "C2"))), null);
        Payload p2 = runtimeFixture.getDao().create(parentType, map(
                "name", "P2", "children", List.of(map("name", "C3"))), null);

        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(3));

        // Delete P1 — only P1's children should be removed
        runtimeFixture.getDao().delete(parentType, p1.getAs(UUID.class, idName));

        assertThat(runtimeFixture.getDao().getAllOf(parentType).size(), equalTo(1));
        assertThat(runtimeFixture.getDao().getAllOf(childType).size(), equalTo(1));
    }

    // ---- Composition with undefined required fields (default expression) ----

    @Test
    public void testCompositionWithUndefinedRequiredFields(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // EntityH — provides default values via expression
        final DataMember alwaysUndefined = newDataMemberBuilder()
                .withName("alwaysUndefined").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityH = newEntityTypeBuilder().withName("EntityH").withAttributes(alwaysUndefined).build();
        entityH.setMapping(newMappingBuilder().withTarget(entityH).build());

        // EntityG — required name with default from EntityH
        final DataMember gName = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withRequired(true).withMemberType(STORED)
                .withDefaultExpression(MODEL_NAME + "::EntityH!any().alwaysUndefined")
                .build();
        final EntityType entityG = newEntityTypeBuilder().withName("EntityG").withAttributes(gName).build();
        entityG.setMapping(newMappingBuilder().withTarget(entityG).build());

        // EntityF — single composition to EntityG
        final OneWayRelationMember gComp = newOneWayRelationMemberBuilder()
                .withName("g").withTarget(entityG)
                .withLower(0).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType entityF = newEntityTypeBuilder().withName("EntityF").withRelations(gComp).build();
        entityF.setMapping(newMappingBuilder().withTarget(entityF).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityH, entityG, entityF).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass fType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityF").orElseThrow();
        final EClass hType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityH").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create EntityF with EntityG child, providing name explicitly
        final Payload f1 = runtimeFixture.getDao().create(fType, map(
                "g", map("name", "Entity")
        ), null);
        final UUID f1Id = f1.getAs(UUID.class, idName);
        List<Payload> g1List = runtimeFixture.getDao().getNavigationResultAt(f1Id, resolveRef(fType, "g"));
        assertThat(g1List.size(), equalTo(1));
        assertThat(g1List.get(0).getAs(String.class, "name"), equalTo("Entity"));

        // Create an EntityH so that the default expression resolves
        runtimeFixture.getDao().create(hType, map("alwaysUndefined", "DefaultName"), null);

        // Create EntityF with EntityG child, not providing name — should use default from EntityH
        final Payload f2 = runtimeFixture.getDao().create(fType, map(
                "g", map()
        ), null);
        final UUID f2Id = f2.getAs(UUID.class, idName);
        List<Payload> g2List = runtimeFixture.getDao().getNavigationResultAt(f2Id, resolveRef(fType, "g"));
        assertThat(g2List.size(), equalTo(1));
        assertThat(g2List.get(0).getAs(String.class, "name"), equalTo("DefaultName"));
    }

    // ---- Composition is not attachable ----

    @Test
    public void testCompositionIsNotAttachableForCreate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember childName = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("CompChild").withAttributes(childName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember parentName = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember singleComp = newOneWayRelationMemberBuilder()
                .withName("singleComp").withTarget(childEntity)
                .withLower(0).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final OneWayRelationMember multiComp = newOneWayRelationMemberBuilder()
                .withName("multiComp").withTarget(childEntity)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("CompParent")
                .withAttributes(parentName).withRelations(singleComp, multiComp).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".CompChild").orElseThrow();
        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".CompParent").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create a standalone child first
        final Payload existingChild = runtimeFixture.getDao().create(childType, map("name", "Existing"), null);
        final UUID existingChildId = existingChild.getAs(UUID.class, idName);

        // Trying to attach existing entity as single composition should fail
        IllegalStateException ex1 = assertThrows(IllegalStateException.class, () ->
                runtimeFixture.getDao().create(parentType, map(
                        "name", "P1",
                        "singleComp", map(idName, existingChildId, "name", "Existing")
                ), null));
        assertTrue(ex1.getMessage().contains("Existing reference element cannot be set as a composition"));

        // Trying to attach existing entity as collection composition should fail
        IllegalStateException ex2 = assertThrows(IllegalStateException.class, () ->
                runtimeFixture.getDao().create(parentType, map(
                        "name", "P2",
                        "multiComp", List.of(map(idName, existingChildId, "name", "Existing"))
                ), null));
        assertTrue(ex2.getMessage().contains("Existing reference element cannot be set as a composition"));
    }

    @Test
    public void testCompositionIsNotAttachableForUpdate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember childName = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType childEntity = newEntityTypeBuilder().withName("UpdChild").withAttributes(childName).build();
        childEntity.setMapping(newMappingBuilder().withTarget(childEntity).build());

        final DataMember parentName = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember singleComp = newOneWayRelationMemberBuilder()
                .withName("singleComp").withTarget(childEntity)
                .withLower(0).withUpper(1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final OneWayRelationMember multiComp = newOneWayRelationMemberBuilder()
                .withName("multiComp").withTarget(childEntity)
                .withLower(0).withUpper(-1).withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parentEntity = newEntityTypeBuilder().withName("UpdParent")
                .withAttributes(parentName).withRelations(singleComp, multiComp).build();
        parentEntity.setMapping(newMappingBuilder().withTarget(parentEntity).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, childEntity, parentEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass childType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".UpdChild").orElseThrow();
        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".UpdParent").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create parent (no compositions)
        final Payload parent = runtimeFixture.getDao().create(parentType, map("name", "P1"), null);
        final UUID parentId = parent.getAs(UUID.class, idName);

        // Create standalone child
        final Payload existingChild = runtimeFixture.getDao().create(childType, map("name", "Existing"), null);
        final UUID existingChildId = existingChild.getAs(UUID.class, idName);

        // Updating parent to attach existing child as single composition should fail
        IllegalStateException ex1 = assertThrows(IllegalStateException.class, () ->
                runtimeFixture.getDao().update(parentType, map(
                        idName, parentId,
                        "name", "P1",
                        "singleComp", map(idName, existingChildId, "name", "Existing")
                ), null));
        assertTrue(ex1.getMessage().contains("Existing reference element cannot be set as a composition"));

        // Updating parent to attach existing child as collection composition should fail
        IllegalStateException ex2 = assertThrows(IllegalStateException.class, () ->
                runtimeFixture.getDao().update(parentType, map(
                        idName, parentId,
                        "name", "P1",
                        "multiComp", List.of(map(idName, existingChildId, "name", "Existing"))
                ), null));
        assertTrue(ex2.getMessage().contains("Existing reference element cannot be set as a composition"));

        // Verify update with new (non-existing) composition children works fine
        final Payload updated = runtimeFixture.getDao().update(parentType, map(
                idName, parentId,
                "name", "P1",
                "singleComp", map("name", "NewChild"),
                "multiComp", List.of(map("name", "NewMultiChild"))
        ), null);
        assertThat(updated.getAs(String.class, "name"), equalTo("P1"));
    }

    // ---- Abstract DAO operations on compositions ----

    /**
     * Tests CRUD operations on a concrete entity via its abstract parent type representation.
     *
     * JSL equivalent: entity EntityB abstract { field String stringB; } entity EntityC extends EntityB { field String stringC; }
     */
    @Test
    public void testAbstractDAOOperations(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember stringB = newDataMemberBuilder().withName("stringB").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityB = newEntityTypeBuilder()
                .withName("EntityB").withAbstract_(true).withAttributes(stringB).build();
        entityB.setMappedEntity(entityB);

        final DataMember stringC = newDataMemberBuilder().withName("stringC").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityC = newEntityTypeBuilder()
                .withName("EntityC")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityB).build())
                .withAttributes(stringC)
                .build();
        entityC.setMappedEntity(entityC);

        final Model model = newModelBuilder().withName(MODEL_NAME).withElements(stringType, entityB, entityC).build();
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityB").orElseThrow();
        EClass cEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityC").orElseThrow();

        // Create C instance — stringB and stringC should be empty
        Payload c = dao.create(cEClass, Payload.empty(), null);
        Serializable cId = c.getAs(idType, idName);
        assertNull(c.getAs(String.class, "stringB"));
        assertNull(c.getAs(String.class, "stringC"));

        // Get as B representation
        Payload b = dao.getByIdentifier(bEClass, cId).orElseThrow();
        assertNotNull(b);

        // Update via C — set stringB
        dao.update(cEClass, Payload.map(idName, cId, "stringB", "B"), null);

        // Verify updated value via C
        Payload updatedC = dao.getByIdentifier(cEClass, cId).orElseThrow();
        assertEquals("B", updatedC.getAs(String.class, "stringB"));

        // Verify updated value via B
        Payload updatedB = dao.getByIdentifier(bEClass, cId).orElseThrow();
        assertEquals("B", updatedB.getAs(String.class, "stringB"));
    }

    // ---- Composition with removed IDs ----

    /**
     * Tests that composition children created inline get new IDs (not reusing existing entity IDs).
     *
     * JSL equivalent: EntityA has required composition EntityC, EntityC extends abstract EntityB with composition EntityD[].
     */
    @Test
    public void testCompositionWithRemovedIds(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // EntityD — leaf composition child
        final DataMember stringD = newDataMemberBuilder().withName("stringD").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityD = newEntityTypeBuilder().withName("EntityD").withAttributes(stringD).build();
        entityD.setMappedEntity(entityD);

        // EntityB abstract with composition to EntityD[]
        final DataMember stringB = newDataMemberBuilder().withName("stringB").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember multipleDonB = newOneWayRelationMemberBuilder()
                .withName("multipleDonB").withTarget(entityD).withLower(0).withUpper(-1)
                .withRelationKind(COMPOSITION).withMemberType(STORED).build();
        final EntityType entityB = newEntityTypeBuilder()
                .withName("EntityB").withAbstract_(true).withAttributes(stringB).withRelations(multipleDonB).build();
        entityB.setMappedEntity(entityB);

        // EntityC extends EntityB
        final DataMember stringC = newDataMemberBuilder().withName("stringC").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityC = newEntityTypeBuilder()
                .withName("EntityC")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityB).build())
                .withAttributes(stringC)
                .build();
        entityC.setMappedEntity(entityC);

        // EntityA with required composition to EntityC
        final DataMember stringA = newDataMemberBuilder().withName("stringA").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember singleRequiredConA = newOneWayRelationMemberBuilder()
                .withName("singleRequiredConA").withTarget(entityC).withLower(1).withUpper(1)
                .withRelationKind(COMPOSITION).withMemberType(STORED).build();
        final EntityType entityA = newEntityTypeBuilder()
                .withName("EntityA").withAttributes(stringA).withRelations(singleRequiredConA).build();
        entityA.setMappedEntity(entityA);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityD, entityB, entityC, entityA).build();
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityA").orElseThrow();
        EClass cEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityC").orElseThrow();
        EClass dEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityD").orElseThrow();

        // Create standalone D instances first
        Payload d1 = dao.create(dEClass, Payload.empty(), null);
        Serializable d1Id = d1.getAs(idType, idName);
        Payload d2 = dao.create(dEClass, Payload.empty(), null);
        Serializable d2Id = d2.getAs(idType, idName);

        // Create C with inline D compositions (without IDs — new children)
        Payload c = dao.create(cEClass, Payload.map(
                "stringC", "C",
                "multipleDonB", List.of(
                        Payload.map("stringD", "D1new"),
                        Payload.map("stringD", "D2new"))
        ), null);
        Serializable cId = c.getAs(idType, idName);

        // Create A with inline C composition (without ID — new child)
        Payload a = dao.create(aEClass, Payload.map(
                "stringA", "A",
                "singleRequiredConA", Payload.map(
                        "stringC", "CinA",
                        "multipleDonB", List.of(
                                Payload.map("stringD", "DinA1"),
                                Payload.map("stringD", "DinA2")))
        ), null);

        // The composition child of A should have a different ID than the standalone C
        Payload aChild = a.getAsPayload("singleRequiredConA");
        assertNotEquals(cId, aChild.getAs(idType, idName));

        // The standalone D instances should still exist with their original IDs
        assertTrue(dao.getByIdentifier(dEClass, d1Id).isPresent());
        assertTrue(dao.getByIdentifier(dEClass, d2Id).isPresent());
    }

    // ---- Delete composition chain with collection back-reference ----

    /**
     * Tests cascade delete through composition chain when children have back-references.
     *
     * JSL: M → compN:N[] → compColO:O[]. O has relation N[] relN (back-ref to N).
     * Deleting M should cascade to N and O. Standalone N should survive.
     */
    @Test
    public void testDeleteCompositionChainWithCollectionBackReference(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // EntityO with name and relation to EntityN[]
        final DataMember oName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityO = newEntityTypeBuilder().withName("EntityO").withAttributes(oName).build();
        entityO.setMappedEntity(entityO);

        // EntityN with name and composition to EntityO[]
        final DataMember nName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember compColO = newOneWayRelationMemberBuilder()
                .withName("compColO").withTarget(entityO).withLower(0).withUpper(-1)
                .withRelationKind(COMPOSITION).withMemberType(STORED).build();
        final EntityType entityN = newEntityTypeBuilder().withName("EntityN").withAttributes(nName).withRelations(compColO).build();
        entityN.setMappedEntity(entityN);

        // Add relation from O back to N[] (association, not composition)
        final OneWayRelationMember relN = newOneWayRelationMemberBuilder()
                .withName("relN").withTarget(entityN).withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION).withMemberType(STORED).build();
        entityO.getRelations().add(relN);

        // EntityM with name and composition to EntityN[]
        final DataMember mName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember compN = newOneWayRelationMemberBuilder()
                .withName("compN").withTarget(entityN).withLower(0).withUpper(-1)
                .withRelationKind(COMPOSITION).withMemberType(STORED).build();
        final EntityType entityM = newEntityTypeBuilder().withName("EntityM").withAttributes(mName).withRelations(compN).build();
        entityM.setMappedEntity(entityM);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityO, entityN, entityM).build();
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass mEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityM").orElseThrow();
        EClass nEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityN").orElseThrow();
        EClass oEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityO").orElseThrow();
        EReference relNRef = resolveRef(oEClass, "relN");

        // Create a standalone N that should survive deletion
        Payload referredN = dao.create(nEClass, Payload.map("name", "ReferredN"), null);
        Serializable referredNId = referredN.getAs(idType, idName);

        // Create M → N1 → [O1, O2, O3]
        Payload m = dao.create(mEClass, Payload.map(
                "name", "M",
                "compN", List.of(Payload.map(
                        "name", "N1",
                        "compColO", List.of(
                                Payload.map("name", "O1"),
                                Payload.map("name", "O2"),
                                Payload.map("name", "O3"))))
        ), null);
        Serializable mId = m.getAs(idType, idName);

        // Navigate to find N1 and O1/O2/O3
        EReference compNRef = resolveRef(mEClass, "compN");
        List<Payload> ns = dao.getNavigationResultAt(mId, compNRef);
        assertEquals(1, ns.size());
        Payload n1 = ns.get(0);
        Serializable n1Id = n1.getAs(idType, idName);

        EReference compColORef = resolveRef(nEClass, "compColO");
        List<Payload> os = dao.getNavigationResultAt(n1Id, compColORef);
        assertEquals(3, os.size());

        // Add back-references from Os to N1 and referredN
        for (Payload o : os) {
            Serializable oId = o.getAs(idType, idName);
            dao.addReferences(relNRef, oId, List.of(n1Id));
        }
        // O3 also references the standalone referredN
        Payload o3 = os.stream().filter(o -> "O3".equals(o.getAs(String.class, "name"))).findFirst().orElseThrow();
        dao.addReferences(relNRef, o3.getAs(idType, idName), List.of(referredNId));

        // Delete M — should cascade to N1 and all Os
        dao.delete(mEClass, mId);

        // Standalone referredN should survive
        assertEquals(1, dao.getAllOf(nEClass).size());
        assertTrue(dao.getByIdentifier(nEClass, referredNId).isPresent());

        // M and all its compositions should be deleted
        assertEquals(0, dao.getAllOf(mEClass).size());
        assertEquals(0, dao.getAllOf(oEClass).size());
    }

    // ---- Delete parent with required relation between compositions ----

    /**
     * Tests that deleting a parent fails when another parent's composition has a required relation to its composition child.
     *
     * JSL: EntityJ { field EntityK compK; field EntityL compL; }
     *      EntityL { relation EntityK relK required; }
     * When J1's L references J's K, deleting J should fail because L1 requires K.
     */
    @Test
    public void testDeleteParentWithRequiredRelationBetweenCompositions(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // EntityK
        final DataMember kName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityK = newEntityTypeBuilder().withName("EntityK").withAttributes(kName).build();
        entityK.setMappedEntity(entityK);

        // EntityL with required relation to K
        final DataMember lName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember relK = newOneWayRelationMemberBuilder()
                .withName("relK").withTarget(entityK).withLower(1).withUpper(1)
                .withRelationKind(ASSOCIATION).withMemberType(STORED).build();
        final EntityType entityL = newEntityTypeBuilder().withName("EntityL").withAttributes(lName).withRelations(relK).build();
        entityL.setMappedEntity(entityL);

        // EntityJ with compositions compK and compL
        final DataMember jName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember compK = newOneWayRelationMemberBuilder()
                .withName("compK").withTarget(entityK).withLower(0).withUpper(1)
                .withRelationKind(COMPOSITION).withMemberType(STORED).build();
        final OneWayRelationMember compL = newOneWayRelationMemberBuilder()
                .withName("compL").withTarget(entityL).withLower(0).withUpper(1)
                .withRelationKind(COMPOSITION).withMemberType(STORED).build();
        final EntityType entityJ = newEntityTypeBuilder().withName("EntityJ")
                .withAttributes(jName).withRelations(compK, compL).build();
        entityJ.setMappedEntity(entityJ);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityK, entityL, entityJ).build();
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass jEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityJ").orElseThrow();
        EClass kEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityK").orElseThrow();
        EClass lEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".EntityL").orElseThrow();
        EReference compKRef = resolveRef(jEClass, "compK");
        EReference compLRef = resolveRef(jEClass, "compL");

        // Create J with compK
        Payload j = dao.create(jEClass, Payload.map(
                "name", "J",
                "compK", Payload.map("name", "K")
        ), null);
        Serializable jId = j.getAs(idType, idName);
        Serializable kId = j.getAsPayload("compK").getAs(idType, idName);

        // Create compL for J that references its own compK
        Payload l = dao.createNavigationInstanceAt(jId, compLRef,
                Payload.map("name", "L", "relK", Payload.map(idName, kId)), null);
        Serializable lId = l.getAs(idType, idName);

        // Refresh J
        j = dao.getByIdentifier(jEClass, jId).orElseThrow();

        // Delete J — should succeed because L references K that is also being deleted
        dao.delete(jEClass, jId);
        assertTrue(dao.getByIdentifier(jEClass, jId).isEmpty());
        assertTrue(dao.getByIdentifier(lEClass, lId).isEmpty());
        assertTrue(dao.getByIdentifier(kEClass, kId).isEmpty());

        // Now create a scenario where deletion should fail:
        // J owns K, J1's L references J's K
        Payload j2 = dao.create(jEClass, Payload.map(
                "name", "J",
                "compK", Payload.map("name", "K")
        ), null);
        Serializable j2Id = j2.getAs(idType, idName);
        Serializable k2Id = j2.getAsPayload("compK").getAs(idType, idName);

        // Create L for J that references its own K
        dao.createNavigationInstanceAt(j2Id, compLRef,
                Payload.map("name", "L", "relK", Payload.map(idName, k2Id)), null);

        // Create J1 with its own K
        Payload j1 = dao.create(jEClass, Payload.map(
                "name", "J1",
                "compK", Payload.map("name", "K1")
        ), null);
        Serializable j1Id = j1.getAs(idType, idName);

        // Create L1 for J1 that references J's K (cross-reference)
        dao.createNavigationInstanceAt(j1Id, compLRef,
                Payload.map("name", "L1", "relK", Payload.map(idName, k2Id)), null);

        // Deleting J should fail because J1's L1 has a required reference to J's K
        IllegalStateException thrown = assertThrows(
                IllegalStateException.class,
                () -> dao.delete(jEClass, j2Id)
        );
        assertTrue(thrown.getMessage().contains("There are mandatory references that cannot be removed"));
        assertTrue(thrown.getMessage().contains("#relK"));

        // All entities should still exist
        assertTrue(dao.getByIdentifier(jEClass, j2Id).isPresent());
        assertTrue(dao.getByIdentifier(jEClass, j1Id).isPresent());
    }
}
