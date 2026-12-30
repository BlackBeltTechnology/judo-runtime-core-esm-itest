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
 * Every place where a lambda can use {@code self}. Users ann and bob work in the same office and have a common favourite, so a
 * record shared by the owners must be evaluated for each of them. User cat has no attributes and no relations.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class SelfInLambdaTest {
    private static final String PACKAGE = "M._default_transferobjecttypes.";
    private final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
    private final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
    private final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

    static Stream<Arguments> cases() {
        return Stream.of(
            Arguments.of("contains", "self.office.balls!filter(b | self.favourites!contains(b))", "Ball", "{ann=[r3, y2], bob=[], cat=[]}"),
            Arguments.of("containsAttr", "self.office.balls!filter(b | self.favourites!contains(b))!count()", "Integer", "{ann=2, bob=0, cat=0}"),
            Arguments.of("containsUserSelf", "self.office.workers!filter(w | w.office.workers!contains(self))", "User", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("memberOfElem", "self.favourites!filter(b | b!memberOf(self.office.balls))", "Ball", "{ann=[r3, y2], bob=[], cat=[]}"),
            Arguments.of("maxSelfOnly", "self.favourites!max(b | self.level)", "Integer", "{ann=2, bob=1, cat=null}"),
            Arguments.of("notSelf", "self.office.workers!filter(e | e != self)", "User", "{ann=[bob], bob=[ann], cat=[]}"),
            Arguments.of("isSelf", "self.office.workers!filter(e | e == self)", "User", "{ann=[ann], bob=[bob], cat=[]}"),
            Arguments.of("notSelfStatic", "M::User!filter(e | e != self)", "User", "{ann=[bob, cat], bob=[ann, cat], cat=[ann, bob]}"),
            Arguments.of("isSelfStatic", "M::User!filter(e | e == self)", "User", "{ann=[ann], bob=[bob], cat=[cat]}"),
            Arguments.of("attr", "self.office.workers!filter(e | e.color == self.color)", "User", "{ann=[ann], bob=[bob], cat=[]}"),
            Arguments.of("viaRelation", "self.favourites!filter(b | b.color == self.office.color)", "Ball", "{ann=[r3], bob=[], cat=[]}"),
            Arguments.of("memberOf", "self.office.balls!filter(b | b!memberOf(self.favourites))", "Ball", "{ann=[r3, y2], bob=[], cat=[]}"),
            Arguments.of("memberOfStatic", "M::Ball!filter(b | b!memberOf(self.favourites))", "Ball", "{ann=[r3, y1, y2], bob=[y1], cat=[]}"),
            Arguments.of("containsStatic", "M::Ball!filter(b | self.favourites!contains(b))", "Ball", "{ann=[r3, y1, y2], bob=[y1], cat=[]}"),
            Arguments.of("avg", "self.favourites!filter(b | b.size > self.favourites!avg(x | x.size))", "Ball", "{ann=[r3], bob=[], cat=[]}"),
            Arguments.of("avgStatic", "M::Ball!filter(b | b.size > self.favourites!avg(x | x.size))", "Ball", "{ann=[r3], bob=[r3, y2], cat=[]}"),
            Arguments.of("sortAttr", "self.favourites!sort(b | b.size == self.level DESC, b.name ASC)", "Ball", "{ann=[y2, r3, y1], bob=[y1], cat=[]}"),
            Arguments.of("sortStatic", "M::Ball!sort(b | b.size == self.level DESC, b.name ASC)", "Ball", "{ann=[y2, r3, y1], bob=[y1, r3, y2], cat=[r3, y1, y2]}"),
            Arguments.of("sortStaticByTwo", "M::Ball!sort(b | b.color ASC, b.name DESC)", "Ball", "{ann=[r3, y2, y1], bob=[r3, y2, y1], cat=[r3, y2, y1]}"),
            Arguments.of("head", "self.favourites!filter(b | b.size >= self.level)!head(b | b.size)", "Ball1", "{ann=y2, bob=y1, cat=null}"),
            Arguments.of("headBySelf", "self.favourites!head(b | b.size - self.level)", "Ball1", "{ann=y1, bob=y1, cat=null}"),
            Arguments.of("headStatic", "M::Ball!filter(b | b.size >= self.level)!head(b | b.size)", "Ball1", "{ann=y2, bob=y1, cat=null}"),
            Arguments.of("any", "self.favourites!filter(b | b.size == self.level)!any()", "Ball1", "{ann=y2, bob=y1, cat=null}"),
            Arguments.of("nestedRel", "self.office.workers!filter(w | w.favourites!filter(f | f.color == self.color)!count() > 0)", "User", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("nestedExists", "self.office.workers!filter(w | w.favourites!exists(f | f.color == self.color))", "User", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("nestedNotSelf", "self.office.workers!filter(w | w.office.workers!filter(x | x != self)!count() > 0)", "User", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("nestedStatic", "M::User!filter(w | w.favourites!exists(f | f.color == self.color))", "User", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("undefined", "M::Ball!filter(b | self.office!isUndefined())", "Ball", "{ann=[], bob=[], cat=[r3, y1, y2]}"),
            Arguments.of("thenNavigate", "self.office.workers!filter(w | w.color == self.color).favourites", "Ball", "{ann=[r3, y1, y2], bob=[y1], cat=[]}"),
            Arguments.of("existsRel", "self.favourites!exists(b | b.color == self.color)", "Boolean", "{ann=true, bob=false, cat=false}"),
            Arguments.of("existsStatic", "M::Ball!exists(b | b.color == self.color)", "Boolean", "{ann=true, bob=true, cat=false}"),
            Arguments.of("forAllRel", "self.favourites!forAll(b | b.color == self.color)", "Boolean", "{ann=false, bob=false, cat=true}"),
            Arguments.of("countRel", "self.favourites!filter(b | b.color == self.color)!count()", "Integer", "{ann=2, bob=0, cat=0}"),
            Arguments.of("countNotSelf", "self.office.workers!filter(e | e != self)!count()", "Integer", "{ann=1, bob=1, cat=0}"),
            Arguments.of("countNotSelfStatic", "M::User!filter(e | e != self)!count()", "Integer", "{ann=2, bob=2, cat=2}"),
            Arguments.of("sumLambda", "self.favourites!sum(b | b.size * self.level)", "Integer", "{ann=12, bob=1, cat=null}"),
            Arguments.of("sumLambdaStatic", "M::Ball!sum(b | b.size * self.level)", "Integer", "{ann=12, bob=6, cat=null}"),
            Arguments.of("maxLambda", "self.favourites!max(b | b.size + self.level)", "Integer", "{ann=5, bob=2, cat=null}"),
            Arguments.of("sumRelLambda", "self.favourites!sum(b | b.size * self.office.rate)", "Integer", "{ann=60, bob=10, cat=null}"),
            Arguments.of("headName", "self.favourites!filter(b | b.size >= self.level)!head(b | b.size).name", "String", "{ann=y2, bob=y1, cat=null}"),
            Arguments.of("headNameStatic", "M::Ball!filter(b | b.size >= self.level)!head(b | b.size).name", "String", "{ann=y2, bob=y1, cat=null}"),
            Arguments.of("anyNameRel", "self.favourites!filter(b | b.size == self.level)!any().name", "String", "{ann=y2, bob=y1, cat=null}"),
            Arguments.of("existsNested", "self.office.workers!exists(w | w.favourites!exists(f | f.color == self.color))", "Boolean", "{ann=true, bob=true, cat=false}"),
            Arguments.of("sumSelfStaticFilter", "M::Ball!filter(b | b.color == self.color)!sum(b | b.size * self.level)", "Integer", "{ann=6, bob=3, cat=null}"),
            Arguments.of("sumNested", "self.office.workers!filter(w | w.favourites!sum(f | f.size * self.level) > 5)", "User", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("sortSelfRel", "self.favourites!sort(b | b.color == self.office.color DESC, b.name ASC)", "Ball", "{ann=[r3, y1, y2], bob=[y1], cat=[]}"),
            Arguments.of("existsNestedShared", "self.office.balls!filter(b | self.favourites!exists(f | f.name == b.name))", "Ball", "{ann=[r3, y2], bob=[], cat=[]}"),
            Arguments.of("maxOfRel", "self.office.workers!max(w | w.level - self.level)", "Integer", "{ann=0, bob=1, cat=null}"),
            Arguments.of("notContains", "self.office.balls!filter(b | not self.favourites!contains(b))", "Ball", "{ann=[], bob=[r3, y2], cat=[]}"));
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
        } finally { f.dropDatabase(); }
    }

    private static Object value(Object x, String getter) {
        return x instanceof Collection ? names((Collection<?>) x, getter) : x instanceof Payload ? ((Payload) x).get("name") : x;
    }

    private static List<String> names(Collection<?> c, String getter) {
        final Stream<String> s = c.stream().map(b -> (String) ((Payload) b).get("name"));
        return (getter.contains("!sort") ? s : s.sorted()).collect(Collectors.toList());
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
