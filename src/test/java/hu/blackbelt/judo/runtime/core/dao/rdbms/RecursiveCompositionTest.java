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

import com.google.common.collect.ImmutableMap;
import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.IdentifierProvider;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.psm.data.Attribute;
import hu.blackbelt.judo.meta.psm.data.Containment;
import hu.blackbelt.judo.meta.psm.data.EntityType;
import hu.blackbelt.judo.meta.psm.namespace.Model;
import hu.blackbelt.judo.meta.psm.service.MappedTransferObjectType;
import hu.blackbelt.judo.meta.psm.service.TransferAttribute;
import hu.blackbelt.judo.meta.psm.service.TransferObjectRelation;
import hu.blackbelt.judo.meta.psm.type.StringType;
import hu.blackbelt.judo.meta.psm.type.util.builder.TypeBuilders;
import hu.blackbelt.judo.runtime.core.dao.core.collectors.InstanceCollector;
import hu.blackbelt.judo.runtime.core.dao.core.collectors.InstanceGraph;
import hu.blackbelt.judo.runtime.core.dao.core.collectors.InstanceReference;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.io.Serializable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static com.google.common.collect.ImmutableList.of;
import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.psm.data.util.builder.DataBuilders.*;
import static hu.blackbelt.judo.meta.psm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.psm.service.util.builder.ServiceBuilders.*;
import static hu.blackbelt.judo.meta.psm.type.util.builder.TypeBuilders.newCardinalityBuilder;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class RecursiveCompositionTest {

    public static final String MODEL_NAME = "recursivecomposition";
    public static final String ENTITY_X = "recursivecomposition.X";
    public static final String ENTITY_Y = "recursivecomposition.Y";

    public static final String P = "recursivecomposition.P";
    public static final String Q = "recursivecomposition.Q";

    public static final String X = "x";
    public static final String XS = "xs";
    public static final String Y = "y";
    public static final String YS = "ys";

    public static final String T_X = "p";
    public static final String T_XS = "ps";
    public static final String T_Y = "q";
    public static final String T_YS = "qs";

    public static final String X1 = "x1";
    public static final String X2 = "x2";
    public static final String X3 = "x3";
    public static final String X4 = "x4";
    public static final String X5 = "x5";
    public static final String X6 = "x6";
    public static final String X7 = "x7";
    public static final String X8 = "x8";
    public static final String X9 = "x9";
    public static final String X10 = "x10";
    public static final String X11 = "x11";
    public static final String X12 = "x12";
    public static final String X13 = "x13";
    public static final String Y1 = "y1";
    public static final String Y2 = "y2";
    public static final String Y3 = "y3";
    public static final String Y4 = "y4";
    public static final String Y5 = "y5";
    public static final String Y6 = "y6";
    public static final String Y7 = "y7";
    public static final String Y8 = "y8";
    public static final String Y9 = "y9";
    public static final String NAME = "name";
    public static final String ID = "id";

    NamedParameterJdbcTemplate jdbcTemplate;
    Map<String, UUID> ids = new ConcurrentHashMap<>();

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getPsmModel() {
        StringType stringType = TypeBuilders.newStringTypeBuilder().withName("String").withMaxLength(10).build();

        Attribute x_name = newAttributeBuilder().withName(NAME).withDataType(stringType).build();
        EntityType x = newEntityTypeBuilder()
                .withName("X")
                .withAttributes(x_name)
                .build();

        Attribute y_name = newAttributeBuilder().withName(NAME).withDataType(stringType).build();
        EntityType y = newEntityTypeBuilder()
                .withName("Y")
                .withAttributes(y_name)
                .build();

        Containment x_x = newContainmentBuilder()
                .withName("x")
                .withCardinality(newCardinalityBuilder().build())
                .withTarget(x)
                .build();

        Containment x_xs = newContainmentBuilder()
                .withName("xs")
                .withCardinality(newCardinalityBuilder().withUpper(-1).build())
                .withTarget(x)
                .build();

        Containment x_y = newContainmentBuilder()
                .withName("y")
                .withCardinality(newCardinalityBuilder().build())
                .withTarget(y)
                .build();

        Containment x_ys = newContainmentBuilder()
                .withName("ys")
                .withCardinality(newCardinalityBuilder().withUpper(-1).build())
                .withTarget(y)
                .build();

        Containment y_x = newContainmentBuilder()
                .withName("x")
                .withCardinality(newCardinalityBuilder().build())
                .withTarget(x)
                .build();

        Containment y_xs = newContainmentBuilder()
                .withName("xs")
                .withCardinality(newCardinalityBuilder().withUpper(-1).build())
                .withTarget(x)
                .build();

        useEntityType(x).withRelations(of(x_x, x_xs, x_y, x_ys)).build();
        useEntityType(y).withRelations(of(y_x, y_xs)).build();

        MappedTransferObjectType p = newMappedTransferObjectTypeBuilder()
                .withName("P")
                .withAttributes(newTransferAttributeBuilder()
                        .withName(NAME)
                        .withDataType(stringType)
                        .withBinding(x_name))
                .withEntityType(x)
                .build();

        MappedTransferObjectType q = newMappedTransferObjectTypeBuilder()
                .withName("Q")
                .withAttributes(newTransferAttributeBuilder()
                        .withName(NAME)
                        .withDataType(stringType)
                        .withBinding(y_name))
                .withEntityType(y)
                .build();

        TransferObjectRelation p_p = newTransferObjectRelationBuilder()
                .withName("p")
                .withCardinality(newCardinalityBuilder().build())
                .withBinding(x_x)
                .withTarget(p)
                .withEmbedded(true)
                .build();

        TransferObjectRelation p_ps = newTransferObjectRelationBuilder()
                .withName("ps")
                .withCardinality(newCardinalityBuilder().withUpper(-1).build())
                .withBinding(x_xs)
                .withTarget(p)
                .withEmbedded(true)
                .build();

        TransferObjectRelation p_q = newTransferObjectRelationBuilder()
                .withName("q")
                .withCardinality(newCardinalityBuilder().build())
                .withBinding(x_y)
                .withTarget(q)
                .withEmbedded(true)
                .build();

        TransferObjectRelation p_qs = newTransferObjectRelationBuilder()
                .withName("qs")
                .withCardinality(newCardinalityBuilder().withUpper(-1).build())
                .withBinding(x_ys)
                .withTarget(q)
                .withEmbedded(true)
                .build();


        TransferObjectRelation q_p = newTransferObjectRelationBuilder()
                .withName("p")
                .withCardinality(newCardinalityBuilder().build())
                .withBinding(y_x)
                .withTarget(p)
                .withEmbedded(true)
                .build();

        TransferObjectRelation q_ps = newTransferObjectRelationBuilder()
                .withName("ps")
                .withCardinality(newCardinalityBuilder().withUpper(-1).build())
                .withBinding(y_xs)
                .withTarget(p)
                .withEmbedded(true)
                .build();

        TransferAttribute p_name = newTransferAttributeBuilder()
                .withName("x_name")
                .withDataType(stringType)
                .withBinding(x_name)
                .build();

        TransferAttribute q_name = newTransferAttributeBuilder()
                .withName("y_name")
                .withDataType(stringType)
                .withBinding(y_name)
                .build();

        useMappedTransferObjectType(p).withAttributes(p_name).withRelations(of(p_p, p_ps, p_q, p_qs)).build();
        useMappedTransferObjectType(q).withAttributes(q_name).withRelations(of(q_p, q_ps)).build();

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(of(stringType, x, y, p, q))
                .build();

        return model;
    }

    private Payload getRecursiveContainmentSamplePayload() {

        Payload x13 = map(NAME, X13);
        Payload x11 = map(NAME, X11);
        Payload x8 = map(NAME, X8);
        Payload x5 = map(NAME, X5);
        Payload x3 = map(NAME, X3);

        Payload y9 = map(NAME, Y9);
        Payload y7 = map(NAME, Y7);
        Payload y4 = map(NAME, Y4);
        Payload y3 = map(NAME, Y3);
        Payload y2 = map(NAME, Y2);
        Payload y1 = map(NAME, Y1);

        Payload y8 = map(NAME, Y8,
                T_X, x13);
        Payload x12 = map(NAME, X12,
                T_Y, y9);
        Payload x4 = map(NAME, X4,
                T_Y, y4);

        Payload x10 = map(NAME, X10,
                T_YS, of(y7, y8));
        Payload x2 = map(NAME, X2,
                T_XS, of(x3, x4),
                T_X, x5);

        Payload y6 = map(NAME, Y6,
                T_XS, of(x11, x12));
        Payload y5 = map(NAME, Y5,
                T_X, x10);

        Payload x9 = map(NAME, X9,
                T_YS, of(y5, y6));
        Payload x7 = map(NAME, X7,
                T_XS, of(x8, x9));
        Payload x6 = map(NAME, X6,
                T_X, x7);

        Payload x1 = map(NAME, X1,
                T_X, x2,
                T_XS, of(x6),
                T_Y, y1,
                T_YS, of(y2, y3));

        return x1;
    }

    private void testInsertGraph(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final EClass x = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_X).orElseThrow();
        final EClass y = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_Y).orElseThrow();
        final EClass p = runtimeFixture.getAsmUtils().getClassByFQName(P).orElseThrow();

        final EAttribute nameOfX = x.getEAllAttributes().stream().filter(r -> RecursiveCompositionTest.NAME.equals(r.getName())).findAny().orElseThrow();
        final EAttribute nameOfY = y.getEAllAttributes().stream().filter(r -> RecursiveCompositionTest.NAME.equals(r.getName())).findAny().orElseThrow();

        runtimeFixture.getDao().create(p, getRecursiveContainmentSamplePayload(), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        jdbcTemplate = new NamedParameterJdbcTemplate(datasourceFixture.getDataSource());

        String sql = "SELECT ID, " + runtimeFixture.getRdbmsResolver().rdbmsField(nameOfX).getSqlName() + " FROM " + runtimeFixture.getRdbmsResolver().rdbmsTable(x).getSqlName();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, ImmutableMap.of());
        for (@SuppressWarnings("rawtypes") Map row : rows) {
            log.debug("Values: " + row.values());
            UUID id = runtimeFixture.getDataTypeManager().getCoercer().coerce(row.get(ID), UUID.class);
            ids.put((String) row.get(runtimeFixture.getRdbmsResolver().rdbmsField(nameOfX).getSqlName()), id);
        }

        sql = "SELECT ID, " + runtimeFixture.getRdbmsResolver().rdbmsField(nameOfY).getSqlName() + " FROM " + runtimeFixture.getRdbmsResolver().rdbmsTable(y).getSqlName();
        rows = jdbcTemplate.queryForList(sql, ImmutableMap.of());
        for (@SuppressWarnings("rawtypes") Map row : rows) {
            UUID id = runtimeFixture.getDataTypeManager().getCoercer().coerce(row.get(ID), UUID.class);
            ids.put((String) row.get(runtimeFixture.getRdbmsResolver().rdbmsField(nameOfY).getSqlName()), id);
        }
    }

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getPsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testRecursiveInstanceCollector(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        testInsertGraph(runtimeFixture, datasourceFixture);

        final EClass x = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_X).orElseThrow();
        final EClass y = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_Y).orElseThrow();

        final EReference xOfX = x.getEAllReferences().stream().filter(r -> X.equals(r.getName())).findAny().orElseThrow();
        final EReference xsOfX = x.getEAllReferences().stream().filter(r -> XS.equals(r.getName())).findAny().orElseThrow();
        final EReference yOfX = x.getEAllReferences().stream().filter(r -> Y.equals(r.getName())).findAny().orElseThrow();
        final EReference ysOfX = x.getEAllReferences().stream().filter(r -> YS.equals(r.getName())).findAny().orElseThrow();
        final EReference xOfY = y.getEAllReferences().stream().filter(r -> X.equals(r.getName())).findAny().orElseThrow();
        final EReference xsOfY = y.getEAllReferences().stream().filter(r -> XS.equals(r.getName())).findAny().orElseThrow();

        final long startTs = System.currentTimeMillis();
        @SuppressWarnings("rawtypes")
        final InstanceCollector instanceCollector = runtimeFixture.getInstanceCollector();

        final long modelCreated = System.currentTimeMillis();
        log.debug("Instance collector created in {} ms:", (modelCreated - startTs));
        @SuppressWarnings("unchecked")
        final Map<Serializable, InstanceGraph> graphs = instanceCollector.collectGraph(x, Collections.singleton(ids.get(X1)));
        final long endTs = System.currentTimeMillis();
        log.debug("Graphs returned in {} ms:\n{}", (endTs - modelCreated), graphs);

        final Optional<InstanceGraph> resultX1 = Optional.ofNullable(graphs.get(ids.get(X1)));
        assertTrue(resultX1.isPresent());
        assertEquals(resultX1.orElseThrow().getId(), ids.get(X1));

        assertEquals(resultX1.orElseThrow().getContainments().size(), 5);
        assertEquals(resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xOfX)).count(), 1);
        assertEquals(resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), yOfX)).count(), 1);
        assertEquals(resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xsOfX)).count(), 1);
        assertEquals(resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), ysOfX)).count(), 2);

        final Optional<InstanceGraph> resultX2 = resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xOfX))
                .filter(c -> ids.get(X2).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultX6 = resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xsOfX))
                .filter(c -> ids.get(X6).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultY1 = resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), yOfX))
                .filter(c -> ids.get(Y1).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultY2 = resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), ysOfX))
                .filter(c -> ids.get(Y2).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultY3 = resultX1.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), ysOfX))
                .filter(c -> ids.get(Y3).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultX2.isPresent());
        assertTrue(resultX6.isPresent());
        assertTrue(resultY1.isPresent());
        assertTrue(resultY2.isPresent());
        assertTrue(resultY3.isPresent());

        assertEquals(resultX2.orElseThrow().getContainments().size(), 3);
        assertEquals(resultX6.orElseThrow().getContainments().size(), 1);
        assertEquals(resultY1.orElseThrow().getContainments().size(), 0);
        assertEquals(resultY2.orElseThrow().getContainments().size(), 0);
        assertEquals(resultY3.orElseThrow().getContainments().size(), 0);

        final Optional<InstanceGraph> resultX3 = resultX2.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xsOfX))
                .filter(c -> ids.get(X3).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultX4 = resultX2.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xsOfX))
                .filter(c -> ids.get(X4).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultX5 = resultX2.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xOfX))
                .filter(c -> ids.get(X5).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultX3.isPresent());
        assertTrue(resultX4.isPresent());
        assertTrue(resultX5.isPresent());

        assertEquals(resultX3.orElseThrow().getContainments().size(), 0);
        assertEquals(resultX4.orElseThrow().getContainments().size(), 1);
        assertEquals(resultX5.orElseThrow().getContainments().size(), 0);

        final Optional<InstanceGraph> resultY4 = resultX4.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), yOfX))
                .filter(c -> ids.get(Y4).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultY4.isPresent());

        assertEquals(resultY4.orElseThrow().getContainments().size(), 0);

        final Optional<InstanceGraph> resultX7 = resultX6.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xOfX))
                .filter(c -> ids.get(X7).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultX7.isPresent());

        assertEquals(resultX7.orElseThrow().getContainments().size(), 2);

        final Optional<InstanceGraph> resultX8 = resultX7.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xsOfX))
                .filter(c -> ids.get(X8).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultX9 = resultX7.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xsOfX))
                .filter(c -> ids.get(X9).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultX8.isPresent());
        assertTrue(resultX9.isPresent());

        assertEquals(resultX8.orElseThrow().getContainments().size(), 0);
        assertEquals(resultX9.orElseThrow().getContainments().size(), 2);

        final Optional<InstanceGraph> resultY5 = resultX9.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), ysOfX))
                .filter(c -> ids.get(Y5).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultY6 = resultX9.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), ysOfX))
                .filter(c -> ids.get(Y6).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultY5.isPresent());
        assertTrue(resultY6.isPresent());

        assertEquals(resultY5.orElseThrow().getContainments().size(), 1);
        assertEquals(resultY6.orElseThrow().getContainments().size(), 2);

        final Optional<InstanceGraph> resultX10 = resultY5.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xOfY))
                .filter(c -> ids.get(X10).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultX10.isPresent());

        assertEquals(resultX10.orElseThrow().getContainments().size(), 2);

        final Optional<InstanceGraph> resultY7 = resultX10.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), ysOfX))
                .filter(c -> ids.get(Y7).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultY8 = resultX10.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), ysOfX))
                .filter(c -> ids.get(Y8).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultY7.isPresent());
        assertTrue(resultY8.isPresent());

        assertEquals(resultY7.orElseThrow().getContainments().size(), 0);
        assertEquals(resultY8.orElseThrow().getContainments().size(), 1);

        final Optional<InstanceGraph> resultX13 = resultY8.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xOfY))
                .filter(c -> ids.get(X13).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultX13.isPresent());

        assertEquals(resultX13.orElseThrow().getContainments().size(), 0);

        final Optional<InstanceGraph> resultX11 = resultY6.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xsOfY))
                .filter(c -> ids.get(X11).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        final Optional<InstanceGraph> resultX12 = resultY6.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), xsOfY))
                .filter(c -> ids.get(X12).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultX11.isPresent());
        assertTrue(resultX12.isPresent());

        assertEquals(resultX11.orElseThrow().getContainments().size(), 0);
        assertEquals(resultX12.orElseThrow().getContainments().size(), 1);

        final Optional<InstanceGraph> resultY9 = resultX12.orElseThrow().getContainments().stream().filter(c -> AsmUtils.equals(c.getReference(), yOfX))
                .filter(c -> ids.get(Y9).equals(c.getReferencedElement().getId())).map(InstanceReference::getReferencedElement)
                .findAny();
        assertTrue(resultY9.isPresent());

        assertEquals(resultY9.orElseThrow().getContainments().size(), 0);
    }

    @Test
    public void testRecursiveDelete(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        testInsertGraph(runtimeFixture, datasourceFixture);

        final EClass x = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_X).orElseThrow();
        final EClass y = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_Y).orElseThrow();

        final EClass p = runtimeFixture.getAsmUtils().getClassByFQName(P).orElseThrow();
        runtimeFixture.getDao().delete(p, ids.get(X1));

        jdbcTemplate = new NamedParameterJdbcTemplate(datasourceFixture.getDataSource());
        int count = jdbcTemplate.queryForObject("SELECT count(1) FROM " + runtimeFixture.getRdbmsResolver().rdbmsTable(x).getSqlName(), new MapSqlParameterSource(), Integer.class);
        assertEquals(0, count);
        count = jdbcTemplate.queryForObject("SELECT count(1) FROM " + runtimeFixture.getRdbmsResolver().rdbmsTable(y).getSqlName(), new MapSqlParameterSource(), Integer.class);
        assertEquals(0, count);
    }

    @Test
    public void testRecursiveQuery(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        testInsertGraph(runtimeFixture, datasourceFixture);

        final EClass p = runtimeFixture.getAsmUtils().getClassByFQName(P).orElseThrow();
        final EClass q = runtimeFixture.getAsmUtils().getClassByFQName(Q).orElseThrow();

        final long queryPrepared = System.currentTimeMillis();
        final Map<String, Object> resultX1 = runtimeFixture.getDao().getByIdentifier(p, ids.get(X1)).orElseThrow();
        final long queryCompleted = System.currentTimeMillis();

        log.debug("Query returned in {} ms:\n{}", (queryCompleted - queryPrepared), resultX1);

        final EReference pOfP = p.getEAllReferences().stream().filter(r -> "p".equals(r.getName())).findAny().orElseThrow();
        final EReference psOfP = p.getEAllReferences().stream().filter(r -> "ps".equals(r.getName())).findAny().orElseThrow();
        final EReference qOfP = p.getEAllReferences().stream().filter(r -> "q".equals(r.getName())).findAny().orElseThrow();
        final EReference qsOfP = p.getEAllReferences().stream().filter(r -> "qs".equals(r.getName())).findAny().orElseThrow();
        final EReference pOfQ = q.getEAllReferences().stream().filter(r -> "p".equals(r.getName())).findAny().orElseThrow();
        final EReference psOfQ = q.getEAllReferences().stream().filter(r -> "ps".equals(r.getName())).findAny().orElseThrow();

        assertEquals(ids.get(X1), resultX1.get(runtimeFixture.getIdProvider().getName()));

        @SuppressWarnings("unchecked")
        final Map<String, Object> resultX2 = (Map<String, Object>) resultX1.get(pOfP.getName());
        @SuppressWarnings("unchecked")
        final Map<String, Object> resultY1 = (Map<String, Object>) resultX1.get(qOfP.getName());
        @SuppressWarnings("unchecked")
        final Collection<Map<String, Object>> xsOfX1 = (Collection<Map<String, Object>>) resultX1.get(psOfP.getName());
        @SuppressWarnings("unchecked")
        final Collection<Map<String, Object>> ysOfX1 = (Collection<Map<String, Object>>) resultX1.get(qsOfP.getName());
        assertEquals(1, xsOfX1.size());
        assertEquals(2, ysOfX1.size());
        final Map<String, Object> resultX6 = xsOfX1.stream().filter(x -> Objects.equals(x.get(runtimeFixture.getIdProvider().getName()), ids.get(X6))).findAny().orElse(null);
        final Map<String, Object> resultY2 = ysOfX1.stream().filter(y -> Objects.equals(y.get(runtimeFixture.getIdProvider().getName()), ids.get(Y2))).findAny().orElse(null);
        final Map<String, Object> resultY3 = ysOfX1.stream().filter(y -> Objects.equals(y.get(runtimeFixture.getIdProvider().getName()), ids.get(Y3))).findAny().orElse(null);
        assertNotNull(resultY1);
        assertNotNull(resultX2);
        assertNotNull(resultX6);
        assertNotNull(resultY2);
        assertNotNull(resultY3);

        assertEquals(ids.get(Y1), resultY1.get(runtimeFixture.getIdProvider().getName()));
        assertNull(resultY1.get(pOfQ.getName()));
        assertEquals(Collections.emptySet(), resultY1.get(psOfQ.getName()));

        assertEquals(ids.get(X2), resultX2.get(runtimeFixture.getIdProvider().getName()));
        @SuppressWarnings("unchecked")
        final Map<String, Object> resultX5 = (Map<String, Object>) resultX2.get(pOfP.getName());
        assertNull(resultX2.get(qOfP.getName()));
        @SuppressWarnings("unchecked")
        final Collection<Map<String, Object>> xsOfX2 = (Collection<Map<String, Object>>) resultX2.get(psOfP.getName());
        assertEquals(Collections.emptySet(), resultX2.get(qsOfP.getName()));
        assertEquals(2, xsOfX2.size());
        final Map<String, Object> resultX3 = xsOfX2.stream().filter(x -> Objects.equals(x.get(runtimeFixture.getIdProvider().getName()), ids.get(X3))).findAny().orElse(null);
        final Map<String, Object> resultX4 = xsOfX2.stream().filter(x -> Objects.equals(x.get(runtimeFixture.getIdProvider().getName()), ids.get(X4))).findAny().orElse(null);
        assertNotNull(resultX5);
        assertNotNull(resultX3);
        assertNotNull(resultX4);

        assertEquals(ids.get(X5), resultX5.get(runtimeFixture.getIdProvider().getName()));
        assertNull(resultX5.get(pOfP.getName()));
        assertNull(resultX5.get(qOfP.getName()));
        assertEquals(Collections.emptySet(), resultX5.get(psOfP.getName()));
        assertEquals(Collections.emptySet(), resultX5.get(qsOfP.getName()));

        assertNull(resultX3.get(pOfP.getName()));
        assertNull(resultX3.get(qOfP.getName()));
        assertEquals(Collections.emptySet(), resultX3.get(psOfP.getName()));
        assertEquals(Collections.emptySet(), resultX3.get(qsOfP.getName()));

        assertNull(resultX4.get(pOfP.getName()));
        @SuppressWarnings("unchecked")
        final Map<String, Object> resultY4 = (Map<String, Object>) resultX4.get(qOfP.getName());
        assertEquals(Collections.emptySet(), resultX4.get(psOfP.getName()));
        assertEquals(Collections.emptySet(), resultX4.get(qsOfP.getName()));
        assertNotNull(resultY4);

        assertEquals(ids.get(Y4), resultY4.get(runtimeFixture.getIdProvider().getName()));
        assertNull(resultY4.get(pOfQ.getName()));
        assertEquals(Collections.emptySet(), resultY4.get(psOfQ.getName()));

        @SuppressWarnings("unchecked")
        final Map<String, Object> resultX7 = (Map<String, Object>) resultX6.get(pOfP.getName());
        assertNull(resultX6.get(qOfP.getName()));
        assertEquals(Collections.emptySet(), resultX6.get(psOfP.getName()));
        assertEquals(Collections.emptySet(), resultX6.get(qsOfP.getName()));
        assertNotNull(resultX7);

        assertEquals(ids.get(X7), resultX7.get(runtimeFixture.getIdProvider().getName()));
        assertNull(resultX7.get(pOfP.getName()));
        assertNull(resultX7.get(qOfP.getName()));
        @SuppressWarnings("unchecked")
        final Collection<Map<String, Object>> xsOfX7 = (Collection<Map<String, Object>>) resultX7.get(psOfP.getName());
        assertEquals(Collections.emptySet(), resultX7.get(qsOfP.getName()));
        assertEquals(2, xsOfX7.size());
        final Map<String, Object> resultX8 = xsOfX7.stream().filter(x -> Objects.equals(x.get(runtimeFixture.getIdProvider().getName()), ids.get(X8))).findAny().orElse(null);
        final Map<String, Object> resultX9 = xsOfX7.stream().filter(x -> Objects.equals(x.get(runtimeFixture.getIdProvider().getName()), ids.get(X9))).findAny().orElse(null);
        assertNotNull(resultX8);
        assertNotNull(resultX9);

        assertNull(resultX8.get(pOfP.getName()));
        assertNull(resultX8.get(qOfP.getName()));
        assertEquals(Collections.emptySet(), resultX8.get(psOfP.getName()));
        assertEquals(Collections.emptySet(), resultX8.get(qsOfP.getName()));

        assertNull(resultX9.get(pOfP.getName()));
        assertNull(resultX9.get(qOfP.getName()));
        assertEquals(Collections.emptySet(), resultX9.get(psOfP.getName()));
        @SuppressWarnings("unchecked")
        final Collection<Map<String, Object>> ysOfX9 = (Collection<Map<String, Object>>) resultX9.get(qsOfP.getName());
        assertEquals(2, ysOfX9.size());
        final Map<String, Object> resultY5 = ysOfX9.stream().filter(y -> Objects.equals(y.get(runtimeFixture.getIdProvider().getName()), ids.get(Y5))).findAny().orElse(null);
        final Map<String, Object> resultY6 = ysOfX9.stream().filter(y -> Objects.equals(y.get(runtimeFixture.getIdProvider().getName()), ids.get(Y6))).findAny().orElse(null);
        assertNotNull(resultY5);
        assertNotNull(resultY6);

        @SuppressWarnings("unchecked")
        final Map<String, Object> resultX10 = (Map<String, Object>) resultY5.get(pOfQ.getName());
        assertEquals(Collections.emptySet(), resultY5.get(psOfQ.getName()));
        assertNotNull(resultX10);

        assertEquals(ids.get(X10), resultX10.get(runtimeFixture.getIdProvider().getName()));
        assertNull(resultX10.get(pOfP.getName()));
        assertNull(resultX10.get(qOfP.getName()));
        assertEquals(Collections.emptySet(), resultX10.get(psOfP.getName()));
        @SuppressWarnings("unchecked")
        final Collection<Map<String, Object>> ysOfX10 = (Collection<Map<String, Object>>) resultX10.get(qsOfP.getName());
        assertEquals(2, ysOfX10.size());
        final Map<String, Object> resultY7 = ysOfX10.stream().filter(y -> Objects.equals(y.get(runtimeFixture.getIdProvider().getName()), ids.get(Y7))).findAny().orElse(null);
        final Map<String, Object> resultY8 = ysOfX10.stream().filter(y -> Objects.equals(y.get(runtimeFixture.getIdProvider().getName()), ids.get(Y8))).findAny().orElse(null);
        assertNotNull(resultY7);
        assertNotNull(resultY8);

        assertNull(resultY7.get(pOfQ.getName()));
        assertEquals(Collections.emptySet(), resultY7.get(psOfQ.getName()));

        @SuppressWarnings("unchecked")
        final Map<String, Object> resultX13 = (Map<String, Object>) resultY8.get(pOfQ.getName());
        assertEquals(Collections.emptySet(), resultY8.get(psOfQ.getName()));
        assertNotNull(resultX13);

        assertEquals(ids.get(X13), resultX13.get(runtimeFixture.getIdProvider().getName()));
        assertNull(resultX13.get(pOfP.getName()));
        assertNull(resultX13.get(qOfP.getName()));
        assertEquals(Collections.emptySet(), resultX13.get(psOfP.getName()));
        assertEquals(Collections.emptySet(), resultX13.get(qsOfP.getName()));

        assertNull(resultY6.get(pOfQ.getName()));
        @SuppressWarnings("unchecked")
        final Collection<Map<String, Object>> xsOfY6 = (Collection<Map<String, Object>>) resultY6.get(psOfP.getName());
        assertEquals(2, xsOfY6.size());
        final Map<String, Object> resultX11 = xsOfY6.stream().filter(x -> Objects.equals(x.get(runtimeFixture.getIdProvider().getName()), ids.get(X11))).findAny().orElse(null);
        final Map<String, Object> resultX12 = xsOfY6.stream().filter(x -> Objects.equals(x.get(runtimeFixture.getIdProvider().getName()), ids.get(X12))).findAny().orElse(null);
        assertNotNull(resultX11);
        assertNotNull(resultX12);

        assertNull(resultX11.get(pOfP.getName()));
        assertNull(resultX11.get(qOfP.getName()));
        assertEquals(Collections.emptySet(), resultX11.get(psOfP.getName()));
        assertEquals(Collections.emptySet(), resultX11.get(qsOfP.getName()));

        assertNull(resultX12.get(pOfP.getName()));
        @SuppressWarnings("unchecked")
        final Map<String, Object> resultY9 = (Map<String, Object>) resultX12.get(qOfP.getName());
        assertEquals(Collections.emptySet(), resultX12.get(psOfP.getName()));
        assertEquals(Collections.emptySet(), resultX12.get(qsOfP.getName()));

        assertEquals(ids.get(Y9), resultY9.get(runtimeFixture.getIdProvider().getName()));
        assertNull(resultY9.get(pOfQ.getName()));
        assertEquals(Collections.emptySet(), resultY9.get(psOfQ.getName()));

        assertNull(resultY2.get(pOfQ.getName()));
        assertEquals(Collections.emptySet(), resultY2.get(psOfQ.getName()));

        assertNull(resultY3.get(pOfQ.getName()));
        assertEquals(Collections.emptySet(), resultY3.get(psOfQ.getName()));
    }

    // =========================================================================
    // ESM-based tests for inherited and multi-level recursive compositions
    // =========================================================================

    private void reinitWithEsmModel(hu.blackbelt.judo.meta.esm.namespace.Model esmModel,
                                     JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.dropDatabase();
        runtimeFixture.init(esmModel, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());
    }

    @Test
    public void testRecursiveCompositionOnInheritedEntity(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.StringType stringType =
                hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder()
                        .withName("String").withMaxLength(255).build();

        hu.blackbelt.judo.meta.esm.structure.DataMember nameAttrA =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder()
                        .withName("name").withDataType(stringType)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember aComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("a").withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember aListComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("alist").withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityA =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityA")
                        .withAttributes(nameAttrA)
                        .withRelations(aComposition, aListComposition)
                        .build();
        entityA.setMappedEntity(entityA);

        // Self-recursive targets
        aComposition.setTarget(entityA);
        aListComposition.setTarget(entityA);

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember baComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("ba").withTarget(entityA).withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember basComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("bas").withTarget(entityA).withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityB =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityB")
                        .withGeneralizations(hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders
                                .newGeneralizationBuilder().withTarget(entityA).build())
                        .withRelations(baComposition, basComposition)
                        .build();
        entityB.setMappedEntity(entityB);

        hu.blackbelt.judo.meta.esm.namespace.Model esmModel =
                hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder()
                        .withName("M")
                        .withElements(stringType, entityA, entityB)
                        .build();

        reinitWithEsmModel(esmModel, runtimeFixture, datasourceFixture);

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        String dtoPackage = "M._default_transferobjecttypes";
        EClass entityBEClass = runtimeFixture.getAsmClassOpt(dtoPackage + ".EntityB").orElseThrow();
        EClass entityAEClass = runtimeFixture.getAsmClassOpt(dtoPackage + ".EntityA").orElseThrow();

        // Create EntityB with nested EntityA compositions via inherited 'a' and own 'ba'
        Payload b = dao.create(entityBEClass, Payload.map(
                "name", "B1",
                "a", Payload.map("name", "A_via_inherited",
                        "a", Payload.map("name", "A_nested")),
                "ba", Payload.map("name", "A_via_ba"),
                "alist", com.google.common.collect.ImmutableList.of(
                        Payload.map("name", "AL1"),
                        Payload.map("name", "AL2")),
                "bas", com.google.common.collect.ImmutableList.of(
                        Payload.map("name", "BAS1"))
        ), null);

        // Verify the inherited composition 'a'
        assertNotNull(b.getAsPayload("a"));
        assertEquals("A_via_inherited", b.getAsPayload("a").getAs(String.class, "name"));

        // Verify nested composition a.a
        assertNotNull(b.getAsPayload("a").getAsPayload("a"));
        assertEquals("A_nested", b.getAsPayload("a").getAsPayload("a").getAs(String.class, "name"));

        // Verify own composition 'ba'
        assertNotNull(b.getAsPayload("ba"));
        assertEquals("A_via_ba", b.getAsPayload("ba").getAs(String.class, "name"));

        // Verify inherited collection composition 'alist'
        @SuppressWarnings("unchecked")
        Collection<Payload> alist = (Collection<Payload>) b.get("alist");
        assertEquals(2, alist.size());

        // Verify own collection composition 'bas'
        @SuppressWarnings("unchecked")
        Collection<Payload> bas = (Collection<Payload>) b.get("bas");
        assertEquals(1, bas.size());

        // Verify cascade delete — deleting B should delete all nested entities
        Serializable bId = b.getAs(idType, idName);
        dao.delete(entityBEClass, bId);
        assertFalse(dao.existsById(entityBEClass, bId));
        assertEquals(0, dao.countAllOf(entityAEClass));
    }

    @Test
    public void testForMultiLevelSingleComposition(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.StringType stringType =
                hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder()
                        .withName("String").withMaxLength(255).build();

        hu.blackbelt.judo.meta.esm.structure.DataMember nameAttr =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder()
                        .withName("name").withDataType(stringType)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember aComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("a").withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember aListComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("alist").withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityA =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityA")
                        .withAttributes(nameAttr)
                        .withRelations(aComposition, aListComposition)
                        .build();
        entityA.setMappedEntity(entityA);
        aComposition.setTarget(entityA);
        aListComposition.setTarget(entityA);

        hu.blackbelt.judo.meta.esm.namespace.Model esmModel =
                hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder()
                        .withName("M")
                        .withElements(stringType, entityA)
                        .build();

        reinitWithEsmModel(esmModel, runtimeFixture, datasourceFixture);

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        String dtoPackage = "M._default_transferobjecttypes";
        EClass entityAEClass = runtimeFixture.getAsmClassOpt(dtoPackage + ".EntityA").orElseThrow();

        // Create 4-level chain: level1 → level2 → level3 → level4
        Payload level1 = dao.create(entityAEClass, Payload.map(
                "name", "level1",
                "a", Payload.map(
                        "name", "level2",
                        "a", Payload.map(
                                "name", "level3",
                                "a", Payload.map("name", "level4")
                        )
                )
        ), null);

        // Verify nested structure
        assertNotNull(level1.getAsPayload("a"));
        assertEquals("level2", level1.getAsPayload("a").getAs(String.class, "name"));
        assertNotNull(level1.getAsPayload("a").getAsPayload("a"));
        assertEquals("level3", level1.getAsPayload("a").getAsPayload("a").getAs(String.class, "name"));

        // Total entities created: 4
        assertEquals(4, dao.countAllOf(entityAEClass));

        // Delete level1 — cascade deletes all
        dao.delete(entityAEClass, level1.getAs(idType, idName));
        assertEquals(0, dao.countAllOf(entityAEClass));
    }

    @Test
    public void testForInheritedMultiLevelSingleComposition(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.StringType stringType =
                hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder()
                        .withName("String").withMaxLength(255).build();

        hu.blackbelt.judo.meta.esm.structure.DataMember nameAttr =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder()
                        .withName("name").withDataType(stringType)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember aComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("a").withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember aListCompositionI =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("alist").withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityA =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityA")
                        .withAttributes(nameAttr)
                        .withRelations(aComposition, aListCompositionI)
                        .build();
        entityA.setMappedEntity(entityA);
        aComposition.setTarget(entityA);
        aListCompositionI.setTarget(entityA);

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember baComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("ba").withTarget(entityA).withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember basComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("bas").withTarget(entityA).withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED)
                        .build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityB =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityB")
                        .withGeneralizations(hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders
                                .newGeneralizationBuilder().withTarget(entityA).build())
                        .withRelations(baComposition, basComposition)
                        .build();
        entityB.setMappedEntity(entityB);

        hu.blackbelt.judo.meta.esm.namespace.Model esmModel =
                hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder()
                        .withName("M")
                        .withElements(stringType, entityA, entityB)
                        .build();

        reinitWithEsmModel(esmModel, runtimeFixture, datasourceFixture);

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        String dtoPackage = "M._default_transferobjecttypes";
        EClass entityBEClass = runtimeFixture.getAsmClassOpt(dtoPackage + ".EntityB").orElseThrow();
        EClass entityAEClass = runtimeFixture.getAsmClassOpt(dtoPackage + ".EntityA").orElseThrow();

        // Create EntityB with both inherited 'a' path and own 'ba' path, each 3 levels deep
        Payload b = dao.create(entityBEClass, Payload.map(
                "name", "B1",
                "a", Payload.map("name", "A1",
                        "a", Payload.map("name", "A2",
                                "a", Payload.map("name", "A3"))),
                "ba", Payload.map("name", "BA1",
                        "a", Payload.map("name", "BA2",
                                "a", Payload.map("name", "BA3")))
        ), null);

        // Verify inherited path: B1.a → A1, B1.a.a → A2, B1.a.a.a → A3
        assertNotNull(b.getAsPayload("a"));
        assertEquals("A1", b.getAsPayload("a").getAs(String.class, "name"));
        assertEquals("A2", b.getAsPayload("a").getAsPayload("a").getAs(String.class, "name"));
        assertEquals("A3", b.getAsPayload("a").getAsPayload("a").getAsPayload("a").getAs(String.class, "name"));

        // Verify own path: B1.ba → BA1, B1.ba.a → BA2, B1.ba.a.a → BA3
        assertNotNull(b.getAsPayload("ba"));
        assertEquals("BA1", b.getAsPayload("ba").getAs(String.class, "name"));
        assertEquals("BA2", b.getAsPayload("ba").getAsPayload("a").getAs(String.class, "name"));
        assertEquals("BA3", b.getAsPayload("ba").getAsPayload("a").getAsPayload("a").getAs(String.class, "name"));

        // Total: 1 EntityB + 6 EntityA = 7 entities (EntityB counted under EntityA too via inheritance)
        assertEquals(1, dao.countAllOf(entityBEClass));

        // Delete B — cascade deletes all compositions
        dao.delete(entityBEClass, b.getAs(idType, idName));
        assertEquals(0, dao.countAllOf(entityBEClass));
        assertEquals(0, dao.countAllOf(entityAEClass));
    }

    @Test
    public void testRecursiveCompositionOnMappedTo(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.StringType stringType =
                hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder()
                        .withName("String").withMaxLength(255).build();

        // EntityX with self-recursive and cross-entity compositions
        hu.blackbelt.judo.meta.esm.structure.DataMember xNameAttr =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder()
                        .withName("name").withDataType(stringType)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember x_x =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("x").withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember x_xs =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("xs").withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember x_y =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("y").withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember x_ys =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("ys").withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityX =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityX")
                        .withAttributes(xNameAttr)
                        .withRelations(x_x, x_xs, x_y, x_ys)
                        .build();
        entityX.setMappedEntity(entityX);
        x_x.setTarget(entityX);
        x_xs.setTarget(entityX);

        // EntityY with cross-entity compositions to EntityX
        hu.blackbelt.judo.meta.esm.structure.DataMember yNameAttr =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder()
                        .withName("name").withDataType(stringType)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember y_x =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("yx").withTarget(entityX).withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember y_xs =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("yxs").withTarget(entityX).withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityY =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityY")
                        .withAttributes(yNameAttr)
                        .withRelations(y_x, y_xs)
                        .build();
        entityY.setMappedEntity(entityY);
        x_y.setTarget(entityY);
        x_ys.setTarget(entityY);

        // Transfer types
        hu.blackbelt.judo.meta.esm.structure.TransferObjectType transferXTO =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newTransferObjectTypeBuilder()
                        .withName("TransferXTO")
                        .withMappedEntity(entityX)
                        .withAttributes(hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders
                                .newDataMemberBuilder().withName("name").withDataType(stringType)
                                .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED)
                                .withBinding(xNameAttr).build())
                        .build();

        hu.blackbelt.judo.meta.esm.structure.TransferObjectType transferYTO =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newTransferObjectTypeBuilder()
                        .withName("TransferYTO")
                        .withMappedEntity(entityY)
                        .withAttributes(hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders
                                .newDataMemberBuilder().withName("name").withDataType(stringType)
                                .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED)
                                .withBinding(yNameAttr).build())
                        .build();

        // Transfer relations
        transferXTO.getRelations().addAll(java.util.List.of(
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("x").withTarget(transferXTO).withLower(0).withUpper(1)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(x_x)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                        .withCreateable(true).build(),
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("xs").withTarget(transferXTO).withLower(0).withUpper(-1)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(x_xs)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                        .withCreateable(true).build(),
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("y").withTarget(transferYTO).withLower(0).withUpper(1)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(x_y)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                        .withCreateable(true).build(),
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("ys").withTarget(transferYTO).withLower(0).withUpper(-1)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(x_ys)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                        .withCreateable(true).build()));

        transferYTO.getRelations().addAll(java.util.List.of(
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("yx").withTarget(transferXTO).withLower(0).withUpper(1)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(y_x)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                        .withCreateable(true).build(),
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("yxs").withTarget(transferXTO).withLower(0).withUpper(-1)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(y_xs)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                        .withCreateable(true).build()));

        hu.blackbelt.judo.meta.esm.namespace.Model esmModel =
                hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder()
                        .withName("M")
                        .withElements(stringType, entityX, entityY, transferXTO, transferYTO)
                        .build();

        reinitWithEsmModel(esmModel, runtimeFixture, datasourceFixture);

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass xtoEClass = runtimeFixture.getAsmUtils().getClassByFQName("M.TransferXTO").orElseThrow();

        // Create recursive structure: x1 → x2 (via x), y1 (via y)
        // y1 → x3 (via yx)
        Payload x1 = dao.create(xtoEClass, Payload.map(
                "name", "x1",
                "x", Payload.map("name", "x2"),
                "y", Payload.map("name", "y1",
                        "yx", Payload.map("name", "x3"))
        ), null);

        // Verify recursive structure
        assertEquals("x1", x1.getAs(String.class, "name"));
        assertNotNull(x1.getAsPayload("x"));
        assertEquals("x2", x1.getAsPayload("x").getAs(String.class, "name"));
        assertNotNull(x1.getAsPayload("y"));
        assertEquals("y1", x1.getAsPayload("y").getAs(String.class, "name"));
        assertNotNull(x1.getAsPayload("y").getAsPayload("yx"));
        assertEquals("x3", x1.getAsPayload("y").getAsPayload("yx").getAs(String.class, "name"));

        // Cascade delete — all nested entities deleted
        dao.delete(xtoEClass, x1.getAs(idType, idName));
        assertEquals(0, dao.countAllOf(xtoEClass));
    }

    @Test
    public void testRecursiveCompositionOnInheritedEntityTransfer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        hu.blackbelt.judo.meta.esm.type.StringType stringType =
                hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder()
                        .withName("String").withMaxLength(255).build();

        hu.blackbelt.judo.meta.esm.structure.DataMember nameAttrA =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder()
                        .withName("name").withDataType(stringType)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember aComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("a").withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember aListCompositionT =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("alist").withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityA =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityA")
                        .withAttributes(nameAttrA)
                        .withRelations(aComposition, aListCompositionT)
                        .build();
        entityA.setMappedEntity(entityA);
        aComposition.setTarget(entityA);
        aListCompositionT.setTarget(entityA);

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember baComposition =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("ba").withTarget(entityA).withLower(0).withUpper(1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember basCompositionT =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("bas").withTarget(entityA).withLower(0).withUpper(-1)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.STORED).build();

        hu.blackbelt.judo.meta.esm.structure.EntityType entityB =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder()
                        .withName("EntityB")
                        .withGeneralizations(hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders
                                .newGeneralizationBuilder().withTarget(entityA).build())
                        .withRelations(baComposition, basCompositionT)
                        .build();
        entityB.setMappedEntity(entityB);

        // Transfer types
        hu.blackbelt.judo.meta.esm.structure.TransferObjectType transferATO =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newTransferObjectTypeBuilder()
                        .withName("TransferATO")
                        .withMappedEntity(entityA)
                        .withAttributes(hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders
                                .newDataMemberBuilder().withName("name").withDataType(stringType)
                                .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED)
                                .withBinding(nameAttrA).build())
                        .build();

        // Self-recursive transfer relations (single + collection)
        transferATO.getRelations().add(
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("a").withTarget(transferATO).withLower(0).withUpper(1)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(aComposition)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                        .withCreateable(true).build());
        transferATO.getRelations().add(
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                        .withName("alist").withTarget(transferATO).withLower(0).withUpper(-1)
                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(aListCompositionT)
                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                        .withCreateable(true).build());

        hu.blackbelt.judo.meta.esm.structure.TransferObjectType transferBTO =
                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newTransferObjectTypeBuilder()
                        .withName("TransferBTO")
                        .withMappedEntity(entityB)
                        .withAttributes(hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders
                                .newDataMemberBuilder().withName("name").withDataType(stringType)
                                .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED)
                                .withBinding(nameAttrA).build())
                        .withRelations(
                                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                                        .withName("a").withTarget(transferATO).withLower(0).withUpper(1)
                                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(aComposition)
                                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                                        .withCreateable(true).build(),
                                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                                        .withName("ba").withTarget(transferATO).withLower(0).withUpper(1)
                                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(baComposition)
                                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                                        .withCreateable(true).build(),
                                hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newOneWayRelationMemberBuilder()
                                        .withName("bas").withTarget(transferATO).withLower(0).withUpper(-1)
                                        .withMemberType(hu.blackbelt.judo.meta.esm.structure.MemberType.MAPPED).withBinding(basCompositionT)
                                        .withRelationKind(hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION)
                                        .withCreateable(true).build())
                        .build();

        hu.blackbelt.judo.meta.esm.namespace.Model esmModel =
                hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder()
                        .withName("M")
                        .withElements(stringType, entityA, entityB, transferATO, transferBTO)
                        .build();

        reinitWithEsmModel(esmModel, runtimeFixture, datasourceFixture);

        DAO dao = runtimeFixture.getDao();
        IdentifierProvider idProvider = runtimeFixture.getIdProvider();
        Class<? extends Serializable> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass btoEClass = runtimeFixture.getAsmUtils().getClassByFQName("M.TransferBTO").orElseThrow();

        // Create TransferBTO with inherited 'a' and own 'ba' composition paths
        Payload b = dao.create(btoEClass, Payload.map(
                "name", "B1",
                "a", Payload.map("name", "A_inherited",
                        "a", Payload.map("name", "A_nested")),
                "ba", Payload.map("name", "A_via_ba")
        ), null);

        // Verify inherited composition via transfer
        assertNotNull(b.getAsPayload("a"));
        assertEquals("A_inherited", b.getAsPayload("a").getAs(String.class, "name"));
        assertNotNull(b.getAsPayload("a").getAsPayload("a"));
        assertEquals("A_nested", b.getAsPayload("a").getAsPayload("a").getAs(String.class, "name"));

        // Verify own composition via transfer
        assertNotNull(b.getAsPayload("ba"));
        assertEquals("A_via_ba", b.getAsPayload("ba").getAs(String.class, "name"));

        // Cascade delete
        dao.delete(btoEClass, b.getAs(idType, idName));
        assertEquals(0, dao.countAllOf(btoEClass));
    }
}
