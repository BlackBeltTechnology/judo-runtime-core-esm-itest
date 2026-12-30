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
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.Primitive;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Aggregations and object selectors of a collection that starts from all records of a type and uses {@code self} in its
 * filter. Several owners are loaded together: each of them must have its own result.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class SelfInCollectionAggregationTest {

    private static final String MODEL_NAME = "M";
    private static final String ENTITY_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";
    private static final String SAME_COLOR = "M::Ball!filter(b | b.color == self.color)";

    private final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
    private final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
    private final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

    private final Map<String, Serializable> users = new HashMap<>();

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final DataMember nameOfBall = stored("name", stringType);
        final EntityType ball = entity(newEntityTypeBuilder().withName("Ball")
                .withAttributes(nameOfBall, stored("color", stringType), stored("size", integerType)).build());
        final TransferObjectType ballTO = newTransferObjectTypeBuilder().withName("BallTO")
                .withMapping(newMappingBuilder().withTarget(ball).build()).withAttributes(mapped(nameOfBall)).build();

        final DataMember countOfOffice = derived("matching", integerType, SAME_COLOR + "!count()");
        final OneWayRelationMember anyOfOffice = anyBall(ball);
        final EntityType office = entity(newEntityTypeBuilder().withName("Office")
                .withAttributes(stored("color", stringType), countOfOffice).withRelations(anyOfOffice).build());
        useEntityType(office).withRelations(newOneWayRelationMemberBuilder().withName("parent").withLower(0).withUpper(1)
                .withTarget(office).withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build()).build();
        final TransferObjectType officeTO = newTransferObjectTypeBuilder().withName("OfficeTO")
                .withMapping(newMappingBuilder().withTarget(office).build())
                .withAttributes(mapped(countOfOffice)).withRelations(mapped(anyOfOffice, ballTO)).build();

        final EntityType person = entity(newEntityTypeBuilder().withName("Person").withAbstract_(true)
                .withAttributes(stored("nick", stringType)).build());

        final DataMember email = stored("email", stringType);
        final OneWayRelationMember officeOfUser = newOneWayRelationMemberBuilder().withName("office").withLower(0).withUpper(1)
                .withTarget(office).withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final OneWayRelationMember favourites = newOneWayRelationMemberBuilder().withName("favourites").withLower(0).withUpper(-1)
                .withTarget(ball).withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        final OneWayRelationMember anyOfUser = anyBall(ball);
        final List<DataMember> aggregations = List.of(
                derived("matching", integerType, SAME_COLOR + "!count()"),
                derived("sumOfSizes", integerType, SAME_COLOR + "!sum(b | b.size)"),
                derived("maxOfSizes", integerType, SAME_COLOR + "!max(b | b.size)"),
                derived("nameOfAny", stringType, "M::Ball!filter(b | b.color == self.color and b.size == 1)!any().name"),
                derived("inherited", integerType, "M::Ball!filter(b | b.color == self.nick)!count()"),
                derived("viaRelation", integerType, "M::Ball!filter(b | b.color == self.office.color)!count()"),
                derived("larger", integerType, "M::Ball!filter(b | b.size > self.favourites!count())!count()"),
                derived("hasMatching", booleanType, SAME_COLOR + "!count() > 1"),
                derived("twoCounts", integerType, SAME_COLOR + "!count() + M::Ball!filter(b | b.color == self.nick)!count() * 10"),
                derived("viaTwoRelations", integerType, "M::Ball!filter(b | b.color == self.office.parent.color)!count()"),
                derived("nested", integerType, "M::Ball!filter(b | M::Ball!filter(c | c.color == self.color)!count() > 1)!count()"),
                derived("plain", integerType, "M::Ball!filter(b | b.color == 'YELLOW')!count()"));
        final EntityType user = entity(newEntityTypeBuilder().withName("User")
                .withGeneralizations(newGeneralizationBuilder().withTarget(person).build())
                .withAttributes(email, stored("color", stringType)).withAttributes(aggregations)
                .withRelations(officeOfUser, favourites, anyOfUser).build());
        final TransferObjectType userTO = newTransferObjectTypeBuilder().withName("UserTO")
                .withMapping(newMappingBuilder().withTarget(user).build())
                .withAttributes(mapped(email))
                .withAttributes(aggregations.stream().map(SelfInCollectionAggregationTest::mapped).collect(Collectors.toList()))
                .withRelations(mapped(officeOfUser, officeTO), mapped(anyOfUser, ballTO)).build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(stringType, integerType, booleanType, ball, ballTO, office, officeTO, person, user, userTO));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final Payload y1 = create(runtimeFixture, "Ball", Payload.map("name", "y1", "color", "YELLOW", "size", 1));
        create(runtimeFixture, "Ball", Payload.map("name", "y2", "color", "YELLOW", "size", 2));
        create(runtimeFixture, "Ball", Payload.map("name", "r1", "color", "RED", "size", 1));
        final Payload redOffice = create(runtimeFixture, "Office", Payload.map("color", "RED",
                "parent", create(runtimeFixture, "Office", Payload.map("color", "YELLOW"))));
        user(runtimeFixture, Payload.map("email", "yellow", "color", "YELLOW", "nick", "RED", "office", redOffice, "favourites", List.of(y1)));
        user(runtimeFixture, Payload.map("email", "red", "color", "RED", "nick", "YELLOW"));
        user(runtimeFixture, Payload.map("email", "empty"));
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testAttributesOfSeveralOwners(JudoRuntimeFixture runtimeFixture) {
        assertAttribute(runtimeFixture, "matching", 2, 1, 0);
        assertAttribute(runtimeFixture, "sumOfSizes", 3, 1, null);
        assertAttribute(runtimeFixture, "maxOfSizes", 2, 1, null);
        assertAttribute(runtimeFixture, "nameOfAny", "y1", "r1", null);
        assertAttribute(runtimeFixture, "inherited", 1, 2, 0);
        assertAttribute(runtimeFixture, "viaRelation", 1, 0, 0);
        assertAttribute(runtimeFixture, "larger", 1, 3, 3);
        assertAttribute(runtimeFixture, "hasMatching", true, false, false);
        assertAttribute(runtimeFixture, "twoCounts", 12, 21, 0);
        assertAttribute(runtimeFixture, "viaTwoRelations", 2, 0, 0);
        assertAttribute(runtimeFixture, "nested", 3, 0, 0);
        assertAttribute(runtimeFixture, "plain", 2, 2, 2);
    }

    @Test
    public void testObjectSelectorOfSeveralOwners(JudoRuntimeFixture runtimeFixture) {
        final Map<String, Object> names = new TreeMap<>();
        for (Payload user : runtimeFixture.getDao().getAllOf(userTO(runtimeFixture))) {
            names.put((String) user.get("email"), nameOf(user.getAsPayload("anyBall")));
        }
        assertThat(names, equalTo(expected("y1", "r1", null)));
    }

    @Test
    public void testEmbeddedOwner(JudoRuntimeFixture runtimeFixture) {
        for (Payload user : runtimeFixture.getDao().getAllOf(userTO(runtimeFixture))) {
            final Payload office = user.getAsPayload("office");
            assertThat(office != null, equalTo("yellow".equals(user.get("email"))));
            if (office != null) {
                assertThat(office.get("matching"), equalTo(1));
                assertThat(nameOf(office.getAsPayload("anyBall")), equalTo("r1"));
            }
        }
    }

    @Test
    public void testFilterAndOrderByAggregation(JudoRuntimeFixture runtimeFixture) {
        assertThat(search(runtimeFixture, DAO.QueryCustomizer.<Serializable>builder().filter("this.matching > 0").build()),
                equalTo(List.of("red", "yellow")));
        assertThat(search(runtimeFixture, DAO.QueryCustomizer.<Serializable>builder().filter("this.matching == 2").build()),
                equalTo(List.of("yellow")));
        assertThat(search(runtimeFixture, DAO.QueryCustomizer.<Serializable>builder().filter("this.plain == 2").build()),
                equalTo(List.of("empty", "red", "yellow")));
        assertThat(search(runtimeFixture, DAO.QueryCustomizer.<Serializable>builder().filter("this.viaRelation == 1").build()),
                equalTo(List.of("yellow")));
        assertThat(search(runtimeFixture, DAO.QueryCustomizer.<Serializable>builder().filter("this.inherited > this.matching").build()),
                equalTo(List.of("red")));
        final EAttribute matching = userTO(runtimeFixture).getEAllAttributes().stream()
                .filter(a -> "matching".equals(a.getName())).findAny().orElseThrow();
        assertThat(runtimeFixture.getDao().search(userTO(runtimeFixture), DAO.QueryCustomizer.<Serializable>builder()
                        .orderByList(List.of(DAO.OrderBy.builder().attribute(matching).descending(true).build()))
                        .seek(DAO.Seek.builder().limit(2).build()).build()).stream()
                .map(u -> u.get("email")).collect(Collectors.toList()), equalTo(List.of("yellow", "red")));
        assertThat(runtimeFixture.getDao().countAllOf(userTO(runtimeFixture)), equalTo(3L));
    }

    private void assertAttribute(JudoRuntimeFixture runtimeFixture, String name, Object ofYellow, Object ofRed, Object ofEmpty) {
        final Map<String, Object> together = new TreeMap<>();
        runtimeFixture.getDao().getAllOf(userTO(runtimeFixture)).forEach(u -> together.put((String) u.get("email"), u.get(name)));
        assertThat(name, together, equalTo(expected(ofYellow, ofRed, ofEmpty)));

        final Map<String, Object> separately = new TreeMap<>();
        users.forEach((email, id) -> separately.put(email,
                runtimeFixture.getDao().getByIdentifier(userTO(runtimeFixture), id).orElseThrow().get(name)));
        assertThat(name, separately, equalTo(expected(ofYellow, ofRed, ofEmpty)));
    }

    private static Map<String, Object> expected(Object ofYellow, Object ofRed, Object ofEmpty) {
        final Map<String, Object> result = new TreeMap<>();
        result.put("yellow", ofYellow);
        result.put("red", ofRed);
        result.put("empty", ofEmpty);
        return result;
    }

    private static List<String> search(JudoRuntimeFixture runtimeFixture, DAO.QueryCustomizer customizer) {
        return runtimeFixture.getDao().search(userTO(runtimeFixture), customizer).stream()
                .map(u -> (String) u.get("email")).sorted().collect(Collectors.toList());
    }

    private static Object nameOf(Payload ball) {
        return ball != null ? ball.get("name") : null;
    }

    private static EClass userTO(JudoRuntimeFixture runtimeFixture) {
        return runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".UserTO").orElseThrow();
    }

    private void user(JudoRuntimeFixture runtimeFixture, Payload payload) {
        users.put((String) payload.get("email"),
                (Serializable) create(runtimeFixture, "User", payload).get(runtimeFixture.getIdProvider().getName()));
    }

    private static Payload create(JudoRuntimeFixture runtimeFixture, String entityName, Payload payload) {
        final EClass type = runtimeFixture.getAsmUtils().getClassByFQName(ENTITY_PACKAGE + "." + entityName).orElseThrow();
        final String id = runtimeFixture.getIdProvider().getName();
        return Payload.map(id, runtimeFixture.getDao().create(type, payload, null).get(id));
    }

    private static EntityType entity(EntityType entity) {
        return useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();
    }

    private static OneWayRelationMember anyBall(EntityType ball) {
        return newOneWayRelationMemberBuilder().withName("anyBall").withLower(0).withUpper(1).withTarget(ball)
                .withMemberType(MemberType.DERIVED).withRelationKind(RelationKind.ASSOCIATION)
                .withGetterExpression("M::Ball!filter(b | b.color == self.color and b.size == 1)!any()").build();
    }

    private static OneWayRelationMember mapped(OneWayRelationMember binding, TransferObjectType target) {
        return newOneWayRelationMemberBuilder().withName(binding.getName()).withLower(0).withUpper(1).withTarget(target)
                .withMemberType(MemberType.MAPPED).withBinding(binding).withRelationKind(RelationKind.AGGREGATION).build();
    }

    private static DataMember stored(String name, Primitive type) {
        return newDataMemberBuilder().withName(name).withDataType(type).withMemberType(MemberType.STORED).build();
    }

    private static DataMember derived(String name, Primitive type, String getter) {
        return newDataMemberBuilder().withName(name).withDataType(type).withMemberType(MemberType.DERIVED).withGetterExpression(getter).build();
    }

    private static DataMember mapped(DataMember binding) {
        return newDataMemberBuilder().withName(binding.getName()).withDataType(binding.getDataType())
                .withMemberType(MemberType.MAPPED).withBinding(binding).build();
    }
}
