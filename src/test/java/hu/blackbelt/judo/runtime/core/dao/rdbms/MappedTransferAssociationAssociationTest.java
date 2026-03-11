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
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.structure.TwoWayRelationMember;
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
public class MappedTransferAssociationAssociationTest {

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

    // ── Existing test ─────────────────────────────────────────────────────────

    @Test
    public void testAssociationToAssociationMapping(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Tag entity
        final DataMember tagName = newDataMemberBuilder().withName("tagName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType tag = newEntityTypeBuilder().withName("Tag").withAttributes(tagName).build();
        tag.setMapping(newMappingBuilder().withTarget(tag).build());

        // Article entity with ASSOCIATION to tags (many-to-many style)
        final DataMember articleTitle = newDataMemberBuilder().withName("title").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember tags = newOneWayRelationMemberBuilder()
                .withName("tags")
                .withTarget(tag)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final OneWayRelationMember primaryTag = newOneWayRelationMemberBuilder()
                .withName("primaryTag")
                .withTarget(tag)
                .withLower(0).withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final EntityType article = newEntityTypeBuilder()
                .withName("Article")
                .withAttributes(articleTitle)
                .withRelations(tags, primaryTag)
                .build();
        article.setMapping(newMappingBuilder().withTarget(article).build());

        // Transfer maps both association relations
        final TransferObjectType articleTransfer = newTransferObjectTypeBuilder()
                .withName("ArticleTransfer")
                .withMappedEntity(article)
                .withAttributes(
                        newDataMemberBuilder().withName("title").withDataType(stringType).withMemberType(MAPPED).withBinding(articleTitle).build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("tags").withTarget(tag)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(tags).withRelationKind(ASSOCIATION).build(),
                        newOneWayRelationMemberBuilder().withName("primaryTag").withTarget(tag)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(primaryTag).withRelationKind(ASSOCIATION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, tag, article, articleTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass tagDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Tag").orElseThrow();
        final EClass articleTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ArticleTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create tags
        final Payload t1 = runtimeFixture.getDao().create(tagDtoType, map("tagName", "Java"), null);
        final Payload t2 = runtimeFixture.getDao().create(tagDtoType, map("tagName", "Spring"), null);
        final Payload t3 = runtimeFixture.getDao().create(tagDtoType, map("tagName", "Maven"), null);

        // Create article
        final Payload articlePayload = runtimeFixture.getDao().create(articleTransferType, map("title", "My Article"), null);
        final UUID articleId = articlePayload.getAs(UUID.class, idName);

        // Set associations
        final EReference tagsRef = articleTransferType.getEAllReferences().stream()
                .filter(r -> "tags".equals(r.getName())).findFirst().orElseThrow();
        final EReference primaryTagRef = articleTransferType.getEAllReferences().stream()
                .filter(r -> "primaryTag".equals(r.getName())).findFirst().orElseThrow();

        runtimeFixture.getDao().addReferences(tagsRef, articleId, List.of(
                t1.getAs(UUID.class, idName), t2.getAs(UUID.class, idName), t3.getAs(UUID.class, idName)));
        runtimeFixture.getDao().setReference(primaryTagRef, articleId,
                Collections.singletonList(t1.getAs(UUID.class, idName)));

        // Verify multi-valued association
        final List<Payload> readTags = runtimeFixture.getDao().getNavigationResultAt(articleId, tagsRef);
        assertThat(readTags.size(), equalTo(3));

        // Verify single-valued association
        final List<Payload> readPrimary = runtimeFixture.getDao().getNavigationResultAt(articleId, primaryTagRef);
        assertThat(readPrimary.size(), equalTo(1));
        assertThat(readPrimary.get(0).getAs(String.class, "tagName"), equalTo("Java"));

        // Remove a tag and verify
        runtimeFixture.getDao().removeReferences(tagsRef, articleId,
                List.of(t2.getAs(UUID.class, idName)));
        final List<Payload> afterRemove = runtimeFixture.getDao().getNavigationResultAt(articleId, tagsRef);
        assertThat(afterRemove.size(), equalTo(2));
    }

    // ── Model builders ────────────────────────────────────────────────────────

    private Model buildOneWayModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // EntityB (target for single optional)
        final DataMember nameB = newDataMemberBuilder().withName("nameB").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityB = newEntityTypeBuilder().withName("EntityB").withAttributes(nameB).build();
        entityB.setMapping(newMappingBuilder().withTarget(entityB).build());

        // EntityA with optional single to B
        final DataMember nameA = newDataMemberBuilder().withName("nameA").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember optionalB = newOneWayRelationMemberBuilder()
                .withName("optionalB").withTarget(entityB).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType entityA = newEntityTypeBuilder().withName("EntityA")
                .withAttributes(nameA).withRelations(optionalB).build();
        entityA.setMapping(newMappingBuilder().withTarget(entityA).build());

        final TransferObjectType transferA = newTransferObjectTypeBuilder()
                .withName("TransferA").withMappedEntity(entityA)
                .withAttributes(newDataMemberBuilder().withName("nameA").withDataType(stringType).withMemberType(MAPPED).withBinding(nameA).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("optionalB").withTarget(entityB)
                        .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(optionalB).withRelationKind(ASSOCIATION).build())
                .build();

        // EntityD (target for required single)
        final DataMember nameD = newDataMemberBuilder().withName("nameD").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityD = newEntityTypeBuilder().withName("EntityD").withAttributes(nameD).build();
        entityD.setMapping(newMappingBuilder().withTarget(entityD).build());

        // EntityC with required single to D
        final DataMember nameC = newDataMemberBuilder().withName("nameC").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember requiredD = newOneWayRelationMemberBuilder()
                .withName("requiredD").withTarget(entityD).withLower(1).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType entityC = newEntityTypeBuilder().withName("EntityC")
                .withAttributes(nameC).withRelations(requiredD).build();
        entityC.setMapping(newMappingBuilder().withTarget(entityC).build());

        final TransferObjectType transferC = newTransferObjectTypeBuilder()
                .withName("TransferC").withMappedEntity(entityC)
                .withAttributes(newDataMemberBuilder().withName("nameC").withDataType(stringType).withMemberType(MAPPED).withBinding(nameC).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("requiredD").withTarget(entityD)
                        .withLower(1).withUpper(1).withMemberType(MAPPED).withBinding(requiredD).withRelationKind(ASSOCIATION).build())
                .build();

        // EntityF (target for multi)
        final DataMember nameF = newDataMemberBuilder().withName("nameF").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityF = newEntityTypeBuilder().withName("EntityF").withAttributes(nameF).build();
        entityF.setMapping(newMappingBuilder().withTarget(entityF).build());

        // EntityE with collection to F
        final DataMember nameE = newDataMemberBuilder().withName("nameE").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember itemsF = newOneWayRelationMemberBuilder()
                .withName("itemsF").withTarget(entityF).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final EntityType entityE = newEntityTypeBuilder().withName("EntityE")
                .withAttributes(nameE).withRelations(itemsF).build();
        entityE.setMapping(newMappingBuilder().withTarget(entityE).build());

        final TransferObjectType transferE = newTransferObjectTypeBuilder()
                .withName("TransferE").withMappedEntity(entityE)
                .withAttributes(newDataMemberBuilder().withName("nameE").withDataType(stringType).withMemberType(MAPPED).withBinding(nameE).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("itemsF").withTarget(entityF)
                        .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(itemsF).withRelationKind(ASSOCIATION).build())
                .build();

        return newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityB, entityA, transferA, entityD, entityC, transferC, entityF, entityE, transferE)
                .build();
    }

    private Model buildTwoWayOptionalModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameG = newDataMemberBuilder().withName("nameG").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityG = newEntityTypeBuilder().withName("EntityG").withAttributes(nameG).build();
        entityG.setMapping(newMappingBuilder().withTarget(entityG).build());

        final DataMember nameH = newDataMemberBuilder().withName("nameH").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityH = newEntityTypeBuilder().withName("EntityH").withAttributes(nameH).build();
        entityH.setMapping(newMappingBuilder().withTarget(entityH).build());

        // Two-way: G.optionalH (0..1) <-> H.optionalG (0..1)
        final TwoWayRelationMember optionalH = newTwoWayRelationMemberBuilder()
                .withName("optionalH").withTarget(entityH).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final TwoWayRelationMember optionalG = newTwoWayRelationMemberBuilder()
                .withName("optionalG").withTarget(entityG).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        optionalH.setPartner(optionalG);
        optionalG.setPartner(optionalH);
        entityG.getRelations().add(optionalH);
        entityH.getRelations().add(optionalG);

        // Transfers
        final TransferObjectType transferG = newTransferObjectTypeBuilder()
                .withName("TransferG").withMappedEntity(entityG)
                .withAttributes(newDataMemberBuilder().withName("nameG").withDataType(stringType).withMemberType(MAPPED).withBinding(nameG).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("optionalH").withTarget(entityH)
                        .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(optionalH).withRelationKind(ASSOCIATION).build())
                .build();

        final TransferObjectType transferH = newTransferObjectTypeBuilder()
                .withName("TransferH").withMappedEntity(entityH)
                .withAttributes(newDataMemberBuilder().withName("nameH").withDataType(stringType).withMemberType(MAPPED).withBinding(nameH).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("optionalG").withTarget(entityG)
                        .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(optionalG).withRelationKind(ASSOCIATION).build())
                .build();

        return newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityG, entityH, transferG, transferH).build();
    }

    private Model buildTwoWayRequiredModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameI = newDataMemberBuilder().withName("nameI").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityI = newEntityTypeBuilder().withName("EntityI").withAttributes(nameI).build();
        entityI.setMapping(newMappingBuilder().withTarget(entityI).build());

        final DataMember nameJ = newDataMemberBuilder().withName("nameJ").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityJ = newEntityTypeBuilder().withName("EntityJ").withAttributes(nameJ).build();
        entityJ.setMapping(newMappingBuilder().withTarget(entityJ).build());

        // Two-way: I.optionalJ (0..1) <-> J.requiredI (1..1)
        final TwoWayRelationMember optionalJ = newTwoWayRelationMemberBuilder()
                .withName("optionalJ").withTarget(entityJ).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final TwoWayRelationMember requiredI = newTwoWayRelationMemberBuilder()
                .withName("requiredI").withTarget(entityI).withLower(1).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        optionalJ.setPartner(requiredI);
        requiredI.setPartner(optionalJ);
        entityI.getRelations().add(optionalJ);
        entityJ.getRelations().add(requiredI);

        // Transfers
        final TransferObjectType transferI = newTransferObjectTypeBuilder()
                .withName("TransferI").withMappedEntity(entityI)
                .withAttributes(newDataMemberBuilder().withName("nameI").withDataType(stringType).withMemberType(MAPPED).withBinding(nameI).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("optionalJ").withTarget(entityJ)
                        .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(optionalJ).withRelationKind(ASSOCIATION).build())
                .build();

        final TransferObjectType transferJ = newTransferObjectTypeBuilder()
                .withName("TransferJ").withMappedEntity(entityJ)
                .withAttributes(newDataMemberBuilder().withName("nameJ").withDataType(stringType).withMemberType(MAPPED).withBinding(nameJ).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("requiredI").withTarget(entityI)
                        .withLower(1).withUpper(1).withMemberType(MAPPED).withBinding(requiredI).withRelationKind(ASSOCIATION).build())
                .build();

        return newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityI, entityJ, transferI, transferJ).build();
    }

    private Model buildTwoWayCollectionModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameK = newDataMemberBuilder().withName("nameK").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityK = newEntityTypeBuilder().withName("EntityK").withAttributes(nameK).build();
        entityK.setMapping(newMappingBuilder().withTarget(entityK).build());

        final DataMember nameL = newDataMemberBuilder().withName("nameL").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityL = newEntityTypeBuilder().withName("EntityL").withAttributes(nameL).build();
        entityL.setMapping(newMappingBuilder().withTarget(entityL).build());

        // Two-way: K.collectionL (0..*) <-> L.collectionK (0..*)
        final TwoWayRelationMember collectionL = newTwoWayRelationMemberBuilder()
                .withName("collectionL").withTarget(entityL).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final TwoWayRelationMember collectionK = newTwoWayRelationMemberBuilder()
                .withName("collectionK").withTarget(entityK).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        collectionL.setPartner(collectionK);
        collectionK.setPartner(collectionL);
        entityK.getRelations().add(collectionL);
        entityL.getRelations().add(collectionK);

        // Transfers
        final TransferObjectType transferK = newTransferObjectTypeBuilder()
                .withName("TransferK").withMappedEntity(entityK)
                .withAttributes(newDataMemberBuilder().withName("nameK").withDataType(stringType).withMemberType(MAPPED).withBinding(nameK).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("collectionL").withTarget(entityL)
                        .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(collectionL).withRelationKind(ASSOCIATION).build())
                .build();

        final TransferObjectType transferL = newTransferObjectTypeBuilder()
                .withName("TransferL").withMappedEntity(entityL)
                .withAttributes(newDataMemberBuilder().withName("nameL").withDataType(stringType).withMemberType(MAPPED).withBinding(nameL).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("collectionK").withTarget(entityK)
                        .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(collectionK).withRelationKind(ASSOCIATION).build())
                .build();

        return newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entityK, entityL, transferK, transferL).build();
    }

    // ── 1. Single association: set, verify, unset ─────────────────────────────

    @Test
    public void testSingleAssociationRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildOneWayModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferAType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferA").orElseThrow();
        final EClass entityBDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityB").orElseThrow();
        final EReference optionalBRef = resolveRef(transferAType, "optionalB");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload b1 = runtimeFixture.getDao().create(entityBDto, map("nameB", "B1"), null);
        Payload b2 = runtimeFixture.getDao().create(entityBDto, map("nameB", "B2"), null);
        Payload a = runtimeFixture.getDao().create(transferAType, map("nameA", "A1"), null);
        UUID aId = a.getAs(UUID.class, idName);

        // Initially empty
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(aId, optionalBRef).isEmpty());

        // Set single association
        runtimeFixture.getDao().setReference(optionalBRef, aId, List.of(b1.getAs(UUID.class, idName)));
        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(aId, optionalBRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "nameB"), equalTo("B1"));

        // Unset
        runtimeFixture.getDao().unsetReference(optionalBRef, aId);
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(aId, optionalBRef).isEmpty());

        // Set again and verify
        runtimeFixture.getDao().setReference(optionalBRef, aId, List.of(b2.getAs(UUID.class, idName)));
        nav = runtimeFixture.getDao().getNavigationResultAt(aId, optionalBRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "nameB"), equalTo("B2"));
    }

    // ── 2. Required single association: validation ────────────────────────────

    @Test
    public void testRequiredSingleAssociationRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildOneWayModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferCType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferC").orElseThrow();
        final EClass entityDDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityD").orElseThrow();
        final EReference requiredDRef = resolveRef(transferCType, "requiredD");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload d1 = runtimeFixture.getDao().create(entityDDto, map("nameD", "D1"), null);
        Payload d2 = runtimeFixture.getDao().create(entityDDto, map("nameD", "D2"), null);

        // Create with required relation
        Payload c = runtimeFixture.getDao().create(transferCType,
                map("nameC", "C1", "requiredD", map(idName, d1.getAs(UUID.class, idName))), null);
        UUID cId = c.getAs(UUID.class, idName);

        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(cId, requiredDRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "nameD"), equalTo("D1"));

        // Reassign required to d2
        runtimeFixture.getDao().setReference(requiredDRef, cId, List.of(d2.getAs(UUID.class, idName)));
        nav = runtimeFixture.getDao().getNavigationResultAt(cId, requiredDRef);
        assertThat(nav.size(), equalTo(1));
        assertThat(nav.get(0).getAs(String.class, "nameD"), equalTo("D2"));

        // Create without required should fail
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferCType, map("nameC", "C2"), null));
    }

    // ── 3. Multi association: add, remove, delete ─────────────────────────────

    @Test
    public void testMultiAssociationRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildOneWayModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferEType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferE").orElseThrow();
        final EClass entityFDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityF").orElseThrow();
        final EReference itemsFRef = resolveRef(transferEType, "itemsF");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload f1 = runtimeFixture.getDao().create(entityFDto, map("nameF", "F1"), null);
        Payload f2 = runtimeFixture.getDao().create(entityFDto, map("nameF", "F2"), null);
        Payload f3 = runtimeFixture.getDao().create(entityFDto, map("nameF", "F3"), null);

        Payload e = runtimeFixture.getDao().create(transferEType, map("nameE", "E1"), null);
        UUID eId = e.getAs(UUID.class, idName);

        // Add all three
        runtimeFixture.getDao().addReferences(itemsFRef, eId, List.of(
                f1.getAs(UUID.class, idName), f2.getAs(UUID.class, idName), f3.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(eId, itemsFRef).size(), equalTo(3));

        // Remove one
        runtimeFixture.getDao().removeReferences(itemsFRef, eId, List.of(f2.getAs(UUID.class, idName)));
        List<Payload> nav = runtimeFixture.getDao().getNavigationResultAt(eId, itemsFRef);
        assertThat(nav.size(), equalTo(2));
        List<String> names = nav.stream().map(p -> p.getAs(String.class, "nameF")).collect(Collectors.toList());
        assertTrue(names.contains("F1"));
        assertTrue(names.contains("F3"));

        // Add another
        Payload f4 = runtimeFixture.getDao().create(entityFDto, map("nameF", "F4"), null);
        runtimeFixture.getDao().addReferences(itemsFRef, eId, List.of(f4.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(eId, itemsFRef).size(), equalTo(3));

        // Remove and verify final count
        runtimeFixture.getDao().removeReferences(itemsFRef, eId, List.of(f4.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(eId, itemsFRef).size(), equalTo(2));
    }

    // ── 4. Reassign optional single association ───────────────────────────────

    @Test
    public void testReassignOptionalSingleAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildOneWayModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferAType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferA").orElseThrow();
        final EClass entityBDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityB").orElseThrow();
        final EReference optionalBRef = resolveRef(transferAType, "optionalB");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload b1 = runtimeFixture.getDao().create(entityBDto, map("nameB", "B1"), null);
        Payload b2 = runtimeFixture.getDao().create(entityBDto, map("nameB", "B2"), null);

        // Create A with b1 set inline
        Payload a = runtimeFixture.getDao().create(transferAType,
                map("nameA", "A1", "optionalB", map(idName, b1.getAs(UUID.class, idName))), null);
        UUID aId = a.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getNavigationResultAt(aId, optionalBRef).get(0).getAs(String.class, "nameB"), equalTo("B1"));

        // Reassign to b2 — setReference replaces existing
        runtimeFixture.getDao().setReference(optionalBRef, aId, List.of(b2.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(aId, optionalBRef).get(0).getAs(String.class, "nameB"), equalTo("B2"));

        // Old b1 still exists
        assertTrue(runtimeFixture.getDao().getByIdentifier(entityBDto, b1.getAs(UUID.class, idName)).isPresent());
    }

    // ── 5. Reassign required single association ───────────────────────────────

    @Test
    public void testReassignRequiredSingleAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildOneWayModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferCType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferC").orElseThrow();
        final EClass entityDDto = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityD").orElseThrow();
        final EReference requiredDRef = resolveRef(transferCType, "requiredD");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload d1 = runtimeFixture.getDao().create(entityDDto, map("nameD", "D1"), null);
        Payload d2 = runtimeFixture.getDao().create(entityDDto, map("nameD", "D2"), null);

        Payload c = runtimeFixture.getDao().create(transferCType,
                map("nameC", "C1", "requiredD", map(idName, d1.getAs(UUID.class, idName))), null);
        UUID cId = c.getAs(UUID.class, idName);

        assertThat(runtimeFixture.getDao().getNavigationResultAt(cId, requiredDRef).get(0).getAs(String.class, "nameD"), equalTo("D1"));

        // Reassign required to d2
        runtimeFixture.getDao().setReference(requiredDRef, cId, List.of(d2.getAs(UUID.class, idName)));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(cId, requiredDRef).get(0).getAs(String.class, "nameD"), equalTo("D2"));

        // Old d1 still exists (association, not composition)
        assertTrue(runtimeFixture.getDao().getByIdentifier(entityDDto, d1.getAs(UUID.class, idName)).isPresent());
    }

    // ── 6. Two-way optional: create and verify both sides ─────────────────────

    @Test
    public void testTwoWayOptionalAssociationCreate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTwoWayOptionalModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass gType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferG").orElseThrow();
        final EClass hType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferH").orElseThrow();
        final EReference optionalHRef = resolveRef(gType, "optionalH");
        final EReference optionalGRef = resolveRef(hType, "optionalG");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload h1 = runtimeFixture.getDao().create(hType, map("nameH", "H1"), null);
        UUID h1Id = h1.getAs(UUID.class, idName);

        Payload g = runtimeFixture.getDao().create(gType, map("nameG", "G1"), null);
        UUID gId = g.getAs(UUID.class, idName);

        // Set G → H
        runtimeFixture.getDao().setReference(optionalHRef, gId, List.of(h1Id));

        // Verify G side
        List<Payload> gNav = runtimeFixture.getDao().getNavigationResultAt(gId, optionalHRef);
        assertThat(gNav.size(), equalTo(1));
        assertThat(gNav.get(0).getAs(String.class, "nameH"), equalTo("H1"));

        // Verify H side (reverse)
        List<Payload> hNav = runtimeFixture.getDao().getNavigationResultAt(h1Id, optionalGRef);
        assertThat(hNav.size(), equalTo(1));
        assertThat(hNav.get(0).getAs(String.class, "nameG"), equalTo("G1"));
    }

    // ── 7. Two-way optional: set/unset from both sides ────────────────────────

    @Test
    public void testTwoWayOptionalAssociationDaoOps(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTwoWayOptionalModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass gType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferG").orElseThrow();
        final EClass hType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferH").orElseThrow();
        final EReference optionalHRef = resolveRef(gType, "optionalH");
        final EReference optionalGRef = resolveRef(hType, "optionalG");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload h1 = runtimeFixture.getDao().create(hType, map("nameH", "H1"), null);
        Payload h2 = runtimeFixture.getDao().create(hType, map("nameH", "H2"), null);
        UUID h1Id = h1.getAs(UUID.class, idName);
        UUID h2Id = h2.getAs(UUID.class, idName);

        Payload g = runtimeFixture.getDao().create(gType, map("nameG", "G1"), null);
        UUID gId = g.getAs(UUID.class, idName);

        // Set from G side
        runtimeFixture.getDao().setReference(optionalHRef, gId, List.of(h1Id));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(gId, optionalHRef).size(), equalTo(1));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(h1Id, optionalGRef).size(), equalTo(1));

        // Unset from G side
        runtimeFixture.getDao().unsetReference(optionalHRef, gId);
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(gId, optionalHRef).isEmpty());
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(h1Id, optionalGRef).isEmpty());

        // Set from H side
        runtimeFixture.getDao().setReference(optionalGRef, h2Id, List.of(gId));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(gId, optionalHRef).size(), equalTo(1));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(h2Id, optionalGRef).size(), equalTo(1));

        // Unset from H side
        runtimeFixture.getDao().unsetReference(optionalGRef, h2Id);
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(gId, optionalHRef).isEmpty());
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(h2Id, optionalGRef).isEmpty());

        // Reassign: set to h1, then replace with h2
        runtimeFixture.getDao().setReference(optionalHRef, gId, List.of(h1Id));
        runtimeFixture.getDao().setReference(optionalHRef, gId, List.of(h2Id));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(gId, optionalHRef).get(0).getAs(String.class, "nameH"), equalTo("H2"));
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(h1Id, optionalGRef).isEmpty());
        assertThat(runtimeFixture.getDao().getNavigationResultAt(h2Id, optionalGRef).size(), equalTo(1));
    }

    // ── 8. Two-way required: create and verify ────────────────────────────────

    @Test
    public void testTwoWayRequiredAssociationCreate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTwoWayRequiredModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass iType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferI").orElseThrow();
        final EClass jType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferJ").orElseThrow();
        final EReference optionalJRef = resolveRef(iType, "optionalJ");
        final EReference requiredIRef = resolveRef(jType, "requiredI");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload i1 = runtimeFixture.getDao().create(iType, map("nameI", "I1"), null);
        UUID i1Id = i1.getAs(UUID.class, idName);

        // Create J with required I
        Payload j = runtimeFixture.getDao().create(jType,
                map("nameJ", "J1", "requiredI", map(idName, i1Id)), null);
        UUID jId = j.getAs(UUID.class, idName);

        // Verify J side
        List<Payload> jNav = runtimeFixture.getDao().getNavigationResultAt(jId, requiredIRef);
        assertThat(jNav.size(), equalTo(1));
        assertThat(jNav.get(0).getAs(String.class, "nameI"), equalTo("I1"));

        // Verify I side (reverse)
        List<Payload> iNav = runtimeFixture.getDao().getNavigationResultAt(i1Id, optionalJRef);
        assertThat(iNav.size(), equalTo(1));
        assertThat(iNav.get(0).getAs(String.class, "nameJ"), equalTo("J1"));

        // Create J without required should fail
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(jType, map("nameJ", "J2"), null));
    }

    // ── 9. Two-way required: dao operations and constraints ───────────────────

    @Test
    public void testTwoWayRequiredAssociationDaoOps(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTwoWayRequiredModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass iType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferI").orElseThrow();
        final EClass jType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferJ").orElseThrow();
        final EReference optionalJRef = resolveRef(iType, "optionalJ");
        final EReference requiredIRef = resolveRef(jType, "requiredI");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload i1 = runtimeFixture.getDao().create(iType, map("nameI", "I1"), null);
        Payload i2 = runtimeFixture.getDao().create(iType, map("nameI", "I2"), null);
        UUID i1Id = i1.getAs(UUID.class, idName);
        UUID i2Id = i2.getAs(UUID.class, idName);

        Payload j = runtimeFixture.getDao().create(jType,
                map("nameJ", "J1", "requiredI", map(idName, i1Id)), null);
        UUID jId = j.getAs(UUID.class, idName);

        // Reassign required to i2
        runtimeFixture.getDao().setReference(requiredIRef, jId, List.of(i2Id));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(jId, requiredIRef).get(0).getAs(String.class, "nameI"), equalTo("I2"));

        // i1 no longer has J
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(i1Id, optionalJRef).isEmpty());
        // i2 now has J
        assertThat(runtimeFixture.getDao().getNavigationResultAt(i2Id, optionalJRef).size(), equalTo(1));

        // Delete J, then I should be free
        runtimeFixture.getDao().delete(jType, jId);
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(i2Id, optionalJRef).isEmpty());
        // i2 still exists
        assertTrue(runtimeFixture.getDao().getByIdentifier(iType, i2Id).isPresent());
    }

    // ── 10. Two-way collection: create, add, remove, verify both sides ────────

    @Test
    public void testTwoWayCollectionAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(buildTwoWayCollectionModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass kType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferK").orElseThrow();
        final EClass lType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferL").orElseThrow();
        final EReference collLRef = resolveRef(kType, "collectionL");
        final EReference collKRef = resolveRef(lType, "collectionK");
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload k1 = runtimeFixture.getDao().create(kType, map("nameK", "K1"), null);
        Payload k2 = runtimeFixture.getDao().create(kType, map("nameK", "K2"), null);
        Payload l1 = runtimeFixture.getDao().create(lType, map("nameL", "L1"), null);
        Payload l2 = runtimeFixture.getDao().create(lType, map("nameL", "L2"), null);
        UUID k1Id = k1.getAs(UUID.class, idName);
        UUID k2Id = k2.getAs(UUID.class, idName);
        UUID l1Id = l1.getAs(UUID.class, idName);
        UUID l2Id = l2.getAs(UUID.class, idName);

        // K1 -> {L1, L2}
        runtimeFixture.getDao().addReferences(collLRef, k1Id, List.of(l1Id, l2Id));
        // K2 -> {L2}
        runtimeFixture.getDao().addReferences(collLRef, k2Id, List.of(l2Id));

        // Verify K side
        assertThat(runtimeFixture.getDao().getNavigationResultAt(k1Id, collLRef).size(), equalTo(2));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(k2Id, collLRef).size(), equalTo(1));

        // Verify L side (reverse)
        assertThat(runtimeFixture.getDao().getNavigationResultAt(l1Id, collKRef).size(), equalTo(1)); // L1 in K1
        assertThat(runtimeFixture.getDao().getNavigationResultAt(l2Id, collKRef).size(), equalTo(2)); // L2 in K1, K2

        // Remove L1 from K1
        runtimeFixture.getDao().removeReferences(collLRef, k1Id, List.of(l1Id));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(k1Id, collLRef).size(), equalTo(1));
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(l1Id, collKRef).isEmpty());

        // Add from L side: L1 -> K2
        runtimeFixture.getDao().addReferences(collKRef, l1Id, List.of(k2Id));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(l1Id, collKRef).size(), equalTo(1));
        assertThat(runtimeFixture.getDao().getNavigationResultAt(k2Id, collLRef).size(), equalTo(2)); // L1, L2

        // Remove from L side: L1 -> remove K2
        runtimeFixture.getDao().removeReferences(collKRef, l1Id, List.of(k2Id));
        assertTrue(runtimeFixture.getDao().getNavigationResultAt(l1Id, collKRef).isEmpty());
        assertThat(runtimeFixture.getDao().getNavigationResultAt(k2Id, collLRef).size(), equalTo(1)); // only L2
    }
}
