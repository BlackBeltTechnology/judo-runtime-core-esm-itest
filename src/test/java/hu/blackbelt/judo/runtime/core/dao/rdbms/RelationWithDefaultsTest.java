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
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class RelationWithDefaultsTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private static Serializable getId(JudoRuntimeFixture runtimeFixture, Payload payload) {
        return payload.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
    }

    @Test
    public void testDefaultValuesOnEntity(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final DataMember name = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED)
                .withDefaultExpression("'Unknown'").build();
        final DataMember priority = newDataMemberBuilder().withName("priority").withDataType(integerType).withMemberType(STORED)
                .withDefaultExpression("0").build();
        final DataMember description = newDataMemberBuilder().withName("description").withDataType(stringType).withMemberType(STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TaskEntity").withAttributes(name, priority, description).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("TaskTransfer")
                .withMappedEntity(entity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(name).build(),
                        newDataMemberBuilder().withName("priority").withDataType(integerType).withMemberType(MAPPED).withBinding(priority).build(),
                        newDataMemberBuilder().withName("description").withDataType(stringType).withMemberType(MAPPED).withBinding(description).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entity, transfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TaskTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Get defaults — should contain default values
        final Payload defaults = runtimeFixture.getDao().getDefaultsOf(transferType);
        assertThat(defaults.getAs(String.class, "name"), equalTo("Unknown"));
        assertThat(defaults.getAs(Integer.class, "priority"), equalTo(0));

        // Create with only description — defaults should be applied
        final Payload created = runtimeFixture.getDao().create(transferType, map("description", "A task"), null);
        final Payload read = runtimeFixture.getDao().getByIdentifier(transferType,
                created.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(String.class, "name"), equalTo("Unknown"));
        assertThat(read.getAs(Integer.class, "priority"), equalTo(0));
        assertThat(read.getAs(String.class, "description"), equalTo("A task"));
    }

    // =========================================================================
    // Helper: build the shared model for transfer-level relation default tests
    // =========================================================================

    private record TransferRelationModel(
            StringType stringType,
            NumericType integerType,
            EntityType itemEntity,
            TransferObjectType itemTransfer,
            EntityType collectorOptEntity,
            EntityType collectorReqEntity,
            EntityType collectorOptDefaultEntity,
            EntityType collectorOptDefaultExtendedEntity,
            EntityType collectorReqDefaultEntity,
            EntityType collectorReqDefaultExtendedEntity,
            OneWayRelationMember optEntityRel,
            OneWayRelationMember reqEntityRel,
            OneWayRelationMember optDefaultEntityRel,
            OneWayRelationMember reqDefaultEntityRel,
            Model model
    ) {}

    private TransferRelationModel buildTransferRelationModel(TransferObjectType... transfers) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Item entity
        final DataMember itemName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember itemNumber = newDataMemberBuilder().withName("number").withDataType(integerType).withMemberType(STORED).build();
        final EntityType itemEntity = newEntityTypeBuilder().withName("Item").withAttributes(itemName, itemNumber).build();
        useEntityType(itemEntity).withMapping(newMappingBuilder().withTarget(itemEntity).build()).build();

        // Item transfer
        final TransferObjectType itemTransfer = newTransferObjectTypeBuilder()
                .withName("ItemTransfer")
                .withMappedEntity(itemEntity)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(itemName).build(),
                        newDataMemberBuilder().withName("number").withDataType(integerType).withMemberType(MAPPED).withBinding(itemNumber).build()
                )
                .build();

        // Entity: optional relation (no default)
        final OneWayRelationMember optEntityRel = newOneWayRelationMemberBuilder()
                .withName("optItem").withTarget(itemEntity).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.AGGREGATION).build();
        final EntityType collectorOptEntity = newEntityTypeBuilder().withName("CollectorOpt").withRelations(optEntityRel).build();
        useEntityType(collectorOptEntity).withMapping(newMappingBuilder().withTarget(collectorOptEntity).build()).build();

        // Entity: required relation (no default)
        final OneWayRelationMember reqEntityRel = newOneWayRelationMemberBuilder()
                .withName("reqItem").withTarget(itemEntity).withLower(1).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.AGGREGATION).build();
        final EntityType collectorReqEntity = newEntityTypeBuilder().withName("CollectorReq").withRelations(reqEntityRel).build();
        useEntityType(collectorReqEntity).withMapping(newMappingBuilder().withTarget(collectorReqEntity).build()).build();

        // Entity: optional relation with default
        final OneWayRelationMember optDefaultEntityRel = newOneWayRelationMemberBuilder()
                .withName("optItem").withTarget(itemEntity).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.AGGREGATION)
                .withDefaultExpression("M::Item!filter(i | i.number < 4)!any()").build();
        final EntityType collectorOptDefaultEntity = newEntityTypeBuilder().withName("CollectorOptDefault").withRelations(optDefaultEntityRel).build();
        useEntityType(collectorOptDefaultEntity).withMapping(newMappingBuilder().withTarget(collectorOptDefaultEntity).build()).build();

        // Extended entity inheriting optional-default
        final EntityType collectorOptDefaultExtendedEntity = newEntityTypeBuilder()
                .withName("CollectorOptDefaultExtended")
                .withGeneralizations(newGeneralizationBuilder().withTarget(collectorOptDefaultEntity).build()).build();
        useEntityType(collectorOptDefaultExtendedEntity).withMapping(newMappingBuilder().withTarget(collectorOptDefaultExtendedEntity).build()).build();

        // Entity: required relation with default
        final OneWayRelationMember reqDefaultEntityRel = newOneWayRelationMemberBuilder()
                .withName("reqItem").withTarget(itemEntity).withLower(1).withUpper(1)
                .withMemberType(STORED).withRelationKind(RelationKind.AGGREGATION)
                .withDefaultExpression("M::Item!filter(i | i.number < 4)!any()").build();
        final EntityType collectorReqDefaultEntity = newEntityTypeBuilder().withName("CollectorReqDefault").withRelations(reqDefaultEntityRel).build();
        useEntityType(collectorReqDefaultEntity).withMapping(newMappingBuilder().withTarget(collectorReqDefaultEntity).build()).build();

        // Extended entity inheriting required-default
        final EntityType collectorReqDefaultExtendedEntity = newEntityTypeBuilder()
                .withName("CollectorReqDefaultExtended")
                .withGeneralizations(newGeneralizationBuilder().withTarget(collectorReqDefaultEntity).build()).build();
        useEntityType(collectorReqDefaultExtendedEntity).withMapping(newMappingBuilder().withTarget(collectorReqDefaultExtendedEntity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, itemEntity, itemTransfer,
                        collectorOptEntity, collectorReqEntity,
                        collectorOptDefaultEntity, collectorOptDefaultExtendedEntity,
                        collectorReqDefaultEntity, collectorReqDefaultExtendedEntity)
                .build();
        for (TransferObjectType t : transfers) {
            model.getElements().add(t);
        }

        return new TransferRelationModel(stringType, integerType, itemEntity, itemTransfer,
                collectorOptEntity, collectorReqEntity,
                collectorOptDefaultEntity, collectorOptDefaultExtendedEntity,
                collectorReqDefaultEntity, collectorReqDefaultExtendedEntity,
                optEntityRel, reqEntityRel, optDefaultEntityRel, reqDefaultEntityRel, model);
    }

    // =========================================================================
    // Transfer-level tests: optional entity relation (no entity default)
    // =========================================================================

    // opt entity - opt transfer (no defaults anywhere)
    @Test
    public void testSingleOptionalRelationOptionalTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptOptT")
                .withMappedEntity(m.collectorOptEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptOptT").orElseThrow();

        // Create without setting relation — should be empty
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector.getAsPayload("optItem"));
    }

    // opt entity - opt transfer with default
    @Test
    public void testSingleOptionalRelationOptionalDefaultTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptOptDefT")
                .withMappedEntity(m.collectorOptEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression("M::Item!filter(i | i.number < 4)!any()").build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptOptDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Default exists — create item with number < 4, then create collector without relation
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("optItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("optItem")),
                equalTo(getId(runtimeFixture, item)));

        // Default undefined (delete item) — relation should be empty
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        final Payload collector2 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector2.getAsPayload("optItem"));

        // No matching default (item number >= 4) — relation should be empty
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        final Payload collector3 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector3.getAsPayload("optItem"));
    }

    // opt entity - req transfer (no defaults)
    @Test
    public void testSingleOptionalRelationRequiredTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptReqT")
                .withMappedEntity(m.collectorOptEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optEntityRel())
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptReqT").orElseThrow();

        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        // Required relation not provided — should throw
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));
    }

    // opt entity - req transfer with default
    @Test
    public void testSingleOptionalRelationRequiredDefaultTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptReqDefT")
                .withMappedEntity(m.collectorOptEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression("M::Item!filter(i | i.number < 4)!any()").build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptReqDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Default exists — should succeed
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("reqItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("reqItem")),
                equalTo(getId(runtimeFixture, item)));

        // Default undefined — should throw required validation error
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));

        // No matching default — should throw required validation error
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));
    }

    // =========================================================================
    // Transfer-level tests: required entity relation (no entity default)
    // =========================================================================

    // req entity - opt transfer
    @Test
    public void testSingleRequiredRelationOptionalTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqOptT")
                .withMappedEntity(m.collectorReqEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqOptT").orElseThrow();

        // ESM does not enforce entity-level required through optional transfer — create succeeds
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector.getAsPayload("optItem"));
    }

    // req entity - opt transfer with default
    @Test
    public void testSingleRequiredRelationOptionalDefaultTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqOptDefT")
                .withMappedEntity(m.collectorReqEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression("M::Item!filter(i | i.number < 4)!any()").build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqOptDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Default exists — entity required relation satisfied by default
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("optItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("optItem")),
                equalTo(getId(runtimeFixture, item)));

        // Default undefined — ESM does not enforce entity-level required through optional transfer
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        final Payload collector2 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector2.getAsPayload("optItem"));

        // No matching default — ESM does not enforce entity-level required through optional transfer
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        final Payload collector3 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector3.getAsPayload("optItem"));
    }

    // req entity - req transfer (no defaults)
    @Test
    public void testSingleRequiredRelationRequiredTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqReqT")
                .withMappedEntity(m.collectorReqEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqReqT").orElseThrow();

        // Required relation not provided — should throw
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));
    }

    // req entity - req transfer with default
    @Test
    public void testSingleRequiredRelationRequiredDefaultTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqReqDefT")
                .withMappedEntity(m.collectorReqEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression("M::Item!filter(i | i.number < 4)!any()").build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqReqDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Default exists
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("reqItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("reqItem")),
                equalTo(getId(runtimeFixture, item)));

        // Default undefined
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));

        // No matching default
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));
    }

    // =========================================================================
    // Transfer-level tests: optional-default entity relation
    // =========================================================================

    // opt-default entity - opt transfer
    @Test
    public void testSingleOptionalDefaultRelationOptionalTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptDefOptT")
                .withMappedEntity(m.collectorOptDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptDefOptT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Entity default exists — relation populated from entity default
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("optItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("optItem")),
                equalTo(getId(runtimeFixture, item)));

        // Entity default undefined — optional so null
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        final Payload collector2 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector2.getAsPayload("optItem"));

        // No matching entity default — optional so null
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        final Payload collector3 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector3.getAsPayload("optItem"));
    }

    // opt-default entity - opt transfer with transfer default (overrides entity default)
    @Test
    public void testSingleOptionalDefaultRelationOptionalDefaultTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptDefOptDefT")
                .withMappedEntity(m.collectorOptDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression("M::Item!filter(i | i.name == 'A1')!any()").build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptDefOptDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Transfer default matches — should use transfer default
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A1", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("optItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("optItem")),
                equalTo(getId(runtimeFixture, item)));

        // Transfer default undefined — optional so null
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        final Payload collector2 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector2.getAsPayload("optItem"));

        // Entity default matches but transfer default doesn't — uses transfer default (null)
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector3 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector3.getAsPayload("optItem"));
    }

    // opt-default entity - req transfer (no transfer default)
    @Test
    public void testSingleOptionalDefaultRelationRequiredTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptDefReqT")
                .withMappedEntity(m.collectorOptDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptDefReqT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Entity default exists — satisfies required transfer relation
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("reqItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("reqItem")),
                equalTo(getId(runtimeFixture, item)));

        // Entity default undefined — required violation
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));

        // No matching entity default — required violation
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));
    }

    // opt-default entity - req transfer with transfer default
    @Test
    public void testSingleOptionalDefaultRelationRequiredDefaultTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptDefReqDefT")
                .withMappedEntity(m.collectorOptDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression("M::Item!filter(i | i.name == 'A1')!any()").build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptDefReqDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Transfer default exists
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A1", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("reqItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("reqItem")),
                equalTo(getId(runtimeFixture, item)));

        // Transfer default undefined — required violation
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));
    }

    // =========================================================================
    // Transfer-level tests: required-default entity relation
    // =========================================================================

    // req-default entity - opt transfer
    @Test
    public void testSingleRequiredDefaultRelationOptionalTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqDefOptT")
                .withMappedEntity(m.collectorReqDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqDefOptT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Entity default exists — relation populated
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("optItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("optItem")),
                equalTo(getId(runtimeFixture, item)));

        // Entity default undefined — ESM does not enforce entity-level required through optional transfer
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        final Payload collector2 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector2.getAsPayload("optItem"));

        // No matching entity default — ESM does not enforce entity-level required through optional transfer
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        final Payload collector3 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector3.getAsPayload("optItem"));
    }

    // req-default entity - opt transfer with transfer default
    @Test
    public void testSingleRequiredDefaultRelationOptionalDefaultTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqDefOptDefT")
                .withMappedEntity(m.collectorReqDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression("M::Item!filter(i | i.name == 'A1')!any()").build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqDefOptDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Transfer default exists
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A1", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("optItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("optItem")),
                equalTo(getId(runtimeFixture, item)));

        // Transfer default undefined — ESM does not enforce entity-level required through optional transfer
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        final Payload collector2 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector2.getAsPayload("optItem"));
    }

    // req-default entity - req transfer (no transfer default)
    @Test
    public void testSingleRequiredDefaultRelationRequiredTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqDefReqT")
                .withMappedEntity(m.collectorReqDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqDefReqT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Entity default exists — satisfies both entity and transfer required
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("reqItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("reqItem")),
                equalTo(getId(runtimeFixture, item)));

        // Entity default undefined — required violation
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));

        // No matching entity default — required violation
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));
    }

    // req-default entity - req transfer with transfer default
    @Test
    public void testSingleRequiredDefaultRelationRequiredDefaultTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqDefReqDefT")
                .withMappedEntity(m.collectorReqDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withDefaultExpression("M::Item!filter(i | i.name == 'A1')!any()").build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqDefReqDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Transfer default exists
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A1", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("reqItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("reqItem")),
                equalTo(getId(runtimeFixture, item)));

        // Transfer default undefined — required violation
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));
    }

    // =========================================================================
    // Entity-level tests: default relation on entity
    // =========================================================================

    // Entity with optional default relation
    @Test
    public void testSingleOptionalDefaultRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        // Transfer that maps the entity (uses entity default, no transfer override)
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptDefT")
                .withMappedEntity(m.collectorOptDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Default element exists (number < 4) — relation populated
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("optItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("optItem")),
                equalTo(getId(runtimeFixture, item)));

        // Default element undefined — relation empty
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        final Payload collector2 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector2.getAsPayload("optItem"));

        // No matching default — relation empty
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        final Payload collector3 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector3.getAsPayload("optItem"));

        // Explicit value provided — overrides default
        final Payload collector4 = runtimeFixture.getDao().create(transferType,
                map("optItem", map("name", "A1", "number", 11)), null);
        assertNotNull(collector4.getAsPayload("optItem"));
        assertThat(collector4.getAsPayload("optItem").getAs(String.class, "name"), equalTo("A1"));
    }

    // Entity with required default relation
    @Test
    public void testSingleRequiredDefaultRelation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqDefT")
                .withMappedEntity(m.collectorReqDefaultEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqDefT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Default exists — required satisfied
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("reqItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("reqItem")),
                equalTo(getId(runtimeFixture, item)));

        // Default undefined — required violation
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));

        // No matching default — required violation
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));

        // Explicit value provided — succeeds
        final Payload collector2 = runtimeFixture.getDao().create(transferType,
                map("reqItem", map("name", "A1", "number", 11)), null);
        assertNotNull(collector2.getAsPayload("reqItem"));
        assertThat(collector2.getAsPayload("reqItem").getAs(String.class, "name"), equalTo("A1"));
    }

    // Inherited entity with optional default relation
    @Test
    public void testSingleOptionalDefaultRelationInherited(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorOptDefExtT")
                .withMappedEntity(m.collectorOptDefaultExtendedEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("optItem").withTarget(m.itemTransfer()).withLower(0).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.optDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorOptDefExtT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Inherited entity default exists — relation populated
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("optItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("optItem")),
                equalTo(getId(runtimeFixture, item)));

        // Inherited entity default undefined — relation empty
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        final Payload collector2 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector2.getAsPayload("optItem"));

        // No matching inherited default — relation empty
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        final Payload collector3 = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNull(collector3.getAsPayload("optItem"));
    }

    // Inherited entity with required default relation
    @Test
    public void testSingleRequiredDefaultRelationInherited(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final TransferRelationModel m = buildTransferRelationModel();
        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("CollectorReqDefExtT")
                .withMappedEntity(m.collectorReqDefaultExtendedEntity())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("reqItem").withTarget(m.itemTransfer()).withLower(1).withUpper(1)
                        .withMemberType(MAPPED).withBinding(m.reqDefaultEntityRel()).withCreateable(true)
                        .withRelationKind(RelationKind.AGGREGATION).build())
                .build();
        m.model().getElements().add(transfer);
        runtimeFixture.init(m.model(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass itemTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ItemTransfer").orElseThrow();
        final EClass transferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CollectorReqDefExtT").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Inherited entity default exists — required satisfied
        final Payload item = runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 1), null);
        final Payload collector = runtimeFixture.getDao().create(transferType, Payload.empty(), null);
        assertNotNull(collector.getAsPayload("reqItem"));
        assertThat(getId(runtimeFixture, collector.getAsPayload("reqItem")),
                equalTo(getId(runtimeFixture, item)));

        // Inherited entity default undefined — required violation
        runtimeFixture.getDao().delete(transferType, getId(runtimeFixture, collector));
        runtimeFixture.getDao().delete(itemTransferType, getId(runtimeFixture, item));
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));

        // No matching inherited default — required violation
        runtimeFixture.getDao().create(itemTransferType, map("name", "A", "number", 5), null);
        assertThrows(IllegalArgumentException.class,
                () -> runtimeFixture.getDao().create(transferType, Payload.empty(), null));

        // Explicit value — succeeds
        final Payload collector2 = runtimeFixture.getDao().create(transferType,
                map("reqItem", map("name", "A1", "number", 11)), null);
        assertNotNull(collector2.getAsPayload("reqItem"));
        assertThat(collector2.getAsPayload("reqItem").getAs(String.class, "name"), equalTo("A1"));
    }
}
