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
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Relations sorted by an aggregation or by a calculated value of the listed record (JNG-6563). Every form is tested with all
 * records of a type and with the records of an owner.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class SortByAggregationTest {
    private static final String PACKAGE = "M._default_transferobjecttypes.";
    private final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
    private final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

    static Stream<Arguments> cases() {
        return Stream.of(
            Arguments.of("allCountOfSelfCompared", "M::User!sort(u | self.favourites!count() > u.favourites!count() DESC, u.name ASC)", "[bob, cat, ann]"),
            Arguments.of("ownCountOfSelfCompared", "self.office.workers!sort(u | self.favourites!count() > u.favourites!count() DESC, u.name ASC)", "[bob, ann]"),
            Arguments.of("filteredCountOfSelfCompared", "M::User!filter(u | u.color != self.color)!sort(u | self.favourites!count() > u.favourites!count() DESC, u.name ASC)", "[bob]"),
            Arguments.of("allCount", "M::User!sort(u | u.favourites!count() DESC)", "[ann, bob, cat]"),
            Arguments.of("filteredCount", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!count() DESC)", "[ann, cat]"),
            Arguments.of("ownCount", "self.office.workers!sort(u | u.favourites!count() DESC)", "[ann, bob]"),
            Arguments.of("allCountAsc", "M::User!sort(u | u.favourites!count() ASC)", "[cat, bob, ann]"),
            Arguments.of("filteredCountAsc", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!count() ASC)", "[cat, ann]"),
            Arguments.of("ownCountAsc", "self.office.workers!sort(u | u.favourites!count() ASC)", "[bob, ann]"),
            Arguments.of("allCountThenName", "M::User!sort(u | u.favourites!count() ASC, u.name DESC)", "[cat, bob, ann]"),
            Arguments.of("filteredCountThenName", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!count() ASC, u.name DESC)", "[cat, ann]"),
            Arguments.of("ownCountThenName", "self.office.workers!sort(u | u.favourites!count() ASC, u.name DESC)", "[bob, ann]"),
            Arguments.of("allNameThenCount", "M::User!sort(u | u.name DESC, u.favourites!count() ASC)", "[cat, bob, ann]"),
            Arguments.of("filteredNameThenCount", "M::User!filter(u | u.name != 'bob')!sort(u | u.name DESC, u.favourites!count() ASC)", "[cat, ann]"),
            Arguments.of("ownNameThenCount", "self.office.workers!sort(u | u.name DESC, u.favourites!count() ASC)", "[bob, ann]"),
            Arguments.of("allTwoCounts", "M::User!sort(u | u.office.workers!count() ASC, u.favourites!count() ASC)", "[cat, bob, ann]"),
            Arguments.of("filteredTwoCounts", "M::User!filter(u | u.name != 'bob')!sort(u | u.office.workers!count() ASC, u.favourites!count() ASC)", "[cat, ann]"),
            Arguments.of("ownTwoCounts", "self.office.workers!sort(u | u.office.workers!count() ASC, u.favourites!count() ASC)", "[bob, ann]"),
            Arguments.of("allCountFiltered", "M::User!sort(u | u.favourites!filter(b | b.color == 'Y')!count() ASC)", "[cat, bob, ann]"),
            Arguments.of("filteredCountFiltered", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!filter(b | b.color == 'Y')!count() ASC)", "[cat, ann]"),
            Arguments.of("ownCountFiltered", "self.office.workers!sort(u | u.favourites!filter(b | b.color == 'Y')!count() ASC)", "[bob, ann]"),
            Arguments.of("allCountCalculated", "M::User!sort(u | u.favourites!count() * -1 ASC)", "[ann, bob, cat]"),
            Arguments.of("filteredCountCalculated", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!count() * -1 ASC)", "[ann, cat]"),
            Arguments.of("ownCountCalculated", "self.office.workers!sort(u | u.favourites!count() * -1 ASC)", "[ann, bob]"),
            Arguments.of("allCountsCalculated", "M::User!sort(u | u.favourites!count() - u.office.balls!count() DESC, u.name ASC)", "[ann, cat, bob]"),
            Arguments.of("filteredCountsCalculated", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!count() - u.office.balls!count() DESC, u.name ASC)", "[ann, cat]"),
            Arguments.of("ownCountsCalculated", "self.office.workers!sort(u | u.favourites!count() - u.office.balls!count() DESC, u.name ASC)", "[ann, bob]"),
            Arguments.of("allCountOfRelation", "M::User!sort(u | u.office.balls!count() DESC, u.name DESC)", "[bob, ann, cat]"),
            Arguments.of("filteredCountOfRelation", "M::User!filter(u | u.name != 'bob')!sort(u | u.office.balls!count() DESC, u.name DESC)", "[ann, cat]"),
            Arguments.of("ownCountOfRelation", "self.office.workers!sort(u | u.office.balls!count() DESC, u.name DESC)", "[bob, ann]"),
            Arguments.of("allCountCompared", "M::User!sort(u | u.favourites!count() > 1 DESC, u.name DESC)", "[ann, cat, bob]"),
            Arguments.of("filteredCountCompared", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!count() > 1 DESC, u.name DESC)", "[ann, cat]"),
            Arguments.of("ownCountCompared", "self.office.workers!sort(u | u.favourites!count() > 1 DESC, u.name DESC)", "[ann, bob]"),
            Arguments.of("allExists", "M::User!sort(u | u.favourites!exists(b | b.color == 'R') DESC, u.name DESC)", "[ann, cat, bob]"),
            Arguments.of("filteredExists", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!exists(b | b.color == 'R') DESC, u.name DESC)", "[ann, cat]"),
            Arguments.of("ownExists", "self.office.workers!sort(u | u.favourites!exists(b | b.color == 'R') DESC, u.name DESC)", "[ann, bob]"),
            Arguments.of("allMax", "M::User!sort(u | u.favourites!max(b | b.size) DESC)", "[cat, ann, bob]"),
            Arguments.of("filteredMax", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!max(b | b.size) DESC)", "[cat, ann]"),
            Arguments.of("ownMax", "self.office.workers!sort(u | u.favourites!max(b | b.size) DESC)", "[ann, bob]"),
            Arguments.of("allSum", "M::User!sort(u | u.favourites!sum(b | b.size) DESC)", "[cat, ann, bob]"),
            Arguments.of("filteredSum", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!sum(b | b.size) DESC)", "[cat, ann]"),
            Arguments.of("ownSum", "self.office.workers!sort(u | u.favourites!sum(b | b.size) DESC)", "[ann, bob]"),
            Arguments.of("allAttribute", "M::User!sort(u | u.level * -1 ASC)", "[ann, bob, cat]"),
            Arguments.of("filteredAttribute", "M::User!filter(u | u.name != 'bob')!sort(u | u.level * -1 ASC)", "[ann, cat]"),
            Arguments.of("ownAttribute", "self.office.workers!sort(u | u.level * -1 ASC)", "[ann, bob]"),
            Arguments.of("allRelatedAttribute", "M::User!sort(u | u.office.color ASC, u.name ASC)", "[ann, bob, cat]"),
            Arguments.of("filteredRelatedAttribute", "M::User!filter(u | u.name != 'bob')!sort(u | u.office.color ASC, u.name ASC)", "[ann, cat]"),
            Arguments.of("ownRelatedAttribute", "self.office.workers!sort(u | u.office.color ASC, u.name ASC)", "[ann, bob]"),
            Arguments.of("allHead", "M::User!sort(u | u.favourites!head(b | b.name DESC).name DESC)", "[cat, ann, bob]"),
            Arguments.of("filteredHead", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!head(b | b.name DESC).name DESC)", "[cat, ann]"),
            Arguments.of("ownHead", "self.office.workers!sort(u | u.favourites!head(b | b.name DESC).name DESC)", "[ann, bob]"),
            Arguments.of("allCountOfSelf", "M::User!sort(u | u.favourites!count() == self.favourites!count() DESC, u.name DESC)", "[ann, cat, bob]"),
            Arguments.of("filteredCountOfSelf", "M::User!filter(u | u.name != 'bob')!sort(u | u.favourites!count() == self.favourites!count() DESC, u.name DESC)", "[ann, cat]"),
            Arguments.of("ownCountOfSelf", "self.office.workers!sort(u | u.favourites!count() == self.favourites!count() DESC, u.name DESC)", "[ann, bob]"));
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
            c(f, "User", Payload.map("name", "cat"));
            final Payload o = c(f, "Office", Payload.map("color", "R", "rate", 10, "balls", List.of(y2, r3), "workers", List.of(ann, bob)));
            final EClass u = f.getAsmUtils().getClassByFQName(PACKAGE + "User").orElseThrow();
            for (Payload w : List.of(ann, bob)) f.getDao().setReference(u.getEAllReferences().stream().filter(x -> x.getName().equals("office")).findAny().orElseThrow(),
                    (Serializable) w.get(f.getIdProvider().getName()), List.of((Serializable) o.get(f.getIdProvider().getName())));
            final EReference x = f.getAsmUtils().getClassByFQName("M.Probe").orElseThrow().getEAllReferences().stream().filter(r -> r.getName().equals("x")).findAny().orElseThrow();
            final Serializable id = (Serializable) ann.get(f.getIdProvider().getName());
            final List<String> all = names(f.getDao().getNavigationResultAt(id, x));
            assertThat("listed", all.toString(), equalTo(expected));
            assertThat("page", names(f.getDao().searchNavigationResultAt(id, x, DAO.QueryCustomizer.builder().seek(DAO.Seek.builder().limit(2).build()).build())),
                    equalTo(all.subList(0, Math.min(all.size(), 2))));
            assertThat("counted", f.getDao().countNavigationResultAt(id, x), equalTo((long) all.size()));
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
