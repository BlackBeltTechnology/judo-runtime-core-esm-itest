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
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class TernaryLogicTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testThreeValuedLogicWithNullableAttributes(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Optional (nullable) integer attributes
        final DataMember valueA = newDataMemberBuilder().withName("valueA").withDataType(integerType).withMemberType(STORED).build();
        final DataMember valueB = newDataMemberBuilder().withName("valueB").withDataType(integerType).withMemberType(STORED).build();

        // Derived: is valueA defined?
        final DataMember isADefined = newDataMemberBuilder().withName("isADefined").withDataType(booleanType)
                .withMemberType(MemberType.DERIVED)
                .withGetterExpression("self.valueA!isDefined()").build();

        // Derived: is valueA undefined?
        final DataMember isAUndefined = newDataMemberBuilder().withName("isAUndefined").withDataType(booleanType)
                .withMemberType(MemberType.DERIVED)
                .withGetterExpression("self.valueA!isUndefined()").build();

        final EntityType entity = newEntityTypeBuilder().withName("TernaryEntity")
                .withAttributes(valueA, valueB, isADefined, isAUndefined)
                .build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(integerType, booleanType, entity)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".TernaryEntity").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create with both values set
        final Payload both = runtimeFixture.getDao().create(entityType, map("valueA", 5, "valueB", 10), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(entityType, both.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(Boolean.class, "isADefined"), equalTo(true));
        assertThat(read.getAs(Boolean.class, "isAUndefined"), equalTo(false));

        // Create with valueA null (undefined)
        final Payload noA = runtimeFixture.getDao().create(entityType, map("valueB", 10), null);
        read = runtimeFixture.getDao().getByIdentifier(entityType, noA.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.get("valueA"), nullValue());
        assertThat(read.getAs(Boolean.class, "isADefined"), equalTo(false));
        assertThat(read.getAs(Boolean.class, "isAUndefined"), equalTo(true));
    }
}
