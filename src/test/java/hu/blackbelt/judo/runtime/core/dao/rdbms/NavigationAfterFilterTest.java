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
public class NavigationAfterFilterTest {
    private static final String PACKAGE = "M._default_transferobjecttypes.";
    private final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
    private final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
    private final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

    static Stream<Arguments> cases() {
        return Stream.of(
            Arguments.of("nav", "M::User!filter(u | u.level == 1).favourites", "Ball", "?"),
            Arguments.of("navAll", "M::User.favourites", "Ball", "?"),
            Arguments.of("navDuplicates", "M::User!filter(u | u.level > 0).favourites", "Ball", "?"),
            Arguments.of("navTwo", "M::User!filter(u | u.level == 1).office.balls", "Ball", "?"),
            Arguments.of("navOffice", "M::Office!filter(o | o.color == 'R').balls", "Ball", "?"),
            Arguments.of("navOfficeWorkersFav", "M::Office!filter(o | o.color == 'R').workers.favourites", "Ball", "?"),
            Arguments.of("navSelf", "M::User!filter(u | u.color == self.color).favourites", "Ball", "?"),
            Arguments.of("navSelfOffice", "M::Office!filter(o | o.color == self.color).balls", "Ball", "?"),
            Arguments.of("navThenFilter", "M::User!filter(u | u.level == 1).favourites!filter(b | b.color == 'Y')", "Ball", "?"),
            Arguments.of("navThenFilterSelf", "M::User!filter(u | u.level == 2).favourites!filter(b | b.color == self.color)", "Ball", "?"),
            Arguments.of("navCount", "M::User!filter(u | u.level == 1).favourites!count()", "Integer", "?"),
            Arguments.of("navCountSelf", "M::User!filter(u | u.color == self.color).favourites!count()", "Integer", "?"),
            Arguments.of("navExists", "M::User!filter(u | u.level == 1).favourites!exists(b | b.color == 'R')", "Boolean", "?"),
            Arguments.of("filterRelation", "M::User!filter(u | u.office.color == 'R').favourites", "Ball", "?"),
            Arguments.of("filterExists", "M::User!filter(u | u.favourites!exists(b | b.color == 'R')).favourites", "Ball", "?"),
            Arguments.of("filterTwice", "M::User!filter(u | u.level > 0)!filter(u | u.color == 'R').favourites", "Ball", "?"),
            Arguments.of("selfNav", "self.office.workers!filter(u | u.level == 1).favourites", "Ball", "?"),
            Arguments.of("anyNav", "M::User!filter(u | u.level == 1)!any().favourites", "Ball", "?"));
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
            System.out.println("PROBE " + res);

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
