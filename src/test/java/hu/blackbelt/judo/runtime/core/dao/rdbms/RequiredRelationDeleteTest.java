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
        EntityType b = newEntityTypeBuilder().withName("B").build();
        b.setMappedEntity(b);

        EntityType a = newEntityTypeBuilder()
                .withName("A")
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("b")
                                .withTarget(b)
                                .withLower(1).withUpper(1)
                                .withMemberType(MemberType.STORED)
                                .withRelationKind(RelationKind.COMPOSITION)
                                .build()
                )
                .build();
        a.setMappedEntity(a);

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
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();

        Payload aPayload = dao.create(aEClass, Payload.map(
                "b", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().build());

        UUID aID = aPayload.getAs(idType, idName);
        UUID bID = aPayload.getAsPayload("b").getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, aID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, bID).isPresent());

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> dao.delete(bEClass, bID));
        MatcherAssert.assertThat(exception.getMessage(), CoreMatchers.startsWith("There is mandatory references which is not removable"));

        assertTrue(dao.getByIdentifier(aEClass, aID).isPresent());
        assertTrue(dao.getByIdentifier(bEClass, bID).isPresent());
    }

    @Test
    public void testAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        EntityType c = newEntityTypeBuilder().withName("C").build();
        c.setMappedEntity(c);

        EntityType a = newEntityTypeBuilder()
                .withName("A")
                .withRelations(
                        newOneWayRelationMemberBuilder()
                                .withName("c")
                                .withTarget(c)
                                .withLower(1).withUpper(1)
                                .withMemberType(MemberType.STORED)
                                .withRelationKind(RelationKind.ASSOCIATION)
                                .build()
                )
                .build();
        a.setMappedEntity(a);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(a, c)
                .build();

        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EReference cEReference = runtimeFixture.getAsmReferenceOf(aEClass, "c").orElseThrow();
        EClass cEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".C").orElseThrow();

        Payload aPayload = dao.create(aEClass, Payload.map(
                "c", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().build());

        UUID aID = aPayload.getAs(idType, idName);
        UUID cID = dao.getNavigationResultAt(aID, cEReference).get(0).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, aID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, cID).isPresent());

        IllegalStateException exception1 = assertThrows(IllegalStateException.class, () -> dao.delete(cEClass, cID));
        MatcherAssert.assertThat(exception1.getMessage(), CoreMatchers.startsWith("There is mandatory references which is not removable"));

        assertTrue(dao.getByIdentifier(aEClass, aID).isPresent());
        assertTrue(dao.getByIdentifier(cEClass, cID).isPresent());
    }

    @Test
    public void testBidirectionalAssociation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        EntityType d = newEntityTypeBuilder().withName("D").build();
        d.setMappedEntity(d);

        EntityType a = newEntityTypeBuilder().withName("A").build();
        a.setMappedEntity(a);

        TwoWayRelationMember toD = newTwoWayRelationMemberBuilder()
                .withName("d")
                .withTarget(d)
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

        toA.setPartner(toD);
        toD.setPartner(toA);

        a.getRelations().add(toD);
        d.getRelations().add(toA);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(a, d)
                .build();

        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EReference dEReference = runtimeFixture.getAsmReferenceOf(aEClass, "d").orElseThrow();
        EClass dEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".D").orElseThrow();

        Payload aPayload = dao.create(aEClass, Payload.map(
                "d", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().build());

        UUID aID = aPayload.getAs(idType, idName);
        UUID dID = dao.getNavigationResultAt(aID, dEReference).get(0).getAs(idType, idName);

        assertTrue(dao.getByIdentifier(aEClass, aID).isPresent());
        assertTrue(dao.getByIdentifier(dEClass, dID).isPresent());

        IllegalStateException exception2 = assertThrows(IllegalStateException.class, () -> dao.delete(dEClass, dID));
        MatcherAssert.assertThat(exception2.getMessage(), CoreMatchers.startsWith("There is mandatory references which is not removable"));

        assertTrue(dao.getByIdentifier(aEClass, aID).isPresent());
        assertTrue(dao.getByIdentifier(dEClass, dID).isPresent());
    }

}
