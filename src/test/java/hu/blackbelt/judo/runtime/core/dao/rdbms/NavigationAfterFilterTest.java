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
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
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
 * Derived members that start from all records of a type and navigate on (JNG-6523). The first record is not the owner: without
 * {@code self} every owner has the same result, even user cat that has no attributes and no relations.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class NavigationAfterFilterTest {
    private static final String PACKAGE = "M._default_transferobjecttypes.";
    private final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
    private final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
    private final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

    static Stream<Arguments> cases() {
        return Stream.of(
            Arguments.of("nav", "M::User!filter(u | u.level == 1).favourites", "Ball", "{ann=[y1], bob=[y1], cat=[y1]}"),
            Arguments.of("navAll", "M::User.favourites", "Ball", "{ann=[r3, y1, y2], bob=[r3, y1, y2], cat=[r3, y1, y2]}"),
            Arguments.of("navDuplicates", "M::User!filter(u | u.level > 0).favourites", "Ball", "{ann=[r3, y1, y2], bob=[r3, y1, y2], cat=[r3, y1, y2]}"),
            Arguments.of("navTwo", "M::User!filter(u | u.level == 1).office.balls", "Ball", "{ann=[r3, y2], bob=[r3, y2], cat=[r3, y2]}"),
            Arguments.of("navOffice", "M::Office!filter(o | o.color == 'R').balls", "Ball", "{ann=[r3, y2], bob=[r3, y2], cat=[r3, y2]}"),
            Arguments.of("navOfficeNone", "M::Office!filter(o | o.color == 'Y').balls", "Ball", "{ann=[], bob=[], cat=[]}"),
            Arguments.of("navOfficeWorkers", "M::Office!filter(o | o.color == 'R').workers.favourites", "Ball", "{ann=[r3, y1, y2], bob=[r3, y1, y2], cat=[r3, y1, y2]}"),
            Arguments.of("navSelf", "M::User!filter(u | u.color == self.color).favourites", "Ball", "{ann=[r3, y1, y2], bob=[y1], cat=[]}"),
            Arguments.of("navSelfOffice", "M::Office!filter(o | o.color == self.color).balls", "Ball", "{ann=[], bob=[r3, y2], cat=[]}"),
            Arguments.of("navSelfRelation", "M::User!filter(u | u.office.color == self.office.color).favourites", "Ball", "{ann=[r3, y1, y2], bob=[r3, y1, y2], cat=[]}"),
            Arguments.of("navThenFilter", "M::User!filter(u | u.level == 1).favourites!filter(b | b.color == 'Y')", "Ball", "{ann=[y1], bob=[y1], cat=[y1]}"),
            Arguments.of("navThenFilterSelf", "M::User!filter(u | u.level == 2).favourites!filter(b | b.color == self.color)", "Ball", "{ann=[y1, y2], bob=[r3], cat=[]}"),
            Arguments.of("navThenSort", "M::User!filter(u | u.level > 0).favourites!sort(b | b.name DESC)", "Ball", "{ann=[y2, y1, r3], bob=[y2, y1, r3], cat=[y2, y1, r3]}"),
            Arguments.of("navThenAny", "M::User!filter(u | u.level == 1).favourites!any()", "Ball1", "{ann=y1, bob=y1, cat=y1}"),
            Arguments.of("navCount", "M::User!filter(u | u.level == 1).favourites!count()", "Integer", "{ann=1, bob=1, cat=1}"),
            Arguments.of("navCountAll", "M::User.favourites!count()", "Integer", "{ann=3, bob=3, cat=3}"),
            Arguments.of("navCountSelf", "M::User!filter(u | u.color == self.color).favourites!count()", "Integer", "{ann=3, bob=1, cat=0}"),
            Arguments.of("navCountFilterSelf", "M::User!filter(u | u.level == 2).favourites!filter(b | b.color == self.color)!count()", "Integer", "{ann=2, bob=1, cat=0}"),
            Arguments.of("navSum", "M::User!filter(u | u.level > 0).favourites!sum(b | b.size)", "Integer", "{ann=6, bob=6, cat=6}"),
            Arguments.of("navSumSelf", "M::User!filter(u | u.color == self.color).favourites!sum(b | b.size)", "Integer", "{ann=6, bob=1, cat=null}"),
            Arguments.of("navExists", "M::User!filter(u | u.level == 1).favourites!exists(b | b.color == 'R')", "Boolean", "{ann=false, bob=false, cat=false}"),
            Arguments.of("navExistsOther", "M::Office!filter(o | o.color == 'R').balls!exists(b | b.color == 'Y')", "Boolean", "{ann=true, bob=true, cat=true}"),
            Arguments.of("navExistsSelf", "M::User!filter(u | u.color == self.color).favourites!exists(b | b.color == 'R')", "Boolean", "{ann=true, bob=false, cat=false}"),
            Arguments.of("filterRelation", "M::User!filter(u | u.office.color == 'R').favourites", "Ball", "{ann=[r3, y1, y2], bob=[r3, y1, y2], cat=[r3, y1, y2]}"),
            Arguments.of("filterExists", "M::User!filter(u | u.favourites!exists(b | b.color == 'R')).favourites", "Ball", "{ann=[r3, y1, y2], bob=[r3, y1, y2], cat=[r3, y1, y2]}"),
            Arguments.of("filterCount", "M::User!filter(u | u.favourites!count() == 1).favourites", "Ball", "{ann=[y1], bob=[y1], cat=[y1]}"),
            Arguments.of("filterTwice", "M::User!filter(u | u.level > 0)!filter(u | u.color == 'R').favourites", "Ball", "{ann=[y1], bob=[y1], cat=[y1]}"),
            Arguments.of("anyNav", "M::User!filter(u | u.level == 1)!any().favourites", "Ball", "{ann=[y1], bob=[y1], cat=[y1]}"),
            Arguments.of("anyNavOffice", "M::User!filter(u | u.level == 1)!any().office.balls", "Ball", "{ann=[r3, y2], bob=[r3, y2], cat=[r3, y2]}"),
            Arguments.of("anyAttribute", "M::User!filter(u | u.level == 1)!any().color", "String", "{ann=R, bob=R, cat=R}"),
            Arguments.of("anyRelationAttribute", "M::User!filter(u | u.level == 1)!any().office.color", "String", "{ann=R, bob=R, cat=R}"),
            Arguments.of("anyNavContains", "M::User!filter(u | u.level == 1)!any().office.workers!contains(self)", "Boolean", "{ann=true, bob=true, cat=false}"),
            Arguments.of("sortThenNav", "M::Office!filter(o | o.color == 'R').workers!sort(u | u.level).favourites", "Ball", "{ann=[r3, y1, y2], bob=[r3, y1, y2], cat=[r3, y1, y2]}"),
            Arguments.of("navThenSortSelf", "M::User!filter(u | u.level > 0).favourites!sort(b | b.color == self.color DESC, b.name ASC)", "Ball", "{ann=[y1, y2, r3], bob=[r3, y1, y2], cat=[r3, y1, y2]}"),
            Arguments.of("anyNavSelf", "M::User!filter(u | u.color == self.color)!any().favourites", "Ball", "{ann=[r3, y1, y2], bob=[y1], cat=[]}"),
            Arguments.of("nestedContains", "self.favourites!filter(b | M::Office!filter(o | o.color == 'R').balls!contains(b))", "Ball", "{ann=[r3, y2], bob=[], cat=[]}"),
            Arguments.of("nestedCount", "self.favourites!filter(b | M::User!filter(u | u.level == 1).favourites!count() == 1)", "Ball", "{ann=[r3, y1, y2], bob=[y1], cat=[]}"),
            Arguments.of("selfNav", "self.office.workers!filter(u | u.level == 1).favourites", "Ball", "{ann=[y1], bob=[y1], cat=[]}"));
    }

    private static OneWayRelationMember rel(String n, int upper, EntityType t) {
        return newOneWayRelationMemberBuilder().withName(n).withLower(0).withUpper(upper).withTarget(t).withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build();
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("cases")
    public void testDerivedMember(String name, String getter, String type, String expected,
                                  JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        run(getter, type, expected, runtimeFixture, datasourceFixture);
    }

    private void run(String getter, String type, String expected, JudoRuntimeFixture f, JudoDatasourceFixture d) {
        final DataMember ballName = stored("name", stringType);
        final EntityType ball = entity(newEntityTypeBuilder().withName("Ball").withAttributes(ballName, stored("color", stringType), stored("size", integerType)).build());
        final EntityType office = entity(newEntityTypeBuilder().withName("Office").withAttributes(stored("color", stringType), stored("rate", integerType)).withRelations(rel("balls", -1, ball)).build());
        final DataMember userName = stored("name", stringType);
        final EntityType user = entity(newEntityTypeBuilder().withName("User").withAttributes(userName, stored("color", stringType), stored("level", integerType))
                .withRelations(rel("office", 1, office), rel("favourites", -1, ball)).build());
        useEntityType(office).withRelations(rel("workers", -1, user)).build();
        final TransferObjectType ballTO = newTransferObjectTypeBuilder().withName("BallTO").withMapping(newMappingBuilder().withTarget(ball).build()).withAttributes(mapped(ballName)).build();
        final DataMember n = mapped(userName);
        final TransferObjectType userTO = newTransferObjectTypeBuilder().withName("UserTO").withMapping(newMappingBuilder().withTarget(user).build()).withAttributes(n).build();
        final boolean relation = type.startsWith("Ball") || type.equals("User");
        final TransferObjectType probe = newTransferObjectTypeBuilder().withName("Probe").withMapping(newMappingBuilder().withTarget(user).build()).withAttributes(mapped(userName)).build();
        if (relation) {
            final OneWayRelationMember x = newOneWayRelationMemberBuilder().withName("x").withLower(0).withUpper(type.endsWith("1") ? 1 : -1).withTarget(type.equals("User") ? user : ball)
                    .withMemberType(MemberType.DERIVED).withRelationKind(RelationKind.ASSOCIATION).withGetterExpression(getter).build();
            useEntityType(user).withRelations(x).build();
            useTransferObjectType(probe).withRelations(newOneWayRelationMemberBuilder().withName("x").withLower(0).withUpper(type.endsWith("1") ? 1 : -1).withTarget(type.equals("User") ? userTO : ballTO)
                    .withMemberType(MemberType.MAPPED).withBinding(x).withRelationKind(RelationKind.AGGREGATION).build()).build();
        } else {
            useTransferObjectType(probe).withAttributes(derived("x", type.equals("Boolean") ? booleanType : type.equals("Integer") ? integerType : stringType, getter)).build();
        }
        final Model model = NamespaceBuilders.newModelBuilder().withName("M").build();
        model.getElements().addAll(Arrays.asList(stringType, integerType, booleanType, ball, ballTO, office, user, userTO, probe));
        f.init(model, d);
        assertTrue(f.isInitialized(), "DAO initialized");
        try {
            final Payload y1 = c(f, "Ball", Payload.map("name", "y1", "color", "Y", "size", 1)), y2 = c(f, "Ball", Payload.map("name", "y2", "color", "Y", "size", 2)),
                    r3 = c(f, "Ball", Payload.map("name", "r3", "color", "R", "size", 3));
            final Payload ann = c(f, "User", Payload.map("name", "ann", "color", "Y", "level", 2, "favourites", List.of(y1, y2, r3)));
            final Payload bob = c(f, "User", Payload.map("name", "bob", "color", "R", "level", 1, "favourites", List.of(y1)));
            c(f, "User", Payload.map("name", "cat"));
            final Payload o = c(f, "Office", Payload.map("color", "R", "rate", 10, "balls", List.of(y2, r3), "workers", List.of(ann, bob)));
            final EClass u = f.getAsmUtils().getClassByFQName(PACKAGE + "User").orElseThrow();
            for (Payload w : List.of(ann, bob)) f.getDao().setReference(u.getEAllReferences().stream().filter(x -> x.getName().equals("office")).findAny().orElseThrow(),
                    (Serializable) w.get(f.getIdProvider().getName()), List.of((Serializable) o.get(f.getIdProvider().getName())));
            final Map<String, Object> res = new TreeMap<>();
            for (Payload p : f.getDao().getAllOf(f.getAsmUtils().getClassByFQName("M.Probe").orElseThrow())) {
                final Object x = p.get("x");
                res.put((String) p.get("name"), value(x, getter));
            }
            assertThat("loaded together", res.toString(), equalTo(expected));

            final EClass probeClass = f.getAsmUtils().getClassByFQName("M.Probe").orElseThrow();
            for (Map.Entry<String, Payload> owner : Map.of("ann", ann, "bob", bob).entrySet()) {
                final Payload single = f.getDao().getByIdentifier(probeClass, (Serializable) owner.getValue().get(f.getIdProvider().getName())).orElseThrow();
                assertThat("loaded owner", single.get("name"), equalTo(owner.getKey()));
                assertThat("loaded alone", String.valueOf(value(single.get("x"), getter)), equalTo(String.valueOf(res.get(owner.getKey()))));
            }
            if (relation && type.equals("Ball")) {
                // paging and counting: a record is listed once, even if more first records lead to it
                final EReference x = probeClass.getEAllReferences().stream().filter(r -> r.getName().equals("x")).findAny().orElseThrow();
                for (Map.Entry<String, Payload> owner : Map.of("ann", ann, "bob", bob).entrySet()) {
                    final Serializable id = (Serializable) owner.getValue().get(f.getIdProvider().getName());
                    final int size = ((List<?>) res.get(owner.getKey())).size();
                    // counting a sorted relation fails: JNG-6554
                    if (!isSorted(getter)) assertThat("count", f.getDao().countNavigationResultAt(id, x, null), equalTo((long) size));
                    final List<?> all = (List<?>) res.get(owner.getKey());
                    final List<String> page = names(f.getDao().searchNavigationResultAt(id, x, DAO.QueryCustomizer.<Serializable>builder()
                            .seek(DAO.Seek.builder().limit(2).build()).build()), getter);
                    if (isSorted(getter)) {
                        assertThat("page", page, equalTo(all.subList(0, Math.min(size, 2))));
                    } else {
                        assertThat("page size", page.size(), equalTo(Math.min(size, 2)));
                        assertThat("records of the page", all.containsAll(page) && page.stream().distinct().count() == page.size(), equalTo(true));
                    }
                }
                if (!getter.contains("self")) {
                    assertThat("without owner", names(f.getDao().searchNavigationResultAt(null, x, null), getter), equalTo(res.get("ann")));
                } else if (getter.startsWith("M::")) {
                    assertThat("without owner", names(f.getDao().searchNavigationResultAt(null, x, null), getter), equalTo(List.of()));
                }
            }
        } finally { f.dropDatabase(); }
    }

    private static Object value(Object x, String getter) {
        return x instanceof Collection ? names((Collection<?>) x, getter) : x instanceof Payload ? ((Payload) x).get("name") : x;
    }

    private static boolean isSorted(String getter) {
        return getter.contains("!sort") && getter.endsWith(")");
    }

    private static List<String> names(Collection<?> c, String getter) {
        final Stream<String> s = c.stream().map(b -> (String) ((Payload) b).get("name"));
        return (isSorted(getter) ? s : s.sorted()).collect(Collectors.toList());
    }

    private static Payload c(JudoRuntimeFixture f, String e, Payload p) {
        final String id = f.getIdProvider().getName();
        return Payload.map(id, f.getDao().create(f.getAsmUtils().getClassByFQName(PACKAGE + e).orElseThrow(), p, null).get(id));
    }

    private static EntityType entity(EntityType entity) {
        return useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();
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
