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
import hu.blackbelt.judo.dao.api.PayloadValidator;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.hamcrest.CoreMatchers;
import org.hamcrest.MatcherAssert;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.util.TreeMap;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class ValidationErrorTest {

    public static final String MODEL_NAME = "TypeValidatorModel";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testMissingRequiredAttributeOnCreate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EntityType entity = newEntityTypeBuilder().withName("RequiredEntity")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .withRequired(true)
                        .build())
                .build();
        entity.setMappedEntity(entity);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".RequiredEntity").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final java.util.Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        // Validate payload with missing required attribute
        ValidationException thrown = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map(), ctx, true));

        assertThat(thrown.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("MISSING_REQUIRED_ATTRIBUTE")),
                hasProperty("location", equalTo("name")))));
    }

    @Test
    public void testRequiredAttributeSetToNull(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EntityType entity = newEntityTypeBuilder().withName("RequiredEntity")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .withRequired(true)
                        .build())
                .build();
        entity.setMappedEntity(entity);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".RequiredEntity").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final java.util.Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        // Validate payload with null required attribute
        ValidationException thrown = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map("name", null), ctx, true));

        assertThat(thrown.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("MISSING_REQUIRED_ATTRIBUTE")),
                hasProperty("location", equalTo("name")))));
    }

    @Test
    public void testStringExceedingMaxLength(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(10).build();

        final EntityType entity = newEntityTypeBuilder().withName("ShortStringEntity")
                .withAttributes(newDataMemberBuilder()
                        .withName("shortName")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        entity.setMappedEntity(entity);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ShortStringEntity").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final java.util.Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        // String exceeding maxLength of 10
        ValidationException thrown = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map("shortName", "This is way too long"), ctx, true));

        assertThat(thrown.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("MAX_LENGTH_VALIDATION_FAILED")),
                hasProperty("location", equalTo("shortName")))));
    }

    @Test
    public void testDecimalExceedingScale(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final EntityType entity = newEntityTypeBuilder().withName("ScaledEntity")
                .withAttributes(newDataMemberBuilder()
                        .withName("amount")
                        .withDataType(scaledType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        entity.setMappedEntity(entity);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(scaledType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ScaledEntity").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final java.util.Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        // Decimal with 3 fractional digits but scale is 2
        ValidationException thrown = assertThrows(ValidationException.class,
                () -> validator.validatePayload(entityType, Payload.map("amount", 1.111), ctx, true));

        assertThat(thrown.getValidationResults(), hasItem(allOf(
                hasProperty("code", equalTo("SCALE_VALIDATION_FAILED")),
                hasProperty("location", equalTo("amount")))));
    }

    @Test
    public void testDeleteEntityReferencedByRequiredRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final EntityType target = newEntityTypeBuilder().withName("Target").build();
        target.setMappedEntity(target);

        final EntityType source = newEntityTypeBuilder()
                .withName("Source")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("t")
                        .withTarget(target)
                        .withLower(1).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.COMPOSITION)
                        .build())
                .build();
        source.setMappedEntity(source);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(source, target).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final DAO dao = runtimeFixture.getDao();
        final String idName = runtimeFixture.getIdProvider().getName();
        final java.lang.Class<? extends Serializable> idType = runtimeFixture.getIdProvider().getType();

        final EClass sourceEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Source").orElseThrow();
        final EClass targetEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Target").orElseThrow();

        final Payload created = dao.create(sourceEClass, Payload.map("t", Payload.empty()), DAO.QueryCustomizer.builder().build());
        final Serializable targetId = created.getAsPayload("t").getAs(idType, idName);

        // Deleting the target should fail because it's required by source
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> dao.delete(targetEClass, targetId));
        MatcherAssert.assertThat(ex.getMessage(), CoreMatchers.startsWith("There are mandatory references that cannot be removed"));

        // Both should still exist
        assertTrue(dao.getByIdentifier(targetEClass, targetId).isPresent());
    }
}
