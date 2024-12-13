package hu.blackbelt.judo.runtime.core.dao.rdbms;

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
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
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.Assert.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class StackOverFlowModelTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        final Model model = newModelBuilder().withName(getModelName()).build();

        DataMember name = newDataMemberBuilder()
                .withName("name")
                .withDataType(stringType)
                .withMemberType(STORED)
                .build();

        EntityType item = EntityTypeBuilder.create()
                .withName("Item")
                .withAttributes(name)
                .build();

        OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("derivedSelf")
                .withTarget(item)
                .withLower(0)
                .withUpper(1)
                .withRelationKind(AGGREGATION)
                .withMemberType(DERIVED)
                .withGetterExpression("self")
                .build();
        item.getRelations().add(items);
        item.setMapping(newMappingBuilder().withTarget(item).build());

        model.getElements().addAll(Arrays.asList(
                stringType, integerType, item
        ));

        return model;
    }

    // Warning StackOverFlow!!!
    @Test
    @Disabled("https://blackbelt.atlassian.net/browse/JNG-6025")
    public void test(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");

        final String idName = runtimeFixture.getIdProvider().getName();
        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();

        final Payload littleOne = runtimeFixture.getDao().create(itemType, map(
                "name", "The Little"
        ), null);

        assertEquals("The Little", littleOne.getAs(String.class, "name"));
        assertEquals(littleOne.getAs(UUID.class, idName), littleOne.getAsPayload("derivedSelf").getAs(UUID.class, idName));
        assertEquals("The Little", littleOne.getAsPayload("derivedSelf").getAs(String.class, "name"));
    }
}
