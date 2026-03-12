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
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.lang.Class;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class AbstractEntityTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    /**
     * Tests that querying an abstract entity returns all concrete subtype instances.
     *
     * JSL model equivalent:
     *   entity O abstract {}
     *   entity P abstract extends O {}
     *   entity Q extends P {}
     *
     * Verifies: creating Q makes it visible via P and O queries (polymorphic getAllOf/getByIdentifier).
     */
    @Test
    public void testAbstractEntityQueryTest(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();

        // O is abstract
        EntityType entityO = newEntityTypeBuilder()
                .withName("O")
                .withAbstract_(true)
                .withAttributes(nameAttr)
                .build();
        entityO.setMappedEntity(entityO);

        // P is abstract, extends O
        EntityType entityP = newEntityTypeBuilder()
                .withName("P")
                .withAbstract_(true)
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityO).build())
                .build();
        entityP.setMappedEntity(entityP);

        // Q is concrete, extends P
        EntityType entityQ = newEntityTypeBuilder()
                .withName("Q")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityP).build())
                .build();
        entityQ.setMappedEntity(entityQ);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, entityO, entityP, entityQ)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass oEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".O").orElseThrow();
        EClass pEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".P").orElseThrow();
        EClass qEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Q").orElseThrow();

        // Create a Q instance (concrete subtype of P, which extends O)
        Payload q = dao.create(qEClass, Payload.map("name", "Q1"), null);
        Serializable qId = q.getAs(idType, idName);

        // Q is visible as P
        assertTrue(dao.getByIdentifier(pEClass, qId).isPresent());
        assertEquals("Q1", dao.getByIdentifier(pEClass, qId).orElseThrow().getAs(String.class, "name"));

        // Q is visible as O
        assertTrue(dao.getByIdentifier(oEClass, qId).isPresent());
        assertEquals("Q1", dao.getByIdentifier(oEClass, qId).orElseThrow().getAs(String.class, "name"));

        // getAllOf on abstract types returns concrete instances
        assertEquals(1, dao.getAllOf(qEClass).size());
        assertEquals(1, dao.getAllOf(pEClass).size());
        assertEquals(1, dao.getAllOf(oEClass).size());

        // Create another Q
        Payload q2 = dao.create(qEClass, Payload.map("name", "Q2"), null);

        assertEquals(2, dao.getAllOf(qEClass).size());
        assertEquals(2, dao.getAllOf(pEClass).size());
        assertEquals(2, dao.getAllOf(oEClass).size());

        // Delete via abstract type
        dao.delete(pEClass, qId);
        assertEquals(1, dao.getAllOf(qEClass).size());
        assertEquals(1, dao.getAllOf(pEClass).size());
        assertEquals(1, dao.getAllOf(oEClass).size());

        assertTrue(dao.getByIdentifier(qEClass, qId).isEmpty());
        assertTrue(dao.getByIdentifier(pEClass, qId).isEmpty());
        assertTrue(dao.getByIdentifier(oEClass, qId).isEmpty());
    }

    /**
     * Tests relation operations on abstract entities (K,M) with inherited concrete entities (L,N).
     *
     * JSL model equivalent:
     *   entity K abstract { relation M single; relation M singleRequired required; relation M[] multi; }
     *   entity M abstract { field String nameM; }
     *   entity N extends M {}
     *   entity L extends K {}
     */
    @Test
    public void testAbstractEntityRelationsOnAbstractEntityWithInheritedEntity(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // M is abstract with nameM attribute
        DataMember nameMAttr = newDataMemberBuilder().withName("nameM").withDataType(stringType).withMemberType(STORED).build();
        EntityType entityM = newEntityTypeBuilder()
                .withName("M")
                .withAbstract_(true)
                .withAttributes(nameMAttr)
                .build();
        entityM.setMappedEntity(entityM);

        // N extends M (concrete)
        EntityType entityN = newEntityTypeBuilder()
                .withName("N")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityM).build())
                .build();
        entityN.setMappedEntity(entityN);

        // K is abstract with relations to M
        OneWayRelationMember singleRel = newOneWayRelationMemberBuilder()
                .withName("relationMOnKSingle")
                .withTarget(entityM)
                .withLower(0).withUpper(1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();
        OneWayRelationMember singleRequiredRel = newOneWayRelationMemberBuilder()
                .withName("relationMOnKSingleRequired")
                .withTarget(entityM)
                .withLower(1).withUpper(1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();
        OneWayRelationMember multiRel = newOneWayRelationMemberBuilder()
                .withName("relationMOnKMulti")
                .withTarget(entityM)
                .withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();
        EntityType entityK = newEntityTypeBuilder()
                .withName("K")
                .withAbstract_(true)
                .withRelations(singleRel, singleRequiredRel, multiRel)
                .build();
        entityK.setMappedEntity(entityK);

        // L extends K (concrete)
        EntityType entityL = newEntityTypeBuilder()
                .withName("L")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityK).build())
                .build();
        entityL.setMappedEntity(entityL);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, entityM, entityN, entityK, entityL)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass mEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".M").orElseThrow();
        EClass nEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".N").orElseThrow();
        EClass kEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".K").orElseThrow();
        EClass lEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".L").orElseThrow();
        EReference singleRef = runtimeFixture.getAsmReferenceOf(kEClass, "relationMOnKSingle").orElseThrow();
        EReference singleRequiredRef = runtimeFixture.getAsmReferenceOf(kEClass, "relationMOnKSingleRequired").orElseThrow();
        EReference multiRef = runtimeFixture.getAsmReferenceOf(kEClass, "relationMOnKMulti").orElseThrow();

        // Create N instances (concrete subtype of M) for use as relation targets
        Payload nOptional = dao.create(nEClass, Payload.empty(), null);
        Serializable nOptionalId = nOptional.getAs(idType, idName);
        Payload nRequired = dao.create(nEClass, Payload.empty(), null);
        Serializable nRequiredId = nRequired.getAs(idType, idName);
        Payload nMulti1 = dao.create(nEClass, Payload.empty(), null);
        Serializable nMulti1Id = nMulti1.getAs(idType, idName);
        Payload nMulti2 = dao.create(nEClass, Payload.empty(), null);
        Serializable nMulti2Id = nMulti2.getAs(idType, idName);
        Payload nMulti3 = dao.create(nEClass, Payload.empty(), null);
        Serializable nMulti3Id = nMulti3.getAs(idType, idName);

        // Create L instance (concrete subtype of K) with relations to N (as M)
        Payload l = dao.create(lEClass, Payload.map(
                "relationMOnKSingle", Payload.map(idName, nOptionalId),
                "relationMOnKSingleRequired", Payload.map(idName, nRequiredId),
                "relationMOnKMulti", List.of(
                        Payload.map(idName, nMulti1Id),
                        Payload.map(idName, nMulti2Id),
                        Payload.map(idName, nMulti3Id))
        ), null);
        Serializable lId = l.getAs(idType, idName);

        // Verify L is accessible as K
        assertTrue(dao.getByIdentifier(kEClass, lId).isPresent());
        // All instances of N are also instances of M
        assertEquals(dao.getAllOf(mEClass).size(), dao.getAllOf(nEClass).size());

        // Update relation targets via M representation
        Serializable mOptionalId = nOptionalId; // N instance viewed as M
        dao.update(mEClass, Payload.map(idName, mOptionalId, "nameM", "mOptionalChanged"), null);
        dao.update(mEClass, Payload.map(idName, nRequiredId, "nameM", "mRequiredChanged"), null);
        dao.update(mEClass, Payload.map(idName, nMulti1Id, "nameM", "mMultiChanged"), null);
        dao.update(mEClass, Payload.map(idName, nMulti2Id, "nameM", "mMultiChanged"), null);
        dao.update(mEClass, Payload.map(idName, nMulti3Id, "nameM", "mMultiChanged"), null);

        // Verify updates via navigation from L (as K)
        List<Payload> singleResult = dao.getNavigationResultAt(lId, singleRef);
        assertEquals(1, singleResult.size());
        assertEquals("mOptionalChanged", singleResult.get(0).getAs(String.class, "nameM"));

        List<Payload> singleRequiredResult = dao.getNavigationResultAt(lId, singleRequiredRef);
        assertEquals(1, singleRequiredResult.size());
        assertEquals("mRequiredChanged", singleRequiredResult.get(0).getAs(String.class, "nameM"));

        List<Payload> multiResult = dao.getNavigationResultAt(lId, multiRef);
        assertEquals(3, multiResult.size());
        multiResult.forEach(m -> assertEquals("mMultiChanged", m.getAs(String.class, "nameM")));

        // Also verify via K representation
        Serializable kId = lId; // L viewed as K
        singleResult = dao.getNavigationResultAt(kId, singleRef);
        assertEquals(1, singleResult.size());
        assertEquals("mOptionalChanged", singleResult.get(0).getAs(String.class, "nameM"));

        // Delete optional single relation target
        dao.delete(mEClass, mOptionalId);
        assertTrue(dao.getByIdentifier(mEClass, mOptionalId).isEmpty());
        singleResult = dao.getNavigationResultAt(lId, singleRef);
        assertTrue(singleResult.isEmpty());

        // Delete one from multi relation
        dao.delete(mEClass, nMulti1Id);
        assertTrue(dao.getByIdentifier(mEClass, nMulti1Id).isEmpty());
        multiResult = dao.getNavigationResultAt(lId, multiRef);
        assertEquals(2, multiResult.size());

        // Add new N to multi relation
        Payload nNew = dao.create(nEClass, Payload.empty(), null);
        Serializable nNewId = nNew.getAs(idType, idName);
        dao.addReferences(multiRef, lId, Collections.singleton(nNewId));
        multiResult = dao.getNavigationResultAt(lId, multiRef);
        assertEquals(3, multiResult.size());

        // Remove from multi relation
        dao.removeReferences(multiRef, lId, Collections.singleton(multiResult.get(0).getAs(idType, idName)));
        multiResult = dao.getNavigationResultAt(lId, multiRef);
        assertEquals(2, multiResult.size());

        // Set new optional single relation
        Payload nForSet = dao.create(nEClass, Payload.map("nameM", "SetNewElement"), null);
        Serializable nForSetId = nForSet.getAs(idType, idName);
        dao.setReference(singleRef, lId, Collections.singleton(nForSetId));
        singleResult = dao.getNavigationResultAt(lId, singleRef);
        assertEquals(1, singleResult.size());
        assertEquals("SetNewElement", singleResult.get(0).getAs(String.class, "nameM"));

        // Unset optional single relation
        dao.unsetReference(singleRef, lId);
        singleResult = dao.getNavigationResultAt(lId, singleRef);
        assertTrue(singleResult.isEmpty());
    }

    /**
     * Tests inherited abstract entity relations on a concrete (non-abstract) entity.
     *
     * JSL model equivalent:
     *   entity H { relation I single; relation I singleRequired required; relation I[] multi; }
     *   entity I abstract { field String nameI; }
     *   entity J extends I {}
     */
    @Test
    public void testAbstractInheritedEntityRelationsOnANotAbstractEntity(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // I is abstract with nameI attribute
        DataMember nameIAttr = newDataMemberBuilder().withName("nameI").withDataType(stringType).withMemberType(STORED).build();
        EntityType entityI = newEntityTypeBuilder()
                .withName("I")
                .withAbstract_(true)
                .withAttributes(nameIAttr)
                .build();
        entityI.setMappedEntity(entityI);

        // J extends I (concrete)
        EntityType entityJ = newEntityTypeBuilder()
                .withName("J")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityI).build())
                .build();
        entityJ.setMappedEntity(entityJ);

        // H is concrete with relations to abstract I
        OneWayRelationMember singleRel = newOneWayRelationMemberBuilder()
                .withName("relationIOnHSingle")
                .withTarget(entityI)
                .withLower(0).withUpper(1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();
        OneWayRelationMember singleRequiredRel = newOneWayRelationMemberBuilder()
                .withName("relationIOnHSingleRequired")
                .withTarget(entityI)
                .withLower(1).withUpper(1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();
        OneWayRelationMember multiRel = newOneWayRelationMemberBuilder()
                .withName("relationIOnHMulti")
                .withTarget(entityI)
                .withLower(0).withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();
        EntityType entityH = newEntityTypeBuilder()
                .withName("H")
                .withRelations(singleRel, singleRequiredRel, multiRel)
                .build();
        entityH.setMappedEntity(entityH);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, entityI, entityJ, entityH)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass iEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".I").orElseThrow();
        EClass jEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".J").orElseThrow();
        EClass hEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".H").orElseThrow();
        EReference singleRef = runtimeFixture.getAsmReferenceOf(hEClass, "relationIOnHSingle").orElseThrow();
        EReference singleRequiredRef = runtimeFixture.getAsmReferenceOf(hEClass, "relationIOnHSingleRequired").orElseThrow();
        EReference multiRef = runtimeFixture.getAsmReferenceOf(hEClass, "relationIOnHMulti").orElseThrow();

        // Create J instances (concrete subtype of I)
        Payload jOptional = dao.create(jEClass, Payload.empty(), null);
        Serializable jOptionalId = jOptional.getAs(idType, idName);
        Payload jRequired = dao.create(jEClass, Payload.empty(), null);
        Serializable jRequiredId = jRequired.getAs(idType, idName);
        Payload jMulti1 = dao.create(jEClass, Payload.empty(), null);
        Payload jMulti2 = dao.create(jEClass, Payload.empty(), null);
        Payload jMulti3 = dao.create(jEClass, Payload.empty(), null);

        // Create H with relations to J instances (viewed as I)
        Payload h = dao.create(hEClass, Payload.map(
                "relationIOnHSingle", Payload.map(idName, jOptionalId),
                "relationIOnHSingleRequired", Payload.map(idName, jRequiredId),
                "relationIOnHMulti", List.of(
                        Payload.map(idName, jMulti1.getAs(idType, idName)),
                        Payload.map(idName, jMulti2.getAs(idType, idName)),
                        Payload.map(idName, jMulti3.getAs(idType, idName)))
        ), null);
        Serializable hId = h.getAs(idType, idName);

        // All J instances are also I instances
        assertEquals(dao.getAllOf(iEClass).size(), dao.getAllOf(jEClass).size());

        // Update via I representation
        dao.update(iEClass, Payload.map(idName, jOptionalId, "nameI", "iOptionalChanged"), null);
        dao.update(iEClass, Payload.map(idName, jRequiredId, "nameI", "iRequiredChanged"), null);
        dao.update(iEClass, Payload.map(idName, jMulti1.getAs(idType, idName), "nameI", "iMultiChanged"), null);
        dao.update(iEClass, Payload.map(idName, jMulti2.getAs(idType, idName), "nameI", "iMultiChanged"), null);
        dao.update(iEClass, Payload.map(idName, jMulti3.getAs(idType, idName), "nameI", "iMultiChanged"), null);

        // Verify updates
        List<Payload> singleResult = dao.getNavigationResultAt(hId, singleRef);
        assertEquals(1, singleResult.size());
        assertEquals("iOptionalChanged", singleResult.get(0).getAs(String.class, "nameI"));

        List<Payload> singleRequiredResult = dao.getNavigationResultAt(hId, singleRequiredRef);
        assertEquals(1, singleRequiredResult.size());
        assertEquals("iRequiredChanged", singleRequiredResult.get(0).getAs(String.class, "nameI"));

        List<Payload> multiResult = dao.getNavigationResultAt(hId, multiRef);
        assertEquals(3, multiResult.size());
        multiResult.forEach(i -> assertEquals("iMultiChanged", i.getAs(String.class, "nameI")));

        // Delete optional single relation target
        Serializable deleteSingleId = singleResult.get(0).getAs(idType, idName);
        dao.delete(iEClass, deleteSingleId);
        assertTrue(dao.getByIdentifier(iEClass, deleteSingleId).isEmpty());
        assertTrue(dao.getByIdentifier(jEClass, deleteSingleId).isEmpty());
        assertEquals(dao.getAllOf(iEClass).size(), dao.getAllOf(jEClass).size());

        // Trying to delete required single relation target should fail
        Serializable deleteRequiredId = singleRequiredResult.get(0).getAs(idType, idName);
        IllegalStateException thrown = assertThrows(
                IllegalStateException.class,
                () -> dao.delete(iEClass, deleteRequiredId)
        );
        assertTrue(thrown.getMessage().contains("There are mandatory references that cannot be removed"));

        // Delete one from multi
        Serializable deleteMultiId = multiResult.get(0).getAs(idType, idName);
        dao.delete(iEClass, deleteMultiId);
        assertTrue(dao.getByIdentifier(iEClass, deleteMultiId).isEmpty());
        multiResult = dao.getNavigationResultAt(hId, multiRef);
        assertEquals(2, multiResult.size());

        // Add to multi
        Payload jNew = dao.create(jEClass, Payload.empty(), null);
        dao.addReferences(multiRef, hId, Collections.singleton(jNew.getAs(idType, idName)));
        multiResult = dao.getNavigationResultAt(hId, multiRef);
        assertEquals(3, multiResult.size());

        // Remove from multi
        dao.removeReferences(multiRef, hId, Collections.singleton(multiResult.get(0).getAs(idType, idName)));
        multiResult = dao.getNavigationResultAt(hId, multiRef);
        assertEquals(2, multiResult.size());

        // Remove all from multi
        dao.removeReferences(multiRef, hId, List.of(
                multiResult.get(0).getAs(idType, idName),
                multiResult.get(1).getAs(idType, idName)));
        multiResult = dao.getNavigationResultAt(hId, multiRef);
        assertEquals(0, multiResult.size());

        // Set new optional single
        Payload jForSet = dao.create(jEClass, Payload.map("nameI", "SetNewElement"), null);
        dao.setReference(singleRef, hId, Collections.singleton(jForSet.getAs(idType, idName)));
        singleResult = dao.getNavigationResultAt(hId, singleRef);
        assertEquals(1, singleResult.size());
        assertEquals("SetNewElement", singleResult.get(0).getAs(String.class, "nameI"));

        // All J still equal all I
        assertEquals(dao.getAllOf(iEClass).size(), dao.getAllOf(jEClass).size());

        // Unset optional single
        dao.unsetReference(singleRef, hId);
        singleResult = dao.getNavigationResultAt(hId, singleRef);
        assertTrue(singleResult.isEmpty());
        assertEquals(dao.getAllOf(iEClass).size(), dao.getAllOf(jEClass).size());
    }

    /**
     * Tests that a concrete entity inherits attributes from an abstract entity,
     * and CRUD operations work correctly via abstract type representation.
     *
     * JSL model equivalent:
     *   entity B abstract { field String nameB; }
     *   entity C extends B {}
     */
    @Test
    public void testInheritanceFromAnAbstractEntity(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // B is abstract with nameB
        DataMember nameBAttr = newDataMemberBuilder().withName("nameB").withDataType(stringType).withMemberType(STORED).build();
        EntityType entityB = newEntityTypeBuilder()
                .withName("B")
                .withAbstract_(true)
                .withAttributes(nameBAttr)
                .build();
        entityB.setMappedEntity(entityB);

        // C extends B (concrete)
        EntityType entityC = newEntityTypeBuilder()
                .withName("C")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityB).build())
                .build();
        entityC.setMappedEntity(entityC);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, entityB, entityC)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();
        EClass cEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".C").orElseThrow();

        // Create C instance
        Payload c = dao.create(cEClass, Payload.empty(), null);
        Serializable cId = c.getAs(idType, idName);
        assertTrue(dao.getByIdentifier(cEClass, cId).isPresent());

        // Get as B representation
        Payload b = dao.getByIdentifier(bEClass, cId).orElseThrow();

        // Update via B representation
        dao.update(bEClass, Payload.map(idName, cId, "nameB", "NameChanged"), null);

        // Verify update visible via C
        c = dao.getByIdentifier(cEClass, cId).orElseThrow();
        assertEquals("NameChanged", c.getAs(String.class, "nameB"));

        // Delete via B representation
        dao.delete(bEClass, cId);
        assertTrue(dao.getByIdentifier(bEClass, cId).isEmpty());
        assertTrue(dao.getByIdentifier(cEClass, cId).isEmpty());
    }

    /**
     * Tests that creating an instance of an abstract entity throws an exception.
     */
    @Test
    public void testAbstractEntityInstanceThrowError(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        // A is abstract with no attributes
        EntityType entityA = newEntityTypeBuilder()
                .withName("A")
                .withAbstract_(true)
                .build();
        entityA.setMappedEntity(entityA);

        // B is abstract with nameB
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        DataMember nameBAttr = newDataMemberBuilder().withName("nameB").withDataType(stringType).withMemberType(STORED).build();
        EntityType entityB = newEntityTypeBuilder()
                .withName("B")
                .withAbstract_(true)
                .withAttributes(nameBAttr)
                .build();
        entityB.setMappedEntity(entityB);

        // C extends B (concrete, to ensure model is valid)
        EntityType entityC = newEntityTypeBuilder()
                .withName("C")
                .withGeneralizations(newGeneralizationBuilder().withTarget(entityB).build())
                .build();
        entityC.setMappedEntity(entityC);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, entityA, entityB, entityC)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO dao = runtimeFixture.getDao();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();

        // Creating an abstract entity should throw
        String aExceptionMessage = "Abstract types cannot be explicitly instantiated: A";
        IllegalStateException aException = assertThrows(IllegalStateException.class,
                () -> dao.create(aEClass, Payload.empty(), null));
        assertEquals(aExceptionMessage, aException.getMessage());

        String bExceptionMessage = "Abstract types cannot be explicitly instantiated: B";
        IllegalStateException bException = assertThrows(IllegalStateException.class,
                () -> dao.create(bEClass, Payload.empty(), null));
        assertEquals(bExceptionMessage, bException.getMessage());
    }
}
