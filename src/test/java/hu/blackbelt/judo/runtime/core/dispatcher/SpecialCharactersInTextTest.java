package hu.blackbelt.judo.runtime.core.dispatcher;

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newAccessBuilder;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Text values of filters and of the uniqueness check are compared as they are, whatever characters they have (JNG-6578).
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class SpecialCharactersInTextTest {

    private static final List<String> TEXTS = List.of("plain", "back\\slash", "backslash at the end\\", "two\\\\", "quo\"te", "\"quoted\"",
            "both\\\"", "both\\\" // ", "both\" or /* ", "apo'strophe", "line\nbreak", "not a line\\nbreak", "\\u0041", "\\b", "a :name ? {0} %_", "árvíztűrő €");

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final DataMember code = newDataMemberBuilder().withName("code").withDataType(stringType).withMemberType(MemberType.STORED)
                .withIdentifier(true).withRequired(true).build();
        final EntityType item = newEntityTypeBuilder().withName("Item").withAttributes(code).build();
        useEntityType(item).withMapping(newMappingBuilder().withTarget(item).build()).build();
        final TransferObjectType itemTO = newTransferObjectTypeBuilder().withName("ItemTO")
                .withMapping(newMappingBuilder().withTarget(item).build())
                .withAttributes(newDataMemberBuilder().withName("code").withDataType(stringType).withMemberType(MemberType.MAPPED)
                        .withBinding(code).withRequired(true).build())
                .build();
        final ActorType actor = newActorTypeBuilder().withName("A").withAnonymous(true).withKind(ActorKind.HUMAN)
                .withAccesses(newAccessBuilder().withName("items").withLower(0).withUpper(-1).withTarget(itemTO)
                        .withAccessType(AccessType.ALL).withCreateable(true).build())
                .build();
        final Model model = NamespaceBuilders.newModelBuilder().withName("M").build();
        model.getElements().addAll(List.of(stringType, item, itemTO, actor));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        TEXTS.forEach(text -> create(runtimeFixture, text));
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void filterFindsTheSameText(JudoRuntimeFixture runtimeFixture) {
        TEXTS.forEach(text -> assertThat(text, list(runtimeFixture, "equal", text), equalTo(List.of(text))));
    }

    @Test
    public void filterCanUseBackslashInARegularExpression(JudoRuntimeFixture runtimeFixture) {
        assertThat(list(runtimeFixture, "matches", "^\\w+$"), equalTo(List.of("plain")));
        assertThat(list(runtimeFixture, "matches", "^.*\\\\$"), equalTo(List.of("backslash at the end\\", "two\\\\")));
    }

    @Test
    public void secondRecordWithTheSameTextIsRefused(JudoRuntimeFixture runtimeFixture) {
        for (String text : TEXTS) {
            final ValidationException error = assertThrows(ValidationException.class, () -> create(runtimeFixture, text), text);
            assertThat(error.getValidationResults().toString(), containsString("IDENTIFIER_ATTRIBUTE_UNIQUENESS_VIOLATION"));
        }
    }

    private static void create(JudoRuntimeFixture runtimeFixture, String code) {
        runtimeFixture.getDispatcher().callOperation("M.A#_createInstanceItems", exchange(Payload.map("code", code)));
    }

    @SuppressWarnings("unchecked")
    private static List<String> list(JudoRuntimeFixture runtimeFixture, String operator, String value) {
        final Map<String, Object> filter = new HashMap<>(Map.of("operator", operator, "value", value));
        final Map<String, Object> output = runtimeFixture.getDispatcher()
                .callOperation("M.A#_listItems", exchange(new HashMap<>(Map.of("code", List.of(filter)))));
        return ((Collection<Map<String, Object>>) output.get("output")).stream().map(i -> (String) i.get("code")).sorted()
                .collect(Collectors.toList());
    }

    private static Map<String, Object> exchange(Map<String, Object> input) {
        return new HashMap<>(Map.of("__exposed", true, "input", input)); // as REST calls do
    }
}
