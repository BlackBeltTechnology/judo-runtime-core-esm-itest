package hu.blackbelt.judo.runtime.core.dao.rdbms.rdbms;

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

import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.psm.namespace.Model;
import hu.blackbelt.judo.meta.psm.runtime.PsmModel;
import hu.blackbelt.judo.meta.psm.support.PsmModelResourceSupport;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.model.northwind.Demo;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Optional;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class RdbmsResolverTest {

    public static final String DEMO_ENTITY_CATEGORY = "demo.entities.Category";

    protected String getModelName() {
        return "northwind";
    }

    protected Model getPsmModel() {
        PsmModel psmModel = new Demo().fullDemo();
        return PsmModelResourceSupport.psmModelResourceSupportBuilder().resourceSet(psmModel.getResourceSet()).uri(psmModel.getUri()).build().getStreamOf(Model.class).findFirst().orElseThrow();
    }

    @BeforeAll
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getPsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @AfterAll
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testSqlTableName(JudoRuntimeFixture runtimeFixture) {
        Optional<EClass> categoryInfoClass = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_ENTITY_CATEGORY);
        assertThat(runtimeFixture.getRdbmsResolver().rdbmsTable(categoryInfoClass.orElseThrow()).getSqlName(), equalTo("T_ENTITIES_CATEGORY"));
    }

    @Test
    public void testSqlColumnName(JudoRuntimeFixture runtimeFixture) {
        EAttribute categoryName = runtimeFixture.getAsmUtils().all(EAttribute.class)
                .filter(a -> AsmUtils.getAttributeFQName(a).equals("demo.entities.Category#categoryName"))
                .findFirst()
                .orElseThrow();

        assertThat(runtimeFixture.getRdbmsResolver().rdbmsField(categoryName).getSqlName(), equalTo("C_CATEGORY_NAME"));
    }

    @Test
    public void testSqlReferenceNameForNormalTableReference(JudoRuntimeFixture runtimeFixture) {
        EReference product = runtimeFixture.getAsmUtils().all(EReference.class)
                .filter(a -> AsmUtils.getReferenceFQName(a).equals("demo.entities.OrderDetail#product"))
                .findFirst()
                .orElseThrow();

        assertThat(runtimeFixture.getRdbmsResolver().rdbmsField(product).getSqlName(), equalTo("C_PRODUCT_ID"));
    }

    @Test
    public void testSqlReferenceNameForJoinTableBidirectionalReference(JudoRuntimeFixture runtimeFixture) {
        EReference manufacturedProducts = runtimeFixture.getAsmUtils().all(EReference.class)
                .filter(a -> AsmUtils.getReferenceFQName(a).equals("demo.entities.Company#manufacturedProducts"))
                .findFirst()
                .orElseThrow();

        EReference manufacturers = runtimeFixture.getAsmUtils().all(EReference.class)
                .filter(a -> AsmUtils.getReferenceFQName(a).equals("demo.entities.Product#manufacturers"))
                .findFirst()
                .orElseThrow();

        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionField(manufacturedProducts).getSqlName(), equalTo("C_MANUFACTURED_PRODUCTS_ID"));
        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionField(manufacturers).getSqlName(), equalTo("C_MANUFACTURERS_ID"));

        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionOppositeField(manufacturedProducts).getSqlName(), equalTo("C_MANUFACTURERS_ID"));
        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionOppositeField(manufacturers).getSqlName(), equalTo("C_MANUFACTURED_PRODUCTS_ID"));
    }

    @Test
    public void testSqlReferenceNameForJoinTableUnidirectionalReference(JudoRuntimeFixture runtimeFixture) {
        EReference employees = runtimeFixture.getAsmUtils().all(EReference.class)
                .filter(a -> AsmUtils.getReferenceFQName(a).equals("demo.entities.PaymentList#employees"))
                .findFirst()
                .orElseThrow();

        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionField(employees).getSqlName(), equalTo("C_EMPLOYEES_ID1"));
        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionOppositeField(employees).getSqlName(), equalTo("EMPLOYEES_T_ENTITIES_PAYMENT_LIST_ID2"));
    }

    @Test
    public void testSqlNameForJoinTableBidirectionalReference(JudoRuntimeFixture runtimeFixture) {
        EReference manufacturedProducts = runtimeFixture.getAsmUtils().all(EReference.class)
                .filter(a -> AsmUtils.getReferenceFQName(a).equals("demo.entities.Company#manufacturedProducts"))
                .findFirst()
                .orElseThrow();

        EReference manufacturers = runtimeFixture.getAsmUtils().all(EReference.class)
                .filter(a -> AsmUtils.getReferenceFQName(a).equals("demo.entities.Product#manufacturers"))
                .findFirst()
                .orElseThrow();

        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionTable(manufacturedProducts).getSqlName(), equalTo("J_ENTITIS_PRODUCT_MANUFCTURD_PRODUCTS_ENTITIS_CMPNY_MNUFCTURRS"));
        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionTable(manufacturers).getSqlName(), equalTo("J_ENTITIS_PRODUCT_MANUFCTURD_PRODUCTS_ENTITIS_CMPNY_MNUFCTURRS"));
    }

    @Test
    public void testSqlNameForJoinTableUnidirectionalReference(JudoRuntimeFixture runtimeFixture) {
        EReference employees = runtimeFixture.getAsmUtils().all(EReference.class)
                .filter(a -> AsmUtils.getReferenceFQName(a).equals("demo.entities.PaymentList#employees"))
                .findFirst()
                .orElseThrow();

        assertThat(runtimeFixture.getRdbmsResolver().rdbmsJunctionTable(employees).getSqlName(), equalTo("J_ENTITIES_PAYMENT_LIST_EMPLOYEES"));
    }
}
