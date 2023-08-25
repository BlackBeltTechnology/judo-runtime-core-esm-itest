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
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import org.eclipse.emf.ecore.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.Class;
import java.util.*;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class CompositionManipulationTest {

    public static final String MODEL_NAME = "demo";

    public static final String DTO_PACKAGE = MODEL_NAME + "." + "_default_transferobjecttypes";
    public static final String TESTER_NAME = "Tester";
    public static final String TESTER_FQNAME = DTO_PACKAGE + ".entities." + TESTER_NAME;
    private Class<UUID> idType;
    private String idName;

    @Test
    void test(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        EntityType b = newEntityTypeBuilder()
                .withName("B")
                .withAttributes(newDataMemberBuilder()
                                        .withName("name")
                                        .withRequired(true)
                                        .withDataType(stringType)
                                        .withMemberType(MemberType.STORED)
                                        .build())
                .build();
        b.setMappedEntity(b);

        EntityType a = newEntityTypeBuilder()
                .withName("A")
                .withAttributes(newDataMemberBuilder()
                                        .withName("name")
                                        .withRequired(true)
                                        .withDataType(stringType)
                                        .withMemberType(MemberType.STORED)
                                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("bs")
                                       .withTarget(b)
                                       .withCreateable(true)
                                       .withUpdateable(true)
                                       .withDeleteable(true)
                                       .withLower(0).withUpper(-1)
                                       .withMemberType(MemberType.STORED)
                                       .withRelationKind(RelationKind.COMPOSITION)
                                       .build())
                .build();
        a.setMappedEntity(a);

        Model model = NamespaceBuilders.newModelBuilder()
                                       .withName(MODEL_NAME)
                                       .withElements(stringType, a, b)
                                       .build();

        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        Assertions.assertTrue(runtimeFixture.isInitialized());

        DAO<UUID> dao = runtimeFixture.getDao();
        idType = runtimeFixture.getIdProvider().getType();
        idName = runtimeFixture.getIdProvider().getName();

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EReference bsEReference = runtimeFixture.getAsmReferenceOf(aEClass, "bs").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();

        Payload a1 = dao.create(aEClass, map(
                "name", "a1",
                "bs", List.of(map("name", "b1"))
        ), null);

        /*

            {
                "entityType": "A",
                "name": "a1",
                "bs": [
                    {
                        "entityType": "B",
                        "name": "b1"
                    }
                ]
            }

         */

        Payload a1Updated = dao.update(aEClass, map(
                idName, getIdOf(a1),
                "name", "a1_updated",
                "bs", List.of(map(
                        idName, getIdOf(a1.getAsCollectionPayload("bs").stream().findAny().orElseThrow()),
                        "name", "b1_updated"
                ))
        ), null);

        /*

            {
                "entityType": "A",
                "name": "a1_updated",
                "bs": [
                    {
                        "entityType": "B",
                        "name": "b1_updated"
                    }
                ]
            }

         */

        Payload a1Updated1 = dao.update(aEClass, map(
                idName, getIdOf(a1Updated),
                "bs", List.of(map(idName, getIdOf(a1Updated.getAsCollectionPayload("bs").stream().findAny().orElseThrow())),
                              map("name", "b2"))
        ), null);

        /*

            {
                "entityType": "A",
                "name": "a1_updated",
                "bs": [
                    {
                        "entityType": "B",
                        "name": "b1_updated"
                    },
                    {
                        "entityType": "B",
                        "name": "b2"
                    }
                ]
            }

         */

        Payload a1Updated2 = dao.update(aEClass, map(
                idName, getIdOf(a1Updated1),
                "bs", List.of(map(idName, getIdOf(a1Updated1.getAsCollectionPayload("bs").stream().filter(_b -> _b.get("name").equals("b1_updated")).findAny().orElseThrow()),
                                  "name", "b1_updated1"),
                              map(idName, getIdOf(a1Updated1.getAsCollectionPayload("bs").stream().filter(_b -> _b.get("name").equals("b2")).findAny().orElseThrow()),
                                  "name", "b2_updated"))
        ), null);

        /*

            {
                "entityType": "A",
                "name": "a1_updated",
                "bs": [
                    {
                        "entityType": "B",
                        "name": "b1_updated1"
                    },
                    {
                        "entityType": "B",
                        "name": "b2_updated"
                    }
                ]
            }

         */

        Payload a1Updated3 = dao.update(aEClass, map(
                idName, getIdOf(a1Updated2),
                "bs", List.of(map(idName, getIdOf(a1Updated2.getAsCollectionPayload("bs").stream().filter(_b -> _b.get("name").equals("b2_updated")).findAny().orElseThrow())))
        ), null);

    }

    private UUID getIdOf(Payload a1) {
        return a1.getAs(idType, idName);
    }

}
