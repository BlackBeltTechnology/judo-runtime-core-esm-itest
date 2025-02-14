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
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class AbstractInstantiationTest {

    public static final String MODEL_NAME = "demo";

    public static final String DTO_PACKAGE = MODEL_NAME + "." + "_default_transferobjecttypes";

    @AfterEach
    void purgeDatabase(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    void testInstantiation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        EntityType b = newEntityTypeBuilder()
                .withName("B")
                .withAbstract_(true)
                .build();
        b.setMappedEntity(b);

        EntityType c = newEntityTypeBuilder()
                .withName("C")
                .withGeneralizations(newGeneralizationBuilder().withTarget(b).build())
                .build();
        c.setMappedEntity(c);

        EntityType a = newEntityTypeBuilder()
                .withName("A")
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("b")
                                       .withTarget(b)
                                       .withLower(1).withUpper(1)
                                       .withRelationKind(RelationKind.COMPOSITION) // If turned on, this relation will cause validator to fail
                                       .withMemberType(MemberType.STORED)
                                       .build())
                .build();
        a.setMappedEntity(a);

        Model model = NamespaceBuilders.newModelBuilder()
                                       .withName(MODEL_NAME)
                                       .withElements(a, b, c)
                                       .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();
        EClass bEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".B").orElseThrow();

        String exceptionMessage = "Abstract types cannot be explicitly instantiated: " + b.getName();

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().create(aEClass, Payload.map("b", Payload.empty()), DAO.QueryCustomizer.<java.io.Serializable>builder().build()));
        assertEquals(exceptionMessage, exception.getMessage());

        IllegalStateException exception1 = assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().create(bEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build()));
        assertEquals(exceptionMessage, exception1.getMessage());
    }

}
