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
import hu.blackbelt.judo.dao.api.IdentifierProvider;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.dispatcher.api.JudoPrincipal;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.accesspoint.ClaimType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.testcontainers.shaded.com.google.common.collect.ImmutableSet;

import java.io.Serializable;
import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class ActorAccessControlTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    private static Serializable item1Id;
    private static Serializable item2Id;
    private static Serializable item3Id;
    private static Serializable userId;

    @BeforeAll
    public static void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Entity with name and group
        final DataMember nameOfItem = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withRequired(true)
                .withMemberType(MemberType.STORED).withIdentifier(true).build();
        final DataMember groupOfItem = newDataMemberBuilder()
                .withName("group").withDataType(stringType).withMemberType(MemberType.STORED).build();

        final EntityType itemEntity = newEntityTypeBuilder()
                .withName("Item")
                .withAttributes(nameOfItem, groupOfItem)
                .build();
        useEntityType(itemEntity).withMapping(newMappingBuilder().withTarget(itemEntity).build()).build();

        // Transfer object mapped to Item
        final TransferObjectType itemTO = newTransferObjectTypeBuilder()
                .withName("ItemTO")
                .withMapping(newMappingBuilder().withTarget(itemEntity).build())
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType)
                                .withRequired(true).withMemberType(MemberType.MAPPED).withBinding(nameOfItem).build())
                .build();

        // User entity with email
        final DataMember emailOfUser = newDataMemberBuilder()
                .withName("email").withDataType(stringType).withIdentifier(true)
                .withMemberType(MemberType.STORED).withRequired(true).build();
        final EntityType userEntity = newEntityTypeBuilder()
                .withName("User")
                .withAttributes(emailOfUser)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("items").withRelationKind(RelationKind.AGGREGATION)
                        .withLower(0).withUpper(-1).withMemberType(MemberType.STORED)
                        .withTarget(itemEntity)
                        .withCreateable(true).withUpdateable(true).withDeleteable(true)
                        .build())
                .build();
        useEntityType(userEntity).withMapping(newMappingBuilder().withTarget(userEntity).build()).build();

        // User DTO
        final DataMember emailOfUserDTO = newDataMemberBuilder()
                .withName("email").withDataType(stringType).withRequired(true)
                .withMemberType(MemberType.MAPPED).withBinding(emailOfUser).build();
        final TransferObjectType userDTO = newTransferObjectTypeBuilder()
                .withName("UserDTO")
                .withMapping(newMappingBuilder().withTarget(userEntity).build())
                .withAttributes(emailOfUserDTO)
                .build();

        // Actor with ALL access
        final ActorType actorAll = newActorTypeBuilder()
                .withName("ActorAll")
                .withAnonymous(false).withKind(ActorKind.HUMAN)
                .withPrincipal(userDTO)
                .withAccesses(newAccessBuilder()
                        .withName("allItems").withLower(0).withUpper(-1)
                        .withTarget(itemTO).withAccessType(AccessType.ALL).build())
                .withClaims(newClaimBuilder().withClaimType(ClaimType.EMAIL).withAttribute(emailOfUserDTO).build())
                .build();

        // Actor with DERIVED access (only items with group='X')
        final ActorType actorDerived = newActorTypeBuilder()
                .withName("ActorDerived")
                .withAnonymous(false).withKind(ActorKind.HUMAN)
                .withPrincipal(userDTO)
                .withAccesses(newAccessBuilder()
                        .withName("filteredItems").withLower(0).withUpper(-1)
                        .withTarget(itemTO).withAccessType(AccessType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Item!filter(i | i.group == 'X')")
                        .build())
                .withClaims(newClaimBuilder().withClaimType(ClaimType.EMAIL).withAttribute(emailOfUserDTO).build())
                .build();

        // Anonymous actor with ALL access
        final ActorType anonymousActor = newActorTypeBuilder()
                .withName("AnonymousActor")
                .withAnonymous(true).withKind(ActorKind.HUMAN)
                .withAccesses(newAccessBuilder()
                        .withName("publicItems").withLower(0).withUpper(-1)
                        .withTarget(itemTO).withAccessType(AccessType.ALL).build())
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(
                stringType, itemEntity, itemTO, userEntity, userDTO,
                actorAll, actorDerived, anonymousActor
        ));

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        // Create test data
        final EClass itemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Item").orElseThrow();
        final EClass userType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".User").orElseThrow();

        final Payload i1 = runtimeFixture.getDao().create(itemType, Payload.map("name", "item1", "group", "X"),
                DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build());
        item1Id = i1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload i2 = runtimeFixture.getDao().create(itemType, Payload.map("name", "item2", "group", "Y"),
                DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build());
        item2Id = i2.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload i3 = runtimeFixture.getDao().create(itemType, Payload.map("name", "item3", "group", "X"),
                DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build());
        item3Id = i3.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload u = runtimeFixture.getDao().create(userType, Payload.map("email", "user@example.com"),
                DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build());
        userId = u.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        log.debug("Items: {}, User: {}", Arrays.asList(item1Id, item2Id, item3Id), userId);
    }

    @AfterAll
    public static void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private Set<Serializable> extractIds(Collection<Payload> payloads, IdentifierProvider idProvider) {
        return payloads.stream()
                .map(p -> p.getAs(idProvider.getType(), idProvider.getName()))
                .collect(Collectors.toSet());
    }

    private Collection<Payload> listAccess(Dispatcher dispatcher, String actorFqName, String referenceName, Principal principal) {
        final Map<String, Object> exchange = new HashMap<>();
        if (principal != null) {
            exchange.put(Dispatcher.PRINCIPAL_KEY, principal);
        }
        @SuppressWarnings("unchecked")
        final Collection<Payload> result = ((Collection<Map<String, Object>>) dispatcher
                .callOperation(actorFqName + "#_list" + referenceName, exchange)
                .get("output")).stream()
                .map(Payload::asPayload)
                .collect(Collectors.toList());
        return result;
    }

    private JudoPrincipal getPrincipal(JudoRuntimeFixture runtimeFixture, EClass actorType) {
        final EClass userDTOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".UserDTO").orElseThrow();
        final Payload user = runtimeFixture.getDao().getByIdentifier(userDTOType, userId).orElseThrow();
        return JudoPrincipal.builder()
                .name(user.getAs(String.class, "email"))
                .attributes(user)
                .client(AsmUtils.getClassifierFQName(actorType))
                .build();
    }

    @Test
    public void testAllAccessGrantsFullList(JudoRuntimeFixture runtimeFixture) {
        final EClass actorAllType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ActorAll").orElseThrow();
        final Principal principal = getPrincipal(runtimeFixture, actorAllType);

        Collection<Payload> items = listAccess(runtimeFixture.getDispatcher(),
                AsmUtils.getClassifierFQName(actorAllType), "AllItems", principal);

        Set<Serializable> ids = extractIds(items, runtimeFixture.getIdProvider());
        assertThat(ids, equalTo(ImmutableSet.of(item1Id, item2Id, item3Id)));
    }

    @Test
    public void testDerivedAccessFiltersResults(JudoRuntimeFixture runtimeFixture) {
        final EClass actorDerivedType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ActorDerived").orElseThrow();
        final Principal principal = getPrincipal(runtimeFixture, actorDerivedType);

        Collection<Payload> items = listAccess(runtimeFixture.getDispatcher(),
                AsmUtils.getClassifierFQName(actorDerivedType), "FilteredItems", principal);

        // Only items with group='X' should be returned (item1, item3)
        Set<Serializable> ids = extractIds(items, runtimeFixture.getIdProvider());
        assertThat(ids, equalTo(ImmutableSet.of(item1Id, item3Id)));
    }

    @Test
    public void testAnonymousActorListsWithoutPrincipal(JudoRuntimeFixture runtimeFixture) {
        final EClass anonymousType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".AnonymousActor").orElseThrow();

        // Anonymous — no principal needed
        Collection<Payload> items = listAccess(runtimeFixture.getDispatcher(),
                AsmUtils.getClassifierFQName(anonymousType), "PublicItems", null);

        Set<Serializable> ids = extractIds(items, runtimeFixture.getIdProvider());
        assertThat(ids, equalTo(ImmutableSet.of(item1Id, item2Id, item3Id)));
    }
}
