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

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dao.api.PayloadValidator;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class TransferPrecisionTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private void initModel(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture,
                           NumericType integerType, NumericType scaledType,
                           DataMember integerAttr, DataMember scaledAttr,
                           EntityType entity, TransferObjectType transfer) {
        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, scaledType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @Test
    public void testPrecisionValidatorFailsWithPrecisionOverflow(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("PrecEntity").withAttributes(integerAttr, scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("PrecTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(integerAttr).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scaledAttr).build()
                )
                .build();

        initModel(runtimeFixture, datasourceFixture, integerType, scaledType, integerAttr, scaledAttr, entity, transfer);

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PrecTransfer").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        ValidationException thrown = assertThrows(
                ValidationException.class,
                () -> validator.validatePayload(transferType, map("integerAttr", 1234567890), ctx, true));

        assertThat(thrown.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("PRECISION_VALIDATION_FAILED")),
                hasProperty("location", equalTo("integerAttr")))
        ));
    }

    @Test
    public void testScaleValidatorFailsWithScaleOverflow(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("ScaleEntity").withAttributes(integerAttr, scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("ScaleTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(integerAttr).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scaledAttr).build()
                )
                .build();

        initModel(runtimeFixture, datasourceFixture, integerType, scaledType, integerAttr, scaledAttr, entity, transfer);

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ScaleTransfer").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        ValidationException thrown = assertThrows(
                ValidationException.class,
                () -> validator.validatePayload(transferType, map("scaledAttr", 123456.123), ctx, true));

        assertThat(thrown.getValidationResults(), containsInAnyOrder(allOf(
                hasProperty("code", equalTo("SCALE_VALIDATION_FAILED")),
                hasProperty("location", equalTo("scaledAttr")))
        ));
    }

    @Test
    public void testValidatePrecisionAndScaleOverflow(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("BothEntity").withAttributes(integerAttr, scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("BothTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(integerAttr).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scaledAttr).build()
                )
                .build();

        initModel(runtimeFixture, datasourceFixture, integerType, scaledType, integerAttr, scaledAttr, entity, transfer);

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".BothTransfer").orElseThrow();
        final PayloadValidator validator = runtimeFixture.getPayloadValidator();
        final Map<String, Object> ctx = new TreeMap<>();
        ctx.put("location", "");
        ctx.put("validateForCreateOrUpdate", true);

        ValidationException thrown = assertThrows(
                ValidationException.class,
                () -> validator.validatePayload(transferType, map("scaledAttr", 1234567.123), ctx, true));

        assertThat(thrown.getValidationResults(), containsInAnyOrder(
                allOf(
                        hasProperty("code", equalTo("SCALE_VALIDATION_FAILED")),
                        hasProperty("location", equalTo("scaledAttr"))),
                allOf(
                        hasProperty("code", equalTo("PRECISION_VALIDATION_FAILED")),
                        hasProperty("location", equalTo("scaledAttr")))
        ));
    }

    @Test
    public void testScaleValidatorPassesForValueWithoutScale(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember integerAttr = newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(STORED).build();
        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("PassEntity").withAttributes(integerAttr, scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("PassTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("integerAttr").withDataType(integerType).withMemberType(MAPPED).withBinding(integerAttr).build(),
                        newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MAPPED).withBinding(scaledAttr).build()
                )
                .build();

        initModel(runtimeFixture, datasourceFixture, integerType, scaledType, integerAttr, scaledAttr, entity, transfer);

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PassTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        final Payload created = runtimeFixture.getDao().create(transferType, map("scaledAttr", 123456789.0), null);
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType,
                created.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(Double.class, "scaledAttr"), equalTo(123456789.0));
    }
}
