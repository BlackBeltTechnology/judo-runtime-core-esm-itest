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
import hu.blackbelt.judo.meta.esm.type.BooleanType;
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
public class MappedTransferContainsTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testContainsOnMappedTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Entity B
        final DataMember bName = newDataMemberBuilder().withName("bName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityB = newEntityTypeBuilder().withName("B").withAttributes(bName).build();
        entityB.setMapping(newMappingBuilder().withTarget(entityB).build());

        // Entity A with single and multi B references + contains-derived booleans
        final DataMember aName = newDataMemberBuilder().withName("aName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember singleB = newOneWayRelationMemberBuilder()
                .withName("singleB")
                .withTarget(entityB)
                .withLower(0).withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final OneWayRelationMember multiB = newOneWayRelationMemberBuilder()
                .withName("multiB")
                .withTarget(entityB)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final EntityType entityA = newEntityTypeBuilder()
                .withName("A")
                .withAttributes(aName)
                .withRelations(singleB, multiB)
                .withAttributes(
                        newDataMemberBuilder().withName("containsSingleB").withDataType(booleanType).withMemberType(DERIVED)
                                .withGetterExpression("self.multiB!contains(self.singleB)").build()
                )
                .build();
        entityA.setMapping(newMappingBuilder().withTarget(entityA).build());

        // Transfer for A with mapped contains check
        final TransferObjectType transferA = newTransferObjectTypeBuilder()
                .withName("TransferA")
                .withMappedEntity(entityA)
                .withAttributes(
                        newDataMemberBuilder().withName("aName").withDataType(stringType).withMemberType(MAPPED).withBinding(aName).build(),
                        newDataMemberBuilder().withName("containsSingleB").withDataType(booleanType).withMemberType(DERIVED)
                                .withGetterExpression("self.multiB!contains(self.singleB)").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("singleB").withTarget(entityB)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(singleB).withRelationKind(ASSOCIATION).build(),
                        newOneWayRelationMemberBuilder().withName("multiB").withTarget(entityB)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(multiB).withRelationKind(ASSOCIATION).build()
                )
                .build();

        // Transfer for B
        final TransferObjectType transferB = newTransferObjectTypeBuilder()
                .withName("TransferB")
                .withMappedEntity(entityB)
                .withAttributes(
                        newDataMemberBuilder().withName("bName").withDataType(stringType).withMemberType(MAPPED).withBinding(bName).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, booleanType, entityA, entityB, transferA, transferB)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityBDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".B").orElseThrow();
        final EClass transferAType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferA").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create B instances
        final Payload b1 = runtimeFixture.getDao().create(entityBDtoType, map("bName", "B1"), null);
        final Payload b2 = runtimeFixture.getDao().create(entityBDtoType, map("bName", "B2"), null);

        // Create A without any B references
        final Payload a1 = runtimeFixture.getDao().create(transferAType, map("aName", "A1"), null);
        final UUID a1Id = a1.getAs(UUID.class, idName);

        // Verify containsSingleB is false (no singleB set, multiB empty)
        final Payload a1Read = runtimeFixture.getDao().getByIdentifier(transferAType, a1Id).orElseThrow();
        // When singleB is null, contains should return false
        assertThat(a1Read.getAs(Boolean.class, "containsSingleB"), equalTo(false));

        // Set singleB to b1 and multiB to [b1, b2]
        final EReference singleBRef = transferAType.getEAllReferences().stream()
                .filter(r -> "singleB".equals(r.getName())).findFirst().orElseThrow();
        final EReference multiBRef = transferAType.getEAllReferences().stream()
                .filter(r -> "multiB".equals(r.getName())).findFirst().orElseThrow();

        runtimeFixture.getDao().setReference(singleBRef, a1Id, Collections.singletonList(b1.getAs(UUID.class, idName)));
        runtimeFixture.getDao().addReferences(multiBRef, a1Id, List.of(b1.getAs(UUID.class, idName), b2.getAs(UUID.class, idName)));

        // Now containsSingleB should be true (b1 is in [b1, b2])
        final Payload a1Updated = runtimeFixture.getDao().getByIdentifier(transferAType, a1Id).orElseThrow();
        assertThat(a1Updated.getAs(Boolean.class, "containsSingleB"), equalTo(true));
    }
}
