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
import hu.blackbelt.judo.dao.api.ValidationResult;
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
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.testcontainers.shaded.com.google.common.collect.ImmutableMap;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static hu.blackbelt.judo.runtime.core.validator.DefaultPayloadValidator.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsCollectionWithSize.hasSize;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class ConditionallyRequiredPayloadElementValidationTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    java.util.Map<String, Object> validationContext;

    protected String getModelName() {
        return MODEL_NAME;
    }

    protected static Model getEsmModel() {

        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember issueTitle = newDataMemberBuilder()
                .withName("title")
                .withDataType(stringType)
                .withRequired(true)
                .withMemberType(MemberType.STORED)
                .build();

        final DataMember issueDescription = newDataMemberBuilder()
                .withName("description")
                .withDataType(stringType)
                .withRequired(true)
                .withMemberType(MemberType.STORED)
                .build();

        final DataMember issueCategoryTitle = newDataMemberBuilder()
                .withName("title")
                .withDataType(stringType)
                .withRequired(true)
                .withMemberType(MemberType.STORED)
                .build();

        final DataMember issueCategoryDescription = newDataMemberBuilder()
                .withName("description")
                .withDataType(stringType)
                .withRequired(true)
                .withMemberType(MemberType.STORED)
                .build();

        final EntityType subIssueCategory = newEntityTypeBuilder()
                .withName("SubIssueCategory")
                .build();
        useEntityType(subIssueCategory).withMapping(newMappingBuilder().withTarget(subIssueCategory).build()).build();

        OneWayRelationMember subIssueCategoryRel = newOneWayRelationMemberBuilder()
                .withName("subIssueCategoryRel")
                .withLower(1).withUpper(1)
                .withTarget(subIssueCategory)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .build();

        final EntityType issueCategory = newEntityTypeBuilder()
                .withName("IssueCategory")
                .withAttributes(issueCategoryTitle)
                .withAttributes(issueCategoryDescription)
                .withRelations(subIssueCategoryRel)
                .build();
        useEntityType(issueCategory).withMapping(newMappingBuilder().withTarget(issueCategory).build()).build();

        OneWayRelationMember issueCategories = newOneWayRelationMemberBuilder()
                .withName("issueCategories")
                .withLower(0).withUpper(-1)
                .withTarget(issueCategory)
                .withMemberType(MemberType.STORED)
                .withRelationKind(RelationKind.ASSOCIATION)
                .build();

        final EntityType issue = newEntityTypeBuilder()
                .withName("Issue")
                .withAttributes(issueTitle)
                .withAttributes(issueDescription)
                .withRelations(issueCategories)
                .build();
        useEntityType(issue).withMapping(newMappingBuilder().withTarget(issue).build()).build();

        final TransferObjectType subIssueCategory_TO = newTransferObjectTypeBuilder()
                .withName("SubIssueCategory_TO")
                .withMapping(newMappingBuilder().withTarget(subIssueCategory).build())
                .build();

        final TransferObjectType issueCategory_TO = newTransferObjectTypeBuilder()
                .withName("IssueCategory_TO")
                .withMapping(newMappingBuilder().withTarget(issueCategory).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("title")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(issueCategoryTitle)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("description")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(issueCategoryDescription)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("subIssueCategories")
                        .withLower(1).withUpper(1)
                        .withBinding(subIssueCategoryRel)
                        .withTarget(subIssueCategory_TO)
                        .withMemberType(MemberType.MAPPED)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .build())
                .build();

        final TransferObjectType createIssueInput = newTransferObjectTypeBuilder()
                .withName("CreateIssueInput")
                .withAttributes(newDataMemberBuilder()
                        .withName("title")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.TRANSIENT)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("description")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.TRANSIENT)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("issueCategories")
                        .withLower(0).withUpper(-1)
                        .withTarget(issueCategory_TO)
                        .withMemberType(MemberType.TRANSIENT)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .build())
                .build();

        final TransferObjectType issue_TO = newTransferObjectTypeBuilder()
                .withName("Issue_TO")
                .withMapping(newMappingBuilder().withTarget(issue).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("title")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(issueTitle)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("description")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(issueDescription)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("issueCategories")
                        .withLower(0).withUpper(-1)
                        .withBinding(issueCategories)
                        .withTarget(issueCategory_TO)
                        .withMemberType(MemberType.MAPPED)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .build())
                .build();


        final ActorType actor = newActorTypeBuilder()
                .withName("Actor")
                .withAnonymous(false)
                .withKind(ActorKind.HUMAN)
                .build();

        final Model model = NamespaceBuilders.newModelBuilder().withName(MODEL_NAME).build();

        model.getElements().addAll(Arrays.asList(
                stringType, issue, issueCategory, issueCategory_TO, issue_TO, actor,
                createIssueInput, subIssueCategory_TO, subIssueCategory
        ));

        return model;
    }

    @BeforeAll
    public static void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getEsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
    }

    @BeforeEach
    public void beforeEach(){
        validationContext = new java.util.TreeMap<>();
        validationContext.put(LOCATION_KEY, "");
        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, false);
        validationContext.put(VALIDATE_MISSING_FEATURES_KEY, true);
    }

    @AfterAll
    public static void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    // Cases
    //
    //  Issue_TO/CreateIssueInput has no id, IssueCategory_TO has id
    //  Issue_TO/CreateIssueInput has no id, IssueCategory_TO has no id
    //  Issue_TO/CreateIssueInput has id, IssueCategory_TO has no id
    //  Issue_TO/CreateIssueInput has id, IssueCategory_TO has id


    //  Issue_TO/CreateIssueInput has no id, IssueCategory_TO has id
    @Test
    public void testPayloadFirstLevelHasIdSubLevelHasNotID(JudoRuntimeFixture runtimeFixture) {

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass issueCategory_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".IssueCategory_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload issueCategory = runtimeFixture.getDao().create(issueCategory_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "subIssueCategories", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().mask(ImmutableMap.of("title", true)).build());

        Payload validePayload = Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategories", List.of(issueCategory)
        );

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, validePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, validePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

    }

    //  Issue_TO/CreateIssueInput has no id, IssueCategory_TO has no id
    @Test
    public void testPayloadFirstLevelHasNoIdSubLevelHasNoID(JudoRuntimeFixture runtimeFixture) {

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload validePayload = Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategories", List.of(
                        Payload.map("title", "Title")
                )
        );

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, validePayload, validationContext, false);
        checkResults(validationResults);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, validePayload, validationContext, false);
        checkResults(validationResults);

    }

    //  Issue_TO/CreateIssueInput has id, IssueCategory_TO has no id
    @Test
    public void testPayloadFirstLevelHasIdSubLevelHasNoID(JudoRuntimeFixture runtimeFixture) {

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload issuePayload = runtimeFixture.getDao().create(issue_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategory", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().build());

        issuePayload.put("issueCategories",List.of(Payload.map("title", "Title")));
        issuePayload.remove("title");

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, issuePayload, validationContext, false);
        checkResults(validationResults);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, issuePayload, validationContext, false);
        checkResults(validationResults);

    }

    //  Issue_TO/CreateIssueInput has id, IssueCategory_TO has id
    @Test
    public void testPayloadFirstLevelHasIdSubLevelHasID(JudoRuntimeFixture runtimeFixture) {

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass issueCategory_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".IssueCategory_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload issuePayload = runtimeFixture.getDao().create(issue_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategory", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().build());

        Payload issueCategoryPayload = runtimeFixture.getDao().create(issueCategory_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "subIssueCategories", Payload.empty()
        ), DAO.QueryCustomizer.<UUID>builder().mask(ImmutableMap.of("title", true)).build());

        issuePayload.put("issueCategories", List.of(issueCategoryPayload));
        issuePayload.remove("title");

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, issuePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, issuePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

    }

    private static void checkResults(Collection<ValidationResult> validationResults) {
        assertThat(validationResults, hasSize(2));
        assertTrue(validationResults.stream().anyMatch(f -> "MISSING_REQUIRED_ATTRIBUTE".equals(f.getCode())
                && ValidationResult.Level.ERROR.equals(f.getLevel())));
        assertTrue(validationResults.stream().anyMatch(f -> "MISSING_REQUIRED_RELATION".equals(f.getCode())
                && ValidationResult.Level.ERROR.equals(f.getLevel())));
    }
}
