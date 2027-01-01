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
import hu.blackbelt.judo.meta.esm.structure.Generalization;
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
 * Inherited attributes of the listed record, of a related record and of the owner ({@code self}) in lambdas (JNG-6569). The
 * attributes are in the tables of the parent types, these have to be joined where the attribute is used.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class InheritedAttributeInLambdaTest {
    private static final String PACKAGE = "M._default_transferobjecttypes.";
    private final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
    private final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

    static Stream<Arguments> cases() {
        return Stream.of(
            Arguments.of("allRelationSort", "M::User!sort(u | u.home.tone ASC, u.name ASC)", "{ann=[ann, bob, cat], bob=[ann, bob, cat], cat=[ann, bob, cat]}"),
            Arguments.of("ownRelationSort", "self.office.workers!sort(u | u.home.tone ASC, u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allRelationFilter", "M::User!filter(u | u.home.tone == 'H')", "{ann=[ann], bob=[ann], cat=[ann]}"),
            Arguments.of("ownRelationFilter", "self.office.workers!filter(u | u.home.tone == 'H')", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allRelationFilterSelf", "M::User!filter(u | u.home.tone == self.home.tone)", "{ann=[ann], bob=[bob], cat=[]}"),
            Arguments.of("ownRelationFilterSelf", "self.office.workers!filter(u | u.home.tone == self.home.tone)", "{ann=[ann], bob=[bob], cat=[]}"),
            Arguments.of("allRelationCount", "M::User!filter(u | u.toys!count() > 1)", "{ann=[ann], bob=[ann], cat=[ann]}"),
            Arguments.of("ownRelationCount", "self.office.workers!filter(u | u.toys!count() > 1)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allRelationSortCount", "M::User!sort(u | u.toys!count() ASC)", "{ann=[cat, bob, ann], bob=[cat, bob, ann], cat=[cat, bob, ann]}"),
            Arguments.of("ownRelationSortCount", "self.office.workers!sort(u | u.toys!count() ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allRelationExists", "M::User!filter(u | u.toys!exists(b | b.shade == self.title))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("ownRelationExists", "self.office.workers!filter(u | u.toys!exists(b | b.shade == self.title))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("allRelationSortExists", "M::User!sort(u | u.toys!exists(b | b.shade == 'R') DESC, u.name DESC)", "{ann=[ann, cat, bob], bob=[ann, cat, bob], cat=[ann, cat, bob]}"),
            Arguments.of("ownRelationSortExists", "self.office.workers!sort(u | u.toys!exists(b | b.shade == 'R') DESC, u.name DESC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allRelationCountSelf", "M::User!filter(u | u.toys!filter(b | b.shade == self.home.tone)!count() > 0)!sort(u | u.name ASC)", "{ann=[], bob=[ann, bob], cat=[]}"),
            Arguments.of("ownRelationCountSelf", "self.office.workers!filter(u | u.toys!filter(b | b.shade == self.home.tone)!count() > 0)!sort(u | u.name ASC)", "{ann=[], bob=[ann, bob], cat=[]}"),
            Arguments.of("allRelationSelfCount", "M::User!filter(u | u.rank == self.toys!count())", "{ann=[], bob=[bob], cat=[]}"),
            Arguments.of("ownRelationSelfCount", "self.office.workers!filter(u | u.rank == self.toys!count())", "{ann=[], bob=[bob], cat=[]}"),
            Arguments.of("allSort", "M::User!sort(u | u.title ASC)", "{ann=[bob, ann, cat], bob=[bob, ann, cat], cat=[bob, ann, cat]}"),
            Arguments.of("ownSort", "self.office.workers!sort(u | u.title ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortDesc", "M::User!sort(u | u.title DESC, u.name ASC)", "{ann=[cat, ann, bob], bob=[cat, ann, bob], cat=[cat, ann, bob]}"),
            Arguments.of("ownSortDesc", "self.office.workers!sort(u | u.title DESC, u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortGrand", "M::User!sort(u | u.rank ASC)", "{ann=[bob, ann, cat], bob=[bob, ann, cat], cat=[bob, ann, cat]}"),
            Arguments.of("ownSortGrand", "self.office.workers!sort(u | u.rank ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortTwo", "M::User!sort(u | u.office.tone ASC, u.title ASC)", "{ann=[bob, ann, cat], bob=[bob, ann, cat], cat=[bob, ann, cat]}"),
            Arguments.of("ownSortTwo", "self.office.workers!sort(u | u.office.tone ASC, u.title ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortMixed", "M::User!sort(u | u.office.tone ASC, u.name DESC)", "{ann=[bob, ann, cat], bob=[bob, ann, cat], cat=[bob, ann, cat]}"),
            Arguments.of("ownSortMixed", "self.office.workers!sort(u | u.office.tone ASC, u.name DESC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortCalculated", "M::User!sort(u | u.rank * -1 ASC)", "{ann=[ann, bob, cat], bob=[ann, bob, cat], cat=[ann, bob, cat]}"),
            Arguments.of("ownSortCalculated", "self.office.workers!sort(u | u.rank * -1 ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allFilter", "M::User!filter(u | u.title == 'Y')", "{ann=[ann], bob=[ann], cat=[ann]}"),
            Arguments.of("ownFilter", "self.office.workers!filter(u | u.title == 'Y')", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allFilterSelf", "M::User!filter(u | u.title == self.title)", "{ann=[ann], bob=[bob], cat=[]}"),
            Arguments.of("ownFilterSelf", "self.office.workers!filter(u | u.title == self.title)", "{ann=[ann], bob=[bob], cat=[]}"),
            Arguments.of("allFilterSort", "M::User!filter(u | u.rank > 0)!sort(u | u.title ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[bob, ann]}"),
            Arguments.of("ownFilterSort", "self.office.workers!filter(u | u.rank > 0)!sort(u | u.title ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allFilterSelfSort", "M::User!filter(u | u.color == self.title)!sort(u | u.title ASC)", "{ann=[ann], bob=[bob], cat=[]}"),
            Arguments.of("ownFilterSelfSort", "self.office.workers!filter(u | u.color == self.title)!sort(u | u.title ASC)", "{ann=[ann], bob=[bob], cat=[]}"),
            Arguments.of("allSortSelf", "M::User!filter(u | u.rank > 0)!sort(u | u.color == self.title DESC, u.name DESC)", "{ann=[ann, bob], bob=[bob, ann], cat=[bob, ann]}"),
            Arguments.of("ownSortSelf", "self.office.workers!filter(u | u.rank > 0)!sort(u | u.color == self.title DESC, u.name DESC)", "{ann=[ann, bob], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortSelfBoth", "M::User!filter(u | u.rank > 0)!sort(u | u.title == self.title DESC, u.rank ASC)", "{ann=[ann, bob], bob=[bob, ann], cat=[bob, ann]}"),
            Arguments.of("ownSortSelfBoth", "self.office.workers!filter(u | u.rank > 0)!sort(u | u.title == self.title DESC, u.rank ASC)", "{ann=[ann, bob], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortSelfGrand", "M::User!filter(u | u.rank > 0)!sort(u | u.rank == self.rank DESC, u.name DESC)", "{ann=[ann, bob], bob=[bob, ann], cat=[bob, ann]}"),
            Arguments.of("ownSortSelfGrand", "self.office.workers!filter(u | u.rank > 0)!sort(u | u.rank == self.rank DESC, u.name DESC)", "{ann=[ann, bob], bob=[bob, ann], cat=[]}"),
            Arguments.of("allExists", "M::User!filter(u | u.favourites!exists(b | b.shade == 'R'))", "{ann=[ann], bob=[ann], cat=[ann]}"),
            Arguments.of("ownExists", "self.office.workers!filter(u | u.favourites!exists(b | b.shade == 'R'))", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allExistsSelf", "M::User!filter(u | u.favourites!exists(b | b.color == self.title))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("ownExistsSelf", "self.office.workers!filter(u | u.favourites!exists(b | b.color == self.title))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("allExistsBoth", "M::User!filter(u | u.favourites!exists(b | b.shade == self.title))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("ownExistsBoth", "self.office.workers!filter(u | u.favourites!exists(b | b.shade == self.title))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("allExistsOfRelation", "M::User!filter(u | u.office.balls!exists(b | b.shade == self.title))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("ownExistsOfRelation", "self.office.workers!filter(u | u.office.balls!exists(b | b.shade == self.title))!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allCount", "M::User!filter(u | u.favourites!filter(b | b.shade == 'R')!count() > 0)", "{ann=[ann], bob=[ann], cat=[ann]}"),
            Arguments.of("ownCount", "self.office.workers!filter(u | u.favourites!filter(b | b.shade == 'R')!count() > 0)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allCountSelf", "M::User!filter(u | u.favourites!filter(b | b.color == self.title)!count() > 0)!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("ownCountSelf", "self.office.workers!filter(u | u.favourites!filter(b | b.color == self.title)!count() > 0)!sort(u | u.name ASC)", "{ann=[ann, bob], bob=[ann], cat=[]}"),
            Arguments.of("allCountBoth", "M::User!filter(u | u.favourites!filter(b | b.shade == self.title)!count() > 0)!sort(u | u.title ASC)", "{ann=[bob, ann], bob=[ann], cat=[]}"),
            Arguments.of("ownCountBoth", "self.office.workers!filter(u | u.favourites!filter(b | b.shade == self.title)!count() > 0)!sort(u | u.title ASC)", "{ann=[bob, ann], bob=[ann], cat=[]}"),
            Arguments.of("allSumSelf", "M::User!filter(u | u.favourites!sum(b | b.size * self.rank) > 6)", "{ann=[ann], bob=[], cat=[]}"),
            Arguments.of("ownSumSelf", "self.office.workers!filter(u | u.favourites!sum(b | b.size * self.rank) > 6)", "{ann=[ann], bob=[], cat=[]}"),
            Arguments.of("allSumInherited", "M::User!filter(u | u.favourites!sum(b | b.weight) > 1)", "{ann=[ann], bob=[ann], cat=[ann]}"),
            Arguments.of("ownSumInherited", "self.office.workers!filter(u | u.favourites!sum(b | b.weight) > 1)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("allSortCountSelf", "M::User!sort(u | u.favourites!filter(b | b.color == self.title)!count() DESC, u.name DESC)", "{ann=[ann, bob, cat], bob=[ann, cat, bob], cat=[cat, bob, ann]}"),
            Arguments.of("ownSortCountSelf", "self.office.workers!sort(u | u.favourites!filter(b | b.color == self.title)!count() DESC, u.name DESC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allSortSumInherited", "M::User!filter(u | u.rank > 0)!sort(u | u.favourites!sum(b | b.weight) ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[bob, ann]}"),
            Arguments.of("ownSortSumInherited", "self.office.workers!filter(u | u.rank > 0)!sort(u | u.favourites!sum(b | b.weight) ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[]}"),
            Arguments.of("allSortExists", "M::User!sort(u | u.favourites!exists(b | b.shade == 'R') DESC, u.name DESC)", "{ann=[ann, cat, bob], bob=[ann, cat, bob], cat=[ann, cat, bob]}"),
            Arguments.of("ownSortExists", "self.office.workers!sort(u | u.favourites!exists(b | b.shade == 'R') DESC, u.name DESC)", "{ann=[ann, bob], bob=[ann, bob], cat=[]}"),
            Arguments.of("allRelationOfSelf", "M::User!filter(u | u.color == self.office.tone)", "{ann=[bob], bob=[bob], cat=[]}"),
            Arguments.of("ownRelationOfSelf", "self.office.workers!filter(u | u.color == self.office.tone)", "{ann=[bob], bob=[bob], cat=[]}"),
            Arguments.of("allCountRelationOfSelf", "M::User!filter(u | u.favourites!filter(b | b.shade == self.office.tone)!count() > 0)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("ownCountRelationOfSelf", "self.office.workers!filter(u | u.favourites!filter(b | b.shade == self.office.tone)!count() > 0)", "{ann=[ann], bob=[ann], cat=[]}"),
            Arguments.of("navSelf", "M::Office!filter(o | o.color == self.title).workers!sort(u | u.title ASC)", "{ann=[], bob=[bob, ann], cat=[]}"),
            Arguments.of("navInherited", "M::Office!filter(o | o.tone == 'R').workers!sort(u | u.rank ASC)", "{ann=[bob, ann], bob=[bob, ann], cat=[bob, ann]}"),
            Arguments.of("navSort", "M::Office!filter(o | o.tone == 'R').workers!filter(u | u.title == self.title)", "{ann=[ann], bob=[bob], cat=[]}"));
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
        final EntityType being = entity(newEntityTypeBuilder().withName("Being").withAttributes(stored("rank", integerType)).build());
        final EntityType thing = entity(newEntityTypeBuilder().withName("Thing").withAttributes(stored("shade", stringType), stored("weight", integerType)).build());
        final EntityType place = entity(newEntityTypeBuilder().withName("Place").withAttributes(stored("tone", stringType)).build());
        final EntityType ball = entity(newEntityTypeBuilder().withName("Ball").withGeneralizations(parent(thing)).withAttributes(ballName, stored("color", stringType), stored("size", integerType)).build());
        final EntityType person = entity(newEntityTypeBuilder().withName("Person").withGeneralizations(parent(being)).withAttributes(stored("title", stringType)).withRelations(rel("home", 1, place), rel("toys", -1, ball)).build());
        final EntityType office = entity(newEntityTypeBuilder().withName("Office").withGeneralizations(parent(place)).withAttributes(stored("color", stringType), stored("rate", integerType)).withRelations(rel("balls", -1, ball)).build());
        final DataMember userName = stored("name", stringType);
        final EntityType user = entity(newEntityTypeBuilder().withName("User").withGeneralizations(parent(person)).withAttributes(userName, stored("color", stringType), stored("level", integerType))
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
        model.getElements().addAll(Arrays.asList(stringType, integerType, being, person, thing, place, ball, office, user, userTO, probe));
        f.init(model, d);
        assertTrue(f.isInitialized(), "DAO initialized");
        try {
            final Payload y1 = c(f, "Ball", Payload.map("name", "y1", "color", "Y", "shade", "Y", "size", 1, "weight", 1)), y2 = c(f, "Ball", Payload.map("name", "y2", "color", "Y", "shade", "Y", "size", 2, "weight", 2)),
                    r3 = c(f, "Ball", Payload.map("name", "r3", "color", "R", "shade", "R", "size", 3, "weight", 3));
            final Payload house = c(f, "Place", Payload.map("tone", "H")), yard = c(f, "Place", Payload.map("tone", "Y"));
            final Payload ann = c(f, "User", Payload.map("name", "ann", "color", "Y", "title", "Y", "level", 2, "rank", 2, "home", house, "toys", List.of(y1, y2, r3), "favourites", List.of(y1, y2, r3)));
            final Payload bob = c(f, "User", Payload.map("name", "bob", "color", "R", "title", "R", "level", 1, "rank", 1, "home", yard, "toys", List.of(y1), "favourites", List.of(y1)));
            final Payload cat = c(f, "User", Payload.map("name", "cat"));
            final Payload o = c(f, "Office", Payload.map("color", "R", "tone", "R", "rate", 10, "balls", List.of(y2, r3), "workers", List.of(ann, bob)));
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

    private static Generalization parent(EntityType type) {
        return newGeneralizationBuilder().withTarget(type).build();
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
