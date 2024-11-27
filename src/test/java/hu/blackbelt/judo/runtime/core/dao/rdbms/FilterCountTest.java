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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.type.DateType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newDateTypeBuilder;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class FilterCountTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testRange(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass aEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".A").orElseThrow();

        DAO<UUID> dao = runtimeFixture.getDao();

        for (LocalDate date = LocalDate.of(2024, 11, 1);
             date.plusDays(6).isBefore(LocalDate.of(2024, 12, 1));
             date = date.plusDays(6)) {
            createAEntity(dao, aEClass, date, date.plusDays(1), date.plusDays(2), date.plusDays(3), date.plusDays(4), date.plusDays(5));
        }

        String allAs = assertDoesNotThrow(() -> dao.search(aEClass, DAO.QueryCustomizer.<UUID>builder().build()).toString());

        log.debug(allAs);

        long countAs = dao.count(aEClass, DAO.QueryCustomizer.<UUID>builder().build());
        assertEquals(4, countAs);

        String allAsWithFilter = assertDoesNotThrow(() -> dao.search(aEClass, DAO.QueryCustomizer.<UUID>builder()
                                                                                                 .filter("this.earliestDate < `2024-11-10`")
                                                                                                 .build()).toString());

        log.debug(allAsWithFilter);

        long countAsWithFilter = dao.count(aEClass, DAO.QueryCustomizer.<UUID>builder()
                                                                       .filter("this.earliestDate < `2024-11-10`")
                                                                       .build());
        assertEquals(2, countAsWithFilter);
    }

    protected Model getEsmModel() {
        final DateType dateType = newDateTypeBuilder().withName("Date").build();

        EntityType c = newEntityTypeBuilder()
                .withName("C")
                .withAttributes(newDataMemberBuilder()
                                        .withName("date")
                                        .withDataType(dateType)
                                        .withMemberType(MemberType.STORED)
                                        .build())
                .build();
        c.setMappedEntity(c);

        EntityType b = newEntityTypeBuilder()
                .withName("B")
                .withAttributes(newDataMemberBuilder()
                                        .withName("date")
                                        .withDataType(dateType)
                                        .withMemberType(MemberType.STORED)
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("actualDate")
                                        .withDataType(dateType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("self.c.date!isDefined() ? self.c.date : self.date")
                                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("c")
                                       .withTarget(c)
                                       .withLower(0).withUpper(1)
                                       .withMemberType(MemberType.STORED)
                                       .withRelationKind(RelationKind.COMPOSITION)
                                       .build())
                .build();
        b.setMappedEntity(b);

        EntityType a = newEntityTypeBuilder()
                .withName("A")
                .withAttributes(newDataMemberBuilder()
                                        .withName("earliestDate")
                                        .withDataType(dateType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("self.bs!min(b | b.actualDate)")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("latestDate")
                                        .withDataType(dateType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("self.bs!max(b | b.actualDate)")
                                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                                       .withName("bs")
                                       .withTarget(b)
                                       .withLower(0).withUpper(-1)
                                       .withMemberType(MemberType.STORED)
                                       .withRelationKind(RelationKind.COMPOSITION)
                                       .build())
                .build();
        a.setMappedEntity(a);

        return newModelBuilder()
                .withName(getModelName())
                .withElements(dateType, a, b, c)
                .build();
    }

    private static void createAEntity(DAO<UUID> dao, EClass aEClass, LocalDate date, LocalDate date1, LocalDate date2, LocalDate date3, LocalDate date4, LocalDate date5) {
        dao.create(aEClass, Payload.map(
                "bs", List.of(
                        Payload.map("date", date),
                        Payload.map("date", date1, "c", Payload.map("date", date2)),
                        Payload.map("date", date3),
                        Payload.map("date", date4, "c", Payload.map("date", date5))
                )
        ), DAO.QueryCustomizer.<UUID>builder().build());
    }

    protected String getModelName() {
        return MODEL_NAME;
    }

}
