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

import hu.blackbelt.judo.dao.api.*;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.*;
import org.hamcrest.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.Class;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class RequiredRelationDeleteTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testComposition(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        EntityType target = newEntityTypeBuilder().withName("Target").build();
        target.setMappedEntity(target);

        EntityType source = newEntityTypeBuilder()
                .withName("Source")
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("t")
                                .withTarget(target)
                                .withLower(1).withUpper(1)
                                .withMemberType(MemberType.STORED)
                                .withRelationKind(RelationKind.COMPOSITION)
                                .build()
                )
                .build();
        source.setMappedEntity(source);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(source, target)
                .build();

        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass sourceEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Source").orElseThrow();
        EClass targetEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Target").orElseThrow();

        Payload aPayload = dao.create(sourceEClass, Payload.map(
                "t", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().build());

        UUID sourceID = aPayload.getAs(idType, idName);
        UUID targetID = aPayload.getAsPayload("t").getAs(idType, idName);

        assertTrue(dao.getByIdentifier(sourceEClass, sourceID).isPresent());
        assertTrue(dao.getByIdentifier(targetEClass, targetID).isPresent());

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> dao.delete(targetEClass, targetID));
        MatcherAssert.assertThat(exception.getMessage(), CoreMatchers.startsWith("There is mandatory references which is not removable"));

        assertTrue(dao.getByIdentifier(sourceEClass, sourceID).isPresent());
        assertTrue(dao.getByIdentifier(targetEClass, targetID).isPresent());
    }

    @Test
    public void testAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        EntityType target = newEntityTypeBuilder().withName("Target").build();
        target.setMappedEntity(target);

        EntityType source = newEntityTypeBuilder()
                .withName("Source")
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("t")
                                .withTarget(target)
                                .withLower(1).withUpper(1)
                                .withMemberType(MemberType.STORED)
                                .withRelationKind(RelationKind.ASSOCIATION)
                                .build()
                )
                .build();
        source.setMappedEntity(source);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(source, target)
                .build();

        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass sourceEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Source").orElseThrow();
        EReference tEReference = runtimeFixture.getAsmReferenceOf(sourceEClass, "t").orElseThrow();
        EClass targetEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Target").orElseThrow();

        Payload aPayload = dao.create(sourceEClass, Payload.map(
                "t", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().build());

        UUID sourceID = aPayload.getAs(idType, idName);
        UUID targetID = dao.getNavigationResultAt(sourceID, tEReference).get(0).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(sourceEClass, sourceID).isPresent());
        assertTrue(dao.getByIdentifier(targetEClass, targetID).isPresent());

        IllegalStateException exception1 = assertThrows(IllegalStateException.class, () -> dao.delete(targetEClass, targetID));
        MatcherAssert.assertThat(exception1.getMessage(), CoreMatchers.startsWith("There is mandatory references which is not removable"));

        assertTrue(dao.getByIdentifier(sourceEClass, sourceID).isPresent());
        assertTrue(dao.getByIdentifier(targetEClass, targetID).isPresent());
    }

    @Test
    public void testBidirectionalAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        EntityType b = newEntityTypeBuilder().withName("B").build();
        b.setMappedEntity(b);

        EntityType a = newEntityTypeBuilder().withName("A").build();
        a.setMappedEntity(a);

        TwoWayRelationMember toB = newTwoWayRelationMemberBuilder()
                .withName("b")
                .withTarget(b)
                .withLower(1).withUpper(1)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .build();
        TwoWayRelationMember toA = newTwoWayRelationMemberBuilder()
                .withName("a")
                .withTarget(a)
                .withLower(0).withUpper(1)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .build();

        toA.setPartner(toB);
        toB.setPartner(toA);

        a.getRelations().add(toB);
        b.getRelations().add(toA);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(a, b)
                .build();

        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EReference bEReference = runtimeFixture.getAsmReferenceOf(aEClass, "b").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();

        Payload aPayload = dao.create(aEClass, Payload.map(
                "b", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().build());

        UUID aID = aPayload.getAs(idType, idName);
        UUID bID = dao.getNavigationResultAt(aID, bEReference).get(0).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, aID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, bID).isPresent());

        IllegalStateException exception2 = assertThrows(IllegalStateException.class, () -> dao.delete(bEClass, bID));
        MatcherAssert.assertThat(exception2.getMessage(), CoreMatchers.startsWith("There is mandatory references which is not removable"));

        assertTrue(dao.getByIdentifier(aEClass, aID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, bID).isPresent());
    }

}
