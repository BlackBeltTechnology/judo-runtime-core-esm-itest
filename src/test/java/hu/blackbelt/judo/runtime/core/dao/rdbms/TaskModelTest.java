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
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.meta.esm.type.NumericType;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Collections;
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
public class TaskModelTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testTaskDomainModel(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Person entity (assignee)
        final DataMember personName = newDataMemberBuilder().withName("personName").withDataType(stringType).withMemberType(STORED).build();
        final EntityType person = newEntityTypeBuilder().withName("Person").withAttributes(personName).build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        // Task entity with assignee association
        final DataMember title = newDataMemberBuilder().withName("title").withDataType(stringType).withMemberType(STORED).build();
        final DataMember completed = newDataMemberBuilder().withName("completed").withDataType(booleanType).withMemberType(STORED).build();
        final OneWayRelationMember assignee = newOneWayRelationMemberBuilder()
                .withName("assignee")
                .withTarget(person)
                .withLower(0).withUpper(1)
                .withMemberType(STORED)
                .withRelationKind(ASSOCIATION)
                .build();
        final EntityType task = newEntityTypeBuilder()
                .withName("Task")
                .withAttributes(title, completed)
                .withRelations(assignee)
                .build();
        task.setMapping(newMappingBuilder().withTarget(task).build());

        // Transfer with derived: assigneeName and isAssigned
        final TransferObjectType taskTransfer = newTransferObjectTypeBuilder()
                .withName("TaskTransfer")
                .withMappedEntity(task)
                .withAttributes(
                        newDataMemberBuilder().withName("title").withDataType(stringType).withMemberType(MAPPED).withBinding(title).build(),
                        newDataMemberBuilder().withName("completed").withDataType(booleanType).withMemberType(MAPPED).withBinding(completed).build(),
                        newDataMemberBuilder().withName("assigneeName").withDataType(stringType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.assignee.personName").build(),
                        newDataMemberBuilder().withName("isAssigned").withDataType(booleanType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.assignee!isDefined()").build()
                )
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("assignee").withTarget(person)
                                .withLower(0).withUpper(1).withMemberType(MAPPED).withBinding(assignee).withRelationKind(ASSOCIATION).build()
                )
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, booleanType, person, task, taskTransfer)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass personDtoType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final EClass taskTransferType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".TaskTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create person
        final Payload alice = runtimeFixture.getDao().create(personDtoType, map("personName", "Alice"), null);

        // Create unassigned task
        final Payload t1 = runtimeFixture.getDao().create(taskTransferType, map("title", "Fix bug", "completed", false), null);
        Payload t1Read = runtimeFixture.getDao().getByIdentifier(taskTransferType, t1.getAs(UUID.class, idName)).orElseThrow();
        assertThat(t1Read.getAs(Boolean.class, "isAssigned"), equalTo(false));

        // Assign task to Alice
        final EReference assigneeRef = taskTransferType.getEAllReferences().stream()
                .filter(r -> "assignee".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().setReference(assigneeRef, t1.getAs(UUID.class, idName),
                Collections.singletonList(alice.getAs(UUID.class, idName)));

        // Verify
        t1Read = runtimeFixture.getDao().getByIdentifier(taskTransferType, t1.getAs(UUID.class, idName)).orElseThrow();
        assertThat(t1Read.getAs(Boolean.class, "isAssigned"), equalTo(true));
        assertThat(t1Read.getAs(String.class, "assigneeName"), equalTo("Alice"));

        // Filter incomplete tasks
        final List<Payload> incomplete = runtimeFixture.getDao().search(taskTransferType,
                DAO.QueryCustomizer.builder().filter("this.completed == false").build());
        assertThat(incomplete.size(), equalTo(1));
    }

    @Test
    public void testTaskWithWorkspaceAggregation(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        // Task entity
        final DataMember taskTitle = newDataMemberBuilder().withName("title").withDataType(stringType).withMemberType(STORED).build();
        final DataMember taskDone = newDataMemberBuilder().withName("done").withDataType(booleanType).withMemberType(STORED).build();
        final DataMember taskPriority = newDataMemberBuilder().withName("priority").withDataType(integerType).withMemberType(STORED).build();
        final EntityType task = newEntityTypeBuilder().withName("WTask")
                .withAttributes(taskTitle, taskDone, taskPriority).build();
        task.setMapping(newMappingBuilder().withTarget(task).build());

        // Workspace entity with composition of tasks and derived aggregates
        final DataMember wsName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember wsTasks = newOneWayRelationMemberBuilder()
                .withName("tasks").withTarget(task).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final EntityType workspace = newEntityTypeBuilder().withName("Workspace")
                .withAttributes(wsName).withRelations(wsTasks).build();
        workspace.setMapping(newMappingBuilder().withTarget(workspace).build());

        // Transfer with derived aggregates
        final TransferObjectType wsTransfer = newTransferObjectTypeBuilder()
                .withName("WsTransfer").withMappedEntity(workspace)
                .withAttributes(
                        newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(MAPPED).withBinding(wsName).build(),
                        newDataMemberBuilder().withName("taskCount").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.tasks!count()").build(),
                        newDataMemberBuilder().withName("maxPriority").withDataType(integerType).withMemberType(MemberType.DERIVED)
                                .withGetterExpression("self.tasks!max(t | t.priority)").build())
                .withRelations(
                        newOneWayRelationMemberBuilder().withName("tasks").withTarget(task)
                                .withLower(0).withUpper(-1).withMemberType(MAPPED).withBinding(wsTasks).withRelationKind(COMPOSITION).build())
                .build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, booleanType, task, workspace, wsTransfer).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass wsType = runtimeFixture.getAsmUtils().getClassByFQName(MODEL_NAME + ".WsTransfer").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();

        // Create workspace with 3 tasks
        Payload ws = runtimeFixture.getDao().create(wsType, map("name", "Dev",
                "tasks", List.of(
                        map("title", "T1", "done", false, "priority", 3),
                        map("title", "T2", "done", true, "priority", 1),
                        map("title", "T3", "done", false, "priority", 5))), null);
        Payload read = runtimeFixture.getDao().getByIdentifier(wsType, ws.getAs(UUID.class, idName)).orElseThrow();

        assertThat(read.getAs(Integer.class, "taskCount"), equalTo(3));
        assertThat(read.getAs(Integer.class, "maxPriority"), equalTo(5));

        // Add another task via createNavigationInstanceAt
        EReference tasksRef = wsType.getEAllReferences().stream()
                .filter(r -> "tasks".equals(r.getName())).findFirst().orElseThrow();
        runtimeFixture.getDao().createNavigationInstanceAt(
                ws.getAs(UUID.class, idName), tasksRef,
                map("title", "T4", "done", false, "priority", 10), null);

        read = runtimeFixture.getDao().getByIdentifier(wsType, ws.getAs(UUID.class, idName)).orElseThrow();
        assertThat(read.getAs(Integer.class, "taskCount"), equalTo(4));
        assertThat(read.getAs(Integer.class, "maxPriority"), equalTo(10));
    }

    @Test
    public void testSumDerivedInSumDerived(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // Task entity
        final DataMember taskName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final DataMember taskTime = newDataMemberBuilder().withName("taskTimeInDay").withDataType(integerType).withMemberType(STORED).build();
        final EntityType task = newEntityTypeBuilder().withName("Task").withAttributes(taskName, taskTime).build();
        task.setMapping(newMappingBuilder().withTarget(task).build());

        // Workplace entity
        final DataMember wpName = newDataMemberBuilder().withName("name").withDataType(stringType).withMemberType(STORED).build();
        final EntityType workplace = newEntityTypeBuilder().withName("Workplace").withAttributes(wpName).build();
        workplace.setMapping(newMappingBuilder().withTarget(workplace).build());

        // Person entity with tasks[] composition and workplace association
        final DataMember firstName = newDataMemberBuilder().withName("firstName").withDataType(stringType).withMemberType(STORED).build();
        final OneWayRelationMember tasksRel = newOneWayRelationMemberBuilder()
                .withName("tasks").withTarget(task).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(COMPOSITION).build();
        final OneWayRelationMember wpRel = newOneWayRelationMemberBuilder()
                .withName("workplace").withTarget(workplace).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        // Derived: sum of task times
        final DataMember allTaskLong = newDataMemberBuilder().withName("allTaskLong").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.tasks!sum(t | t.taskTimeInDay)").build();
        final EntityType person = newEntityTypeBuilder().withName("Person")
                .withAttributes(firstName, allTaskLong).withRelations(tasksRel, wpRel).build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        // Add persons[] to workplace and derived allTime = sum of persons' allTaskLong
        final OneWayRelationMember personsRel = newOneWayRelationMemberBuilder()
                .withName("persons").withTarget(person).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final DataMember allTime = newDataMemberBuilder().withName("allTime").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.persons!sum(p | p.allTaskLong)").build();
        useEntityType(workplace).withRelations(personsRel).withAttributes(allTime).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, task, workplace, person).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass personType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Person").orElseThrow();
        final EClass wpType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".Workplace").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();
        final DAO dao = runtimeFixture.getDao();

        // Create workplace
        Payload wp = dao.create(wpType, map("name", "Blackbelt"), null);
        UUID wpId = wp.getAs(UUID.class, idName);

        // Create person1 with 3 tasks (2 + 3 + 5 = 10)
        Payload p1 = dao.create(personType, map("firstName", "Adam",
                "tasks", List.of(
                        map("name", "Build", "taskTimeInDay", 2),
                        map("name", "Architect", "taskTimeInDay", 3),
                        map("name", "Think", "taskTimeInDay", 5))), null);
        UUID p1Id = p1.getAs(UUID.class, idName);

        // Create person2 with 2 tasks (1 + 5 = 6)
        Payload p2 = dao.create(personType, map("firstName", "Patrik",
                "tasks", List.of(
                        map("name", "Drink", "taskTimeInDay", 1),
                        map("name", "Architect", "taskTimeInDay", 5))), null);
        UUID p2Id = p2.getAs(UUID.class, idName);

        // Set workplace on both persons
        EReference wpRef = personType.getEAllReferences().stream()
                .filter(r -> "workplace".equals(r.getName())).findFirst().orElseThrow();
        dao.setReference(wpRef, p1Id, Collections.singletonList(wpId));
        dao.setReference(wpRef, p2Id, Collections.singletonList(wpId));

        // Add persons to workplace
        EReference personsRef = wpType.getEAllReferences().stream()
                .filter(r -> "persons".equals(r.getName())).findFirst().orElseThrow();
        dao.addReferences(personsRef, wpId, List.of(p1Id, p2Id));

        // Verify person1's allTaskLong
        Payload p1Read = dao.getByIdentifier(personType, p1Id).orElseThrow();
        assertThat(p1Read.getAs(Integer.class, "allTaskLong"), equalTo(10));

        // Verify workplace's allTime (sum of derived sums: 10 + 6 = 16)
        Payload wpRead = dao.getByIdentifier(wpType, wpId).orElseThrow();
        assertThat(wpRead.getAs(Integer.class, "allTime"), equalTo(16));
    }

    @Test
    public void testSumDerivedWithOtherDerived(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();

        // SalesPerson with constant derived allTaskLong = 1
        final DataMember spNum = newDataMemberBuilder().withName("num").withDataType(integerType).withMemberType(STORED).build();
        final DataMember spAllTaskLong = newDataMemberBuilder().withName("allTaskLong").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("1").build();
        final EntityType salesPerson = newEntityTypeBuilder().withName("SalesPerson")
                .withAttributes(spNum, spAllTaskLong).build();
        salesPerson.setMapping(newMappingBuilder().withTarget(salesPerson).build());

        // MarketPlace with salesPersons[] and derived allTime = sum of salesPersons' allTaskLong
        final OneWayRelationMember spRel = newOneWayRelationMemberBuilder()
                .withName("salesPersons").withTarget(salesPerson).withLower(0).withUpper(-1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        final DataMember mpAllTime = newDataMemberBuilder().withName("allTime").withDataType(integerType)
                .withMemberType(MemberType.DERIVED).withGetterExpression("self.salesPersons!sum(p | p.allTaskLong)").build();
        final EntityType marketPlace = newEntityTypeBuilder().withName("MarketPlace")
                .withAttributes(mpAllTime).withRelations(spRel).build();
        marketPlace.setMapping(newMappingBuilder().withTarget(marketPlace).build());

        // Add workplace relation to SalesPerson (back-reference)
        final OneWayRelationMember wpRel = newOneWayRelationMemberBuilder()
                .withName("workplace").withTarget(marketPlace).withLower(0).withUpper(1)
                .withMemberType(STORED).withRelationKind(ASSOCIATION).build();
        useEntityType(salesPerson).withRelations(wpRel).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, integerType, salesPerson, marketPlace).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        final EClass spType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".SalesPerson").orElseThrow();
        final EClass mpType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".MarketPlace").orElseThrow();
        final String idName = runtimeFixture.getIdProvider().getName();
        final DAO dao = runtimeFixture.getDao();

        // Create marketplace
        Payload mp = dao.create(mpType, map(), null);
        UUID mpId = mp.getAs(UUID.class, idName);

        // Create 2 sales persons
        Payload sp1 = dao.create(spType, map(), null);
        Payload sp2 = dao.create(spType, map(), null);
        UUID sp1Id = sp1.getAs(UUID.class, idName);
        UUID sp2Id = sp2.getAs(UUID.class, idName);

        // Add salesPersons to marketplace
        EReference spRef = mpType.getEAllReferences().stream()
                .filter(r -> "salesPersons".equals(r.getName())).findFirst().orElseThrow();
        dao.addReferences(spRef, mpId, List.of(sp1Id, sp2Id));

        // Set workplace on both
        EReference wpRef = spType.getEAllReferences().stream()
                .filter(r -> "workplace".equals(r.getName())).findFirst().orElseThrow();
        dao.setReference(wpRef, sp1Id, Collections.singletonList(mpId));
        dao.setReference(wpRef, sp2Id, Collections.singletonList(mpId));

        // Verify marketplace's allTime (sum of constant derived 1 per person: 1 + 1 = 2)
        Payload mpRead = dao.getByIdentifier(mpType, mpId).orElseThrow();
        assertThat(mpRead.getAs(Integer.class, "allTime"), equalTo(2));
    }
}
