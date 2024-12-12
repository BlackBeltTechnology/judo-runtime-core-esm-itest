package hu.blackbelt.judo.runtime.core.dao.rdbms;

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.dispatcher.api.JudoPrincipal;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.accesspoint.ClaimType;
import hu.blackbelt.judo.meta.esm.accesspoint.util.builder.ClaimBuilder;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.util.builder.EntityTypeBuilder;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newAccessBuilder;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.ASSOCIATION;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class TransfersMappedToTheSameEntityTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    private static final String EMAIL = "email";


    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();


        final Model model = newModelBuilder().withName(getModelName()).build();

        DataMember points = newDataMemberBuilder()
                .withName("points")
                .withDataType(integerType)
                .withMemberType(STORED)
                .build();

        EntityType entityItem = EntityTypeBuilder.create()
                .withName("EntityItem")
                .withAttributes(points)
                .build();
        entityItem.setMapping(newMappingBuilder().withTarget(entityItem).build());

        DataMember name = newDataMemberBuilder()
                .withName("name")
                .withDataType(stringType)
                .withMemberType(STORED)
                .build();

        OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("items")
                .withTarget(entityItem)
                .withLower(0)
                .withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();

        EntityType entityCollector = EntityTypeBuilder.create()
                .withName("EntityCollector")
                .withAttributes(name)
                .withRelations(items)
                .build();
        entityCollector.setMapping(newMappingBuilder().withTarget(entityCollector).build());


        final TransferObjectType transferC = newTransferObjectTypeBuilder()
                .withName("TransferC")
                .withAttributes(newDataMemberBuilder()
                        .withName("points")
                        .withDataType(integerType)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.points")
                        .build()
                )
                .withMappedEntity(entityItem)
                .build();

        final TransferObjectType transferB = newTransferObjectTypeBuilder()
                .withName("TransferB")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.name")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("derivedItems")
                        .withTarget(transferC)
                        .withLower(0)
                        .withUpper(-1)
                        .withRelationKind(AGGREGATION)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.items")
                        .build()
                )
                .withMappedEntity(entityCollector)
                .build();

        final TransferObjectType transferA = newTransferObjectTypeBuilder()
                .withName("TransferA")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.name")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("derivedSelf")
                        .withTarget(transferB)
                        .withLower(0)
                        .withUpper(1)
                        .withRelationKind(AGGREGATION)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self")
                        .build()
                )
                .withMappedEntity(entityCollector)
                .build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType, entityCollector, entityItem, transferA, transferB, transferC
        ));

        return model;
    }

    @Test
    public void test(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");
        final String idName = runtimeFixture.getIdProvider().getName();

        final EClass entityCollectorType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityCollector").orElseThrow();
        final EClass transferAType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferA").orElseThrow();

        final Payload littleOne = runtimeFixture.getDao().create(entityCollectorType, map(
                "name", "The Little",
                "items", List.of(map("points", 1), map("points", 2), map("points", 3))

        ), null);
        final UUID littleOneID = littleOne.getAs(UUID.class, idName);

        // getByID
        final Payload transferAByIdentifier = runtimeFixture.getDao().getByIdentifier(transferAType, littleOneID).orElseThrow();

        assertEquals(transferAByIdentifier.getAs(UUID.class, idName), transferAByIdentifier.getAsPayload("derivedSelf").getAs(UUID.class, idName));

    }
}

