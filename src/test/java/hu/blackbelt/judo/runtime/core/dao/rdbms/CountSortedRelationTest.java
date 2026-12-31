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
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The count of a derived relation is the number of the listed records, the ordering is ignored (JNG-6554).
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class CountSortedRelationTest {
    private static final String PACKAGE = "M._default_transferobjecttypes.";
    private final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
    private final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

    static Stream<Arguments> cases() {
        return Stream.of(
            Arguments.of("plain", "self.favourites", "Ball", "{ann=3, bob=1, cat=0}"),
            Arguments.of("sort", "self.favourites!sort(b | b.name DESC)", "Ball", "{ann=3, bob=1, cat=0}"),
            Arguments.of("sortTwoKeys", "self.favourites!sort(b | b.color DESC, b.name ASC)", "Ball", "{ann=3, bob=1, cat=0}"),
            Arguments.of("sortEqualKeys", "self.favourites!sort(b | b.color ASC)", "Ball", "{ann=3, bob=1, cat=0}"),
            Arguments.of("sortBySelf", "self.favourites!sort(b | b.color == self.color DESC, b.name ASC)", "Ball", "{ann=3, bob=1, cat=0}"),
            Arguments.of("filterThenSort", "self.favourites!filter(b | b.color == 'Y')!sort(b | b.name DESC)", "Ball", "{ann=2, bob=1, cat=0}"),
            Arguments.of("sortThenFilter", "self.favourites!sort(b | b.name DESC)!filter(b | b.color == 'Y')", "Ball", "{ann=2, bob=1, cat=0}"),
            Arguments.of("all", "M::Ball!sort(b | b.name DESC)", "Ball", "{ann=3, bob=3, cat=3}"),
            Arguments.of("allFilter", "M::Ball!filter(b | b.color == 'Y')!sort(b | b.name DESC)", "Ball", "{ann=2, bob=2, cat=2}"),
            Arguments.of("allFilterSelf", "M::Ball!filter(b | b.color == self.color)!sort(b | b.name DESC)", "Ball", "{ann=2, bob=1, cat=0}"),
            Arguments.of("twoRelations", "self.office.balls!sort(b | b.name DESC)", "Ball", "{ann=2, bob=2, cat=0}"),
            Arguments.of("manyPaths", "self.office.workers.favourites", "Ball", "{ann=3, bob=3, cat=0}"),
            Arguments.of("manyPathsSort", "self.office.workers.favourites!sort(b | b.name DESC)", "Ball", "{ann=3, bob=3, cat=0}"),
            Arguments.of("sortBeforeNavigation", "self.office.workers!sort(u | u.level).favourites", "Ball", "{ann=3, bob=3, cat=0}"),
            Arguments.of("fromAll", "M::User!filter(u | u.level > 0).favourites!sort(b | b.name DESC)", "Ball", "{ann=3, bob=3, cat=3}"),
            Arguments.of("workersByRelation", "self.office.workers!sort(u | u.office.color ASC)", "User", "{ann=2, bob=2, cat=0}"),
            Arguments.of("workersByCount", "self.office.workers!sort(u | u.favourites!count() DESC)", "User", "{ann=2, bob=2, cat=0}"),
            Arguments.of("allUsersByRelation", "M::User!sort(u | u.office.color ASC)", "User", "{ann=3, bob=3, cat=3}"),
            Arguments.of("any", "self.favourites!any()", "Ball1", "{ann=1, bob=1, cat=0}"),
            Arguments.of("sortAny", "self.favourites!sort(b | b.name DESC)!any()", "Ball1", "{ann=1, bob=1, cat=0}"),
            Arguments.of("head", "self.favourites!head(b | b.name DESC)", "Ball1", "{ann=1, bob=1, cat=0}"),
            Arguments.of("heads", "self.favourites!heads(b | b.color ASC)", "Ball", "{ann=1, bob=1, cat=0}"),
            Arguments.of("allHead", "M::Ball!head(b | b.name DESC)", "Ball1", "{ann=1, bob=1, cat=1}"),
            Arguments.of("allAny", "M::Ball!any()", "Ball1", "{ann=1, bob=1, cat=1}"),
            Arguments.of("allFilterSelfAny", "M::Ball!filter(b | b.color == self.color)!any()", "Ball1", "{ann=1, bob=1, cat=0}"));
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
        final TransferObjectType probe = newTransferObjectTypeBuilder().withName("Probe").withMapping(newMappingBuilder().withTarget(user).build()).withAttributes(mapped(userName)).build();
        final OneWayRelationMember getterMember = newOneWayRelationMemberBuilder().withName("x").withLower(0).withUpper(type.endsWith("1") ? 1 : -1).withTarget(type.equals("User") ? user : ball)
                .withMemberType(MemberType.DERIVED).withRelationKind(RelationKind.ASSOCIATION).withGetterExpression(getter).build();
        useEntityType(user).withRelations(getterMember).build();
        useTransferObjectType(probe).withRelations(newOneWayRelationMemberBuilder().withName("x").withLower(0).withUpper(type.endsWith("1") ? 1 : -1).withTarget(type.equals("User") ? userTO : ballTO)
                .withMemberType(MemberType.MAPPED).withBinding(getterMember).withRelationKind(RelationKind.AGGREGATION).build()).build();
        final Model model = NamespaceBuilders.newModelBuilder().withName("M").build();
        model.getElements().addAll(Arrays.asList(stringType, integerType, ball, ballTO, office, user, userTO, probe));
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
            final EClass probeClass = f.getAsmUtils().getClassByFQName("M.Probe").orElseThrow();
            final EReference x = probeClass.getEAllReferences().stream().filter(r -> r.getName().equals("x")).findAny().orElseThrow();
            final Map<String, Object> listed = new TreeMap<>(), counted = new TreeMap<>(), countedByDefault = new TreeMap<>(), listedFiltered = new TreeMap<>(), countedFiltered = new TreeMap<>();
            for (Map.Entry<String, Payload> owner : Map.of("ann", ann, "bob", bob, "cat", cat).entrySet()) {
                final Serializable id = (Serializable) owner.getValue().get(f.getIdProvider().getName());
                final Supplier<DAO.QueryCustomizer> filter = () -> DAO.QueryCustomizer.builder().filter("this.name != 'y2' and this.name != 'bob'").build();
                listed.put(owner.getKey(), (long) f.getDao().getNavigationResultAt(id, x).size());
                counted.put(owner.getKey(), (long) f.getDao().countNavigationResultAt(id, x));
                countedByDefault.put(owner.getKey(), (long) f.getDao().countNavigationResultAt(id, x, DAO.QueryCustomizer.builder().build()));
                listedFiltered.put(owner.getKey(), (long) f.getDao().searchNavigationResultAt(id, x, filter.get()).size());
                countedFiltered.put(owner.getKey(), (long) f.getDao().countNavigationResultAt(id, x, filter.get()));
            }
            assertThat("listed", listed.toString(), equalTo(expected));
            assertThat("counted", counted, equalTo(listed));
            assertThat("counted by default customizer", countedByDefault, equalTo(listed));
            assertThat("counted with a filter", countedFiltered, equalTo(listedFiltered));
        } finally { f.dropDatabase(); }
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
