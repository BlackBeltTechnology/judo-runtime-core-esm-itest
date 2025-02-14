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
import hu.blackbelt.judo.meta.esm.structure.util.builder.EntityTypeBuilder;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MultipleInheritanceTest {

    public static final String MODEL_NAME = "M";

    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testMultipleInheritance(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        EntityType a = createEntity("A", stringType).build();
        EntityType b = createEntity("B", stringType, a).build();
        EntityType c = createEntity("C", stringType).build();
        EntityType d = createEntity("D", stringType, b, c).build();

        OneWayRelationMember multipleConA = newOneWayRelationMemberBuilder()
                .withName("multipleConA")
                .withTarget(c)
                .withMemberType(STORED)
                .withLower(0).withUpper(-1)
                .withRelationKind(COMPOSITION)
                .build();
        a.getRelations().add(multipleConA);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, a, b, c, d)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass dEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".D").orElseThrow();

        Payload result = runtimeFixture.getDao().create(dEClass, Payload.map(
                "nameA", "AD1",
                "nameB", "BD1",
                "nameC", "CD1",
                "nameD", "DD1"
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertEquals("AD1", result.getAs(String.class, "nameA"));
        assertEquals("BD1", result.getAs(String.class, "nameB"));
        assertEquals("CD1", result.getAs(String.class, "nameC"));
        assertEquals("DD1", result.getAs(String.class, "nameD"));

        Collection<Payload> multipleDonBPayload = result.getAsCollectionPayload("multipleConA");
        assertNotNull(multipleDonBPayload);
        assertTrue(multipleDonBPayload.isEmpty());

        Payload result2 = runtimeFixture.getDao().create(dEClass, Payload.map(
                "nameA", "AD2",
                "nameB", "BD2",
                "nameC", "CD2",
                "nameD", "DD2",
                "multipleConA", List.of(Payload.map("nameC", "CC1"),
                                        Payload.map("nameC", "CC2"))
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        assertEquals("AD2", result2.getAs(String.class, "nameA"));
        assertEquals("BD2", result2.getAs(String.class, "nameB"));
        assertEquals("CD2", result2.getAs(String.class, "nameC"));
        assertEquals("DD2", result2.getAs(String.class, "nameD"));

        Collection<Payload> multipleDonBPayload2 = result2.getAsCollectionPayload("multipleConA");
        assertNotNull(multipleDonBPayload2);
        assertEquals(2, multipleDonBPayload2.size());
        assertTrue(multipleDonBPayload2.stream().anyMatch(dd -> "CC1".equals(dd.getAs(String.class, "nameC"))));
        assertTrue(multipleDonBPayload2.stream().anyMatch(dd -> "CC2".equals(dd.getAs(String.class, "nameC"))));
    }

    private static DataMember createNameAttribute(String nameB, StringType stringType) {
        return newDataMemberBuilder()
                .withName(nameB)
                .withRequired(true)
                .withMemberType(STORED)
                .withDataType(stringType)
                .build();
    }

    private static EntityTypeBuilder createEntity(String name, StringType stringType, EntityType... supertypes) {
        EntityType newEntity = newEntityTypeBuilder()
                .withName(name)
                .withAttributes(createNameAttribute("name" + name, stringType))
                .withGeneralizations(Arrays.stream(supertypes).map(s -> newGeneralizationBuilder().withTarget(s).build()).collect(Collectors.toList()))
                .build();
        newEntity.setMappedEntity(newEntity);
        return EntityTypeBuilder.use(newEntity);
    }


}
