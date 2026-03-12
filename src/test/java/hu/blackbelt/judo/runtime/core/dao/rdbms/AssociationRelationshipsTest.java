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
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.TwoWayRelationMember;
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

import java.util.Collections;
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
public class AssociationRelationshipsTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testSingleValuedAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember addressName = newDataMemberBuilder().withName("street").withDataType(stringType).withMemberType(STORED).build();
        final EntityType address = newEntityTypeBuilder().withName("Address").withAttributes(addressName).build();
        address.setMapping(newMappingBuilder().withTarget(address).build());

        final DataMember personName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember homeAddress = newOneWayRelationMemberBuilder()
                .withName("homeAddress")
                .withTarget(address)
                .withLower(0).withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final EntityType person = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(personName)
                .withRelations(homeAddress)
                .build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, address, person)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass addressType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Address").orElseThrow();
        final EClass personType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload addr = runtimeFixture.getDao().create(addressType, map("street", "Main St"), null);
        final Payload per = runtimeFixture.getDao().create(personType, map("name", "Alice"), null);
        final UUID perId = per.getAs(UUID.class, idName);

        // Set single-valued association
        final EReference homeRef = personType.getEAllReferences().stream()
                .filter(r -> "homeAddress".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(homeRef, perId, Collections.singletonList(addr.getAs(UUID.class, idName)));

        // Verify
        final List<Payload> homeResult = runtimeFixture.getDao().getNavigationResultAt(perId, homeRef);
        assertThat(homeResult.size(), equalTo(1));
        assertThat(homeResult.get(0).getAs(String.class, "street"), equalTo("Main St"));

        // Unset
        runtimeFixture.getDao().unsetReference(homeRef, perId);
        final List<Payload> afterUnset = runtimeFixture.getDao().getNavigationResultAt(perId, homeRef);
        assertThat(afterUnset.size(), equalTo(0));
    }

    @Test
    public void testMultiValuedAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember skillName = newDataMemberBuilder().withName("skillName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType skill = newEntityTypeBuilder().withName("Skill").withAttributes(skillName).build();
        skill.setMapping(newMappingBuilder().withTarget(skill).build());

        final DataMember devName = newDataMemberBuilder().withName("devName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember skills = newOneWayRelationMemberBuilder()
                .withName("skills")
                .withTarget(skill)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final EntityType dev = newEntityTypeBuilder()
                .withName("Developer")
                .withAttributes(devName)
                .withRelations(skills)
                .build();
        dev.setMapping(newMappingBuilder().withTarget(dev).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, skill, dev)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass skillType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Skill").orElseThrow();
        final EClass devType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Developer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload s1 = runtimeFixture.getDao().create(skillType, map("skillName", "Java"), null);
        final Payload s2 = runtimeFixture.getDao().create(skillType, map("skillName", "Python"), null);
        final Payload s3 = runtimeFixture.getDao().create(skillType, map("skillName", "Go"), null);
        final Payload d = runtimeFixture.getDao().create(devType, map("devName", "Bob"), null);
        final UUID dId = d.getAs(UUID.class, idName);

        final EReference skillsRef = devType.getEAllReferences().stream()
                .filter(r -> "skills".equals(r.getName())).findFirst().orElseThrow();

        // Add references
        runtimeFixture.getDao().addReferences(skillsRef, dId, List.of(
                s1.getAs(UUID.class, idName), s2.getAs(UUID.class, idName)));
        List<Payload> result = runtimeFixture.getDao().getNavigationResultAt(dId, skillsRef);
        assertThat(result.size(), equalTo(2));

        // Add another
        runtimeFixture.getDao().addReferences(skillsRef, dId, List.of(s3.getAs(UUID.class, idName)));
        result = runtimeFixture.getDao().getNavigationResultAt(dId, skillsRef);
        assertThat(result.size(), equalTo(3));

        // Remove one
        runtimeFixture.getDao().removeReferences(skillsRef, dId, List.of(s2.getAs(UUID.class, idName)));
        result = runtimeFixture.getDao().getNavigationResultAt(dId, skillsRef);
        assertThat(result.size(), equalTo(2));
    }

    // ── 3. Required association enforcement ──────────────────────────────────

    @Test
    public void testRequiredAssociationEnforced(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember tagName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType tag = newEntityTypeBuilder().withName("Tag").withAttributes(tagName).build();
        tag.setMapping(newMappingBuilder().withTarget(tag).build());

        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember requiredTag = newOneWayRelationMemberBuilder()
                .withName("requiredTag").withTarget(tag).withLower(1).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName).withRelations(requiredTag).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, tag, item).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();

        // Creating without required relation should throw
        assertThrows(IllegalArgumentException.class, () ->
                runtimeFixture.getDao().create(itemType, map("name", "test"), null));
    }

    // ── 4. Reassign single association ───────────────────────────────────────

    @Test
    public void testReassignSingleAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember addrStreet = newDataMemberBuilder().withName("street").withDataType(stringType).withMemberType(STORED).build();
        final EntityType address = newEntityTypeBuilder().withName("Address").withAttributes(addrStreet).build();
        address.setMapping(newMappingBuilder().withTarget(address).build());

        final DataMember perName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember homeAddr = newOneWayRelationMemberBuilder()
                .withName("homeAddress").withTarget(address).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType person = newEntityTypeBuilder().withName("Person").withAttributes(perName).withRelations(homeAddr).build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, address, person).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass addressType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Address").orElseThrow();
        final EClass personType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload a1 = runtimeFixture.getDao().create(addressType, map("street", "First St"), null);
        Payload a2 = runtimeFixture.getDao().create(addressType, map("street", "Second St"), null);
        Payload p = runtimeFixture.getDao().create(personType, map("name", "Alice"), null);
        UUID pId = p.getAs(UUID.class, idName);

        EReference homeRef = personType.getEAllReferences().stream()
                .filter(r -> "homeAddress".equals(r.getName())).findFirst().orElseThrow();

        // Set first address
        runtimeFixture.getDao().setReference(homeRef, pId, List.of(a1.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(pId, homeRef).get(0).getAs(String.class, "street"), equalTo("First St"));

        // Reassign to second address
        runtimeFixture.getDao().setReference(homeRef, pId, List.of(a2.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(pId, homeRef).get(0).getAs(String.class, "street"), equalTo("Second St"));
    }

    // ── 5. Bidirectional (two-way) association ───────────────────────────────

    @Test
    public void testBidirectionalAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameA = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityA = newEntityTypeBuilder().withName("EntityA").withAttributes(nameA).build();
        entityA.setMapping(newMappingBuilder().withTarget(entityA).build());

        final DataMember nameB = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityB = newEntityTypeBuilder().withName("EntityB").withAttributes(nameB).build();
        entityB.setMapping(newMappingBuilder().withTarget(entityB).build());

        // Two-way: A.optionalB (0..1) ↔ B.multiA (0..*)
        final TwoWayRelationMember optionalB = newTwoWayRelationMemberBuilder()
                .withName("optionalB").withTarget(entityB).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final TwoWayRelationMember multiA = newTwoWayRelationMemberBuilder()
                .withName("multiA").withTarget(entityA).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        optionalB.setPartner(multiA);
        multiA.setPartner(optionalB);
        entityA.getRelations().add(optionalB);
        entityB.getRelations().add(multiA);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityA, entityB).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass typeA = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityA").orElseThrow();
        final EClass typeB = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityB").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload a1 = runtimeFixture.getDao().create(typeA, map("name", "A1"), null);
        Payload a2 = runtimeFixture.getDao().create(typeA, map("name", "A2"), null);
        Payload b = runtimeFixture.getDao().create(typeB, map("name", "B1"), null);
        UUID bId = b.getAs(UUID.class, idName);

        EReference optBRef = typeA.getEAllReferences().stream()
                .filter(r -> "optionalB".equals(r.getName())).findFirst().orElseThrow();
        EReference multiARef = typeB.getEAllReferences().stream()
                .filter(r -> "multiA".equals(r.getName())).findFirst().orElseThrow();

        // Set A1 → B1
        runtimeFixture.getDao().setReference(optBRef, a1.getAs(UUID.class, idName), List.of(bId));
        // Set A2 → B1
        runtimeFixture.getDao().setReference(optBRef, a2.getAs(UUID.class, idName), List.of(bId));

        // Navigate forward: A1 → B1
        List<Payload> fromA1 = runtimeFixture.getDao().getNavigationResultAt(a1.getAs(UUID.class, idName), optBRef);
        assertThat(fromA1.size(), equalTo(1));
        assertThat(fromA1.get(0).getAs(String.class, "name"), equalTo("B1"));

        // Navigate reverse: B1 → [A1, A2]
        List<Payload> fromB = runtimeFixture.getDao().getNavigationResultAt(bId, multiARef);
        assertThat(fromB.size(), equalTo(2));
    }

    // ── 6. Delete related element unsets association ──────────────────────────

    @Test
    public void testDeleteRelatedElementUnsetsAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember tagName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType tag = newEntityTypeBuilder().withName("Tag").withAttributes(tagName).build();
        tag.setMapping(newMappingBuilder().withTarget(tag).build());

        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember itemTags = newOneWayRelationMemberBuilder()
                .withName("tags").withTarget(tag).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName).withRelations(itemTags).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, tag, item).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass tagType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Tag").orElseThrow();
        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload t1 = runtimeFixture.getDao().create(tagType, map("name", "X"), null);
        Payload t2 = runtimeFixture.getDao().create(tagType, map("name", "Y"), null);
        Payload it = runtimeFixture.getDao().create(itemType, map("name", "I1"), null);
        UUID itId = it.getAs(UUID.class, idName);

        EReference tagsRef = itemType.getEAllReferences().stream()
                .filter(r -> "tags".equals(r.getName())).findFirst().orElseThrow();

        runtimeFixture.getDao().addReferences(tagsRef, itId, List.of(
                t1.getAs(UUID.class, idName), t2.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(itId, tagsRef).size(), equalTo(2));

        // Delete tag t1 — should unset the association
        runtimeFixture.getDao().delete(tagType, t1.getAs(UUID.class, idName));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(itId, tagsRef).size(), equalTo(1));
    }

    // ── 7. Shared target across multiple containers ──────────────────────────

    @Test
    public void testAssociationSharedTarget(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember catName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType category = newEntityTypeBuilder().withName("Category").withAttributes(catName).build();
        category.setMapping(newMappingBuilder().withTarget(category).build());

        final DataMember prodName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember prodCategory = newOneWayRelationMemberBuilder()
                .withName("category").withTarget(category).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType product = newEntityTypeBuilder().withName("Product").withAttributes(prodName).withRelations(prodCategory).build();
        product.setMapping(newMappingBuilder().withTarget(product).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, category, product).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass catType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Category").orElseThrow();
        final EClass prodType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Product").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload cat = runtimeFixture.getDao().create(catType, map("name", "Electronics"), null);
        Payload p1 = runtimeFixture.getDao().create(prodType, map("name", "Phone"), null);
        Payload p2 = runtimeFixture.getDao().create(prodType, map("name", "Tablet"), null);

        EReference catRef = prodType.getEAllReferences().stream()
                .filter(r -> "category".equals(r.getName())).findFirst().orElseThrow();

        // Both products point to same category
        runtimeFixture.getDao().setReference(catRef, p1.getAs(UUID.class, idName), List.of(cat.getAs(UUID.class, idName)));
        runtimeFixture.getDao().setReference(catRef, p2.getAs(UUID.class, idName), List.of(cat.getAs(UUID.class, idName)));

        // Both should resolve to the same category
        assertThat(runtimeFixture.getDao().getNavigationResultAt(p1.getAs(UUID.class, idName), catRef).get(0).getAs(String.class, "name"),
                equalTo("Electronics"));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(p2.getAs(UUID.class, idName), catRef).get(0).getAs(String.class, "name"),
                equalTo("Electronics"));
    }

    // ── 8. Self-referencing association ───────────────────────────────────────

    @Test
    public void testSelfReferencingAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nodeName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType node = newEntityTypeBuilder().withName("Node").withAttributes(nodeName).build();
        node.setMapping(newMappingBuilder().withTarget(node).build());

        // Self-referencing: Node.parent (0..1) and Node.children (0..*)
        final OneWayRelationMember parent = newOneWayRelationMemberBuilder()
                .withName("parent").withTarget(node).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final OneWayRelationMember children = newOneWayRelationMemberBuilder()
                .withName("children").withTarget(node).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        node.getRelations().add(parent);
        node.getRelations().add(children);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, node).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass nodeType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Node").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload root = runtimeFixture.getDao().create(nodeType, map("name", "root"), null);
        Payload child1 = runtimeFixture.getDao().create(nodeType, map("name", "child1"), null);
        Payload child2 = runtimeFixture.getDao().create(nodeType, map("name", "child2"), null);

        EReference childrenRef = nodeType.getEAllReferences().stream()
                .filter(r -> "children".equals(r.getName())).findFirst().orElseThrow();
        EReference parentRef = nodeType.getEAllReferences().stream()
                .filter(r -> "parent".equals(r.getName())).findFirst().orElseThrow();

        UUID rootId = root.getAs(UUID.class, idName);
        UUID c1Id = child1.getAs(UUID.class, idName);
        UUID c2Id = child2.getAs(UUID.class, idName);

        // Add children to root
        runtimeFixture.getDao().addReferences(childrenRef, rootId, List.of(c1Id, c2Id));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(rootId, childrenRef).size(), equalTo(2));

        // Set parent on child1
        runtimeFixture.getDao().setReference(parentRef, c1Id, List.of(rootId));
        List<Payload> parentResult = runtimeFixture.getDao().getNavigationResultAt(c1Id, parentRef);
        assertThat(parentResult.size(), equalTo(1));
        assertThat(parentResult.get(0).getAs(String.class, "name"), equalTo("root"));
    }

    // ── 9. Empty association navigation ──────────────────────────────────────

    @Test
    public void testEmptyAssociationNavigation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember tagName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType tag = newEntityTypeBuilder().withName("Tag").withAttributes(tagName).build();
        tag.setMapping(newMappingBuilder().withTarget(tag).build());

        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember optTag = newOneWayRelationMemberBuilder()
                .withName("tag").withTarget(tag).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final OneWayRelationMember tags = newOneWayRelationMemberBuilder()
                .withName("tags").withTarget(tag).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName).withRelations(optTag, tags).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, tag, item).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload it = runtimeFixture.getDao().create(itemType, map("name", "test"), null);
        UUID itId = it.getAs(UUID.class, idName);

        EReference tagRef = itemType.getEAllReferences().stream()
                .filter(r -> "tag".equals(r.getName())).findFirst().orElseThrow();
        EReference tagsRef = itemType.getEAllReferences().stream()
                .filter(r -> "tags".equals(r.getName())).findFirst().orElseThrow();

        // Empty single association
        assertThat(runtimeFixture.getDao().getNavigationResultAt(itId, tagRef).size(), equalTo(0));
        // Empty multi association
        assertThat(runtimeFixture.getDao().getNavigationResultAt(itId, tagsRef).size(), equalTo(0));
    }

    // ── 10. Association with inheritance ──────────────────────────────────────

    @Test
    public void testAssociationWithInheritance(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember baseName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType base = newEntityTypeBuilder().withName("Base").withAttributes(baseName).build();
        base.setMapping(newMappingBuilder().withTarget(base).build());

        final DataMember extraAttr = newDataMemberBuilder().withName("extra").withDataType(stringType).withMemberType(STORED).build();
        final EntityType derived = newEntityTypeBuilder().withName("Derived")
                .withGeneralizations(newGeneralizationBuilder().withTarget(base).build())
                .withAttributes(extraAttr).build();
        derived.setMapping(newMappingBuilder().withTarget(derived).build());

        final DataMember holderName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember ref = newOneWayRelationMemberBuilder()
                .withName("ref").withTarget(base).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType holder = newEntityTypeBuilder().withName("Holder").withAttributes(holderName).withRelations(ref).build();
        holder.setMapping(newMappingBuilder().withTarget(holder).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, base, derived, holder).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass baseType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Base").orElseThrow();
        final EClass derivedType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Derived").orElseThrow();
        final EClass holderType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Holder").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create a derived instance and associate it via the base-typed reference
        Payload d = runtimeFixture.getDao().create(derivedType, map("name", "DerivedItem", "extra", "bonus"), null);
        Payload h = runtimeFixture.getDao().create(holderType, map("name", "H1"), null);

        EReference refRef = holderType.getEAllReferences().stream()
                .filter(r -> "ref".equals(r.getName())).findFirst().orElseThrow();

        runtimeFixture.getDao().setReference(refRef, h.getAs(UUID.class, idName), List.of(d.getAs(UUID.class, idName)));

        List<Payload> result = runtimeFixture.getDao().getNavigationResultAt(h.getAs(UUID.class, idName), refRef);
        assertThat(result.size(), equalTo(1));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("DerivedItem"));
    }

    // ── 11. Add reference is idempotent ──────────────────────────────────────

    @Test
    public void testAddReferenceIdempotent(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember tagName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType tag = newEntityTypeBuilder().withName("Tag").withAttributes(tagName).build();
        tag.setMapping(newMappingBuilder().withTarget(tag).build());

        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember tags = newOneWayRelationMemberBuilder()
                .withName("tags").withTarget(tag).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName).withRelations(tags).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, tag, item).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass tagType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Tag").orElseThrow();
        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload t = runtimeFixture.getDao().create(tagType, map("name", "X"), null);
        Payload it = runtimeFixture.getDao().create(itemType, map("name", "I1"), null);
        UUID itId = it.getAs(UUID.class, idName);
        UUID tId = t.getAs(UUID.class, idName);

        EReference tagsRef = itemType.getEAllReferences().stream()
                .filter(r -> "tags".equals(r.getName())).findFirst().orElseThrow();

        // Add same reference twice
        runtimeFixture.getDao().addReferences(tagsRef, itId, List.of(tId));
        runtimeFixture.getDao().addReferences(tagsRef, itId, List.of(tId));

        // Should still be just 1
        assertThat(runtimeFixture.getDao().getNavigationResultAt(itId, tagsRef).size(), equalTo(1));
    }

    // ── 12. Set replaces existing single association ─────────────────────────

    @Test
    public void testSetReplacesSingleAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember aName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType target = newEntityTypeBuilder().withName("Target").withAttributes(aName).build();
        target.setMapping(newMappingBuilder().withTarget(target).build());

        final DataMember hName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember ref = newOneWayRelationMemberBuilder()
                .withName("ref").withTarget(target).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType holder = newEntityTypeBuilder().withName("Holder").withAttributes(hName).withRelations(ref).build();
        holder.setMapping(newMappingBuilder().withTarget(holder).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, target, holder).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass targetType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Target").orElseThrow();
        final EClass holderType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Holder").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload t1 = runtimeFixture.getDao().create(targetType, map("name", "T1"), null);
        Payload t2 = runtimeFixture.getDao().create(targetType, map("name", "T2"), null);
        Payload h = runtimeFixture.getDao().create(holderType, map("name", "H"), null);
        UUID hId = h.getAs(UUID.class, idName);

        EReference refRef = holderType.getEAllReferences().stream()
                .filter(r -> "ref".equals(r.getName())).findFirst().orElseThrow();

        // Set T1
        runtimeFixture.getDao().setReference(refRef, hId, List.of(t1.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(hId, refRef).get(0).getAs(String.class, "name"), equalTo("T1"));

        // Set T2 replaces T1
        runtimeFixture.getDao().setReference(refRef, hId, List.of(t2.getAs(UUID.class, idName)));
        List<Payload> result = runtimeFixture.getDao().getNavigationResultAt(hId, refRef);
        assertThat(result.size(), equalTo(1));
        assertThat(result.get(0).getAs(String.class, "name"), equalTo("T2"));

        // Old target T1 still exists
        assertTrue(runtimeFixture.getDao().getByIdentifier(targetType, t1.getAs(UUID.class, idName)).isPresent());
    }

    // ── 13. Remove from empty collection is safe ─────────────────────────────

    @Test
    public void testRemoveFromEmptyCollection(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember tagName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType tag = newEntityTypeBuilder().withName("Tag").withAttributes(tagName).build();
        tag.setMapping(newMappingBuilder().withTarget(tag).build());

        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember tags = newOneWayRelationMemberBuilder()
                .withName("tags").withTarget(tag).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName).withRelations(tags).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, tag, item).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass tagType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Tag").orElseThrow();
        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload t = runtimeFixture.getDao().create(tagType, map("name", "X"), null);
        Payload it = runtimeFixture.getDao().create(itemType, map("name", "I1"), null);
        UUID itId = it.getAs(UUID.class, idName);

        EReference tagsRef = itemType.getEAllReferences().stream()
                .filter(r -> "tags".equals(r.getName())).findFirst().orElseThrow();

        // Remove from empty collection — should not throw
        runtimeFixture.getDao().removeReferences(tagsRef, itId, List.of(t.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(itId, tagsRef).size(), equalTo(0));
    }

    // ── 14. Cardinality enforcement on multi-valued association ──────────────

    @Test
    public void testMultiAssociationCardinality(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember tagName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType tag = newEntityTypeBuilder().withName("Tag").withAttributes(tagName).build();
        tag.setMapping(newMappingBuilder().withTarget(tag).build());

        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember tags = newOneWayRelationMemberBuilder()
                .withName("tags").withTarget(tag).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(itemName).withRelations(tags).build();
        item.setMapping(newMappingBuilder().withTarget(item).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, tag, item).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass tagType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Tag").orElseThrow();
        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create many tags
        Payload t1 = runtimeFixture.getDao().create(tagType, map("name", "A"), null);
        Payload t2 = runtimeFixture.getDao().create(tagType, map("name", "B"), null);
        Payload t3 = runtimeFixture.getDao().create(tagType, map("name", "C"), null);
        Payload t4 = runtimeFixture.getDao().create(tagType, map("name", "D"), null);
        Payload t5 = runtimeFixture.getDao().create(tagType, map("name", "E"), null);

        Payload it = runtimeFixture.getDao().create(itemType, map("name", "I1"), null);
        UUID itId = it.getAs(UUID.class, idName);

        EReference tagsRef = itemType.getEAllReferences().stream()
                .filter(r -> "tags".equals(r.getName())).findFirst().orElseThrow();

        // Add all 5 at once
        runtimeFixture.getDao().addReferences(tagsRef, itId, List.of(
                t1.getAs(UUID.class, idName), t2.getAs(UUID.class, idName),
                t3.getAs(UUID.class, idName), t4.getAs(UUID.class, idName),
                t5.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(itId, tagsRef).size(), equalTo(5));

        // Remove 3
        runtimeFixture.getDao().removeReferences(tagsRef, itId, List.of(
                t1.getAs(UUID.class, idName), t3.getAs(UUID.class, idName), t5.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(itId, tagsRef).size(), equalTo(2));
    }

    // ---- Set/Unset eager-style relations ----

    /**
     * Tests setting/unsetting single and multi-valued associations using setReference/unsetReference/addReferences/removeReferences.
     *
     * JSL equivalent: entity A { relation B b; relation C[] cs; }
     */
    @Test
    public void testSetUnsetEagerRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember bName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityB = newEntityTypeBuilder().withName("B").withAttributes(bName).build();
        entityB.setMapping(newMappingBuilder().withTarget(entityB).build());

        final DataMember cName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityC = newEntityTypeBuilder().withName("C").withAttributes(cName).build();
        entityC.setMapping(newMappingBuilder().withTarget(entityC).build());

        final DataMember aName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember bRel = newOneWayRelationMemberBuilder()
                .withName("b").withTarget(entityB).withLower(0).withUpper(1)
                .withRelationKind(ASSOCIATION).withMemberType(STORED).build();
        final OneWayRelationMember csRel = newOneWayRelationMemberBuilder()
                .withName("cs").withTarget(entityC).withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION).withMemberType(STORED).build();
        final EntityType entityA = newEntityTypeBuilder()
                .withName("A").withAttributes(aName).withRelations(bRel, csRel).build();
        entityA.setMapping(newMappingBuilder().withTarget(entityA).build());

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityB, entityC, entityA).build();
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final String idName = runtimeFixture.getIdProvider().getName();
        final EClass aType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".A").orElseThrow();
        final EClass bType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".B").orElseThrow();
        final EClass cType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".C").orElseThrow();
        final EReference bRef = aType.getEAllReferences().stream().filter(r -> "b".equals(r.getName())).findFirst().orElseThrow();
        final EReference csRef = aType.getEAllReferences().stream().filter(r -> "cs".equals(r.getName())).findFirst().orElseThrow();

        final Payload b1 = runtimeFixture.getDao().create(bType, map("name", "b1"), null);
        final Payload b2 = runtimeFixture.getDao().create(bType, map("name", "b2"), null);
        final Payload c1 = runtimeFixture.getDao().create(cType, map("name", "c1"), null);
        final Payload c2 = runtimeFixture.getDao().create(cType, map("name", "c2"), null);
        final Payload a = runtimeFixture.getDao().create(aType, map("name", "a"), null);
        final UUID aId = a.getAs(UUID.class, idName);

        // Initially no b relation
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(aId, bRef).isEmpty());

        // Set b to b1
        runtimeFixture.getDao().setReference(bRef, aId, Collections.singletonList(b1.getAs(UUID.class, idName)));
        List<Payload> bResult = runtimeFixture.getDao().getNavigationResultAt(aId, bRef);
        assertEquals(1, bResult.size());
        assertEquals("b1", bResult.get(0).getAs(String.class, "name"));

        // Switch b to b2
        runtimeFixture.getDao().setReference(bRef, aId, Collections.singletonList(b2.getAs(UUID.class, idName)));
        bResult = runtimeFixture.getDao().getNavigationResultAt(aId, bRef);
        assertEquals(1, bResult.size());
        assertEquals("b2", bResult.get(0).getAs(String.class, "name"));

        // Unset b
        runtimeFixture.getDao().unsetReference(bRef, aId);
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(aId, bRef).isEmpty());

        // Multi: initially no cs
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(aId, csRef).isEmpty());

        // Add c1
        runtimeFixture.getDao().addReferences(csRef, aId, Collections.singletonList(c1.getAs(UUID.class, idName)));
        List<Payload> csResult = runtimeFixture.getDao().getNavigationResultAt(aId, csRef);
        assertEquals(1, csResult.size());

        // Add c2
        runtimeFixture.getDao().addReferences(csRef, aId, Collections.singletonList(c2.getAs(UUID.class, idName)));
        csResult = runtimeFixture.getDao().getNavigationResultAt(aId, csRef);
        assertEquals(2, csResult.size());

        // Remove c1
        runtimeFixture.getDao().removeReferences(csRef, aId, Collections.singletonList(c1.getAs(UUID.class, idName)));
        csResult = runtimeFixture.getDao().getNavigationResultAt(aId, csRef);
        assertEquals(1, csResult.size());
        assertEquals("c2", csResult.get(0).getAs(String.class, "name"));

        // Set empty — remove all
        runtimeFixture.getDao().setReference(csRef, aId, List.of());
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(aId, csRef).isEmpty());
    }
}
