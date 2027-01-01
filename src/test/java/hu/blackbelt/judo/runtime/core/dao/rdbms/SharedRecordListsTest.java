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

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A record that several records of an answer refer to has its lists at every place, not only at one of them (JNG-6585).
 * Model: {@code Rack.groups[*] -> Group.template[1] -> Template.parameters[*]}, {@code Template.kind[1] -> Kind.values[*]}.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class SharedRecordListsTest {
    /** Number of IDs in one SQL statement (chunkSize of SelectStatementExecutor). */
    private static final int CHUNK_SIZE = 1000;

    private static final String DEFAULT = "M._default_transferobjecttypes.";

    private JudoRuntimeFixture fixture;

    @BeforeEach
    void setUp(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType string = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final Type parameter = new Type("Parameter", string);
        final Type value = new Type("Value", string);
        final Type kind = new Type("Kind", string);
        final Type template = new Type("Template", string);
        final Type group = new Type("Group", string);
        final Type rack = new Type("Rack", string);
        kind.relation("values", -1, value);
        template.relation("parameters", -1, parameter);
        template.relation("kind", 1, kind);
        group.relation("template", 1, template);
        rack.relation("groups", -1, group);

        final Model model = NamespaceBuilders.newModelBuilder().withName("M").build();
        model.getElements().add(string);
        for (Type type : List.of(parameter, value, kind, template, group, rack)) {
            model.getElements().addAll(Arrays.asList(type.entity, type.transfer));
        }
        fixture = runtimeFixture;
        fixture.init(model, datasourceFixture);
        assertTrue(fixture.isInitialized(), "DAO initialized");
    }

    @AfterEach
    void tearDown() {
        fixture.dropDatabase();
    }

    @Test
    void sharedRecordOfListedRecords() {
        final Payload shared = template("shared", "a", "b");
        final Payload own = template("own", "c");
        final Payload empty = template("empty");
        create("Group", "g1", Map.of("template", shared));
        create("Group", "g2", Map.of("template", shared));
        create("Group", "g3", Map.of("template", shared));
        create("Group", "g4", Map.of("template", own));
        create("Group", "g5", Map.of("template", empty));
        create("Group", "g6", Map.of());

        assertEquals(Map.of(
                "g1", "shared[a, b] shared-kind[shared-value]",
                "g2", "shared[a, b] shared-kind[shared-value]",
                "g3", "shared[a, b] shared-kind[shared-value]",
                "g4", "own[c] own-kind[own-value]",
                "g5", "empty[] empty-kind[empty-value]",
                "g6", "-"), groups(all("GroupTO")));
    }

    @Test
    void sharedRecordInNestedLists() {
        final Payload shared = template("shared", "a", "b");
        final Payload g1 = create("Group", "g1", Map.of("template", shared));
        final Payload g2 = create("Group", "g2", Map.of("template", shared));
        final Payload g3 = create("Group", "g3", Map.of("template", shared));
        create("Rack", "r1", Map.of("groups", List.of(g1, g2)));
        create("Rack", "r2", Map.of("groups", List.of(g2, g3)));

        final String expected = "shared[a, b] shared-kind[shared-value]";
        final Map<String, Object> racks = new TreeMap<>();
        all("RackTO").forEach(r -> racks.put(r.getAs(String.class, "name"), groups(r.getAsCollectionPayload("groups"))));
        assertEquals(Map.of(
                "r1", Map.of("g1", expected, "g2", expected),
                "r2", Map.of("g2", expected, "g3", expected)), racks);
    }

    /** The records do not fit into one SQL statement: neither missing, nor repeated elements. */
    @Test
    void sharedRecordOfMoreRecordsThanTheChunkSize() {
        final Payload shared = template("shared", "a", "b");
        final List<Payload> groups = IntStream.range(0, 2 * CHUNK_SIZE + 10)
                .mapToObj(i -> create("Group", "g" + i, Map.of("template", shared))).toList();
        create("Rack", "r1", Map.of("groups", groups));

        final Map<String, String> read = groups(all("RackTO").get(0).getAsCollectionPayload("groups"));
        assertEquals(groups.size(), read.size());
        assertEquals(Map.of("shared[a, b] shared-kind[shared-value]", (long) groups.size()),
                read.values().stream().collect(Collectors.groupingBy(v -> v, Collectors.counting())));

        final Map<String, String> byIds = groups(fixture.getDao().getByIdentifiers(type("GroupTO"),
                groups.stream().map(g -> (Serializable) g.get(fixture.getIdProvider().getName())).collect(Collectors.toList())));
        assertEquals(read, byIds);
    }

    private Payload template(String name, String... parameters) {
        final Payload kind = create("Kind", name + "-kind", Map.of("values", List.of(create("Value", name + "-value", Map.of()))));
        final List<Payload> created = new ArrayList<>();
        for (String parameter : parameters) {
            created.add(create("Parameter", parameter, Map.of()));
        }
        return create("Template", name, Map.of("parameters", created, "kind", kind));
    }

    private Payload create(String type, String name, Map<String, Object> relations) {
        final Payload payload = Payload.map("name", name);
        payload.putAll(relations);
        final String id = fixture.getIdProvider().getName();
        return Payload.map(id, fixture.getDao().create(type(DEFAULT + type), payload, null).get(id));
    }

    private List<Payload> all(String type) {
        return fixture.getDao().getAllOf(type(type));
    }

    private EClass type(String name) {
        return fixture.getAsmUtils().getClassByFQName(name.contains(".") ? name : "M." + name).orElseThrow();
    }

    /** Group name -> {@code template[parameters] kind[values]}. */
    private static Map<String, String> groups(Collection<Payload> groups) {
        final Map<String, String> result = new TreeMap<>();
        for (Payload group : groups) {
            final Payload template = group.getAsPayload("template");
            final String name = group.getAs(String.class, "name");
            assertNull(result.put(name, template == null ? "-"
                    : withList(template, "parameters") + " " + withList(template.getAsPayload("kind"), "values")), () -> name + " is repeated");
        }
        return result;
    }

    private static String withList(Payload record, String list) {
        return record.getAs(String.class, "name") + record.getAsCollectionPayload(list).stream()
                .map(e -> e.getAs(String.class, "name")).sorted().toList();
    }

    /** An entity with a name, and the transfer object that contains all of its relations. */
    private static final class Type {
        private final EntityType entity;
        private final TransferObjectType transfer;

        private Type(String name, StringType string) {
            final DataMember stored = newDataMemberBuilder().withName("name").withDataType(string).withMemberType(MemberType.STORED).build();
            entity = newEntityTypeBuilder().withName(name).withAttributes(stored).build();
            entity.setMapping(newMappingBuilder().withTarget(entity).build());
            transfer = newTransferObjectTypeBuilder().withName(name + "TO").withMapping(newMappingBuilder().withTarget(entity).build())
                    .withAttributes(newDataMemberBuilder().withName("name").withDataType(string).withMemberType(MemberType.MAPPED).withBinding(stored).build())
                    .build();
        }

        private void relation(String name, int upper, Type target) {
            final OneWayRelationMember stored = newOneWayRelationMemberBuilder().withName(name).withLower(0).withUpper(upper)
                    .withTarget(target.entity).withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build();
            useEntityType(entity).withRelations(stored).build();
            useTransferObjectType(transfer).withRelations(newOneWayRelationMemberBuilder().withName(name).withLower(0).withUpper(upper)
                    .withTarget(target.transfer).withMemberType(MemberType.MAPPED).withBinding(stored).withRelationKind(RelationKind.AGGREGATION).build()).build();
        }
    }
}
