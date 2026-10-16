package hu.blackbelt.judo.runtime.core.dispatcher;

/*-
 * #%L
 * JUDO Runtime Core :: JUDO Language Integration Tests
 * %%
 * Copyright (C) 2018 - 2022 BlackBelt Technology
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
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.accesspoint.AccessType;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorKind;
import hu.blackbelt.judo.meta.esm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.ENamedElement;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the key filter of {@link ResponseConverter} against the real pipeline-generated ASM model:
 * only declared features (minus default-value companions) and keep properties with non-null values may be returned.
 */
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class ResponseConverterKeyFilterTest {

    private static final String MODEL_NAME = "M";
    private static final String ENTITY_TYPE_KEY = "__entityType";
    private static final String VERSION_KEY = "__version";

    @BeforeAll
    public static void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        // Child entity + ChildTO (label has a default value)
        final DataMember labelOfChild = newDataMemberBuilder()
                .withName("label").withDataType(stringType).withMemberType(MemberType.STORED).build();
        final EntityType child = newEntityTypeBuilder().withName("Child").withAttributes(labelOfChild).build();
        useEntityType(child).withMapping(newMappingBuilder().withTarget(child).build()).build();
        final TransferObjectType childTO = newTransferObjectTypeBuilder()
                .withName("ChildTO")
                .withMapping(newMappingBuilder().withTarget(child).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("label").withDataType(stringType).withMemberType(MemberType.MAPPED)
                        .withBinding(labelOfChild).withDefaultExpression("'defaultLabel'").build())
                .build();

        // Parent entity + ParentTO (name has a default value, code has not, child is embedded)
        final DataMember nameOfParent = newDataMemberBuilder()
                .withName("name").withDataType(stringType).withMemberType(MemberType.STORED).build();
        final DataMember codeOfParent = newDataMemberBuilder()
                .withName("code").withDataType(stringType).withMemberType(MemberType.STORED).build();
        final OneWayRelationMember childOfParent = newOneWayRelationMemberBuilder()
                .withName("child").withTarget(child)
                .withCreateable(true).withUpdateable(true).withDeleteable(true)
                .withLower(0).withUpper(1)
                .withMemberType(MemberType.STORED).withRelationKind(RelationKind.COMPOSITION)
                .build();
        final EntityType parent = newEntityTypeBuilder().withName("Parent")
                .withAttributes(nameOfParent, codeOfParent).withRelations(childOfParent).build();
        useEntityType(parent).withMapping(newMappingBuilder().withTarget(parent).build()).build();
        final TransferObjectType parentTO = newTransferObjectTypeBuilder()
                .withName("ParentTO")
                .withMapping(newMappingBuilder().withTarget(parent).build())
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MemberType.MAPPED)
                                .withBinding(nameOfParent).withDefaultExpression("'defaultName'").build(),
                        newDataMemberBuilder().withName("code").withDataType(stringType).withMemberType(MemberType.MAPPED)
                                .withBinding(codeOfParent).build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("child").withTarget(childTO).withBinding(childOfParent)
                        .withCreateable(true).withUpdateable(true).withDeleteable(true)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.MAPPED).withRelationKind(RelationKind.AGGREGATION)
                        .build())
                .build();

        final ActorType actor = newActorTypeBuilder()
                .withName("PublicActor")
                .withAnonymous(true).withKind(ActorKind.HUMAN)
                .withAccesses(newAccessBuilder()
                        .withName("parents").withLower(0).withUpper(-1)
                        .withTarget(parentTO).withAccessType(AccessType.ALL).build())
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();
        model.getElements().addAll(Arrays.asList(stringType, child, childTO, parent, parentTO, actor));

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass parentEntityType = runtimeFixture.getAsmUtils()
                .getClassByFQName(MODEL_NAME + "._default_transferobjecttypes.Parent").orElseThrow();
        runtimeFixture.getDao().create(parentEntityType,
                Payload.map("name", "p1", "code", "c1", "child", Payload.map("label", "l1")),
                DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build());
    }

    @AfterAll
    public static void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void keepsDeclaredFeatures(JudoRuntimeFixture runtimeFixture) {
        final Payload result = convert(runtimeFixture, Payload.map("name", "n", "code", "c"));

        assertThat(result.keySet(), containsInAnyOrder("name", "code"));
        assertThat(result.get("name"), equalTo("n"));
        assertThat(result.get("code"), equalTo("c"));
    }

    @Test
    public void removesDefaultValueCompanionKey(JudoRuntimeFixture runtimeFixture) {
        final EClass parentTO = parentTO(runtimeFixture);
        final String companion = companionOf(parentTO, "name");
        // Precondition: the companion IS a real feature of the generated type, so only the default rule can drop it.
        assertThat(featureNames(parentTO), hasItem(companion));

        final Payload result = convert(runtimeFixture, Payload.map("name", "n", companion, "leakedDefault"));

        assertThat(result.keySet(), contains("name"));
    }

    @Test
    public void removesUnknownKeys(JudoRuntimeFixture runtimeFixture) {
        final Payload result = convert(runtimeFixture, Payload.map("name", "n", "notAFeature", "x", "_hidden", "y"));

        assertThat(result.keySet(), contains("name"));
    }

    @Test
    public void removesDeclaredFeatureWithNullValue(JudoRuntimeFixture runtimeFixture) {
        final Map<String, Object> input = new HashMap<>();
        input.put("name", "n");
        input.put("code", null);

        final Payload result = convert(runtimeFixture, input);

        assertThat(result.keySet(), contains("name"));
    }

    @Test
    public void keepsKeepPropertiesAndDropsThemWhenNull(JudoRuntimeFixture runtimeFixture) {
        final String idName = runtimeFixture.getIdProvider().getName();
        final Map<String, Object> input = new HashMap<>();
        input.put("name", "n");
        input.put(idName, UUID.randomUUID());
        input.put(ENTITY_TYPE_KEY, "M.Parent");
        input.put(VERSION_KEY, null);

        final Payload result = convert(runtimeFixture, input);

        assertThat(result.keySet(), containsInAnyOrder("name", idName, ENTITY_TYPE_KEY));
    }

    @Test
    public void appliesEmbeddedTypesOwnRules(JudoRuntimeFixture runtimeFixture) {
        final EClass parentTO = parentTO(runtimeFixture);
        final EReference childReference = (EReference) parentTO.getEStructuralFeature("child");
        assertTrue(AsmUtils.isEmbedded(childReference), "child must be embedded so the converter descends into it");
        final EClass childTO = childReference.getEReferenceType();
        final String childCompanion = companionOf(childTO, "label");
        final String parentCompanion = companionOf(parentTO, "name");

        final Payload result = convert(runtimeFixture, Payload.map(
                "name", "n",
                "child", Payload.map(
                        "label", "l",
                        childCompanion, "leakedChildDefault",
                        "notAFeature", "x",
                        // a key that is allowed on the parent type only
                        "code", "parentOnly")));

        assertThat(result.keySet(), containsInAnyOrder("name", "child"));
        assertThat(result.getAsPayload("child").keySet(), contains("label"));
        assertThat(featureNames(childTO), not(hasItem(parentCompanion)));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void exposedDispatcherListReturnsOnlyAllowedKeys(JudoRuntimeFixture runtimeFixture) {
        final EClass actorType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".PublicActor").orElseThrow();
        final Map<String, Object> exchange = new HashMap<>();
        exchange.put("__exposed", true);

        final Collection<Map<String, Object>> rows = (Collection<Map<String, Object>>) runtimeFixture.getDispatcher()
                .callOperation(AsmUtils.getClassifierFQName(actorType) + "#_listParents", exchange).get("output");

        assertThat(rows, hasSize(1));
        final Map<String, Object> row = rows.iterator().next();
        assertThat(row.get("name"), equalTo("p1"));
        assertThat(row.get("code"), equalTo("c1"));
        assertOnlyAllowedKeys(row, parentTO(runtimeFixture));

        final Map<String, Object> child = (Map<String, Object>) row.get("child");
        assertThat(child.get("label"), equalTo("l1"));
        assertOnlyAllowedKeys(child, ((EReference) parentTO(runtimeFixture).getEStructuralFeature("child")).getEReferenceType());
    }

    /** Every non-metadata key must be a declared, non-companion feature; no value may be null. */
    private static void assertOnlyAllowedKeys(final Map<String, Object> row, final EClass type) {
        final Set<String> companions = companionsOf(type);
        assertThat("type must have default companions for this check to be meaningful", companions, not(empty()));
        final Set<String> allowed = featureNames(type);
        allowed.removeAll(companions);

        for (final Map.Entry<String, Object> entry : row.entrySet()) {
            assertThat("value of " + entry.getKey(), entry.getValue(), notNullValue());
            if (!entry.getKey().startsWith("__")) {
                assertThat("key " + entry.getKey() + " of " + type.getName(), allowed, hasItem(entry.getKey()));
            }
        }
        assertThat(row.keySet(), everyItem(not(in(companions))));
    }

    private static Payload convert(final JudoRuntimeFixture runtimeFixture, final Map<String, Object> input) {
        return ResponseConverter.builder()
                .transferObjectType(parentTO(runtimeFixture))
                .asmModel(runtimeFixture.getAsmModel())
                .coercer(runtimeFixture.getDataTypeManager().getCoercer())
                .keepProperties(Arrays.asList(runtimeFixture.getIdProvider().getName(), ENTITY_TYPE_KEY, VERSION_KEY))
                .build()
                .convert(input)
                .orElseThrow();
    }

    private static EClass parentTO(final JudoRuntimeFixture runtimeFixture) {
        return runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ParentTO").orElseThrow();
    }

    private static String companionOf(final EClass type, final String featureName) {
        return AsmUtils.getExtensionAnnotationValue(type.getEStructuralFeature(featureName), "default", false)
                .orElseThrow(() -> new AssertionError(type.getName() + "." + featureName + " has no default annotation"));
    }

    private static Set<String> companionsOf(final EClass type) {
        return type.getEAllStructuralFeatures().stream()
                .map(f -> AsmUtils.getExtensionAnnotationValue(f, "default", false))
                .flatMap(Optional::stream)
                .collect(Collectors.toSet());
    }

    private static Set<String> featureNames(final EClass type) {
        return type.getEAllStructuralFeatures().stream()
                .map(ENamedElement::getName)
                .collect(Collectors.toCollection(HashSet::new));
    }
}
