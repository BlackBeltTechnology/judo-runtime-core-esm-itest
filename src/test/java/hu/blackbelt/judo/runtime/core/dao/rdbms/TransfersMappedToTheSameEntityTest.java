package hu.blackbelt.judo.runtime.core.dao.rdbms;

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.structure.util.builder.EntityTypeBuilder;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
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

    // open with http://www.plantuml.com/plantuml/
    /*
        @startuml

        Class EntityCollector {
            - name : String
        }

        Class EntityItem {
            - points : Integer
        }

        Class TransferC {
            - points : Integer {Derived: self.points}
        }

        Class TransferB {
            - name : String {Derived: self.name}
            --
            + derivedItems : TransferC [0..*] {Derived: self.items}
        }

        Class TransferA {
            - name : String {Derived: self.name}
            --
            + derivedSelf : TransferB [0..1] {Derived: self}
        }

        EntityCollector --> "0..*" EntityItem : items
        EntityCollector <.. TransferB : Mapped
        EntityCollector <.. TransferA : Mapped
        EntityItem <.. TransferC : Mapped
        TransferB o--> "0..*" TransferC : derivedItems {self.items}
        TransferA o--> "0..1" TransferB : derivedSelf {self}

        @enduml
     */

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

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
    @Disabled("https://blackbelt.atlassian.net/browse/JNG-5943")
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
        // Error List is not initialized: M.TransferB#derivedItems
        final Payload transferAByIdentifier = runtimeFixture.getDao().getByIdentifier(transferAType, littleOneID).orElseThrow();

        assertEquals(transferAByIdentifier.getAs(UUID.class, idName), transferAByIdentifier.getAsPayload("derivedSelf").getAs(UUID.class, idName));

    }
}

