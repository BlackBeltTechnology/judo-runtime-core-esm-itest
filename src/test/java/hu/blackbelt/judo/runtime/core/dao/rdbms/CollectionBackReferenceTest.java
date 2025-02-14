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
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.util.builder.*;
import hu.blackbelt.judo.meta.esm.type.*;
import hu.blackbelt.judo.meta.esm.type.util.builder.NumericTypeBuilder;
import hu.blackbelt.judo.meta.esm.type.util.builder.StringTypeBuilder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.*;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static java.util.Arrays.stream;
import static java.util.stream.Collectors.toSet;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsCollectionWithSize.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class CollectionBackReferenceTest {

    public static final String MODEL_NAME = "BackReferenceTest";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getEsmModel() {
        final StringType stringType = StringTypeBuilder.create().withName("String").withMaxLength(10).build(); //TODO JNG-4309 Test the min length for a string type
        final NumericType doubleType = NumericTypeBuilder.create().withName("Double").withPrecision(10).withScale(2).build();
        final NumericType integerType = NumericTypeBuilder.create().withName("Integer").withPrecision(5).withScale(0).build();

        final EntityType entityB = createEntity("B")
                .withAttributes(
                        createMandatoryAttribute("doubleAttr", doubleType),
                        createMandatoryAttribute("integerAttr", integerType)
                )
                .build();

        final EntityType entityA = createEntity("A")
                .withRelations(
                        createAggregation(entityB, "bs", 2, 2),
                        createAggregation(entityB, "b", 1, 1),
                        createAggregation(entityB, "bRange", 0, -1))
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(
                stringType, doubleType, integerType,
                entityA, entityB
        ));
        return model;
    }

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testDuplicatedBackReferenceInTheJoinTable(JudoRuntimeFixture runtimeFixture) {
        final EClass aType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".A").orElseThrow();
        final EClass bType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".B").orElseThrow();

        final Payload b1 = runtimeFixture.getDao().create(bType, map(
                "doubleAttr", 2.3,
                "integerAttr", 6
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        final Payload b2 = runtimeFixture.getDao().create(bType, map(
                "doubleAttr", 2.4,
                "integerAttr", 6
        ), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build());

        final Payload a = runtimeFixture.getDao().create(aType, map(
                "bs", Arrays.asList(
                        b1,
                        b2
                ),
                "b", b1
        ), null);

        runtimeFixture.getDao().delete(aType, a.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()));

        assertEquals(0, runtimeFixture.getDao().getAllOf(aType).size());
        assertEquals(2, runtimeFixture.getDao().getAllOf(bType).size());

    }

    private static OneWayRelationMember createAggregation(TransferObjectType target, String relationName, int lower, int upper) {
        return OneWayRelationMemberBuilder.create()
                .withName(relationName)
                .withTarget(target)
                .withLower(lower)
                .withUpper(upper)
                .withMemberType(STORED)
                .withRelationKind(AGGREGATION)
                .build();
    }

    static EntityTypeBuilder createEntity(String name, final EntityType... parents) {
        final EntityType entityType = EntityTypeBuilder.create()
                .withName(name)
                .withGeneralizations(stream(parents).map(e -> GeneralizationBuilder.create().withTarget(e).build()).collect(toSet()))
                .build();
        entityType.setMapping(MappingBuilder.create().withTarget(entityType).build());
        return EntityTypeBuilder.use(entityType);
    }


    @NonNull
    static DataMember createMandatoryAttribute(String name, FlatPrimitiveType dataType) {
        return DataMemberBuilder.create()
                .withName(name)
                .withRequired(true)
                .withMemberType(STORED)
                .withDataType(dataType)
                .build();
    }
}


