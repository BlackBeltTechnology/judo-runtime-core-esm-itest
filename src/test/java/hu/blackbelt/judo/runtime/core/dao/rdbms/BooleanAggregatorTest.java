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
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newBooleanTypeBuilder;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class BooleanAggregatorTest {

    private EClass boolerEClass;
    private EClass testerEClass;
    private JudoRuntimeFixture fixture;

    @AfterEach
    void purgeDatabase(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    void testBooleanAggregators(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        /*

        |--------------------------------------------|
        | T || 3 | 2 | 2 | 1 | 1 | 1 | 0 | 0 | 0 | 0 |
        | F || 0 | 1 | 0 | 2 | 1 | 0 | 3 | 2 | 1 | 0 |
        | U || 0 | 0 | 1 | 0 | 1 | 2 | 0 | 1 | 2 | 3 |
        |--------------------------------------------|

        |------------------------------------------------------|
        | A | B | C || anyTrue | allTrue | anyFalse | allFalse |
        | - | - | - ||    F    |    T    |    F     |    T     |
        | U | - | - ||    F    |    F    |    F     |    F     |
        | T | - | - ||    T    |    T    |    F     |    F     |
        | F | - | - ||    F    |    F    |    T     |    T     |
        | T | T | T ||    T    |    T    |    F     |    F     |
        | T | T | F ||    T    |    F    |    T     |    F     |
        | T | T | U ||    T    |    F    |    F     |    F     |
        | T | F | F ||    T    |    F    |    T     |    F     |
        | T | F | U ||    T    |    F    |    T     |    F     |
        | T | U | U ||    T    |    F    |    F     |    F     |
        | F | F | F ||    F    |    F    |    T     |    T     |
        | F | F | U ||    F    |    F    |    T     |    F     |
        | F | U | U ||    F    |    F    |    T     |    F     |
        | U | U | U ||    F    |    F    |    F     |    F     |
        |------------------------------------------------------|

        */

        BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        EntityType booler = newEntityTypeBuilder()
                .withName("Booler")
                .withAttributes(newDataMemberBuilder()
                                        .withName("b")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.STORED)
                                        .build())
                .build();
        booler.setMappedEntity(booler);

        TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withAttributes(newDataMemberBuilder()
                                        .withName("anyTrue")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("M::Booler!anyTrue(b | b.b)")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("allTrue")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("M::Booler!allTrue(b | b.b)")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("anyFalse")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("M::Booler!anyFalse(b | b.b)")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("allFalse")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("M::Booler!allFalse(b | b.b)")
                                        .build())
                .build();

        Model model = newModelBuilder()
                .withName("M")
                .withElements(booleanType, booler, tester)
                .build();

        fixture = runtimeFixture;
        fixture.init(model, datasourceFixture);
        assertTrue(fixture.isInitialized());

        boolerEClass = fixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.Booler").orElseThrow();
        testerEClass = fixture.getAsmUtils().getClassByFQName("M.Tester").orElseThrow();

        // | - | - | - ||    F    |    T    |    F     |    T     |
        assertBoolers(false, true, false, true);

        // | U | - | - ||    F    |    F    |    F     |    F     |
        Serializable a = createBooler(null);
        assertBoolers(false, false, false, false);

        // | T | - | - ||    T    |    T    |    F     |    F     |
        a = updateBooler(a, true);
        assertBoolers(true, true, false, false);

        // | F | - | - ||    F    |    F    |    T     |    T     |
        a = updateBooler(a, false);
        assertBoolers(false, false, true, true);

        // | T | T | T ||    T    |    T    |    F     |    F     |
        a = updateBooler(a, true);
        Serializable b = createBooler(true);
        Serializable c = createBooler(true);
        assertBoolers(true, true, false, false);

        // | T | T | F ||    T    |    F    |    T     |    F     |
        c = updateBooler(c, false);
        assertBoolers(true, false, true, false);

        // | T | T | U ||    T    |    F    |    F     |    F     |
        c = updateBooler(c, null);
        assertBoolers(true, false, false, false);

        // | T | F | F ||    T    |    F    |    T     |    F     |
        b = updateBooler(b, false);
        c = updateBooler(c, false);
        assertBoolers(true, false, true, false);

        // | T | F | U ||    T    |    F    |    T     |    F     |
        c = updateBooler(c, null);
        assertBoolers(true, false, true, false);

        // | T | U | U ||    T    |    F    |    F     |    F     |
        b = updateBooler(b, null);
        assertBoolers(true, false, false, false);

        // | F | F | F ||    F    |    F    |    T     |    T     |
        a = updateBooler(a, false);
        b = updateBooler(b, false);
        c = updateBooler(c, false);
        assertBoolers(false, false, true, true);

        // | F | F | U ||    F    |    F    |    T     |    F     |
        c = updateBooler(c, null);
        assertBoolers(false, false, true, false);

        // | F | U | U ||    F    |    F    |    T     |    F     |
        b = updateBooler(b, null);
        assertBoolers(false, false, true, false);

        // | U | U | U ||    F    |    F    |    F     |    F     |
        a = updateBooler(a, null);
        assertBoolers(false, false, false, false);
    }

    private void assertBoolers(Boolean anyTrue, Boolean allTrue, Boolean anyFalse, Boolean allFalse) {
        Payload result = fixture.getDao().getStaticFeatures(testerEClass);
        assertNotNull(result);
        Boolean anyTrueGot = result.getAs(Boolean.class, "anyTrue");
        assertEquals(anyTrue, anyTrueGot, String.format("anyTrue should be %s, but is %s", anyTrue, anyTrueGot));
        Boolean allTrueGot = result.getAs(Boolean.class, "allTrue");
        assertEquals(allTrue, allTrueGot, String.format("allTrue should be %s, but is %s", allTrue, allTrueGot));
        Boolean anyFalseGot = result.getAs(Boolean.class, "anyFalse");
        assertEquals(anyFalse, anyFalseGot, String.format("anyFalse should be %s, but is %s", anyFalse, anyFalseGot));
        Boolean allFalseGot = result.getAs(Boolean.class, "allFalse");
        assertEquals(allFalse, allFalseGot, String.format("allFalse should be %s, but is %s", allFalse, allFalseGot));
    }

    private Serializable createBooler(Boolean b) {
        return fixture.getDao().create(boolerEClass, Payload.map("b", b), DAO.QueryCustomizer.builder().build())
                      .getAs(fixture.getIdProvider().getType(), fixture.getIdProvider().getName());
    }

    private Serializable updateBooler(Serializable boolerId, Boolean b) {
        return fixture.getDao().update(boolerEClass, Payload.map(
                              fixture.getIdProvider().getName(), boolerId,
                              "b", b
                      ), DAO.QueryCustomizer.builder().build())
                      .getAs(fixture.getIdProvider().getType(), fixture.getIdProvider().getName());
    }

}
