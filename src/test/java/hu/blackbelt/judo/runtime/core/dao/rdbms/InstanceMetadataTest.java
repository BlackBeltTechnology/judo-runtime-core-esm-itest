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
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.dispatcher.api.JudoPrincipal;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.executors.StatementExecutor;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.util.Map;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Metadata of an instance names the users who created and last updated it. See change: JNG-6482.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class InstanceMetadataTest {

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.getContext().remove(Dispatcher.PRINCIPAL_KEY);
        runtimeFixture.getContext().remove(Dispatcher.ACTOR_KEY);
        runtimeFixture.dropDatabase();
    }

    @Test
    public void metadataContainsNameAndIdOfUsers(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType string = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        EntityType person = newEntityTypeBuilder().withName("Person")
                .withAttributes(newDataMemberBuilder().withName("name").withDataType(string)
                        .withMemberType(MemberType.STORED).build())
                .build();
        useEntityType(person).withMapping(newMappingBuilder().withTarget(person).build()).build();
        runtimeFixture.init(newModelBuilder().withName("M").withElements(string, person).build(), datasourceFixture);

        EClass personType = runtimeFixture.getAsmUtils()
                .getClassByFQName("M._default_transferobjecttypes.Person").orElseThrow();
        String idName = runtimeFixture.getIdProvider().getName();
        UUID creatorId = UUID.randomUUID();
        UUID updaterId = UUID.randomUUID();

        loginAs(runtimeFixture, "creator", creatorId);
        Serializable id = (Serializable) runtimeFixture.getDao()
                .create(personType, Payload.map("name", "Gipsz Jakab"), null).get(idName);
        loginAs(runtimeFixture, "updater", updaterId);
        runtimeFixture.getDao().update(personType, Payload.map(idName, id, "name", "Teszt Elek"), null);

        Payload metadata = (Payload) runtimeFixture.getDao().getMetadata(personType, id).orElseThrow();

        assertEquals("creator", metadata.get(StatementExecutor.ENTITY_CREATE_USERNAME_MAP_KEY));
        assertEquals(creatorId, metadata.get(StatementExecutor.ENTITY_CREATE_USER_ID_MAP_KEY));
        assertEquals("updater", metadata.get(StatementExecutor.ENTITY_UPDATE_USERNAME_MAP_KEY));
        assertEquals(updaterId, metadata.get(StatementExecutor.ENTITY_UPDATE_USER_ID_MAP_KEY));
    }

    private static void loginAs(JudoRuntimeFixture runtimeFixture, String name, UUID id) {
        runtimeFixture.getContext().put(Dispatcher.PRINCIPAL_KEY, JudoPrincipal.builder()
                .name(name).realm("test").client("test").attributes(Map.of()).build());
        runtimeFixture.getContext().put(Dispatcher.ACTOR_KEY,
                Payload.map(runtimeFixture.getIdProvider().getName(), id));
    }
}
