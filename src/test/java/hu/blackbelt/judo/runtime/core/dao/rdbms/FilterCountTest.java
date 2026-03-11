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
import hu.blackbelt.judo.meta.esm.structure.DataMember;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.MemberType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.structure.TransferObjectType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.*;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.*;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class FilterCountTest {

    public static final String MODEL_NAME = "M";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testFilterWithCountPredicate(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Task entity
        final DataMember taskName = newDataMemberBuilder().withName("taskName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType task = newEntityTypeBuilder().withName("Task").withAttributes(taskName).build();
        task.setMapping(newMappingBuilder().withTarget(task).build());

        // Project entity with COMPOSITION tasks
        final DataMember projectName = newDataMemberBuilder().withName("projectName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember tasks = newOneWayRelationMemberBuilder()
                .withName("tasks")
                .withTarget(task)
                .withLower(0).withUpper(-1)
                .withMemberType(STORED)
                .withRelationKind(COMPOSITION)
                .build();
        final EntityType project = newEntityTypeBuilder()
                .withName("Project")
                .withAttributes(projectName)
                .withRelations(tasks)
                .build();
        project.setMapping(newMappingBuilder().withTarget(project).build());

        // Transfer with taskCount derived attribute
        final TransferObjectType projectTransfer = newTransferObjectTypeBuilder()
                .withName("ProjectTransfer")
                .withMappedEntity(project)
                .withAttributes(
                        newDataMemberBuilder().withName("projectName").withDataType(stringType).withMemberType(MAPPED).withBinding(projectName).build(),
                        newDataMemberBuilder().withName("taskCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.tasks!count()").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("tasks").withTarget(task)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(tasks).withRelationKind(COMPOSITION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, task, project, projectTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass projectTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".ProjectTransfer").orElseThrow();

        // Create projects with varying task counts
        runtimeFixture.getDao().create(projectTransferType, map("projectName", "P1",
                "tasks", List.of(map("taskName", "T1"))), null);
        runtimeFixture.getDao().create(projectTransferType, map("projectName", "P2",
                "tasks", List.of(map("taskName", "T1"), map("taskName", "T2"), map("taskName", "T3"))), null);
        runtimeFixture.getDao().create(projectTransferType, map("projectName", "P3",
                "tasks", List.of(map("taskName", "T1"), map("taskName", "T2"))), null);

        // Verify derived taskCount on each project
        final List<Payload> allProjects = runtimeFixture.getDao().search(projectTransferType,
                DAO.QueryCustomizer.builder().build());
        assertThat(allProjects.size(), equalTo(3));

        // Filter by derived taskCount attribute
        final List<Payload> multiTask = runtimeFixture.getDao().search(projectTransferType,
                DAO.QueryCustomizer.builder().filter("this.taskCount > 1").build());
        assertThat(multiTask.size(), equalTo(2));

        // Filter by taskCount == 3
        final List<Payload> threeTasks = runtimeFixture.getDao().search(projectTransferType,
                DAO.QueryCustomizer.builder().filter("this.taskCount == 3").build());
        assertThat(threeTasks.size(), equalTo(1));
        assertThat(threeTasks.get(0).getAs(String.class, "projectName"), equalTo("P2"));
    }

    @Test
    public void testFilterWithAggregatePredicates(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Score entity
        final DataMember scoreValue = newDataMemberBuilder().withName("value").withDataType(integerType).withMemberType(STORED).build();
        final EntityType score = newEntityTypeBuilder().withName("Score").withAttributes(scoreValue).build();
        score.setMapping(newMappingBuilder().withTarget(score).build());

        // Team entity with COMPOSITION scores
        final DataMember teamName = newDataMemberBuilder().withName("teamName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember scores = newOneWayRelationMemberBuilder()
                .withName("scores").withTarget(score).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType team = newEntityTypeBuilder().withName("Team").withAttributes(teamName).withRelations(scores).build();
        team.setMapping(newMappingBuilder().withTarget(team).build());

        // Transfer with derived aggregates
        final TransferObjectType teamTransfer = newTransferObjectTypeBuilder()
                .withName("TeamTransfer").withMappedEntity(team)
                .withAttributes(
                        newDataMemberBuilder().withName("teamName").withDataType(stringType).withMemberType(MAPPED).withBinding(teamName).build(),
                        newDataMemberBuilder().withName("scoreCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.scores!count()").build(),
                        newDataMemberBuilder().withName("totalScore").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.scores!sum(s | s.value)").build(),
                        newDataMemberBuilder().withName("maxScore").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.scores!max(s | s.value)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("scores").withTarget(score)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(scores).withRelationKind(COMPOSITION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, score, team, teamTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass teamType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TeamTransfer").orElseThrow();

        runtimeFixture.getDao().create(teamType, map("teamName", "A",
                "scores", List.of(map("value", 10), map("value", 20))), null);
        runtimeFixture.getDao().create(teamType, map("teamName", "B",
                "scores", List.of(map("value", 50), map("value", 30), map("value", 40))), null);
        runtimeFixture.getDao().create(teamType, map("teamName", "C",
                "scores", List.of(map("value", 5))), null);

        // Filter by totalScore > 50
        List<Payload> results = runtimeFixture.getDao().search(teamType,
                DAO.QueryCustomizer.builder().filter("this.totalScore > 50").build());
        assertThat(results.size(), equalTo(1));
        assertThat(results.get(0).getAs(String.class, "teamName"), equalTo("B"));

        // Filter by maxScore >= 20
        results = runtimeFixture.getDao().search(teamType,
                DAO.QueryCustomizer.builder().filter("this.maxScore >= 20").build());
        assertThat(results.size(), equalTo(2));

        // Filter by scoreCount == 1
        results = runtimeFixture.getDao().search(teamType,
                DAO.QueryCustomizer.builder().filter("this.scoreCount == 1").build());
        assertThat(results.size(), equalTo(1));
        assertThat(results.get(0).getAs(String.class, "teamName"), equalTo("C"));
    }

    @Test
    public void testAncestorFilterCount(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Entity B with name
        final DataMember bName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType entityB = newEntityTypeBuilder().withName("B").withAttributes(bName).build();
        entityB.setMappedEntity(entityB);

        // Entity C with num
        final DataMember cNum = newDataMemberBuilder().withName("num").withDataType(integerType).withMemberType(STORED).build();
        final EntityType entityC = newEntityTypeBuilder().withName("C").withAttributes(cNum).build();
        entityC.setMappedEntity(entityC);

        // ParentA with ancestorName and ancestorB relation
        final DataMember ancestorName = newDataMemberBuilder().withName("ancestorName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember ancestorBRel = newOneWayRelationMemberBuilder()
                .withName("ancestorB").withTarget(entityB).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final DataMember ancestorBName = newDataMemberBuilder().withName("ancestorBName").withDataType(stringType)
                .withMemberType(DERIVED).withGetterExpression("self.ancestorB.name").build();
        final EntityType parentA = newEntityTypeBuilder().withName("ParentA")
                .withAttributes(ancestorName, ancestorBName).withRelations(ancestorBRel).build();
        parentA.setMappedEntity(parentA);

        // A extends ParentA with name, numb, cs[], c, derived bname, sum, cnum
        final DataMember aName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember aNumb = newDataMemberBuilder().withName("numb").withDataType(integerType).withMemberType(STORED).build();
        final OneWayRelationMember csRel = newOneWayRelationMemberBuilder()
                .withName("cs").withTarget(entityC).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final OneWayRelationMember cRel = newOneWayRelationMemberBuilder()
                .withName("c").withTarget(entityC).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final DataMember bname = newDataMemberBuilder().withName("bname").withDataType(stringType)
                .withMemberType(DERIVED).withGetterExpression("self.ancestorB.name").build();
        final DataMember sum = newDataMemberBuilder().withName("sum").withDataType(integerType)
                .withMemberType(DERIVED).withGetterExpression("self.cs!sum(c | c.num)").build();
        final DataMember cnum = newDataMemberBuilder().withName("cnum").withDataType(integerType)
                .withMemberType(DERIVED).withGetterExpression("self.c.num").build();
        final EntityType entityA = newEntityTypeBuilder().withName("A")
                .withGeneralizations(newGeneralizationBuilder().withTarget(parentA).build())
                .withAttributes(aName, aNumb, bname, sum, cnum)
                .withRelations(csRel, cRel).build();
        entityA.setMappedEntity(entityA);

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, entityB, entityC, parentA, entityA).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";
        final EClass aType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".A").orElseThrow();
        final EClass bType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".B").orElseThrow();
        final EClass cType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".C").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();
        final DAO dao = runtimeFixture.getDao();

        // Create test data: C instances, B, and A
        final Payload c = dao.create(cType, map("num", 2), null);
        final Payload c1 = dao.create(cType, map("num", 10), null);
        final Payload c2 = dao.create(cType, map("num", 15), null);
        final Payload b = dao.create(bType, map("name", "B"), null);

        // Create A with references
        final Payload a = dao.create(aType, map("name", "A", "ancestorName", "PA", "numb", 2), null);
        final UUID aId = a.getAs(UUID.class, idName);

        // Set ancestorB, c, and cs on A
        final org.eclipse.emf.ecore.EReference ancestorBRef = aType.getEAllReferences().stream()
                .filter(r -> "ancestorB".equals(r.getName())).findFirst().orElseThrow();
        dao.setReference(ancestorBRef, aId, java.util.Collections.singletonList(b.getAs(UUID.class, idName)));

        final org.eclipse.emf.ecore.EReference cRef = aType.getEAllReferences().stream()
                .filter(r -> "c".equals(r.getName())).findFirst().orElseThrow();
        dao.setReference(cRef, aId, java.util.Collections.singletonList(c.getAs(UUID.class, idName)));

        final org.eclipse.emf.ecore.EReference csRef = aType.getEAllReferences().stream()
                .filter(r -> "cs".equals(r.getName())).findFirst().orElseThrow();
        dao.addReferences(csRef, aId, List.of(
                c.getAs(UUID.class, idName),
                c1.getAs(UUID.class, idName),
                c2.getAs(UUID.class, idName)));

        // Verify derived attributes
        final Payload aRead = dao.getByIdentifier(aType, aId).orElseThrow();
        assertThat(aRead.getAs(String.class, "name"), equalTo("A"));
        assertThat(aRead.getAs(String.class, "ancestorName"), equalTo("PA"));
        assertThat(aRead.getAs(String.class, "ancestorBName"), equalTo("B"));
        assertThat(aRead.getAs(String.class, "bname"), equalTo("B"));
        assertThat(aRead.getAs(Integer.class, "cnum"), equalTo(2));
        assertThat(aRead.getAs(Integer.class, "sum"), equalTo(27)); // 2 + 10 + 15

        // Filter by inherited derived attribute ancestorBName
        List<Payload> results = dao.search(aType,
                DAO.QueryCustomizer.builder().filter("this.ancestorBName!matches('B')").build());
        assertThat(results.size(), equalTo(1));

        // Filter by inherited stored attribute ancestorName
        results = dao.search(aType,
                DAO.QueryCustomizer.builder().filter("this.ancestorName!matches('PA')").build());
        assertThat(results.size(), equalTo(1));

        // Filter by own derived attribute bname
        results = dao.search(aType,
                DAO.QueryCustomizer.builder().filter("this.bname!matches('B')").build());
        assertThat(results.size(), equalTo(1));

        // Filter by own stored attribute name
        results = dao.search(aType,
                DAO.QueryCustomizer.builder().filter("this.name!matches('A')").build());
        assertThat(results.size(), equalTo(1));

        // Filter by derived cnum
        results = dao.search(aType,
                DAO.QueryCustomizer.builder().filter("this.cnum == 2").build());
        assertThat(results.size(), equalTo(1));

        // Filter by derived sum
        results = dao.search(aType,
                DAO.QueryCustomizer.builder().filter("this.sum == 27").build());
        assertThat(results.size(), equalTo(1));
    }
}
