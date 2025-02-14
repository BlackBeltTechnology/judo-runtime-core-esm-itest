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

import java.util.UUID;
import java.util.stream.Stream;

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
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
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.junit.jupiter.MockitoExtension;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newDataMemberBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newEntityTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.newTransferObjectTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class SequenceTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    private static final String NEXT_VALUE = "next";

    protected String getModelName() {
        return MODEL_NAME;
    }

    @AfterEach
    public void teardown(final JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private static Stream<String> testSequenceSource() {
        return Stream.of("Xárvíztűrő \\'tükörfúrógép\"", "ORDER", "SELECT", "GROUP BY", "@%££$", "+", "-", "a", " ", "_", "+++", "  -  ",
                         "   ", "   _", "_   ", "\"", "\"\"", "\" @ \"", "\\'", "\\'\\'", "\\' @ \\'", "3", " 333 ");
    }

    @ParameterizedTest
    @MethodSource("testSequenceSource")
    void testSequenceWithDifferentNames(final String name, final @NotNull JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withAttributes(newDataMemberBuilder()
                        .withName(NEXT_VALUE)
                        .withDataType(integerType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("M::Integer!getVariable('SEQUENCE', '" + name + "')")
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(integerType, tester)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EAttribute nextOfTesterAttribute = runtimeFixture.getAsmUtils().resolveAttribute(MODEL_NAME + ".Tester#" + NEXT_VALUE).orElseThrow();

        final Payload payload1 = runtimeFixture.getDao().getStaticData(nextOfTesterAttribute);
        assertThat(payload1, equalTo(Payload.map(NEXT_VALUE, 1)));

        final Payload payload2 = runtimeFixture.getDao().getStaticData(nextOfTesterAttribute);
        assertThat(payload2, equalTo(Payload.map(NEXT_VALUE, 2)));
    }

    @Test
    void testSequenceInDefault(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        DataMember seq = newDataMemberBuilder()
                .withName("seq")
                .withDataType(integerType)
                .withMemberType(MemberType.STORED)
                .withDefaultExpression("Integer!getVariable('SEQUENCE', 'DEFAULT')")
                .build();

        EntityType tester = newEntityTypeBuilder()
                .withName("Tester")
                .withAttributes(seq)
                .build();
        tester.setMappedEntity(tester);

        TransferObjectType tTester = newTransferObjectTypeBuilder()
                .withName("TTester")
                .withMappedEntity(tester)
                .withAttributes(newDataMemberBuilder()
                                        .withName("seq")
                                        .withBinding(seq)
                                        .withDataType(integerType)
                                        .withMemberType(MemberType.MAPPED)
                                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(integerType, tester, tTester)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();

        EClass testerEClass = runtimeFixture.getAsmClassOpt(DTO_PACKAGE + ".Tester").orElseThrow();
//        EClass tTesterEClass = runtimeFixture.getAsmClassOpt(getModelName() + ".TTester").orElseThrow();

        Payload result = dao.create(testerEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        assertEquals(1, result.get("seq"));
        Payload result1 = dao.create(testerEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
        assertEquals(2, result1.get("seq"));

        // TODO JNG-6121: sequences with default values works properly only with DTO-s for now
//        Payload result3 = dao.create(tTesterEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
//        assertEquals(3, result3.get("seq"));
//        Payload result4 = dao.create(tTesterEClass, Payload.empty(), DAO.QueryCustomizer.<java.io.Serializable>builder().build());
//        assertEquals(4, result4.get("seq"));
    }

}
