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
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.empty;
import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class StatefulFlagTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getEsmModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(getModelName()).build();

        final EntityType referenced = newEntityTypeBuilder()
                .withName("Referenced")
                .build();
        useEntityType(referenced)
                .withMapping(newMappingBuilder().withTarget(referenced).build())
                .build();

        final EntityType referrer = newEntityTypeBuilder()
                .withName("Referrer")
                .build();
        useEntityType(referrer)
                .withMapping(newMappingBuilder().withTarget(referrer).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("single")
                        .withLower(0).withUpper(1)
                        .withTarget(referenced)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("many")
                        .withLower(0).withUpper(-1)
                        .withTarget(referenced)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();

        model.getElements().addAll(Arrays.asList(
                stringType, referenced, referrer
        ));
        return model;
    }


    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testRange(JudoRuntimeFixture runtimeFixture) {
        final EClass referencedType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Referenced").orElseThrow();
        final EClass referrerType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Referrer").orElseThrow();
        final EReference singleOfReferrerReference = referrerType.getEAllReferences().stream().filter(r -> "single".equals(r.getName())).findAny().orElseThrow();
        final EReference manyOfReferrerReference = referrerType.getEAllReferences().stream().filter(r -> "many".equals(r.getName())).findAny().orElseThrow();

        final UUID referenced1Id = runtimeFixture.getDao().create(referencedType, empty(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build()).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        final UUID referenced2Id = runtimeFixture.getDao().create(referencedType, empty(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build()).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        final UUID referrerId = runtimeFixture.getDao().create(referrerType, empty(), DAO.QueryCustomizer.<java.io.Serializable>builder()
                .mask(Collections.emptyMap())
                .build()).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        runtimeFixture.getDao().setReference(singleOfReferrerReference, referrerId, Collections.singleton(referenced1Id));
        runtimeFixture.getDao().setReference(manyOfReferrerReference, referrerId, Collections.singleton(referenced2Id));

        runtimeFixture.getContext().put("STATEFUL", Boolean.FALSE);

        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().create(referencedType, empty(), null), "INSERT is not supported in stateless operation");
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().update(referencedType, map(runtimeFixture.getIdProvider().getName(), referenced1Id), null), "UPDATE is not supported in stateless operation");
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().delete(referencedType, referenced1Id), "DELETE is not supported in stateless operation");
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().setReference(singleOfReferrerReference, referrerId, Collections.singleton(referenced2Id)), "SET is not supported in stateless operation");
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().unsetReference(singleOfReferrerReference, referrerId), "UNSET is not supported in stateless operation");
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().addReferences(manyOfReferrerReference, referrerId, Collections.singleton(referenced1Id)), "ADD is not supported in stateless operation");
        assertThrows(IllegalStateException.class, () -> runtimeFixture.getDao().removeReferences(manyOfReferrerReference, referrerId, Collections.singleton(referenced1Id)), "REMOVE is not supported in stateless operation");
    }
}
