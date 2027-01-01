package hu.blackbelt.judo.runtime.core.dispatcher;

import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.dao.api.ValidationResult;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.measure.DurationType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.RangeType;
import hu.blackbelt.judo.meta.esm.structure.RelationKind;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.Primitive;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.exception.ValidationException;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newAccessBuilder;
import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A filter value that cannot be converted is an error. It used to become null, which means "the attribute has no value", so the client
 * got wrong records without an error (JNG-6495).
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class InvalidFilterValueTest {

    private static final String LIST = "M.A#_listThings";
    private static final String RANGE = "M.ThingTO#_getRangeReferenceSimilar";

    private static final Map<String, List<Object>> INVALID_VALUES = Map.of(
            "at", List.of("abc", "", "2026-07-15", "2026-07-15T12:00:00+02:00[Europe/Budapest]", 5),
            "day", List.of("abc", "", "2026-02-30", "2026-07-15T10:00:00Z"),
            "clock", List.of("abc", "", "25:00"),
            "count", List.of("abc", "", 5.5, 99999999999L),
            "price", List.of("abc", ""),
            "color", List.of("PINK", ""));

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final Map<String, Primitive> types = new LinkedHashMap<>();
        types.put("text", newStringTypeBuilder().withName("String").withMaxLength(255).build());
        types.put("count", newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build());
        types.put("price", newNumericTypeBuilder().withName("Decimal").withPrecision(12).withScale(3).build());
        types.put("day", newDateTypeBuilder().withName("Date").build());
        types.put("at", newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.MILLISECOND).build());
        types.put("clock", newTimeTypeBuilder().withName("Time").build());
        types.put("color", newEnumerationTypeBuilder().withName("Color").withMembers(
                newEnumerationMemberBuilder().withName("RED").withOrdinal(0).build(),
                newEnumerationMemberBuilder().withName("BLUE").withOrdinal(1).build()).build());
        final List<DataMember> stored = new ArrayList<>();
        final List<DataMember> mapped = new ArrayList<>();
        types.forEach((name, type) -> {
            final DataMember attribute = newDataMemberBuilder().withName(name).withDataType(type).withMemberType(MemberType.STORED).build();
            stored.add(attribute);
            mapped.add(newDataMemberBuilder().withName(name).withDataType(type).withMemberType(MemberType.MAPPED).withBinding(attribute).build());
        });

        final EntityType thing = newEntityTypeBuilder().withName("Thing").withAttributes(stored).build();
        final OneWayRelationMember similar = newOneWayRelationMemberBuilder().withName("similar").withLower(0).withUpper(-1).withTarget(thing)
                .withMemberType(MemberType.STORED).withRelationKind(RelationKind.ASSOCIATION).build();
        useEntityType(thing).withMapping(newMappingBuilder().withTarget(thing).build()).withRelations(similar).build();
        final TransferObjectType thingTO = newTransferObjectTypeBuilder().withName("ThingTO")
                .withMapping(newMappingBuilder().withTarget(thing).build()).withAttributes(mapped).build();
        useTransferObjectType(thingTO).withRelations(newOneWayRelationMemberBuilder().withName("similar").withLower(0).withUpper(-1)
                .withTarget(thingTO).withMemberType(MemberType.MAPPED).withRelationKind(RelationKind.ASSOCIATION).withBinding(similar)
                .withRangeType(RangeType.DERIVED).withRangeExpression("M::Thing").build()).build();
        final ActorType actor = newActorTypeBuilder().withName("A").withAnonymous(true).withKind(ActorKind.HUMAN)
                .withAccesses(newAccessBuilder().withName("things").withLower(0).withUpper(-1).withTarget(thingTO)
                        .withAccessType(AccessType.DERIVED).withGetterExpression("M::Thing").withCreateable(true).withUpdateable(true).build())
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName("M").build();
        model.getElements().addAll(types.values());
        model.getElements().addAll(List.of(thing, thingTO, actor));
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass type = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.Thing").orElseThrow();
        runtimeFixture.getDao().create(type, Payload.map("text", "full", "count", 5, "price", 2.5, "day", LocalDate.of(2026, 7, 15),
                "at", LocalDateTime.of(2026, 7, 15, 10, 0), "clock", LocalTime.of(10, 30), "color", 0), null);
        runtimeFixture.getDao().create(type, Payload.map("text", "empty"), null);
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void invalidValueOfAListFilterIsRefused(JudoRuntimeFixture runtimeFixture) {
        INVALID_VALUES.forEach((attribute, values) -> values.forEach(value ->
                List.of(equal(attribute), notEqual(attribute)).forEach(operator ->
                        assertRefused(attribute + "[0].value", () -> call(runtimeFixture, LIST, filter(attribute, operator, value))))));
    }

    @Test
    public void invalidOperatorIsRefused(JudoRuntimeFixture runtimeFixture) {
        assertRefused("text[0].operator", () -> call(runtimeFixture, LIST, filter("text", "nonsense", "full")));
    }

    @Test
    public void validValueAndNullWork(JudoRuntimeFixture runtimeFixture) {
        final Map<String, Object> values = Map.of("at", "2026-07-15T12:00:00+02:00", "day", "2026-07-15", "clock", "10:30",
                "count", "5", "price", 2.5, "color", "RED");
        values.forEach((attribute, value) -> {
            assertThat(attribute, call(runtimeFixture, LIST, filter(attribute, equal(attribute), value)), equalTo(List.of("full")));
            assertThat(attribute, call(runtimeFixture, LIST, filter(attribute, equal(attribute), null)), equalTo(List.of("empty")));
            assertThat(attribute, call(runtimeFixture, LIST, filter(attribute, notEqual(attribute), null)), equalTo(List.of("full")));
        });
    }

    @Test
    public void onlyTheFilterOfARangeIsStrict(JudoRuntimeFixture runtimeFixture) {
        // the form can be half filled when the user opens the selector
        final Map<String, Object> form = new HashMap<>(Map.of("text", "new", "day", "abc", "count", "abc"));

        assertThat(call(runtimeFixture, RANGE, range(form, filter("day", "equal", "2026-07-15"))), equalTo(List.of("full")));
        assertThat(call(runtimeFixture, RANGE, range(form, filter("day", "equal", null))), equalTo(List.of("empty")));
        assertRefused("queryCustomizer.day[0].value", () -> call(runtimeFixture, RANGE, range(form, filter("day", "equal", "abc"))));
    }

    private static void assertRefused(String location, Runnable call) {
        final ValidationException error = assertThrows(ValidationException.class, call::run, location);
        assertThat(error.getValidationResults().stream().map(ValidationResult::getCode).collect(Collectors.toList()),
                equalTo(List.of("CONVERSION_FAILED")));
        final String actual = String.valueOf(error.getValidationResults().iterator().next().getLocation());
        assertTrue(actual.endsWith(location), actual);
    }

    private static String equal(String attribute) {
        return "color".equals(attribute) ? "equals" : "equal";
    }

    private static String notEqual(String attribute) {
        return "color".equals(attribute) ? "notEquals" : "notEqual";
    }

    private static Map<String, Object> filter(String attribute, String operator, Object value) {
        final Map<String, Object> filter = new HashMap<>();
        filter.put("operator", operator);
        filter.put("value", value);
        return new HashMap<>(Map.of(attribute, List.of(filter)));
    }

    private static Map<String, Object> range(Map<String, Object> form, Map<String, Object> queryCustomizer) {
        return new HashMap<>(Map.of("owner", new HashMap<>(form), "queryCustomizer", queryCustomizer));
    }

    @SuppressWarnings("unchecked")
    private static List<Object> call(JudoRuntimeFixture runtimeFixture, String operation, Map<String, Object> input) {
        final Map<String, Object> exchange = new HashMap<>(Map.of("__exposed", true, "input", input)); // as REST calls do
        return ((Collection<Map<String, Object>>) runtimeFixture.getDispatcher().callOperation(operation, exchange).get("output")).stream()
                .map(thing -> thing.get("text")).collect(Collectors.toList());
    }
}
