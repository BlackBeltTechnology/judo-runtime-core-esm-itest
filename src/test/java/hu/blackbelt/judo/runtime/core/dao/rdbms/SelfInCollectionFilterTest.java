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
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.accesspoint.ClaimType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.meta.esm.type.Primitive;
import java.util.LinkedHashMap;
import java.util.List;
import java.io.Serializable;
import org.eclipse.emf.ecore.EReference;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newBooleanTypeBuilder;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The filter of a collection over all records of a type uses {@code self}: the principal in an access of an actor, the owner
 * in a DERIVED relation. Expressions that start from {@code self} are listed as well, their result must be the same.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class SelfInCollectionFilterTest {

    private static final String MODEL_NAME = "M";
    private static final String ENTITY_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";
    private static final Map<String, String> GETTERS = new LinkedHashMap<>();
    private static final Set<String> WITHOUT_SELF = Set.of("plain", "ofBoxes", "ofFilteredBoxes", "ofFilteredUser", "ofAnyUser");
    private static final Map<String, String> OF_YELLOW_USER = new LinkedHashMap<>();
    private static final Map<String, String> OF_RED_USER = new LinkedHashMap<>();
    static {
        getter("plain", "M::Ball!filter(b | b.color == 'YELLOW')", "y1,y2", "y1,y2");
        getter("viaSelf", "self.favourites!filter(b | b.color == self.color)", "y1", "");
        getter("flag", "M::Ball!filter(b | b.color == 'YELLOW' and self.canSeeYellow)", "y1,y2", "");
        getter("onlySelf", "M::Ball!filter(b | self.canSeeYellow)", "boxed,r1,y1,y2", "");
        getter("attr", "M::Ball!filter(b | b.color == self.color)", "y1,y2", "r1");
        getter("viaRelation", "M::Ball!filter(b | b.color == self.office.color)", "r1", "");
        getter("viaTwoRelations", "M::Ball!filter(b | b.color == self.office.parent.color)", "boxed", "");
        getter("inheritedOfSelf", "M::Ball!filter(b | b.color == self.nick)", "r1", "y1,y2");
        getter("inheritedOfBoth", "M::Ball!filter(b | b.label == self.nick)", "y1", "r1");
        getter("relationOfBoth", "M::Ball!filter(b | b.box.color == self.office.color)", "boxed", "");
        getter("sorted", "M::Ball!filter(b | b.color == self.color)!sort(b | b.name DESC)", "y2,y1", "r1");
        getter("chained", "M::Ball!filter(b | b.color == self.color)!filter(c | c.label != self.nick)", "y2", "");
        getter("countOfSelf", "M::Ball!filter(b | b.color == self.color and self.favourites!count() > 0)", "y1,y2", "");
        getter("countOfSelfViaSelf", "self.favourites!filter(b | self.favourites!count() > 0)", "r1,y1", "");
        getter("countCompared", "M::Ball!filter(b | b.color == self.color and self.favourites!count() == 2)", "y1,y2", "");
        getter("countWithFilter", "M::Ball!filter(b | self.favourites!filter(f | f.color == 'RED')!count() == 1)", "boxed,r1,y1,y2", "");
        getter("existsOfSelf", "M::Ball!filter(b | self.favourites!exists(f | f.name == b.name))", "r1,y1", "");
        getter("containsOfSelf", "M::Ball!filter(b | self.favourites!contains(b))", "r1,y1", "");
        getter("derivedInDerived", "self.sameColor", "y1,y2", "r1");
        getter("derivedOfOffice", "self.office.officeBalls", "r1", "");
        getter("nestedSelf", "M::Ball!filter(b | M::Ball!filter(c | c.color == self.color)!count() > 1)", "boxed,r1,y1,y2", "");
        getter("nestedInRelation", "self.favourites!filter(b | M::Ball!filter(c | c.color == self.color)!count() > 1)", "r1,y1", "");
        // navigation from all records
        getter("ofBoxes", "M::Box.balls", "r1,y1,y2", "r1,y1,y2");
        getter("ofFilteredBoxes", "M::Box!filter(x | x.color == 'RED').balls", "y1,y2", "y1,y2");
        getter("ofBoxesOfSelf", "M::Box!filter(x | x.color == self.color).balls", "r1", "y1,y2");
        getter("ofFilteredUser", "M::User!filter(u | u.email == 'yellow').favourites", "r1,y1", "r1,y1");
        getter("ofPrincipal", "M::User!filter(u | u.email == self.email).favourites", "r1,y1", "");
        getter("ofInherited", "M::User!filter(u | u.nick == self.nick).favourites", "r1,y1", "");
        getter("ofAnyUser", "M::User!filter(u | u.email == 'yellow')!any().favourites", "r1,y1", "r1,y1");
        GETTERS.put("nestedOuter", "M::Ball!filter(b | M::Ball!filter(c | c.color == b.color)!count() > 1)");
        GETTERS.put("nestedBoth", "M::Ball!filter(b | M::Ball!filter(c | c.color == self.color and c.name != b.name)!count() > 1)");
        getter("negated", "M::Ball!filter(b | not (b.color == self.color))", "boxed,r1", "boxed,y1,y2");
    }

    private static void getter(String access, String expression, String ofYellowUser, String ofRedUser) {
        GETTERS.put(access, expression);
        OF_YELLOW_USER.put(access, ofYellowUser);
        OF_RED_USER.put(access, ofRedUser);
    }

    private static OneWayRelationMember relation(String name, int upper, EntityType target) {
        return newOneWayRelationMemberBuilder().withName(name).withLower(0).withUpper(upper).withTarget(target)
                .withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build();
    }

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final EntityType toy = newEntityTypeBuilder().withName("Toy").withAbstract_(true).withAttributes(storedAttribute("label", stringType)).build();
        useEntityType(toy).withMapping(newMappingBuilder().withTarget(toy).build()).build();
        final EntityType box = newEntityTypeBuilder().withName("Box").withAttributes(storedAttribute("color", stringType)).build();
        useEntityType(box).withMapping(newMappingBuilder().withTarget(box).build()).build();
        final DataMember nameOfBall = storedAttribute("name", stringType);
        final DataMember colorOfBall = storedAttribute("color", stringType);
        final EntityType ball = newEntityTypeBuilder().withName("Ball").withGeneralizations(newGeneralizationBuilder().withTarget(toy).build())
                .withAttributes(nameOfBall, colorOfBall).withRelations(relation("box", 1, box)).build();
        useEntityType(ball).withMapping(newMappingBuilder().withTarget(ball).build()).build();
        useEntityType(box).withRelations(relation("balls", -1, ball)).build();
        final TransferObjectType ballTO = newTransferObjectTypeBuilder().withName("BallTO")
                .withMapping(newMappingBuilder().withTarget(ball).build()).withAttributes(mappedAttribute(nameOfBall), mappedAttribute(colorOfBall)).build();

        final EntityType office = newEntityTypeBuilder().withName("Office").withAttributes(storedAttribute("color", stringType)).build();
        useEntityType(office).withMapping(newMappingBuilder().withTarget(office).build()).build();
        final OneWayRelationMember officeBalls = newOneWayRelationMemberBuilder().withName("officeBalls")
                .withLower(0).withUpper(-1).withTarget(ball).withMemberType(MemberType.DERIVED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression("M::Ball!filter(b | b.color == self.color and self.parent.color == 'BLUE' and self.shown!count() == 1)").build();
        useEntityType(office).withRelations(relation("parent", 1, office), relation("shown", -1, ball)).build();
        useEntityType(office).withRelations(officeBalls).build();
        final TransferObjectType officeTO = newTransferObjectTypeBuilder().withName("OfficeTO")
                .withMapping(newMappingBuilder().withTarget(office).build())
                .withRelations(newOneWayRelationMemberBuilder().withName("officeBalls").withLower(0).withUpper(-1).withTarget(ballTO)
                        .withMemberType(MemberType.MAPPED).withBinding(officeBalls)
                        .withRelationKind(RelationKind.AGGREGATION).build()).build();
        final OneWayRelationMember officeOfUser = relation("office", 1, office);
        final EntityType person = newEntityTypeBuilder().withName("Person").withAbstract_(true).withAttributes(storedAttribute("nick", stringType)).build();
        useEntityType(person).withMapping(newMappingBuilder().withTarget(person).build()).build();
        final DataMember emailOfUser = storedAttribute("email", stringType);
        useDataMember(emailOfUser).withIdentifier(true).withRequired(true).build();
        final OneWayRelationMember derived = newOneWayRelationMemberBuilder().withName("sameColor")
                .withLower(0).withUpper(-1).withTarget(ball).withMemberType(MemberType.DERIVED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression("M::Ball!filter(b | b.color == self.color)").build();
        final EntityType user = newEntityTypeBuilder().withName("User").withGeneralizations(newGeneralizationBuilder().withTarget(person).build())
                .withAttributes(emailOfUser, storedAttribute("canSeeYellow", booleanType), storedAttribute("color", stringType))
                .withRelations(officeOfUser, relation("favourites", -1, ball)).build();
        useEntityType(user).withRelations(derived).build();
        useEntityType(user).withMapping(newMappingBuilder().withTarget(user).build()).build();
        final DataMember emailOfUserDTO = mappedAttribute(emailOfUser);
        useDataMember(emailOfUserDTO).withRequired(true).build();
        final TransferObjectType userDTO = newTransferObjectTypeBuilder().withName("UserDTO")
                .withMapping(newMappingBuilder().withTarget(user).build()).withAttributes(emailOfUserDTO)
                .withRelations(newOneWayRelationMemberBuilder().withName("sameColor").withLower(0).withUpper(-1).withTarget(ballTO)
                        .withMemberType(MemberType.MAPPED).withBinding(derived)
                        .withRelationKind(RelationKind.AGGREGATION).build(),
                        newOneWayRelationMemberBuilder().withName("office").withLower(0).withUpper(1).withTarget(officeTO)
                        .withMemberType(MemberType.MAPPED).withBinding(officeOfUser)
                        .withRelationKind(RelationKind.AGGREGATION).build()).build();

        final ActorType actor = newActorTypeBuilder().withName("BallActor").withAnonymous(false).withKind(ActorKind.HUMAN)
                .withPrincipal(userDTO)
                .withClaims(newClaimBuilder().withClaimType(ClaimType.EMAIL).withAttribute(emailOfUserDTO).build()).build();
        GETTERS.forEach((name, getter) -> useActorType(actor).withAccesses(newAccessBuilder().withName(name).withLower(0).withUpper(-1)
                .withTarget(ballTO).withAccessType(AccessType.DERIVED).withCreateable(true).withGetterExpression(getter).build()).build());

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(stringType, booleanType, toy, box, ball, ballTO, office, officeTO, person, user, userDTO, actor));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final Object y1 = create(runtimeFixture, "Ball", Payload.map("name", "y1", "color", "YELLOW", "label", "RED"));
        final Object y2 = create(runtimeFixture, "Ball", Payload.map("name", "y2", "color", "YELLOW", "label", "GREEN"));
        final Object r1 = create(runtimeFixture, "Ball", Payload.map("name", "r1", "color", "RED", "label", "YELLOW"));
        final Object yBox = create(runtimeFixture, "Box", Payload.map("color", "YELLOW", "balls", List.of(ref(runtimeFixture, r1))));
        final Object rBox = create(runtimeFixture, "Box", Payload.map("color", "RED", "balls", List.of(ref(runtimeFixture, y1), ref(runtimeFixture, y2))));
        create(runtimeFixture, "Ball", Payload.map("name", "boxed", "color", "BLUE", "box", ref(runtimeFixture, rBox)));
        final Object redOffice = create(runtimeFixture, "Office", Payload.map("color", "RED", "shown", List.of(ref(runtimeFixture, y1)), "parent", ref(runtimeFixture, create(runtimeFixture, "Office", Payload.map("color", "BLUE")))));
        create(runtimeFixture, "User", Payload.map("email", "yellow", "canSeeYellow", true, "color", "YELLOW", "nick", "RED",
                "office", ref(runtimeFixture, redOffice), "favourites", List.of(ref(runtimeFixture, y1), ref(runtimeFixture, r1))));
        create(runtimeFixture, "User", Payload.map("email", "red", "canSeeYellow", false, "color", "RED", "nick", "YELLOW"));
        create(runtimeFixture, "User", Payload.map("email", "empty"));
    }

    private static Payload ref(JudoRuntimeFixture f, Object id) {
        return Payload.map(f.getIdProvider().getName(), id);
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testAccessesOfUsersWithDifferentAttributes(JudoRuntimeFixture runtimeFixture) {
        for (String access : OF_YELLOW_USER.keySet()) {
            assertThat(access, list(runtimeFixture, access, "yellow"), equalTo(names(OF_YELLOW_USER.get(access))));
            assertThat(access, list(runtimeFixture, access, "red"), equalTo(names(OF_RED_USER.get(access))));
            // undefined attributes: nothing is listed, not even by the negated filter
            assertThat(access, list(runtimeFixture, access, "empty"), equalTo(names(WITHOUT_SELF.contains(access) ? OF_RED_USER.get(access) : "")));
        }
    }

    @Test
    public void testNestedFilterUsesOuterRecord(JudoRuntimeFixture runtimeFixture) {
        assertThat(list(runtimeFixture, "nestedOuter", "yellow"), equalTo(names("y1,y2")));

        Throwable cause = assertThrows(RuntimeException.class, () -> list(runtimeFixture, "nestedBoth", "yellow"));
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        assertThat(cause.getMessage(), equalTo("Expression of Ball records uses more than one outer record (User, Ball)"));
    }

    @Test
    public void testCreateThroughAccessIsCheckedForTheCurrentUser(JudoRuntimeFixture runtimeFixture) {
        final Payload ball = Payload.map("name", "new", "color", "YELLOW");
        assertThrows(RuntimeException.class, () -> call(runtimeFixture, "_createInstanceAttr", "red", Map.of("input", ball)));
        assertThat(list(runtimeFixture, "attr", "yellow"), equalTo(names("y1,y2")));
        call(runtimeFixture, "_createInstanceAttr", "yellow", Map.of("input", ball));
        assertThat(list(runtimeFixture, "attr", "yellow"), equalTo(names("new,y1,y2")));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testDerivedRelationOfSeveralOwners(JudoRuntimeFixture runtimeFixture) {
        final Map<String, List<String>> ballsOfUsers = new HashMap<>();
        final Map<String, List<String>> ballsOfOffices = new HashMap<>();
        for (Payload user : runtimeFixture.getDao().getAllOf(userDTO(runtimeFixture))) {
            ballsOfUsers.put((String) user.get("email"), sortedNames((Collection<Payload>) user.get("sameColor")));
            final Payload office = user.getAsPayload("office");
            if (office != null) {
                ballsOfOffices.put((String) user.get("email"), sortedNames((Collection<Payload>) office.get("officeBalls")));
            }
        }
        assertThat(ballsOfUsers, equalTo(Map.of("yellow", names("y1,y2"), "red", names("r1"), "empty", names(""))));
        assertThat(ballsOfOffices, equalTo(Map.of("yellow", names("r1"))));
    }

    @Test
    public void testSearchPageAndCount(JudoRuntimeFixture runtimeFixture) {
        final EReference sameColor = userDTO(runtimeFixture).getEAllReferences().stream()
                .filter(r -> "sameColor".equals(r.getName())).findAny().orElseThrow();
        final Map<String, Serializable> users = new HashMap<>();
        runtimeFixture.getDao().getAllOf(userDTO(runtimeFixture)).forEach(u ->
                users.put((String) u.get("email"), (Serializable) u.get(runtimeFixture.getIdProvider().getName())));

        final DAO.QueryCustomizer onlyY1 = DAO.QueryCustomizer.<Serializable>builder().filter("this.name == 'y1'").build();
        assertThat(sortedNames(runtimeFixture.getDao().searchNavigationResultAt(users.get("yellow"), sameColor, onlyY1)), equalTo(names("y1")));
        assertThat(sortedNames(runtimeFixture.getDao().searchNavigationResultAt(users.get("red"), sameColor, onlyY1)), equalTo(names("")));

        final DAO.QueryCustomizer firstPage = DAO.QueryCustomizer.<Serializable>builder().seek(DAO.Seek.builder().limit(1).build()).build();
        final List<String> page = sortedNames(runtimeFixture.getDao().searchNavigationResultAt(users.get("yellow"), sameColor, firstPage));
        assertThat(page.size(), equalTo(1));
        assertTrue(names("y1,y2").containsAll(page), "Page has a record of another user: " + page);

        assertThat(runtimeFixture.getDao().countNavigationResultAt(users.get("yellow"), sameColor, null), equalTo(2L));
        assertThat(runtimeFixture.getDao().countNavigationResultAt(users.get("red"), sameColor, null), equalTo(1L));
        assertThat(runtimeFixture.getDao().countNavigationResultAt(users.get("empty"), sameColor, null), equalTo(0L));
        assertThat(runtimeFixture.getDao().countNavigationResultAt(users.get("red"), sameColor, onlyY1), equalTo(0L));
    }

    private static EClass userDTO(JudoRuntimeFixture runtimeFixture) {
        return runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".UserDTO").orElseThrow();
    }

    private static List<String> names(String commaSeparated) {
        return commaSeparated.isEmpty() ? List.of() : Arrays.asList(commaSeparated.split(","));
    }

    private static List<String> sortedNames(Collection<? extends Map<String, Object>> balls) {
        return balls.stream().map(b -> (String) b.get("name")).sorted().collect(Collectors.toList());
    }

    private static DataMember storedAttribute(String name, Primitive type) {
        return newDataMemberBuilder().withName(name).withDataType(type).withMemberType(MemberType.STORED).build();
    }

    private static DataMember mappedAttribute(DataMember binding) {
        return newDataMemberBuilder().withName(binding.getName()).withDataType(binding.getDataType())
                .withMemberType(MemberType.MAPPED).withBinding(binding).build();
    }

    private static Object create(JudoRuntimeFixture runtimeFixture, String entityName, Payload payload) {
        final EClass type = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_PACKAGE + "." + entityName).orElseThrow();
        return runtimeFixture.getDao().create(type, payload, null).get(runtimeFixture.getIdProvider().getName());
    }

    @SuppressWarnings("unchecked")
    private static List<String> list(JudoRuntimeFixture runtimeFixture, String access, String email) {
        final Collection<Map<String, Object>> result = (Collection<Map<String, Object>>) call(runtimeFixture,
                "_list" + access.substring(0, 1).toUpperCase() + access.substring(1), email, Map.of()).get("output");
        return "sorted".equals(access)
                ? result.stream().map(b -> (String) b.get("name")).collect(Collectors.toList())
                : sortedNames(result);
    }

    private static Map<String, Object> call(JudoRuntimeFixture runtimeFixture, String operation, String email, Map<String, Object> parameters) {
        final String actor = AsmUtils.getClassifierFQName(
                runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".BallActor").orElseThrow());
        final Map<String, Object> exchange = new HashMap<>(parameters);
        exchange.put("__exposed", true); // as REST calls do: the context of the previous call is dropped
        exchange.put(Dispatcher.PRINCIPAL_KEY, JudoPrincipal.builder()
                .name(email).client(actor).attributes(Map.of("email", email)).build());
        return runtimeFixture.getDispatcher().callOperation(actor + "#" + operation, exchange);
    }
}
