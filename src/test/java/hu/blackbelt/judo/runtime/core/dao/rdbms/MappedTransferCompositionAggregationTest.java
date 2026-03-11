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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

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
public class MappedTransferCompositionAggregationTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testAggregationOnCompositionRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType decimalType = newNumericTypeBuilder().withName("Decimal").withPrecision(15).withScale(4).build();

        // Score entity (owned via composition)
        final DataMember label = newDataMemberBuilder().withName("label").withDataType(stringType).withMemberType(STORED).build();
        final DataMember value = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final EntityType score = newEntityTypeBuilder().withName("Score").withAttributes(label, value).build();
        score.setMapping(newMappingBuilder().withTarget(score).build());

        // Player entity with COMPOSITION scores
        final DataMember playerName = newDataMemberBuilder().withName("playerName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember scores = newOneWayRelationMemberBuilder()
                .withName("scores")
                .withTarget(score)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType player = newEntityTypeBuilder()
                .withName("Player")
                .withAttributes(playerName)
                .withRelations(scores)
                .build();
        player.setMapping(newMappingBuilder().withTarget(player).build());

        // Transfer with all aggregation functions on composition
        final TransferObjectType playerTransfer = newTransferObjectTypeBuilder()
                .withName("PlayerTransfer")
                .withMappedEntity(player)
                .withAttributes(
                        newDataMemberBuilder().withName("playerName").withDataType(stringType).withMemberType(MAPPED).withBinding(playerName).build(),
                        newDataMemberBuilder().withName("scoreCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.scores!count()").build(),
                        newDataMemberBuilder().withName("totalScore").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.scores!sum(s | s.value)").build(),
                        newDataMemberBuilder().withName("minScore").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.scores!min(s | s.value)").build(),
                        newDataMemberBuilder().withName("maxScore").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.scores!max(s | s.value)").build(),
                        newDataMemberBuilder().withName("avgScore").withDataType(decimalType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.scores!avg(s | s.value)").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("scores").withTarget(score)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(scores).withRelationKind(COMPOSITION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, decimalType, score, player, playerTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass playerTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PlayerTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create player with inline scores
        final Payload created = runtimeFixture.getDao().create(playerTransferType, map(
                "playerName", "Alice",
                "scores", List.of(
                        map("label", "Round1", "value", 10),
                        map("label", "Round2", "value", 20),
                        map("label", "Round3", "value", 30),
                        map("label", "Round4", "value", 40)
                )
        ), null);

        final Payload read = runtimeFixture.getDao().getByIdentifier(playerTransferType,
                created.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(Integer.class, "scoreCount"), equalTo(4));
        assertThat(read.getAs(Integer.class, "totalScore"), equalTo(100));
        assertThat(read.getAs(Integer.class, "minScore"), equalTo(10));
        assertThat(read.getAs(Integer.class, "maxScore"), equalTo(40));
        assertNotNull(read.get("avgScore"));
    }

    // ── Shared model ─────────────────────────────────────────────────────────

    private EReference resolveRef(EClass eClass, String name) {
        return eClass.getEAllReferences().stream()
                .filter(r -> name.equals(r.getName())).findFirst().orElseThrow();
    }

    private Model buildCompositionAggModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Child entity
        final DataMember childName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember childValue = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final EntityType child = newEntityTypeBuilder().withName("Child").withAttributes(childName, childValue).build();
        child.setMapping(newMappingBuilder().withTarget(child).build());

        // Parent with single composition
        final DataMember parentName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember singleChild = newOneWayRelationMemberBuilder()
                .withName("singleChild").withTarget(child).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final OneWayRelationMember children = newOneWayRelationMemberBuilder()
                .withName("children").withTarget(child).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType parent = newEntityTypeBuilder().withName("Parent")
                .withAttributes(parentName).withRelations(singleChild, children).build();
        parent.setMapping(newMappingBuilder().withTarget(parent).build());

        // Transfer for child
        final TransferObjectType transferChild = newTransferObjectTypeBuilder()
                .withName("TransferChild").withMappedEntity(child)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(childName).build(),
                        newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(MAPPED).withBinding(childValue).build())
                .build();

        // Transfer for parent with composition aggregation
        final TransferObjectType transferParent = newTransferObjectTypeBuilder()
                .withName("TransferParent").withMappedEntity(parent)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(parentName).build(),
                        newDataMemberBuilder().withName("childCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.children!count()").build(),
                        newDataMemberBuilder().withName("totalValue").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.children!sum(c | c.value)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("singleChild").withTarget(transferChild)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(singleChild).withRelationKind(COMPOSITION).build(),
                        newOneWayRelationMemberBuilder().withName("children").withTarget(transferChild)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(children).withRelationKind(COMPOSITION).build())
                .build();

        return newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, child, parent, transferChild, transferParent).build();
    }

    // ── 1. Single composition aggregation ────────────────────────────────────

    @Test
    public void testSingleCompositionAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionAggModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EReference singleRef = resolveRef(parentType, "singleChild");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create parent with single composition child
        final Payload p = runtimeFixture.getDao().create(parentType,
                map("name", "P1", "singleChild", map("name", "Only", "value", 42)), null);
        final UUID pId = p.getAs(UUID.class, idName);

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(pId, singleRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "name"), equalTo("Only"));
        assertThat(nav.get(0).getAs(Integer.class, "value"), equalTo(42));
    }

    // ── 2. Multi composition aggregation ─────────────────────────────────────

    @Test
    public void testMultiCompositionAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionAggModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EReference childrenRef = resolveRef(parentType, "children");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload p = runtimeFixture.getDao().create(parentType, map(
                "name", "P1",
                "children", List.of(
                        map("name", "A", "value", 10),
                        map("name", "B", "value", 20),
                        map("name", "C", "value", 30))), null);
        final UUID pId = p.getAs(UUID.class, idName);

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(pId, childrenRef);
        assertThat(nav.size(), equalTo(3));

        Payload read = runtimeFixture.getDao().getByIdentifier(parentType, pId).orElseThrow();
        assertThat(read.getAs(Integer.class, "childCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "totalValue"), equalTo(60));
    }

    // ── 3. Navigation through composition aggregation ────────────────────────

    @Test
    public void testNavigateCompositionAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionAggModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EReference childrenRef = resolveRef(parentType, "children");
        final String idName = runtimeFixture.getIdProvider().getName();

        // Empty children
        final Payload p = runtimeFixture.getDao().create(parentType, map("name", "Empty"), null);
        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(p.getAs(UUID.class, idName), childrenRef);
        assertThat(nav.size(), equalTo(0));

        // With children
        final Payload p2 = runtimeFixture.getDao().create(parentType, map(
                "name", "WithKids",
                "children", List.of(map("name", "X", "value", 1), map("name", "Y", "value", 2))), null);

        nav = runtimeFixture.getDao().getNavigationResultAt(p2.getAs(UUID.class, idName), childrenRef);
        assertThat(nav.size(), equalTo(2));
        Set<String> names = nav.stream().map(c -> c.getAs(String.class, "name")).collect(Collectors.toSet());
        assertThat(names, equalTo(Set.of("X", "Y")));
    }

    // ── 4. Add to composition collection ─────────────────────────────────────

    @Test
    public void testAddToCompositionCollection(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionAggModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EReference childrenRef = resolveRef(parentType, "children");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload p = runtimeFixture.getDao().create(parentType, map(
                "name", "P1",
                "children", List.of(map("name", "First", "value", 1))), null);
        final UUID pId = p.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getNavigationResultAt(pId, childrenRef).size(), equalTo(1));

        // Add another child via createNavigationInstanceAt
        runtimeFixture.getDao().createNavigationInstanceAt(pId, childrenRef,
                map("name", "Second", "value", 2), null);

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(pId, childrenRef);
        assertThat(nav.size(), equalTo(2));

        Payload read = runtimeFixture.getDao().getByIdentifier(parentType, pId).orElseThrow();
        assertThat(read.getAs(Integer.class, "childCount"), equalTo(2));
        assertThat(read.getAs(Integer.class, "totalValue"), equalTo(3));
    }

    // ── 5. Remove from composition collection ────────────────────────────────

    @Test
    public void testRemoveFromCompositionCollection(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionAggModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EClass childDtoType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + "._default_transferobjecttypes.Child").orElseThrow();
        final EReference childrenRef = resolveRef(parentType, "children");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload p = runtimeFixture.getDao().create(parentType, map(
                "name", "P1",
                "children", List.of(
                        map("name", "A", "value", 10),
                        map("name", "B", "value", 20),
                        map("name", "C", "value", 30))), null);
        final UUID pId = p.getAs(UUID.class, idName);

        List<Payload> kids = runtimeFixture.getDao().getNavigationResultAt(pId, childrenRef);
        assertThat(kids.size(), equalTo(3));

        // Delete the middle child (B)
        Payload b = kids.stream().filter(k -> "B".equals(k.getAs(String.class, "name"))).findFirst().orElseThrow();
        runtimeFixture.getDao().deleteNavigationInstanceAt(pId, childrenRef, map(idName, b.getAs(UUID.class, idName)));

        kids = runtimeFixture.getDao().getNavigationResultAt(pId, childrenRef);
        assertThat(kids.size(), equalTo(2));
        Set<String> names = kids.stream().map(k -> k.getAs(String.class, "name")).collect(Collectors.toSet());
        assertThat(names, equalTo(Set.of("A", "C")));

        Payload read = runtimeFixture.getDao().getByIdentifier(parentType, pId).orElseThrow();
        assertThat(read.getAs(Integer.class, "childCount"), equalTo(2));
        assertThat(read.getAs(Integer.class, "totalValue"), equalTo(40));
    }

    // ── 6. Update composition collection via parent ──────────────────────────

    @Test
    public void testUpdateCompositionCollectionViaParent(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionAggModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EReference childrenRef = resolveRef(parentType, "children");
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload p = runtimeFixture.getDao().create(parentType, map(
                "name", "P1",
                "children", List.of(map("name", "X", "value", 10))), null);
        final UUID pId = p.getAs(UUID.class, idName);

        // Get child
        List<Payload> kids = runtimeFixture.getDao().getNavigationResultAt(pId, childrenRef);
        UUID childId = kids.get(0).getAs(UUID.class, idName);

        // Update child directly via updateNavigationInstanceAt
        runtimeFixture.getDao().updateNavigationInstanceAt(pId, childrenRef,
                map(idName, childId, "name", "X-updated", "value", 99), null);

        // Update parent name
        runtimeFixture.getDao().update(parentType,
                map(idName, pId, "name", "P1-updated"), null);

        Payload read = runtimeFixture.getDao().getByIdentifier(parentType, pId).orElseThrow();
        assertThat(read.getAs(String.class, "name"), equalTo("P1-updated"));
        assertThat(read.getAs(Integer.class, "totalValue"), equalTo(99));

        kids = runtimeFixture.getDao().getNavigationResultAt(pId, childrenRef);
        assertThat(kids.get(0).getAs(String.class, "name"), equalTo("X-updated"));
    }

    // ── 7. Delete parent cascades to composition children ────────────────────

    @Test
    public void testDeleteParentCascadesToCompositionChildren(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildCompositionAggModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass parentType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferParent").orElseThrow();
        final EClass childDtoType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + "._default_transferobjecttypes.Child").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload p = runtimeFixture.getDao().create(parentType, map(
                "name", "P1",
                "children", List.of(
                        map("name", "A", "value", 1),
                        map("name", "B", "value", 2))), null);
        final UUID pId = p.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getAllOf(childDtoType).size(), equalTo(2));

        // Delete parent - children should be cascade deleted
        runtimeFixture.getDao().delete(parentType, pId);

        assertThat(runtimeFixture.getDao().getAllOf(childDtoType).size(), equalTo(0));
        assertTrue(runtimeFixture.getDao().getByIdentifier(parentType, pId).isEmpty());
    }
}
