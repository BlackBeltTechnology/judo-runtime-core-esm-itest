package hu.blackbelt.judo.runtime.core.dao.rdbms;

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dispatcher.api.Dispatcher;
import hu.blackbelt.judo.dispatcher.api.JudoPrincipal;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.accesspoint.ClaimType;
import hu.blackbelt.judo.meta.esm.accesspoint.util.builder.ClaimBuilder;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.util.builder.EntityTypeBuilder;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newAccessBuilder;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.AGGREGATION;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.ASSOCIATION;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class TransfersMappedToTheSameEntityTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    private static final String EMAIL = "email";


    protected String getModelName() {
        return MODEL_NAME;
    }

    protected Model getModel() {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();


        final Model model = newModelBuilder().withName(getModelName()).build();

        DataMember points = newDataMemberBuilder()
                .withName("points")
                .withDataType(integerType)
                .withMemberType(STORED)
                .build();

        EntityType entityItem = EntityTypeBuilder.create()
                .withName("EntityItem")
                .withAttributes(points)
                .build();
        entityItem.setMapping(newMappingBuilder().withTarget(entityItem).build());

        DataMember name = newDataMemberBuilder()
                .withName("name")
                .withDataType(stringType)
                .withMemberType(STORED)
                .build();

        OneWayRelationMember items = newOneWayRelationMemberBuilder()
                .withName("items")
                .withTarget(entityItem)
                .withLower(0)
                .withUpper(-1)
                .withRelationKind(ASSOCIATION)
                .withMemberType(STORED)
                .build();

        EntityType entityCollector = EntityTypeBuilder.create()
                .withName("EntityCollector")
                .withAttributes(name)
                .withRelations(items)
                .build();
        entityCollector.setMapping(newMappingBuilder().withTarget(entityCollector).build());


        final TransferObjectType transferC = newTransferObjectTypeBuilder()
                .withName("TransferC")
                .withAttributes(newDataMemberBuilder()
                        .withName("points")
                        .withDataType(integerType)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.points")
                        .build()
                )
                .withMappedEntity(entityItem)
                .build();

        final TransferObjectType transferB = newTransferObjectTypeBuilder()
                .withName("TransferB")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.name")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("derivedItems")
                        .withTarget(transferC)
                        .withLower(0)
                        .withUpper(-1)
                        .withRelationKind(AGGREGATION)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.items")
                        .build()
                )
                .withMappedEntity(entityCollector)
                .build();

        final TransferObjectType transferA = newTransferObjectTypeBuilder()
                .withName("TransferA")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self.name")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("derivedSelf")
                        .withTarget(transferB)
                        .withLower(0)
                        .withUpper(1)
                        .withRelationKind(AGGREGATION)
                        .withMemberType(DERIVED)
                        .withGetterExpression("self")
                        .build()
                )
                .withMappedEntity(entityCollector)
                .build();

//        final DataMember emailOfUser = newDataMemberBuilder()
//                .withName(EMAIL)
//                .withDataType(stringType)
//                .withIdentifier(true)
//                .withMemberType(MemberType.STORED)
//                .withRequired(true)
//                .build();
//
//        final EntityType user = newEntityTypeBuilder()
//                .withName("User")
//                .withAttributes(emailOfUser)
//                .build();
//        useEntityType(user).withMapping(newMappingBuilder().withTarget(user).build()).build();
//
//        final DataMember emailOfUserDTO = newDataMemberBuilder()
//                .withName(EMAIL)
//                .withDataType(stringType)
//                .withRequired(true)
//                .withMemberType(MemberType.MAPPED)
//                .withBinding(emailOfUser)
//                .build();
//
//        final TransferObjectType userDTO = newTransferObjectTypeBuilder()
//                .withName("UserDTO")
//                .withMapping(newMappingBuilder().withTarget(user).build())
//                .withAttributes(emailOfUserDTO)
//                .build();
//
//        final ActorType actor = newActorTypeBuilder()
//                .withName("Actor")
//                .withKind(ActorKind.HUMAN)
//                .withClaims(ClaimBuilder.create()
//                        .withClaimType(ClaimType.EMAIL)
//                        .withAttribute(emailOfUserDTO)
//                        .build()
//                )
//                .withRealm("DEFAULT")
//                .withPrincipal(userDTO)
//                .withAccesses(
//                        newAccessBuilder()
//                                .withName("transferAs")
//                                .withLower(0).withUpper(-1)
//                                .withTarget(transferA)
//                                .withGetterExpression("M.EntityCollector!all()")
//                                .withCreateable(true).withUpdateable(true).withDeleteable(true)
//                                .build()
//                )
//                .build();

        model.getElements().addAll(Arrays.asList(
                stringType, integerType, entityCollector, entityItem, transferA, transferB, transferC
//                , user, userDTO, actor
        ));

        return model;
    }

    @Test
    public void test(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "Dao is not initialized");
        final String idName = runtimeFixture.getIdProvider().getName();

        final EClass entityCollectorType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityCollector").orElseThrow();
//        final EClass entityItemType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EntityItem").orElseThrow();
        final EClass transferAType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferA").orElseThrow();
//        final EClass transferBType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferB").orElseThrow();
//        final EClass transferCType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TransferC").orElseThrow();
//        final EClass actorType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Actor").orElseThrow();
//        final EClass userDTOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".UserDTO").orElseThrow();
//        final EReference derivedReference = transferAType.getEAllReferences().stream().filter(r -> "derivedSelf".equals(r.getName())).findAny().orElseThrow();
//        final EReference transferAsOfActor = actorType.getEAllReferences().stream()
//                .filter(r -> "transferAs".equals(r.getName()))
//                .findAny()
//                .orElseThrow();

        final Payload littleOne = runtimeFixture.getDao().create(entityCollectorType, map(
                "name", "The Little",
                "items", List.of(map("points", 1), map("points", 2), map("points", 3))

        ), null);
        final UUID littleOneID = littleOne.getAs(UUID.class, idName);

        // getByID
        final Payload transferAByIdentifier = runtimeFixture.getDao().getByIdentifier(transferAType, littleOneID).orElseThrow();

        assertEquals(transferAByIdentifier.getAs(UUID.class, idName), transferAByIdentifier.getAsPayload("derivedSelf").getAs(UUID.class, idName));

//        final Payload user1 = runtimeFixture.getDao().create(
//                userDTOType,
//                Payload.map(EMAIL, "user1@example.com", "point", 69),
//                DAO.QueryCustomizer.<UUID>builder()
//                    .mask(Collections.emptyMap())
//                    .build()
//        );

        // trough dispatcher access
//        JudoPrincipal principal = getPrincipal(runtimeFixture, actorType, user1.getAs(UUID.class, idName));
//        List<Payload> accessElements = new ArrayList<>(getTransferAs(runtimeFixture, actorType, principal));
//
//        assertEquals(1, accessElements.size());
//
//        assertEquals(accessElements.get(0).getAs(UUID.class, idName), accessElements.get(0).getAsPayload("derivedSelf").getAs(UUID.class, idName));

    }
//
//    private Collection<Payload> getTransferAs(JudoRuntimeFixture runtimeFixture, EClass actorType, JudoPrincipal principal) {
//        return getAccessElements(runtimeFixture.getDispatcher(),
//                AsmUtils.getClassifierFQName(actorType),
//                "TransferAs",
//                principal
//        );
//    }
//
//    private JudoPrincipal getPrincipal(JudoRuntimeFixture runtimeFixture, EClass actorType, UUID id) {
//        final Payload actor = runtimeFixture.getDao().getByIdentifier(actorType, id).orElseThrow();
//
//        return JudoPrincipal.builder().name(actor.getAs(String.class, EMAIL))
//                .attributes(actor)
//                .client(AsmUtils.getClassifierFQName(actorType))
//                .build();
//    }
//
//    private Collection<Payload> getAccessElements(Dispatcher dispatcher, final String actorFqName, final String referenceName, final Principal principal) {
//        final Map<String, Object> exchange = new HashMap<>();
//        if (principal != null) {
//            exchange.put(Dispatcher.PRINCIPAL_KEY, principal);
//
//            Map<String, Object> inputMap = new HashMap<>();
//            inputMap.put("_orderBy", new ArrayList<>());
//            inputMap.put("_seek", new HashMap<>(Map.of("limit", 11)));
//
//            exchange.put("input", inputMap);
//            exchange.put("__exposed", true);
//        }
//
//
//        @SuppressWarnings("unchecked") final Collection<Payload> result = ((Collection<Map<String, Object>>) dispatcher
//                .callOperation(actorFqName + "#_list" + referenceName, exchange)
//                .get("output")).stream()
//                .map(Payload::asPayload)
//                .collect(Collectors.toList());
//
//        log.debug("Result of {}._list{} by {}: {}", new Object[]{actorFqName, referenceName, principal != null ? principal.getName() : "ANONYMOUS", result});
//
//        return result;
//    }
}

