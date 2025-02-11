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
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.shaded.com.google.common.collect.ImmutableMap;

import java.util.Arrays;
import java.util.Collection;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static hu.blackbelt.judo.runtime.core.validator.DefaultPayloadValidator.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    protected static Model getEsmModel(RelationKind relationType) {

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


        final DataMember subIssueCategoryTitle = newDataMemberBuilder()
                .withName("title")
                .withDataType(stringType)
                .withRequired(true)
                .withMemberType(MemberType.STORED)
                .build();

        final EntityType subIssueCategory = newEntityTypeBuilder()
                .withName("SubIssueCategory")
                .withAttributes(subIssueCategoryTitle)
                .build();
        subIssueCategory.setMappedEntity(subIssueCategory);


        OneWayRelationMember subIssueCategoryRel = newOneWayRelationMemberBuilder()
                .withName("subIssueCategory")
                .withLower(1).withUpper(1)
                .withTarget(subIssueCategory)
                .withMemberType(MemberType.STORED)
                .withRelationKind(relationType)
                .build();

        final EntityType issueCategory = newEntityTypeBuilder()
                .withName("IssueCategory")
                .withAttributes(issueCategoryTitle)
                .withAttributes(issueCategoryDescription)
                .withRelations(subIssueCategoryRel)
                .build();
        useEntityType(issueCategory).withMapping(newMappingBuilder().withTarget(issueCategory).build()).build();

        OneWayRelationMember issueCategoryForAgg = newOneWayRelationMemberBuilder()
                .withName("issueCategoryForAgg")
                .withLower(1).withUpper(1)
                .withTarget(issueCategory)
                .withMemberType(MemberType.STORED)
                .withRelationKind(relationType)
                .build();

        OneWayRelationMember issueCategoryForAss = newOneWayRelationMemberBuilder()
                .withName("issueCategoryForAss")
                .withLower(1).withUpper(1)
                .withTarget(issueCategory)
                .withMemberType(MemberType.STORED)
                .withRelationKind(relationType)
                .build();

        final EntityType issue = newEntityTypeBuilder()
                .withName("Issue")
                .withAttributes(issueTitle)
                .withAttributes(issueDescription)
                .withRelations(issueCategoryForAgg)
                .withRelations(issueCategoryForAss)
                .build();
        issue.setMappedEntity(issue);

        final TransferObjectType subIssueCategory_TO = newTransferObjectTypeBuilder()
                .withName("SubIssueCategory_TO")
                .withMapping(newMappingBuilder().withTarget(subIssueCategory).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("title")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(subIssueCategoryTitle)
                        .build())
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
                        .withName("subIssueCategory")
                        .withLower(1).withUpper(1)
                        .withBinding(subIssueCategoryRel)
                        .withTarget(subIssueCategory_TO)
                        .withMemberType(MemberType.MAPPED)
                        .withRelationKind(RelationKind.ASSOCIATION)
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
                        .withName("issueCategoryAgg")
                        .withLower(1).withUpper(1)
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
                        .withName("issueCategoryAgg")
                        .withLower(1).withUpper(1)
                        .withBinding(issueCategoryForAgg)
                        .withTarget(issueCategory_TO)
                        .withMemberType(MemberType.MAPPED)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("issueCategoryAss")
                        .withLower(1).withUpper(1)
                        .withBinding(issueCategoryForAss)
                        .withTarget(issueCategory_TO)
                        .withMemberType(MemberType.MAPPED)
                        .withRelationKind(RelationKind.ASSOCIATION)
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

    @BeforeEach
    public void beforeEach() {
        validationContext = new java.util.TreeMap<>();
        validationContext.put(LOCATION_KEY, "");
        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, true);
        validationContext.put(VALIDATE_MISSING_FEATURES_KEY, true);
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    // Cases
    //
    //  Issue_TO/CreateIssueInput doesn't have id, IssueCategory_TO has id
    //  Issue_TO/CreateIssueInput doesn't have id, IssueCategory_TO doesn't have id
    //  Issue_TO/CreateIssueInput has id, IssueCategory_TO doesn't have id
    //  Issue_TO/CreateIssueInput has id, IssueCategory_TO has id
    //  Issue_TO/CreateIssueInput has id and required elements value is null
    //  Issue_TO/CreateIssueInput doesn't have id and required elements value is null

    //  Issue_TO/CreateIssueInput doesn't have id, IssueCategory_TO has id
    @ParameterizedTest
    @EnumSource(value = RelationKind.class, names = {"ASSOCIATION", "COMPOSITION"})
    public void testPayloadFirstLevelDoesNotHaveIdSubLevelHasID(RelationKind relationKind, JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getEsmModel(relationKind), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass issueCategory_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".IssueCategory_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();
        EClass subIssueCategory_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".SubIssueCategory_TO").orElseThrow();

        //issueCategory must contains subIssueCategories

        Payload issueCategory = runtimeFixture.getDao().create(issueCategory_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "subIssueCategory", Payload.map("title", "Title") // create new subIssueCategories
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        Payload subIssueCategory = runtimeFixture.getDao().getAllOf(subIssueCategory_TOType).get(0);

        // Manipulate payload
        subIssueCategory.remove("title");
        issueCategory.put("subIssueCategory", subIssueCategory);
        issueCategory.remove("title");

        Payload validatePayload = Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategoryAgg", issueCategory
        );

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, false);

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, validatePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, true);

        validatePayload.put("issueCategoryAss", issueCategory);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, validatePayload, validationContext, true);
        assertTrue(validationResults.isEmpty());

        // Payload doesn't contain the required issueCategoryAgg
        validatePayload.remove("issueCategoryAgg", issueCategory);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, validatePayload, validationContext, false);
        assertEquals(1, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg");

        // Payload doesn't contain the required issueCategoryAss
        validatePayload.put("issueCategoryAgg", issueCategory);
        validatePayload.remove("issueCategoryAss", issueCategory);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, validatePayload, validationContext, false);
        assertEquals(1, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAss");

    }

    //  Issue_TO/CreateIssueInput doesn't have id, IssueCategory_TO doesn't have id
    @ParameterizedTest
    @EnumSource(value = RelationKind.class, names = {"ASSOCIATION", "COMPOSITION"})
    public void testPayloadFirstLevelDoesNotHaveIdSubLevelDoesNotHaveID(RelationKind relationKind,JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getEsmModel(relationKind), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload validatePayload = Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategoryAgg", Payload.map("title", "Title")
        );

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, false);

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, validatePayload, validationContext, false);
        assertEquals(2, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_ATTRIBUTE", "issueCategoryAgg.description");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg.subIssueCategory");

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, true);

        validatePayload.put("issueCategoryAss", Payload.map("title", "Title"));

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, validatePayload, validationContext, false);
        assertEquals(4, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_ATTRIBUTE", "issueCategoryAgg.description");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg.subIssueCategory");
        checkResultsError(validationResults, "MISSING_REQUIRED_ATTRIBUTE", "issueCategoryAss.description");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAss.subIssueCategory");

        // Payload doesn't contain the required issueCategoryAss and issueCategoryAgg
        validatePayload.remove("issueCategoryAgg");
        validatePayload.remove("issueCategoryAss");

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, validatePayload, validationContext, false);
        assertEquals(2, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAss");

    }

    //  Issue_TO/CreateIssueInput has id, IssueCategory_TO doesn't have id
    @ParameterizedTest
    @EnumSource(value = RelationKind.class, names = {"ASSOCIATION", "COMPOSITION"})
    public void testPayloadFirstLevelHasIdSubLevelDoesNotHaveID(RelationKind relationKind, JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getEsmModel(relationKind), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload issuePayload = runtimeFixture.getDao().create(issue_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategoryAgg", Payload.map(
                        "title", "Title",
                        "description", "Description",
                        "subIssueCategory", Payload.map("title", "Title")
                ),
                "issueCategoryAss", Payload.map("title", "Title",
                        "description", "Description",
                        "subIssueCategory", Payload.map("title", "Title")
                )
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        issuePayload.put("issueCategoryAgg", Payload.map("title", "Title"));

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, false);

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, issuePayload, validationContext, false);
        assertEquals(2, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_ATTRIBUTE", "issueCategoryAgg.description");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg.subIssueCategory");

        issuePayload.put("issueCategoryAss", Payload.map("title", "Title"));

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, true);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, issuePayload, validationContext, false);
        assertEquals(4, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_ATTRIBUTE", "issueCategoryAgg.description");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg.subIssueCategory");
        checkResultsError(validationResults, "MISSING_REQUIRED_ATTRIBUTE", "issueCategoryAss.description");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAss.subIssueCategory");

        // Check payload is okay without relations

        issuePayload.remove("issueCategoryAss");
        issuePayload.remove("issueCategoryAgg");

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, issuePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

    }

    //  Issue_TO/CreateIssueInput has id, IssueCategory_TO has id
    @ParameterizedTest
    @EnumSource(value = RelationKind.class, names = {"ASSOCIATION", "COMPOSITION"})
    public void testPayloadFirstLevelHasIdSubLevelHasID(RelationKind relationKind, JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getEsmModel(relationKind), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass issueCategory_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".IssueCategory_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload issuePayload = runtimeFixture.getDao().create(issue_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategoryAgg", Payload.map(
                        "title", "Title",
                        "description", "Description",
                        "subIssueCategory", Payload.map("title", "Title")
                ),
                "issueCategoryAss", Payload.map("title", "Title",
                        "description", "Description",
                        "subIssueCategory", Payload.map("title", "Title")
                )
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        Payload issueCategoryPayload = runtimeFixture.getDao().create(issueCategory_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "subIssueCategory", Payload.map("title", "Title")
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().mask(ImmutableMap.of("title", true)).build());

        issueCategoryPayload.remove("title");
        issuePayload.put("issueCategoryAgg", issueCategoryPayload);
        issuePayload.remove("title");

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, false);

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, issuePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, true);

        issuePayload.put("issueCategoryAss", issueCategoryPayload);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, issuePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

        // Check payload is okey without relations

        issuePayload.remove("issueCategoryAss");
        issuePayload.remove("issueCategoryAgg");

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, issuePayload, validationContext, false);
        assertTrue(validationResults.isEmpty());

    }


    @ParameterizedTest
    @EnumSource(value = RelationKind.class, names = {"ASSOCIATION", "COMPOSITION"})
    public void testPayloadFirstLevelHasIdAndContainsRequiredElementWithNull(RelationKind relationKind, JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getEsmModel(relationKind), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload issuePayload = runtimeFixture.getDao().create(issue_TOType, Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategoryAgg", Payload.map(
                        "title", "Title",
                        "description", "Description",
                        "subIssueCategory", Payload.map("title", "Title")
                ),
                "issueCategoryAss", Payload.map(
                        "title", "Title",
                        "description", "Description",
                        "subIssueCategory", Payload.map("title", "Title")
                )
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        issuePayload.put("issueCategoryAgg", null);

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, false);

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, issuePayload, validationContext, false);
        assertEquals(1, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg");

        issuePayload.put("issueCategoryAss", null);

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, true);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, issuePayload, validationContext, false);
        assertEquals(2, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAss");

    }

    @ParameterizedTest
    @EnumSource(value = RelationKind.class, names = {"ASSOCIATION", "COMPOSITION"})
    public void testPayloadFirstLevelDoesNotHaveIdAndContainsRequiredElementWithNull(RelationKind relationKind, JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(getEsmModel(relationKind), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass issue_TOType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".Issue_TO").orElseThrow();
        EClass createIssueInputType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".CreateIssueInput").orElseThrow();

        Payload issuePayload =  Payload.map(
                "title", "Title",
                "description", "Description",
                "issueCategoryAgg", null
        );

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, false);

        Collection<ValidationResult> validationResults = runtimeFixture.getPayloadValidator().validatePayload(createIssueInputType, issuePayload, validationContext, false);
        assertEquals(1, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg");

        issuePayload.put("issueCategoryAss", null);

        validationContext.put(VALIDATE_FOR_CREATE_OR_UPDATE_KEY, true);

        validationResults = runtimeFixture.getPayloadValidator().validatePayload(issue_TOType, issuePayload, validationContext, false);
        assertEquals(2, validationResults.size());
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAgg");
        checkResultsError(validationResults, "MISSING_REQUIRED_RELATION", "issueCategoryAss");

    }

    private static void checkResultsError(Collection<ValidationResult> validationResults, String code, String location) {
        assertTrue(validationResults.stream().anyMatch(f -> code.equals(f.getCode())
                && location.equals(f.getLocation())));
    }

}
