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
import hu.blackbelt.judo.meta.esm.type.EnumerationType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class EnumTypeTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(final JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private EnumerationType buildColorType() {
        return newEnumerationTypeBuilder().withName("Color")
                .withMembers(
                        newEnumerationMemberBuilder().withName("RED").withOrdinal(0).build(),
                        newEnumerationMemberBuilder().withName("GREEN").withOrdinal(1).build(),
                        newEnumerationMemberBuilder().withName("BLUE").withOrdinal(2).build())
                .build();
    }

    @Test
    public void testEnumPersistenceRoundTrip(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final EnumerationType colorType = buildColorType();

        final DataMember color = newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ColorEntity").withAttributes(color).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ColorTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(MAPPED).withBinding(color).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, colorType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ColorTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create with RED (ordinal 0)
        Payload created = runtimeFixture.getDao().create(transferType, Payload.map("color", 0), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(Integer.class, "color"), equalTo(0));

        // Create with GREEN (ordinal 1)
        Payload created1 = runtimeFixture.getDao().create(transferType, Payload.map("color", 1), null);
        Payload read1 = runtimeFixture.getDao().getByIdentifier(transferType, created1.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read1.getAs(Integer.class, "color"), equalTo(1));

        // Create with BLUE (ordinal 2)
        Payload created2 = runtimeFixture.getDao().create(transferType, Payload.map("color", 2), null);
        Payload read2 = runtimeFixture.getDao().getByIdentifier(transferType, created2.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read2.getAs(Integer.class, "color"), equalTo(2));
    }

    @Test
    public void testEnumFilterEquality(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final EnumerationType colorType = buildColorType();

        final DataMember color = newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ColorEntity").withAttributes(color).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ColorTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(MAPPED).withBinding(color).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, colorType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ColorTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, Payload.map("color", 0), null); // RED
        runtimeFixture.getDao().create(transferType, Payload.map("color", 1), null); // GREEN
        runtimeFixture.getDao().create(transferType, Payload.map("color", 2), null); // BLUE

        // Filter by equality
        List<Payload> reds = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder().filter("this.color == " + MODEL_NAME + "::Color#RED").build());
        assertThat(reds, hasSize(1));
        assertThat(reds.get(0).getAs(Integer.class, "color"), equalTo(0));

        // Filter by inequality
        List<Payload> notRed = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder().filter("this.color != " + MODEL_NAME + "::Color#RED").build());
        assertThat(notRed, hasSize(2));
    }

    @Test
    public void testEnumOrdering(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final EnumerationType colorType = buildColorType();

        final DataMember color = newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ColorEntity").withAttributes(color).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ColorTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(MAPPED).withBinding(color).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, colorType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ColorTransfer").orElseThrow();

        runtimeFixture.getDao().create(transferType, Payload.map("color", 2), null); // BLUE
        runtimeFixture.getDao().create(transferType, Payload.map("color", 0), null); // RED
        runtimeFixture.getDao().create(transferType, Payload.map("color", 1), null); // GREEN

        final EAttribute colorAttribute = transferType.getEAllAttributes().stream()
                .filter(a -> "color".equals(a.getName())).findAny().orElseThrow();

        List<Payload> ordered = runtimeFixture.getDao().search(transferType,
                DAO.QueryCustomizer.builder().orderBy(DAO.OrderBy.builder()
                        .attribute(colorAttribute)
                        .descending(false)
                        .build()).build());
        assertThat(ordered, hasSize(3));
        assertThat(ordered.get(0).getAs(Integer.class, "color"), equalTo(0)); // RED
        assertThat(ordered.get(1).getAs(Integer.class, "color"), equalTo(1)); // GREEN
        assertThat(ordered.get(2).getAs(Integer.class, "color"), equalTo(2)); // BLUE
    }

    @Test
    public void testEnumDefaultValue(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final EnumerationType colorType = buildColorType();

        final DataMember color = newDataMemberBuilder()
                .withName("color").withDataType(colorType).withMemberType(STORED)
                .withDefaultExpression(MODEL_NAME + "::Color#GREEN")
                .build();
        final EntityType entity = newEntityTypeBuilder().withName("ColorEntity").withAttributes(color).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ColorTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(MAPPED).withBinding(color).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, colorType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ColorTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create without specifying color — should get GREEN (ordinal 1) as default
        Payload created = runtimeFixture.getDao().create(transferType, Payload.map(), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(Integer.class, "color"), equalTo(1));
    }

    @Test
    public void testEnumAsString(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final EnumerationType colorType = buildColorType();

        final DataMember color = newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("ColorEntity").withAttributes(color).build();
        entity.setMapping(newMappingBuilder().withTarget(entity).build());

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ColorTransfer").withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("color").withDataType(colorType).withMemberType(MAPPED).withBinding(color).build(),
                        newDataMemberBuilder().withName("colorAsString").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.color!asString()").build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, colorType, entity, transfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ColorTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        Payload created = runtimeFixture.getDao().create(transferType, Payload.map("color", 0), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(transferType, created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "colorAsString"), equalTo("RED"));

        Payload created1 = runtimeFixture.getDao().create(transferType, Payload.map("color", 2), null);
        Payload read1 = runtimeFixture.getDao().getByIdentifier(transferType, created1.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read1.getAs(String.class, "colorAsString"), equalTo("BLUE"));
    }
}
