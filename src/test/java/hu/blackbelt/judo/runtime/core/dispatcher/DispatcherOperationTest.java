package hu.blackbelt.judo.runtime.core.dispatcher;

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
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.Serializable;
import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class DispatcherOperationTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    private static Serializable item1Id;
    private static Serializable item2Id;

    @BeforeAll
    public static void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameOfItem = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withRequired(true)
                .withMemberType(MemberType.STORED).withIdentifier(true).build();

        final EntityType itemEntity = newEntityTypeBuilder()
                .withName("Item").withAttributes(nameOfItem).build();
        useEntityType(itemEntity).withMapping(newMappingBuilder().withTarget(itemEntity).build()).build();

        final TransferObjectType itemTO = newTransferObjectTypeBuilder()
                .withName("ItemTO")
                .withMapping(newMappingBuilder().withTarget(itemEntity).build())
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType)
                                .withRequired(true).withMemberType(MemberType.MAPPED).withBinding(nameOfItem).build())
                .build();

        // Anonymous actor with ALL access for listing
        final ActorType actor = newActorTypeBuilder()
                .withName("PublicActor")
                .withAnonymous(true).withKind(ActorKind.HUMAN)
                .withAccesses(newAccessBuilder()
                        .withName("items").withLower(0).withUpper(-1)
                        .withTarget(itemTO).withAccessType(AccessType.ALL).build())
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(stringType, itemEntity, itemTO, actor));

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();

        final Payload i1 = runtimeFixture.getDao().create(itemType, Payload.map("name", "alpha"),
                DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build());
        item1Id = i1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload i2 = runtimeFixture.getDao().create(itemType, Payload.map("name", "beta"),
                DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build());
        item2Id = i2.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
    }

    @AfterAll
    public static void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testListViaDispatcher(JudoRuntimeFixture runtimeFixture) {
        final EClass actorType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PublicActor").orElseThrow();
        final String actorFqName = AsmUtils.getClassifierFQName(actorType);

        final Map<String, Object> exchange = new HashMap<>();
        @SuppressWarnings("unchecked")
        final Collection<Payload> result = ((Collection<Map<String, Object>>) runtimeFixture.getDispatcher()
                .callOperation(actorFqName + "#_listItems", exchange)
                .get("output")).stream()
                .map(Payload::asPayload)
                .collect(Collectors.toList());

        assertThat(result, hasSize(2));
        Set<Serializable> ids = result.stream()
                .map(p -> p.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()))
                .collect(Collectors.toSet());
        assertTrue(ids.contains(item1Id));
        assertTrue(ids.contains(item2Id));
    }

    @Test
    public void testDispatchInvalidOperationThrowsException(JudoRuntimeFixture runtimeFixture) {
        assertThrows(Exception.class, () -> {
            runtimeFixture.getDispatcher().callOperation("M.NonExistent#_listFoo", new HashMap<>());
        });
    }

    @Test
    public void testListReturnsPayloadWithAttributes(JudoRuntimeFixture runtimeFixture) {
        final EClass actorType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PublicActor").orElseThrow();
        final String actorFqName = AsmUtils.getClassifierFQName(actorType);

        final Map<String, Object> exchange = new HashMap<>();
        @SuppressWarnings("unchecked")
        final Collection<Payload> result = ((Collection<Map<String, Object>>) runtimeFixture.getDispatcher()
                .callOperation(actorFqName + "#_listItems", exchange)
                .get("output")).stream()
                .map(Payload::asPayload)
                .collect(Collectors.toList());

        // Verify that returned payloads contain the "name" attribute
        List<String> names = result.stream()
                .map(p -> p.getAs(String.class, "name"))
                .sorted()
                .collect(Collectors.toList());
        assertThat(names, equalTo(Arrays.asList("alpha", "beta")));
    }
}
