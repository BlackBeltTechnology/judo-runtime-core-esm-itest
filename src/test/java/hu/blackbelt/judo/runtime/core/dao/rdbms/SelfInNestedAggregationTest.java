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
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.Primitive;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Aggregations and nested queries inside of a lambda that belong to the listed record: their filter uses the owner of the relation
 * ({@code self}, JNG-6565), they do not repeat the listed records (JNG-6567) and they can be a sort key (JNG-6568).
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class SelfInNestedAggregationTest {
    private static final String PACKAGE = "M._default_transferobjecttypes.";
    private final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
    private final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

    static Stream<Arguments> cases() {
        return Stream.of(
            Arguments.of("allExistsPlain", "M::User!filter(u | u.favourites!exists(b | b.color == 'Y'))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[ann, bob]}"),
            Arguments.of("ownExistsPlain", "self.office.workers!filter(u | u.favourites!exists(b | b.color == 'Y'))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allExistsNot", "M::User!filter(u | not u.favourites!exists(b | b.color == 'R'))!sort(u | u.name ASC)", "{ann=[bob, cat], bob=[bob, cat], cat=[bob, cat]}"),
            Arguments.of("ownExistsNot", "self.office.workers!filter(u | not u.favourites!exists(b | b.color == 'R'))!sort(u | u.name ASC)", "{ann=[bob], bob=[bob], cat=[]}"),
            Arguments.of("allExistsOfRelation", "M::User!filter(u | u.office.balls!exists(b | b.color == 'Y'))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[ann, bob]}"),
            Arguments.of("ownExistsOfRelation", "self.office.workers!filter(u | u.office.balls!exists(b | b.color == 'Y'))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allExistsTwice", "M::User!filter(u | u.favourites!exists(b | b.color == 'R') and u.office.balls!exists(b | b.color == 'R'))!sort(u | u.name ASC)", "{ann=[ann], bob=[ann], cat=[ann]}"),
            Arguments.of("ownExistsTwice", "self.office.workers!filter(u | u.favourites!exists(b | b.color == 'R') and u.office.balls!exists(b | b.color == 'R'))!sort(u | u.name ASC)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allContains", "M::User!filter(u | u.favourites!contains(M::Ball!filter(b | b.name == 'y1')!any()))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[ann, bob]}"),
            Arguments.of("ownContains", "self.office.workers!filter(u | u.favourites!contains(M::Ball!filter(b | b.name == 'y1')!any()))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortExistsPlain", "M::User!sort(u | u.favourites!exists(b | b.color == 'R') DESC, u.name DESC)", "{ann=[ann, cat, bob], bob=[ann, cat, bob], cat=[ann, cat, bob]}"),
            Arguments.of("ownSortExistsPlain", "self.office.workers!sort(u | u.favourites!exists(b | b.color == 'R') DESC, u.name DESC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortExistsAsc", "M::User!sort(u | u.favourites!exists(b | b.color == 'R') ASC, u.name ASC)", "{ann=[bob, cat, ann], bob=[bob, cat, ann], cat=[bob, cat, ann]}"),
            Arguments.of("ownSortExistsAsc", "self.office.workers!sort(u | u.favourites!exists(b | b.color == 'R') ASC, u.name ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortNotExists", "M::User!sort(u | not u.favourites!exists(b | b.color == 'R') DESC, u.name ASC)", "{ann=[bob, cat, ann], bob=[bob, cat, ann], cat=[bob, cat, ann]}"),
            Arguments.of("ownSortNotExists", "self.office.workers!sort(u | not u.favourites!exists(b | b.color == 'R') DESC, u.name ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortExistsOfRelation", "M::User!sort(u | u.office.balls!exists(b | b.color == 'R') ASC, u.name ASC)", "{ann=[cat, ann, bob], bob=[cat, ann, bob], cat=[cat, ann, bob]}"),
            Arguments.of("ownSortExistsOfRelation", "self.office.workers!sort(u | u.office.balls!exists(b | b.color == 'R') ASC, u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortForAll", "M::User!sort(u | u.favourites!forAll(b | b.color == 'R') ASC, u.name ASC)", "{ann=[ann, bob, cat], bob=[ann, bob, cat], cat=[ann, bob, cat]}"),
            Arguments.of("ownSortForAll", "self.office.workers!sort(u | u.favourites!forAll(b | b.color == 'R') ASC, u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortForAllDesc", "M::User!sort(u | u.favourites!forAll(b | b.color == 'Y') DESC, u.name DESC)", "{ann=[cat, bob, ann], bob=[cat, bob, ann], cat=[cat, bob, ann]}"),
            Arguments.of("ownSortForAllDesc", "self.office.workers!sort(u | u.favourites!forAll(b | b.color == 'Y') DESC, u.name DESC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allAllBalls", "M::User!filter(u | M::Ball!filter(b | b.color == self.color)!count() == 2)!sort(u | u.name ASC)", "{ann=[ann, bob, cat], bob=[], cat=[]}"),
            Arguments.of("ownAllBalls", "self.office.workers!filter(u | M::Ball!filter(b | b.color == self.color)!count() == 2)!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[], cat=[]}"),
            Arguments.of("allCount", "M::User!filter(u | u.favourites!filter(b | b.color == self.color)!count() > 0)!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("ownCount", "self.office.workers!filter(u | u.favourites!filter(b | b.color == self.color)!count() > 0)!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("allCountZero", "M::User!filter(u | u.favourites!filter(b | b.color == self.color)!count() == 0)!sort(u | u.name ASC)", "{ann=[cat], bob=[bob, cat], cat=[ann, bob, cat]}"),
            Arguments.of("ownCountZero", "self.office.workers!filter(u | u.favourites!filter(b | b.color == self.color)!count() == 0)!sort(u | u.name ASC)", "{ann=[], bob=[bob], cat=[]}"),
            Arguments.of("allExists", "M::User!filter(u | u.favourites!exists(b | b.color == self.color))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("ownExists", "self.office.workers!filter(u | u.favourites!exists(b | b.color == self.color))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("allSum", "M::User!filter(u | u.favourites!filter(b | b.color == self.color)!sum(b | b.size) > 1)!sort(u | u.name ASC)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("ownSum", "self.office.workers!filter(u | u.favourites!filter(b | b.color == self.color)!sum(b | b.size) > 1)!sort(u | u.name ASC)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allSumOfSelf", "M::User!filter(u | u.favourites!sum(b | b.size * self.level) > 6)!sort(u | u.name ASC)", "{ann=[ann], bob=[], cat=[]}"),
            Arguments.of("ownSumOfSelf", "self.office.workers!filter(u | u.favourites!sum(b | b.size * self.level) > 6)!sort(u | u.name ASC)", "{ann=[ann], bob=[], cat=[]}"),
            Arguments.of("allRelation", "M::User!filter(u | u.favourites!filter(b | b.color == self.office.color)!count() > 0)!sort(u | u.name ASC)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("ownRelation", "self.office.workers!filter(u | u.favourites!filter(b | b.color == self.office.color)!count() > 0)!sort(u | u.name ASC)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allSelfCount", "M::User!filter(u | u.favourites!filter(b | b.size == self.favourites!count())!count() > 0)!sort(u | u.name ASC)", "{ann=[ann], bob=[ann, bob], cat=[]}"),
            Arguments.of("ownSelfCount", "self.office.workers!filter(u | u.favourites!filter(b | b.size == self.favourites!count())!count() > 0)!sort(u | u.name ASC)", "{ann=[ann], bob=[ann, bob], cat=[]}"),
            Arguments.of("allNavigation", "M::User!filter(u | u.office.balls!filter(b | b.color == self.color)!count() > 0)!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("ownNavigation", "self.office.workers!filter(u | u.office.balls!filter(b | b.color == self.color)!count() > 0)!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortCount", "M::User!sort(u | u.favourites!filter(b | b.color == self.color)!count() DESC, u.name DESC)", "{ann=[ann, bob, cat], bob=[ann, cat, bob], cat=[cat, bob, ann]}"),
            Arguments.of("ownSortCount", "self.office.workers!sort(u | u.favourites!filter(b | b.color == self.color)!count() DESC, u.name DESC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortSum", "M::User!sort(u | u.favourites!sum(b | b.size * self.level) ASC, u.name ASC)", "{ann=[bob, ann, cat], bob=[bob, ann, cat], cat=[ann, bob, cat]}"),
            Arguments.of("ownSortSum", "self.office.workers!sort(u | u.favourites!sum(b | b.size * self.level) ASC, u.name ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortCalculated", "M::User!sort(u | u.favourites!filter(b | b.color == self.color)!count() * -1 ASC, u.name DESC)", "{ann=[ann, bob, cat], bob=[ann, cat, bob], cat=[cat, bob, ann]}"),
            Arguments.of("ownSortCalculated", "self.office.workers!sort(u | u.favourites!filter(b | b.color == self.color)!count() * -1 ASC, u.name DESC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortExists", "M::User!sort(u | u.favourites!exists(b | b.color == self.color) DESC, u.name DESC)", "{ann=[bob, ann, cat], bob=[ann, cat, bob], cat=[cat, bob, ann]}"),
            Arguments.of("ownSortExists", "self.office.workers!sort(u | u.favourites!exists(b | b.color == self.color) DESC, u.name DESC)", "{ann=[bob, ann], bob=[ann, bob], cat=[]}"),
            Arguments.of("allBoth", "M::User!filter(u | u.favourites!filter(b | b.color == self.color)!count() > 0)!sort(u | u.favourites!filter(b | b.color == self.color)!count() ASC, u.name ASC)", "{ann=[bob, ann], bob=[ann], cat=[]}"),
            Arguments.of("ownBoth", "self.office.workers!filter(u | u.favourites!filter(b | b.color == self.color)!count() > 0)!sort(u | u.favourites!filter(b | b.color == self.color)!count() ASC, u.name ASC)", "{ann=[bob, ann], bob=[ann], cat=[]}"));
    }

    private static OneWayRelationMember rel(String n, int upper, EntityType t) {
        return newOneWayRelationMemberBuilder().withName(n).withLower(0).withUpper(upper).withTarget(t).withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build();
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("cases")
    public void testDerivedMember(String name, String getter, String expected,
                                  JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        run(getter, expected, runtimeFixture, datasourceFixture);
    }

    private void run(String getter, String expected, JudoRuntimeFixture f, JudoDatasourceFixture d) {
        final DataMember ballName = stored("name", stringType);
        final EntityType ball = entity(newEntityTypeBuilder().withName("Ball").withAttributes(ballName, stored("color", stringType), stored("size", integerType)).build());
        final EntityType office = entity(newEntityTypeBuilder().withName("Office").withAttributes(stored("color", stringType), stored("rate", integerType)).withRelations(rel("balls", -1, ball)).build());
        final DataMember userName = stored("name", stringType);
        final EntityType user = entity(newEntityTypeBuilder().withName("User").withAttributes(userName, stored("color", stringType), stored("level", integerType))
                .withRelations(rel("office", 1, office), rel("favourites", -1, ball)).build());
        useEntityType(office).withRelations(rel("workers", -1, user)).build();
        final DataMember n = mapped(userName);
        final TransferObjectType userTO = newTransferObjectTypeBuilder().withName("UserTO").withMapping(newMappingBuilder().withTarget(user).build()).withAttributes(n).build();
        final TransferObjectType probe = newTransferObjectTypeBuilder().withName("Probe").withMapping(newMappingBuilder().withTarget(user).build()).withAttributes(mapped(userName)).build();
        final OneWayRelationMember getterMember = newOneWayRelationMemberBuilder().withName("x").withLower(0).withUpper(-1).withTarget(user)
                .withMemberType(MemberType.DERIVED).withRelationKind(RelationKind.ASSOCIATION).withGetterExpression(getter).build();
        useEntityType(user).withRelations(getterMember).build();
        useTransferObjectType(probe).withRelations(newOneWayRelationMemberBuilder().withName("x").withLower(0).withUpper(-1).withTarget(userTO)
                .withMemberType(MemberType.MAPPED).withBinding(getterMember).withRelationKind(RelationKind.AGGREGATION).build()).build();
        final Model model = NamespaceBuilders.newModelBuilder().withName("M").build();
        model.getElements().addAll(Arrays.asList(stringType, integerType, ball, office, user, userTO, probe));
        f.init(model, d);
        assertTrue(f.isInitialized(), "DAO initialized");
        try {
            final Payload y1 = c(f, "Ball", Payload.map("name", "y1", "color", "Y", "size", 1)), y2 = c(f, "Ball", Payload.map("name", "y2", "color", "Y", "size", 2)),
                    r3 = c(f, "Ball", Payload.map("name", "r3", "color", "R", "size", 3));
            final Payload ann = c(f, "User", Payload.map("name", "ann", "color", "Y", "level", 2, "favourites", List.of(y1, y2, r3)));
            final Payload bob = c(f, "User", Payload.map("name", "bob", "color", "R", "level", 1, "favourites", List.of(y1)));
            final Payload cat = c(f, "User", Payload.map("name", "cat"));
            final Payload o = c(f, "Office", Payload.map("color", "R", "rate", 10, "balls", List.of(y2, r3), "workers", List.of(ann, bob)));
            final EClass u = f.getAsmUtils().getClassByFQName(PACKAGE + "User").orElseThrow();
            for (Payload w : List.of(ann, bob)) f.getDao().setReference(u.getEAllReferences().stream().filter(x -> x.getName().equals("office")).findAny().orElseThrow(),
                    (Serializable) w.get(f.getIdProvider().getName()), List.of((Serializable) o.get(f.getIdProvider().getName())));
            final EReference x = f.getAsmUtils().getClassByFQName("M.Probe").orElseThrow().getEAllReferences().stream().filter(r -> r.getName().equals("x")).findAny().orElseThrow();
            final Map<String, List<String>> listed = new TreeMap<>();
            for (Map.Entry<String, Payload> owner : Map.of("ann", ann, "bob", bob, "cat", cat).entrySet()) {
                final Serializable id = (Serializable) owner.getValue().get(f.getIdProvider().getName());
                final List<String> all = names(f.getDao().getNavigationResultAt(id, x));
                listed.put(owner.getKey(), all);
                assertThat("page", names(f.getDao().searchNavigationResultAt(id, x, DAO.QueryCustomizer.builder().seek(DAO.Seek.builder().limit(2).build()).build())),
                        equalTo(all.subList(0, Math.min(all.size(), 2))));
                assertThat("counted", f.getDao().countNavigationResultAt(id, x), equalTo((long) all.size()));
            }
            assertThat("listed", listed.toString(), equalTo(expected));
            // owners are loaded together
            final Map<String, List<String>> together = new TreeMap<>();
            for (Payload p : f.getDao().getAllOf(f.getAsmUtils().getClassByFQName("M.Probe").orElseThrow())) {
                final List<String> previous = together.put((String) p.get("name"), names(p.getAsCollectionPayload("x")));
                assertThat("owner is loaded once", previous, equalTo(null));
            }
            assertThat("loaded together", together, equalTo(listed));
        } finally { f.dropDatabase(); }
    }

    private static List<String> names(Collection<Payload> records) {
        return records.stream().map(r -> (String) r.get("name")).collect(Collectors.toList());
    }

    private static Payload c(JudoRuntimeFixture f, String e, Payload p) {
        final String id = f.getIdProvider().getName();
        return Payload.map(id, f.getDao().create(f.getAsmUtils().getClassByFQName(PACKAGE + e).orElseThrow(), p, null).get(id));
    }

    private static EntityType entity(EntityType entity) {
        return useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();
    }

    private static DataMember stored(String name, Primitive type) {
        return newDataMemberBuilder().withName(name).withDataType(type).withMemberType(MemberType.STORED).build();
    }

    private static DataMember mapped(DataMember binding) {
        return newDataMemberBuilder().withName(binding.getName()).withDataType(binding.getDataType())
                .withMemberType(MemberType.MAPPED).withBinding(binding).build();
    }
}
