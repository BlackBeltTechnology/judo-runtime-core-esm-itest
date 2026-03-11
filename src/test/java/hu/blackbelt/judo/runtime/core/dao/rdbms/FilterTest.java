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

import com.google.common.collect.ImmutableMap;
import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.measure.DurationType;
import hu.blackbelt.judo.meta.esm.measure.Measure;
import hu.blackbelt.judo.meta.esm.measure.Unit;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.*;
import hu.blackbelt.judo.meta.psm.accesspoint.ActorType;
import hu.blackbelt.judo.meta.psm.data.Attribute;
import hu.blackbelt.judo.meta.psm.data.util.builder.DataBuilders;
import hu.blackbelt.judo.meta.psm.derived.ExpressionDialect;
import hu.blackbelt.judo.meta.psm.derived.StaticNavigation;
import hu.blackbelt.judo.meta.psm.derived.util.builder.DerivedBuilders;
import hu.blackbelt.judo.meta.psm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.psm.type.util.builder.TypeBuilders;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.testcontainers.shaded.com.google.common.collect.ImmutableSet;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.meta.esm.measure.util.builder.MeasureBuilders.newDurationUnitBuilder;
import static hu.blackbelt.judo.meta.esm.measure.util.builder.MeasureBuilders.newMeasureBuilder;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newPackageBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.*;
import static hu.blackbelt.judo.meta.psm.accesspoint.util.builder.AccesspointBuilders.newActorTypeBuilder;
import static hu.blackbelt.judo.meta.psm.service.util.builder.ServiceBuilders.*;
import static hu.blackbelt.judo.meta.psm.type.util.builder.TypeBuilders.newCardinalityBuilder;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsCollectionWithSize.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class FilterTest {

    public static final String MODEL_NAME = "M";
    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    protected String getModelName() {
        return MODEL_NAME;
    }

    @AfterEach
    public void teardown(final JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    void testSimpleFilter(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType doubleType = newNumericTypeBuilder().withName("Double").withPrecision(15).withScale(4).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();
        final DateType dateType = newDateTypeBuilder().withName("Date").build();
        @SuppressWarnings("unused")
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.SECOND).build();
        final Unit day = newDurationUnitBuilder().withName("day").withRateDividend(1.0).withRateDivisor(1.0).withUnitType(DurationType.DAY).build();
        final Measure time = newMeasureBuilder().withName("Time").withUnits(Arrays.asList(day)).build();
        final NumericType yearType = newNumericTypeBuilder().withName("Day").withPrecision(9).withScale(0).build();

        final DataFeature firstNameOfPerson = newDataMemberBuilder()
                .withName("firstName")
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();
        final DataFeature lastNameOfPerson = newDataMemberBuilder()
                .withName("lastName")
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();
        final DataFeature nameOfPerson = newDataMemberBuilder()
                .withName("name")
                .withDataType(stringType)
                .withMemberType(MemberType.DERIVED)
                .withGetterExpression("self.firstName + ' ' + self.lastName")
                .build();
        final DataFeature birthDateOfPerson = newDataMemberBuilder()
                .withName("birthDate")
                .withDataType(dateType)
                .withMemberType(MemberType.STORED)
                .build();
        final DataFeature emailOfPerson = newDataMemberBuilder()
                .withName("email")
                .withRequired(true)
                .withIdentifier(true)
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();
        final EntityType personEntity = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(Arrays.asList(firstNameOfPerson, lastNameOfPerson, nameOfPerson, emailOfPerson, birthDateOfPerson))
                .build();
        final RelationFeature childrenOfPerson = newOneWayRelationMemberBuilder()
                .withName("children")
                .withLower(0).withUpper(-1)
                .withTarget(personEntity)
                .withCreateable(true).withUpdateable(true).withDeleteable(true)
                .withRelationKind(RelationKind.ASSOCIATION)
                .withMemberType(MemberType.STORED)
                .build();
        useEntityType(personEntity)
                .withMapping(newMappingBuilder().withTarget(personEntity).build())
                .withRelations(childrenOfPerson)
                .build();

        final TransferObjectType accessToken = newTransferObjectTypeBuilder()
                .withName("PersonToken")
                .withMapping(newMappingBuilder().withTarget(personEntity).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("fullName")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(nameOfPerson)
                        .withDataType(stringType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("firstName")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(firstNameOfPerson)
                        .withDataType(stringType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("lastName")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(lastNameOfPerson)
                        .withDataType(stringType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("email")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(emailOfPerson)
                        .withRequired(true)
                        .withDataType(stringType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("birthDate")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(birthDateOfPerson)
                        .withDataType(dateType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("ageAt2020")
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("`2021-01-01`!elapsedTimeFrom(self.birthDate) / 365.25")
                        .withDataType(yearType)
                        .build())
                .build();
        useTransferObjectType(accessToken)
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("children")
                        .withTarget(accessToken)
                        .withLower(0).withUpper(-1)
                        .withBinding(childrenOfPerson)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withCreateable(true).withUpdateable(true).withDeleteable(true)
                        .withMemberType(MemberType.MAPPED)
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(newPackageBuilder()
                        .withName("type")
                        .withElements(Arrays.asList(stringType, integerType, doubleType, booleanType, dateType, yearType, time))
                        .build())
                .withElements(newPackageBuilder()
                        .withName("entity")
                        .withElements(personEntity)
                        .build())
                .withElements(newPackageBuilder()
                        .withName("dto")
                        .withElements(accessToken)
                        .build())
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass personType = runtimeFixture.getAsmUtils().all(EClass.class)
                .filter(c -> (DTO_PACKAGE + ".entity.Person").equals(AsmUtils.getClassifierFQName(c)))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Default transfer object type of Person not found in ASM model"));

        final EClass accessTokenType = runtimeFixture.getAsmUtils().all(EClass.class)
                .filter(c -> (MODEL_NAME + ".dto.PersonToken").equals(AsmUtils.getClassifierFQName(c)))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("PersonToken type not found in ASM model"));
        final EReference childrenOfAccessTokenReference = accessTokenType.getEAllReferences().stream()
                .filter(r -> "children".equals(r.getName()))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Children relation of Person not found in ASM model"));
        @SuppressWarnings("unused")
        final EAttribute emailOfPersonTokenAttribute = accessTokenType.getEAllAttributes().stream().filter(a -> "email".equals(a.getName()))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Email attribute not found"));
        final EAttribute firstNameOfPersonTokenAttribute = accessTokenType.getEAllAttributes().stream().filter(a -> "firstName".equals(a.getName()))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Firstname attribute not found"));
        final EAttribute lastNameOfPersonTokenAttribute = accessTokenType.getEAllAttributes().stream().filter(a -> "lastName".equals(a.getName()))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Lastname attribute not found"));

        final Payload p1 = runtimeFixture.getDao().create(personType, Payload.map(
                "firstName", "Jakab",
                "lastName", "Gipsz",
                "email", "gipsz.jakab@example.com",
                "birthDate", LocalDate.of(2001, 2, 3)
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable p1Id = p1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        log.debug("Created person #1 ({}): {}", p1Id, p1);

        final Payload p2 = runtimeFixture.getDao().create(personType, Payload.map(
                "firstName", "Elek",
                "lastName", "Teszt",
                "email", "teszt.elek@example.com",
                "birthDate", LocalDate.of(2001, 3, 1)
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable p2Id = p2.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        log.debug("Created person #2 ({}): {}", p2Id, p2);

        final Payload p3 = runtimeFixture.getDao().create(personType, Payload.map(
                "firstName", "Anyó",
                "lastName", "Nagy",
                "email", "nagyanyo@example.com",
                "birthDate", LocalDate.of(1972, 9, 10)
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable p3Id = p3.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        log.debug("Created person #3 ({}): {}", p3Id, p3);

        runtimeFixture.getDao().setReference(childrenOfAccessTokenReference, p3Id, Collections.singleton(p2Id));

        final List<Payload> peopleByEmail = runtimeFixture.getDao().search(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.email == 'teszt.elek@example.com'")
                .build());
        log.debug("People by email: {}", peopleByEmail);
        assertThat(peopleByEmail, hasSize(1));
        assertThat(peopleByEmail.get(0).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()), equalTo(p2Id));

        final long peopleByEmailCount = runtimeFixture.getDao().count(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.email == 'teszt.elek@example.com'")
                .build());
        log.debug("People by email count: {}", peopleByEmailCount);
        assertThat(peopleByEmailCount, equalTo(1L));

        final List<Payload> peopleByName = runtimeFixture.getDao().search(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.fullName == 'Jakab Gipsz'")
                .build());
        log.debug("People by name: {}", peopleByName);
        assertThat(peopleByName, hasSize(1));
        assertThat(peopleByName.get(0).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()), equalTo(p1Id));

        final List<Payload> noChildrenByName = runtimeFixture.getDao().searchNavigationResultAt(p3Id, childrenOfAccessTokenReference, DAO.QueryCustomizer.builder()
                .filter("this.fullName == 'Teszt, Elek'")
                .build());
        log.debug("Children by name: {}", noChildrenByName);
        assertThat(noChildrenByName, hasSize(0));

        final long noChildrenByNameCount = runtimeFixture.getDao().countNavigationResultAt(p3Id, childrenOfAccessTokenReference, DAO.QueryCustomizer.builder()
                .filter("this.fullName == 'Teszt, Elek'")
                .build());
        log.debug("Children by name count: {}", noChildrenByNameCount);
        assertThat(noChildrenByNameCount, equalTo(0L));

        final List<Payload> childrenByName = runtimeFixture.getDao().searchNavigationResultAt(p3Id, childrenOfAccessTokenReference, DAO.QueryCustomizer.builder()
                .filter("this.fullName == 'Elek Teszt'")
                .build());
        log.debug("Children by name: {}", childrenByName);
        assertThat(childrenByName, hasSize(1));
        assertThat(childrenByName.get(0).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()), equalTo(p2Id));

        final long childrenByNameCount = runtimeFixture.getDao().countNavigationResultAt(p3Id, childrenOfAccessTokenReference, DAO.QueryCustomizer.builder()
                .filter("this.fullName == 'Elek Teszt'")
                .build());
        log.debug("Children by name count: {}", childrenByNameCount);
        assertThat(childrenByNameCount, equalTo(1L));

        final List<Payload> peopleByBirthDate = runtimeFixture.getDao().search(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.birthDate >= `2001-02-01` and this.birthDate < `2001-03-01`")
                .build());
        log.debug("People by birth date: {}", peopleByBirthDate);
        assertThat(peopleByBirthDate, hasSize(1));
        assertThat(peopleByBirthDate.get(0).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()), equalTo(p1Id));

        final long peopleByBirthDateCount = runtimeFixture.getDao().count(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.birthDate >= `2001-02-01` and this.birthDate < `2001-03-01`")
                .build());
        log.debug("People by birth date count: {}", peopleByBirthDateCount);
        assertThat(peopleByBirthDateCount, equalTo(1L));

        final List<Payload> peopleOver18a = runtimeFixture.getDao().search(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.ageAt2020 >= 18.0")
                .orderByList(Arrays.asList(
                        DAO.OrderBy.builder().attribute(firstNameOfPersonTokenAttribute).descending(false).build(),
                        DAO.OrderBy.builder().attribute(lastNameOfPersonTokenAttribute).descending(false).build()
                ))
                .build());
        log.debug("People over 18 at 2020 (ordered): {}", peopleOver18a);
        assertThat(peopleOver18a.stream().map(p -> p.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())).collect(Collectors.toList()), equalTo(Arrays.asList(p3Id, p2Id, p1Id)));
        final List<Payload> peopleOver18b = runtimeFixture.getDao().search(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.ageAt2020 >= 18.0")
                .orderByList(Arrays.asList(
                        DAO.OrderBy.builder().attribute(firstNameOfPersonTokenAttribute).descending(true).build(),
                        DAO.OrderBy.builder().attribute(lastNameOfPersonTokenAttribute).descending(true).build()
                ))
                .build());
        log.debug("People over 18 at 2020 (reverse ordered): {}", peopleOver18b);
        assertThat(peopleOver18b.stream().map(p -> p.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName())).collect(Collectors.toList()), equalTo(Arrays.asList(p1Id, p2Id, p3Id)));

        final List<Payload> examplePeople = runtimeFixture.getDao().search(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.email!matches('.*@example.com')")
                .build());
        log.debug("Example people: {}", examplePeople);
        assertThat(examplePeople, hasSize(3));


        final long examplePeopleCount = runtimeFixture.getDao().count(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.email!matches('.*@example.com')")
                .build());
        log.debug("Example people count: {}", examplePeopleCount);
        assertThat(examplePeopleCount, equalTo(3L));

        final List<Payload> kPeople = runtimeFixture.getDao().search(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.fullName!matches('.*k.*')")
                .build());
        log.debug("People with name containing k: {}", kPeople);
        assertThat(kPeople, hasSize(2));

        final long kPeopleCount = runtimeFixture.getDao().count(accessTokenType, DAO.QueryCustomizer.builder()
                .filter("this.fullName!matches('.*k.*')")
                .build());
        log.debug("People with name containing k count: {}", kPeopleCount);
        assertThat(kPeopleCount, equalTo(2L));

    }

    @Test
    void testNegativeFilterNumbers(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType integerType = newNumericTypeBuilder().withName("Integer").withPrecision(9).withScale(0).build();
        final NumericType doubleType = newNumericTypeBuilder().withName("Double").withPrecision(15).withScale(4).build();

        final DataFeature nameOfEntity = newDataMemberBuilder()
                .withName("name")
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();
        final DataFeature doubleNumOfEntity = newDataMemberBuilder()
                .withName("doubleNum")
                .withDataType(doubleType)
                .withMemberType(MemberType.STORED)
                .build();
        final DataFeature integerNumOfEntity = newDataMemberBuilder()
                .withName("integerNum")
                .withDataType(integerType)
                .withMemberType(MemberType.STORED)
                .build();
        final DataFeature derivedDoubleNumOfEntity = newDataMemberBuilder()
                .withName("derivedDoubleNum")
                .withDataType(doubleType)
                .withMemberType(MemberType.DERIVED)
                .withGetterExpression("self.doubleNum")
                .build();
        final DataFeature derivedIntegerNum = newDataMemberBuilder()
                .withName("derivedIntegerNum")
                .withDataType(integerType)
                .withMemberType(MemberType.DERIVED)
                .withGetterExpression("self.integerNum")
                .build();
        final EntityType entity = newEntityTypeBuilder()
                .withName("Entity")
                .withAttributes(Arrays.asList(nameOfEntity, doubleNumOfEntity, integerNumOfEntity, derivedDoubleNumOfEntity, derivedIntegerNum))
                .build();
        useEntityType(entity)
                .withMapping(newMappingBuilder().withTarget(entity).build())
                .build();

        final TransferObjectType transfer = newTransferObjectTypeBuilder()
                .withName("Transfer")
                .withMapping(newMappingBuilder().withTarget(entity).build())
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(nameOfEntity)
                        .withDataType(stringType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("doubleNum")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(doubleNumOfEntity)
                        .withDataType(doubleType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("integerNum")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(integerNumOfEntity)
                        .withDataType(integerType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("derivedDoubleNum")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(derivedDoubleNumOfEntity)
                        .withRequired(true)
                        .withDataType(doubleType)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("derivedIntegerNum")
                        .withMemberType(MemberType.MAPPED)
                        .withBinding(integerNumOfEntity)
                        .withDataType(integerType)
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(newPackageBuilder()
                        .withName("type")
                        .withElements(Arrays.asList(stringType, integerType, doubleType))
                        .build())
                .withElements(newPackageBuilder()
                        .withName("entity")
                        .withElements(entity)
                        .build())
                .withElements(newPackageBuilder()
                        .withName("dto")
                        .withElements(transfer)
                        .build())
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().all(EClass.class)
                .filter(c -> (DTO_PACKAGE + ".entity.Entity").equals(AsmUtils.getClassifierFQName(c)))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Default transfer object type of Person not found in ASM model"));

        final EClass transferType = runtimeFixture.getAsmUtils().all(EClass.class)
                .filter(c -> (MODEL_NAME + ".dto.Transfer").equals(AsmUtils.getClassifierFQName(c)))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("PersonToken type not found in ASM model"));


        final Payload e1 = runtimeFixture.getDao().create(entityType, Payload.map(
                "name", "E1",
                "integerNum", -1,
                "doubleNum", 1.0
        ), null);
        final Serializable e1Id = e1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        log.debug("Created entity #1 ({}): {}", e1Id, e1);

        final Payload e2 = runtimeFixture.getDao().create(entityType, Payload.map(
                "name", "E2",
                "integerNum", 1,
                "doubleNum", 1.0
        ), null);
        final Serializable e2Id = e2.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        log.debug("Created entity #2 ({}): {}", e2Id, e2);

        final Payload e3 = runtimeFixture.getDao().create(entityType, Payload.map(
                "name", "E3",
                "integerNum", 1,
                "doubleNum", -1.0
        ), null);
        final Serializable e3Id = e3.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        log.debug("Created entity #3 ({}): {}", e3Id, e3);

        List<Payload> listOfNegativeIntegerNum = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.integerNum == -1")
                .build());

        log.debug("Entity by negative integerNum list: {}", listOfNegativeIntegerNum);
        assertThat(listOfNegativeIntegerNum.size(), equalTo(1));
        assertEquals(e1Id, listOfNegativeIntegerNum.get(0).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()));

        List<Payload> listOfNegativeDoubleNum = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.doubleNum == -1.0")
                .build());

        log.debug("Entity by negative doubleNum list: {}", listOfNegativeIntegerNum);
        assertThat(listOfNegativeDoubleNum.size(), equalTo(1));
        assertEquals(e3Id, listOfNegativeDoubleNum.get(0).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()));

        List<Payload> listOfNegativeDerivedIntegerNum = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.derivedIntegerNum == -1")
                .build());

        log.debug("Entity by negative integerNum list: {}", listOfNegativeIntegerNum);
        assertThat(listOfNegativeDerivedIntegerNum.size(), equalTo(1));
        assertEquals(e1Id, listOfNegativeDerivedIntegerNum.get(0).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()));

        List<Payload> listOfNegativeDerivedDoubleNum = runtimeFixture.getDao().search(transferType, DAO.QueryCustomizer.builder()
                .filter("this.derivedDoubleNum == -1.0")
                .build());

        log.debug("Entity by negative doubleNum list: {}", listOfNegativeIntegerNum);
        assertThat(listOfNegativeDerivedDoubleNum.size(), equalTo(1));
        assertEquals(e3Id, listOfNegativeDerivedDoubleNum.get(0).getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName()));

    }

    @Test
    public void testEscapeCharacterInString(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataFeature stringAttr = newDataMemberBuilder()
                .withName("stringAttr")
                .withDataType(stringType)
                .withMemberType(MemberType.STORED)
                .build();

        final EntityType exampleEntity = newEntityTypeBuilder()
                .withName("Example")
                .withAttributes(stringAttr)
                .build();


        final Model model = newModelBuilder()
                .withName(getModelName())
                .withElements(newPackageBuilder()
                        .withName("type")
                        .withElements(Arrays.asList(stringType))
                        .build())
                .withElements(newPackageBuilder()
                        .withName("entity")
                        .withElements(exampleEntity)
                        .build())
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass exampleType = runtimeFixture.getAsmUtils().all(EClass.class)
                .filter(c -> (DTO_PACKAGE + ".entity.Example").equals(AsmUtils.getClassifierFQName(c)))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Default transfer object type of Example not found in ASM model"));

        final Payload example1 = runtimeFixture.getDao().create(exampleType, Payload.map(
                "stringAttr", "\\apple"
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable e1Id = example1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        log.debug("Created example entity #1 ({}): {}", e1Id, example1);

        assertThat(
                runtimeFixture.getDao().count(exampleType, DAO.QueryCustomizer.builder()
                        .filter("this.stringAttr!like('%\\\\apple%')")
                        .build()),
                equalTo(1L)
        );

        final Payload example2 = runtimeFixture.getDao().create(exampleType, Payload.map(
                "stringAttr", "\\a\n"
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable e2Id = example2.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("Created example entity #2 ({}): {}", e2Id, example2);
        assertThat(
                runtimeFixture.getDao().count(exampleType, DAO.QueryCustomizer.builder()
                        .filter("this.stringAttr!like('%\\\\a\n%')")
                        .build()),
                equalTo(1L)
        );

        final Payload example3 = runtimeFixture.getDao().create(exampleType, Payload.map(
                "stringAttr", "\t\r\n\b\f"
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable e3Id = example3.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("Created example entity #3 ({}): {}", e3Id, example3);
        assertThat(
                runtimeFixture.getDao().count(exampleType, DAO.QueryCustomizer.builder()
                        .filter("this.stringAttr!like('%\t\r\n\b\f%')")
                        .build()),
                equalTo(1L)
        );

        final Payload example4 = runtimeFixture.getDao().create(exampleType, Payload.map(
                "stringAttr", "\\napple"
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable e4Id = example4.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        log.debug("Created example entity #4 ({}): {}", e2Id, example2);
        assertThat(
                runtimeFixture.getDao().count(exampleType, DAO.QueryCustomizer.builder()
                        .filter("this.stringAttr!like('%\\\\napple%')")
                        .build()),
                equalTo(1L)
        );

    }

    @Test
    public void testFilteredAccess(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final hu.blackbelt.judo.meta.psm.type.StringType stringType = TypeBuilders.newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final Attribute colorOfBall = DataBuilders.newAttributeBuilder()
                .withName("color")
                .withRequired(true)
                .withDataType(stringType)
                .build();
        final hu.blackbelt.judo.meta.psm.data.EntityType ball = DataBuilders.newEntityTypeBuilder()
                .withName("Ball")
                .withAttributes(colorOfBall)
                .build();

        final hu.blackbelt.judo.meta.psm.service.TransferObjectType ballDTO = newMappedTransferObjectTypeBuilder()
                .withName("BallDTO")
                .withEntityType(ball)
                .withAttributes(newTransferAttributeBuilder()
                        .withName("color")
                        .withRequired(true)
                        .withDataType(stringType)
                        .withBinding(colorOfBall)
                        .build())
                .build();

        final StaticNavigation allRedBalls = DerivedBuilders.newStaticNavigationBuilder()
                .withName("allRedBalls")
                .withCardinality(newCardinalityBuilder().withLower(0).withUpper(-1).build())
                .withTarget(ball)
                .withGetterExpression(DerivedBuilders.newReferenceExpressionTypeBuilder()
                        .withDialect(ExpressionDialect.JQL)
                        .withExpression(MODEL_NAME + "::entity::Ball!filter(b | b.color == 'red')")
                        .build())
                .build();

        final ActorType actor = newActorTypeBuilder()
                .withName("Actor")
                .withRelations(newTransferObjectRelationBuilder()
                        .withName("redBalls")
                        .withAccess(true)
                        .withBinding(allRedBalls)
                        .withCardinality(newCardinalityBuilder().withLower(0).withUpper(-1).build())
                        .withTarget(ballDTO)
                        .build())
                .build();

        final hu.blackbelt.judo.meta.psm.namespace.Model model = NamespaceBuilders.newModelBuilder()
                .withName(getModelName())
                .withPackages(NamespaceBuilders.newPackageBuilder()
                        .withName("type")
                        .withElements(stringType)
                        .build())
                .withPackages(NamespaceBuilders.newPackageBuilder()
                        .withName("entity")
                        .withElements(ball, allRedBalls)
                        .build())
                .withPackages(NamespaceBuilders.newPackageBuilder()
                        .withName("dto")
                        .withElements(ballDTO)
                        .build())
                .withElements(actor)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass ballType = runtimeFixture.getAsmUtils().all(EClass.class)
                .filter(c -> (MODEL_NAME + ".dto.BallDTO").equals(AsmUtils.getClassifierFQName(c)))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Default transfer object type of Ball not found in ASM model"));

        final EClass actorType = runtimeFixture.getAsmUtils().all(EClass.class)
                .filter(c -> (MODEL_NAME + ".Actor").equals(AsmUtils.getClassifierFQName(c)))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("Actor type not found in ASM model"));
        final EReference redBallsOfActor = actorType.getEAllReferences().stream()
                .filter(r -> "redBalls".equals(r.getName()))
                .findAny()
                .orElseThrow(() -> new IllegalStateException("RedBalls reference of actor not found in ASM model"));

        runtimeFixture.getDao().create(ballType, Payload.map("color", "red"), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        runtimeFixture.getDao().create(ballType, Payload.map("color", "blue"), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        runtimeFixture.getDao().create(ballType, Payload.map("color", "yellow"), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        runtimeFixture.getDao().create(ballType, Payload.map("color", "green"), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        runtimeFixture.getDao().create(ballType, Payload.map("color", "yellow"), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        runtimeFixture.getDao().create(ballType, Payload.map("color", "red"), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        runtimeFixture.getDao().create(ballType, Payload.map("color", "yellow"), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());

        final List<Payload> results = runtimeFixture.getDao().getAllReferencedInstancesOf(redBallsOfActor, ballType);
        log.debug("Results: {}", results);

        assertThat(results, hasSize(2));
    }

    @Test
    public void testFilteredAccessWithNavigationInside(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final EnumerationType continent = newEnumerationTypeBuilder()
                .withName("Continent")
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Africa")
                        .withOrdinal(0)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Asia")
                        .withOrdinal(1)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Europe")
                        .withOrdinal(2)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("America")
                        .withOrdinal(3)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Antarctica")
                        .withOrdinal(4)
                        .build())
                .withMembers(newEnumerationMemberBuilder()
                        .withName("Australia")
                        .withOrdinal(5)
                        .build())
                .build();

        final EntityType country = newEntityTypeBuilder()
                .withName("Country")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("continent")
                        .withDataType(continent)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        country.setMapping(newMappingBuilder().withTarget(country).build());

        final EntityType city = newEntityTypeBuilder()
                .withName("City")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("country")
                        .withTarget(country)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        city.setMapping(newMappingBuilder().withTarget(city).build());

        final EntityType person = newEntityTypeBuilder()
                .withName("Person")
                .withAttributes(newDataMemberBuilder()
                        .withName("name")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("city")
                        .withTarget(city)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        person.setMapping(newMappingBuilder().withTarget(person).build());

        final EntityType car = newEntityTypeBuilder()
                .withName("Car")
                .withAttributes(newDataMemberBuilder()
                        .withName("licensePlate")
                        .withDataType(stringType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("owner")
                        .withTarget(person)
                        .withLower(0).withUpper(1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        car.setMapping(newMappingBuilder().withTarget(car).build());

        final TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("carsOfTesztElek")
                        .withLower(0).withUpper(-1)
                        .withTarget(car)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(MODEL_NAME + "::Car!filter(c | c.owner.name == 'Teszt Elek')")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("carsInBudapest")
                        .withLower(0).withUpper(-1)
                        .withTarget(car)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(MODEL_NAME + "::Car!filter(c | c.owner.city.name == 'Budapest')")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("carsInHungary")
                        .withLower(0).withUpper(-1)
                        .withTarget(car)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(MODEL_NAME + "::Car!filter(c | c.owner.city.country.name == 'Hungary')")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("carsOfKnownContinents")
                        .withLower(0).withUpper(-1)
                        .withTarget(car)
                        .withMemberType(MemberType.DERIVED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .withGetterExpression(MODEL_NAME + "::Car!filter(c | c.owner.city.country.continent!isDefined())")
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, continent, country, city, person, car, tester)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass countryType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".Country").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass cityType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".City").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass personType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".Person").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass carType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".Car").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass testerType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (MODEL_NAME + ".Tester").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EReference carsOfTesztElekReference = testerType.getEAllReferences().stream().filter(r -> "carsOfTesztElek".equals(r.getName())).findAny().orElseThrow();
        final EReference carsInBudapestReference = testerType.getEAllReferences().stream().filter(r -> "carsInBudapest".equals(r.getName())).findAny().orElseThrow();
        final EReference carsInHungaryReference = testerType.getEAllReferences().stream().filter(r -> "carsInHungary".equals(r.getName())).findAny().orElseThrow();
        final EReference carsOfKnownContinentsReference = testerType.getEAllReferences().stream().filter(r -> "carsOfKnownContinents".equals(r.getName())).findAny().orElseThrow();

        final Payload country1 = runtimeFixture.getDao().create(countryType, Payload.map("name", "Hungary", "continent", 2), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Payload city1 = runtimeFixture.getDao().create(cityType, Payload.map("name", "Budapest", "country", country1), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Payload city2 = runtimeFixture.getDao().create(cityType, Payload.map("name", "Debrecen", "country", country1), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Payload p1 = runtimeFixture.getDao().create(personType, Payload.map("name", "Gipsz Jakab", "city", city1), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Payload p2 = runtimeFixture.getDao().create(personType, Payload.map("name", "Teszt Elek", "city", city2), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Payload c1 = runtimeFixture.getDao().create(carType, Payload.map("licensePlate", "ABC-123", "owner", p1), null);
        c1.remove("__$created");
        final Payload c2 = runtimeFixture.getDao().create(carType, Payload.map("licensePlate", "ABC-124", "owner", p2), null);
        c2.remove("__$created");

        final List<Payload> carsOfTesztElek = runtimeFixture.getDao().getAllReferencedInstancesOf(carsOfTesztElekReference, carsOfTesztElekReference.getEReferenceType());
        log.debug("Cars of Teszt Elek: {}", carsOfTesztElek);

        assertThat(carsOfTesztElek, hasSize(1));
        assertThat(carsOfTesztElek.get(0), equalTo(c2));

        final List<Payload> carsInBudapest = runtimeFixture.getDao().getAllReferencedInstancesOf(carsInBudapestReference, carsInBudapestReference.getEReferenceType());
        log.debug("Cars in Budapest: {}", carsInBudapest);

        assertThat(carsInBudapest, hasSize(1));
        assertThat(carsInBudapest.get(0), equalTo(c1));

        final Set<Payload> carsInHungary = new HashSet<>(runtimeFixture.getDao().getAllReferencedInstancesOf(carsInHungaryReference, carsInHungaryReference.getEReferenceType()));
        log.debug("Cars in Hungary: {}", carsInHungary);

        assertThat(carsInHungary, hasSize(2));
        assertThat(carsInHungary, equalTo(ImmutableSet.of(c1, c2)));

        final Set<Payload> carsOfKnownContinents = new HashSet<>(runtimeFixture.getDao().getAllReferencedInstancesOf(carsOfKnownContinentsReference, carsOfKnownContinentsReference.getEReferenceType()));
        log.debug("Cars of known continents: {}", carsOfKnownContinents);

        assertThat(carsOfKnownContinents, hasSize(2));
        assertThat(carsOfKnownContinents, equalTo(ImmutableSet.of(c1, c2)));
    }

    @Test
    public void testSingleFilter(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final EntityType system = newEntityTypeBuilder()
                .withName("System")
                .withAttributes(newDataMemberBuilder()
                        .withName("url")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("production")
                        .withDataType(booleanType)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(system)
                .withMapping(newMappingBuilder().withTarget(system).build())
                .build();

        final TransferObjectType access = newTransferObjectTypeBuilder()
                .withName("Access")
                .withAttributes(newDataMemberBuilder()
                        .withName("productionUrl")
                        .withDataType(stringType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::System!any()!filter(s | s.production).url")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("developmentUrl")
                        .withDataType(stringType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::System!any()!filter(s | not s.production).url")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("systems")
                        .withTarget(system)
                        .withLower(0).withUpper(-1)
                        .withRelationKind(RelationKind.AGGREGATION)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::System")
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, booleanType, system, access)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass systemType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".System").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass accessType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (MODEL_NAME + ".Access").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EAttribute productionUrlOfAccessAttribute = accessType.getEAllAttributes().stream().filter(a -> "productionUrl".equals(a.getName())).findAny().orElseThrow();
        final EAttribute developmentUrlOfAccessAttribute = accessType.getEAllAttributes().stream().filter(a -> "developmentUrl".equals(a.getName())).findAny().orElseThrow();
        final EReference systemsOfAccessReference = accessType.getEAllReferences().stream().filter(r -> "systems".equals(r.getName())).findAny().orElseThrow();

        final Payload system1 = runtimeFixture.getDao().create(systemType, Payload.map(
                "production", true,
                "url", "http://www.store.com"
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable system1Id = system1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload productionUrlHolder = runtimeFixture.getDao().getStaticData(productionUrlOfAccessAttribute);
        assertThat(productionUrlHolder.getAs(String.class, productionUrlOfAccessAttribute.getName()), equalTo("http://www.store.com"));

        final Payload developmentUrlHolder = runtimeFixture.getDao().getStaticData(developmentUrlOfAccessAttribute);
        assertThat(developmentUrlHolder.getAs(String.class, developmentUrlOfAccessAttribute.getName()), nullValue());

        final Function<Payload, Serializable> extractor = p -> p.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        final Set<Serializable> allSystems1 = runtimeFixture.getDao().search(systemType, DAO.QueryCustomizer.builder()
                        .mask(Collections.emptyMap())
                        .build())
                .stream().map(extractor).collect(Collectors.toSet());
        final Set<Serializable> system1Only1 = runtimeFixture.getDao().search(systemType, DAO.QueryCustomizer.builder()
                        .mask(Collections.emptyMap())
                        .instanceIds(Collections.singleton(system1Id))
                        .build())
                .stream().map(extractor).collect(Collectors.toSet());
        final Set<Serializable> noSystem1 = runtimeFixture.getDao().search(systemType, DAO.QueryCustomizer.builder()
                        .mask(Collections.emptyMap())
                        .instanceIds(Collections.singleton(UUID.randomUUID()))
                        .build())
                .stream().map(extractor).collect(Collectors.toSet());

        final Set<Serializable> system1Only2 = runtimeFixture.getDao().searchReferencedInstancesOf(systemsOfAccessReference, systemsOfAccessReference.getEReferenceType(), DAO.QueryCustomizer.builder()
                        .mask(Collections.emptyMap())
                        .build())
                .stream().map(extractor).collect(Collectors.toSet());
        final Set<Serializable> noSystem2 = runtimeFixture.getDao().searchReferencedInstancesOf(systemsOfAccessReference, systemsOfAccessReference.getEReferenceType(), DAO.QueryCustomizer.builder()
                        .mask(Collections.emptyMap())
                        .instanceIds(Collections.singleton(UUID.randomUUID()))
                        .build())
                .stream().map(extractor).collect(Collectors.toSet());

        assertThat(allSystems1, equalTo(Collections.singleton(system1Id)));
        assertThat(system1Only1, equalTo(Collections.singleton(system1Id)));
        assertThat(noSystem1, equalTo(Collections.emptySet()));
        assertThat(system1Only2, equalTo(Collections.singleton(system1Id)));
        assertThat(noSystem2, equalTo(Collections.emptySet()));
    }

    @Test
    public void testExists(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        final EntityType ball = newEntityTypeBuilder()
                .withName("Ball")
                .withAttributes(newDataMemberBuilder()
                        .withName("color")
                        .withDataType(stringType)
                        .withRequired(true)
                        .withMemberType(MemberType.STORED)
                        .build())
                .build();
        useEntityType(ball)
                .withMapping(newMappingBuilder().withTarget(ball).build())
                .build();

        final EntityType box = newEntityTypeBuilder()
                .withName("Box")
                .withAttributes(newDataMemberBuilder()
                        .withName("hasNoBalls1")
                        .withDataType(booleanType)
                        .withRequired(true)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.balls!empty()")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("hasBalls1")
                        .withDataType(booleanType)
                        .withRequired(true)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("not self.balls!empty()")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("hasNoBalls2")
                        .withDataType(booleanType)
                        .withRequired(true)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("not self.balls!exists(b | true)")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("hasBalls2")
                        .withDataType(booleanType)
                        .withRequired(true)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.balls!exists(b | true)")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("hasNoBalls3")
                        .withDataType(booleanType)
                        .withRequired(true)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression("self.balls!count() == 0")
                        .build())
                .withRelations(newOneWayRelationMemberBuilder()
                        .withName("balls")
                        .withTarget(ball)
                        .withLower(0).withUpper(-1)
                        .withMemberType(MemberType.STORED)
                        .withRelationKind(RelationKind.ASSOCIATION)
                        .build())
                .build();
        useEntityType(box)
                .withMapping(newMappingBuilder().withTarget(box).build())
                .build();

        final TransferObjectType access = newTransferObjectTypeBuilder()
                .withName("Access")
                .withAttributes(newDataMemberBuilder()
                        .withName("existsAnyBall")
                        .withDataType(booleanType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!exists(b | true)")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("noBall")
                        .withDataType(booleanType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!empty()")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("existsRedBall")
                        .withDataType(booleanType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!exists(b | b.color == 'RED')")
                        .build())
                .withAttributes(newDataMemberBuilder()
                        .withName("noRedBall")
                        .withDataType(booleanType)
                        .withMemberType(MemberType.DERIVED)
                        .withGetterExpression(MODEL_NAME + "::Ball!filter(b | b.color == 'RED')!empty()")
                        .build())
                .build();

        final Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, booleanType, box, ball, access)
                .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass boxType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".Box").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EReference ballsOfBoxReference = boxType.getEAllReferences().stream().filter(r -> "balls".equals(r.getName())).findAny().orElseThrow();
        final EClass ballType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (DTO_PACKAGE + ".Ball").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();
        final EClass accessType = runtimeFixture.getAsmUtils().all(EClass.class).filter(c -> (MODEL_NAME + ".Access").equals(AsmUtils.getClassifierFQName(c))).findAny().orElseThrow();

        final Payload info1 = runtimeFixture.getDao().getStaticFeatures(accessType);
        log.debug("info #1: {}", info1);
        assertThat(info1, equalTo(ImmutableMap.of(
                "existsAnyBall", false,
                "existsRedBall", false,
                "noBall", true,
                "noRedBall", true
        )));

        final Payload ball1 = runtimeFixture.getDao().create(ballType, Payload.map(
                "color", "BLUE"
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        final Serializable ball1Id = ball1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload info2 = runtimeFixture.getDao().getStaticFeatures(accessType);
        log.debug("info #2: {}", info2);
        assertThat(info2, equalTo(ImmutableMap.of(
                "existsAnyBall", true,
                "existsRedBall", false,
                "noBall", false,
                "noRedBall", true
        )));

        final Payload ball2 = runtimeFixture.getDao().create(ballType, Payload.map(
                "color", "RED"
        ), DAO.QueryCustomizer.builder()
                .mask(Collections.emptyMap())
                .build());
        @SuppressWarnings("unused")
        final Serializable ball2Id = ball2.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());

        final Payload info3 = runtimeFixture.getDao().getStaticFeatures(accessType);
        log.debug("info #3: {}", info3);
        assertThat(info3, equalTo(ImmutableMap.of(
                "existsAnyBall", true,
                "existsRedBall", true,
                "noBall", false,
                "noRedBall", false
        )));

        final Payload box1 = runtimeFixture.getDao().create(boxType, Payload.empty(), null);
        log.debug("Box1: {}", box1);
        final Serializable box1Id = box1.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        assertThat(box1.get("hasBalls1"), equalTo(false));
        assertThat(box1.get("hasBalls2"), equalTo(false));
        assertThat(box1.get("hasNoBalls1"), equalTo(true));
        assertThat(box1.get("hasNoBalls2"), equalTo(true));
        assertThat(box1.get("hasNoBalls3"), equalTo(true));

        runtimeFixture.getDao().setReference(ballsOfBoxReference, box1Id, Collections.singleton(ball1Id));
        final Payload box1Reloaded = runtimeFixture.getDao().getByIdentifier(boxType, box1Id).orElseThrow();
        log.debug("Box1 with balls: {}", box1Reloaded);
        assertThat(box1Reloaded.get("hasBalls1"), equalTo(true));
        assertThat(box1Reloaded.get("hasBalls2"), equalTo(true));
        assertThat(box1Reloaded.get("hasNoBalls1"), equalTo(false));
        assertThat(box1Reloaded.get("hasNoBalls2"), equalTo(false));
        assertThat(box1Reloaded.get("hasNoBalls3"), equalTo(false));

        final Payload box2 = runtimeFixture.getDao().create(boxType, Payload.empty(), null);
        log.debug("Box2: {}", box2);
        assertThat(box2.get("hasBalls1"), equalTo(false));
        assertThat(box2.get("hasBalls2"), equalTo(false));
        assertThat(box2.get("hasNoBalls1"), equalTo(true));
        assertThat(box2.get("hasNoBalls2"), equalTo(true));
        assertThat(box2.get("hasNoBalls3"), equalTo(true));
    }

    @Test
    public void testScaledNumberFilter(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final NumericType scaledType = newNumericTypeBuilder().withName("Scaled").withPrecision(9).withScale(2).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true).withMemberType(MemberType.STORED).build();
        final DataMember scaledAttr = newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType).withMemberType(MemberType.STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("ScaledEntity").withAttributes(nameAttr, scaledAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, scaledType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".ScaledEntity").orElseThrow();

        runtimeFixture.getDao().create(entityType, Payload.map("name", "A", "scaledAttr", 1.23), null);
        runtimeFixture.getDao().create(entityType, Payload.map("name", "B", "scaledAttr", 2.34), null);
        runtimeFixture.getDao().create(entityType, Payload.map("name", "C"), null); // undefined

        // Equality
        List<Payload> results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr == 1.23").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Range
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr >= 1 and this.scaledAttr <= 2").build());
        assertThat(results, hasSize(1));

        // Inequality
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr != 1.23").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("B"));

        // Greater than / less than
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr >= 1.23").build());
        assertThat(results, hasSize(2));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr > 1.23").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("B"));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr <= 2.34").build());
        assertThat(results, hasSize(2));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr < 2.34").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // isDefined / isUndefined
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr!isUndefined()").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("C"));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.scaledAttr!isDefined()").build());
        assertThat(results, hasSize(2));
    }

    @Test
    public void testTimestampFilter(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final TimestampType timestampType = newTimestampTypeBuilder().withName("Timestamp").withBaseUnit(DurationType.SECOND).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true).withMemberType(MemberType.STORED).build();
        final DataMember tsAttr = newDataMemberBuilder().withName("tsAttr").withDataType(timestampType).withMemberType(MemberType.STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TsEntity").withAttributes(nameAttr, tsAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, timestampType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".TsEntity").orElseThrow();

        runtimeFixture.getDao().create(entityType, Payload.map("name", "A", "tsAttr", LocalDateTime.of(2022, 7, 11, 19, 9, 33)), null);
        runtimeFixture.getDao().create(entityType, Payload.map("name", "B", "tsAttr", LocalDateTime.of(1999, 9, 19, 9, 9, 9)), null);
        runtimeFixture.getDao().create(entityType, Payload.map("name", "C"), null); // undefined

        // Equality
        List<Payload> results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr == `2022-07-11T19:09:33`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Inequality
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr != `2022-07-11T19:09:33`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("B"));

        // Range
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr >= `1999-09-19T09:09:09`").build());
        assertThat(results, hasSize(2));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr <= `2022-07-11T19:09:33`").build());
        assertThat(results, hasSize(2));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr > `1999-09-19T09:09:09`").build());
        assertThat(results, hasSize(1));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr < `2022-07-11T19:09:33`").build());
        assertThat(results, hasSize(1));

        // isDefined / isUndefined
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr!isUndefined()").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("C"));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.tsAttr!isDefined()").build());
        assertThat(results, hasSize(2));
    }

    @Test
    public void testTimeFilter(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final TimeType timeType = newTimeTypeBuilder().withName("Time").withBaseUnit(DurationType.SECOND).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true).withMemberType(MemberType.STORED).build();
        final DataMember timeAttr = newDataMemberBuilder().withName("timeAttr").withDataType(timeType).withMemberType(MemberType.STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("TimeEntity").withAttributes(nameAttr, timeAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, timeType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".TimeEntity").orElseThrow();

        runtimeFixture.getDao().create(entityType, Payload.map("name", "A", "timeAttr", LocalTime.of(23, 59, 59)), null);
        runtimeFixture.getDao().create(entityType, Payload.map("name", "B", "timeAttr", LocalTime.of(12, 34, 56)), null);
        runtimeFixture.getDao().create(entityType, Payload.map("name", "C"), null); // undefined

        // Equality
        List<Payload> results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr == `23:59:59`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Range
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr >= `12:34:56`").build());
        assertThat(results, hasSize(2));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr <= `23:59:59`").build());
        assertThat(results, hasSize(2));

        // Greater than / less than
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr > `12:34:56`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr < `23:59:59`").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("B"));

        // isDefined / isUndefined
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr!isUndefined()").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("C"));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.timeAttr!isDefined()").build());
        assertThat(results, hasSize(2));
    }

    @Test
    public void testEnumFilter(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        final EnumerationType myEnum = newEnumerationTypeBuilder().withName("MyEnum")
                .withMembers(
                        newEnumerationMemberBuilder().withName("Atomic").withOrdinal(0).build(),
                        newEnumerationMemberBuilder().withName("Bombastic").withOrdinal(1).build(),
                        newEnumerationMemberBuilder().withName("Crazy").withOrdinal(2).build())
                .build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true).withMemberType(MemberType.STORED).build();
        final DataMember enumAttr = newDataMemberBuilder().withName("enumAttr").withDataType(myEnum).withMemberType(MemberType.STORED).build();

        final EntityType entity = newEntityTypeBuilder().withName("EnumEntity").withAttributes(nameAttr, enumAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, myEnum, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".EnumEntity").orElseThrow();

        runtimeFixture.getDao().create(entityType, Payload.map("name", "A", "enumAttr", 1), null); // Bombastic
        runtimeFixture.getDao().create(entityType, Payload.map("name", "B", "enumAttr", 0), null); // Atomic
        runtimeFixture.getDao().create(entityType, Payload.map("name", "C"), null); // undefined

        // Equality
        List<Payload> results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.enumAttr == " + MODEL_NAME + "::MyEnum#Bombastic").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("A"));

        // Not equal
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.enumAttr != " + MODEL_NAME + "::MyEnum#Bombastic").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("B"));

        // isDefined / isUndefined
        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.enumAttr!isUndefined()").build());
        assertThat(results, hasSize(1));
        assertThat(results.get(0).getAs(String.class, "name"), equalTo("C"));

        results = runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                .filter("this.enumAttr!isDefined()").build());
        assertThat(results, hasSize(2));
    }

    @Test
    public void testFilterByNameWithNonExistName(final JudoRuntimeFixture runtimeFixture, final JudoDatasourceFixture datasourceFixture) {
        final StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        final DataMember nameAttr = newDataMemberBuilder().withName("name").withDataType(stringType).withRequired(true).withMemberType(MemberType.STORED).build();
        final EntityType entity = newEntityTypeBuilder().withName("SimpleEntity").withAttributes(nameAttr).build();
        useEntityType(entity).withMapping(newMappingBuilder().withTarget(entity).build()).build();

        final Model model = newModelBuilder().withName(MODEL_NAME)
                .withElements(stringType, entity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        final EClass entityType = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".SimpleEntity").orElseThrow();

        runtimeFixture.getDao().create(entityType, Payload.map("name", "Test"), null);

        // Filtering by a non-existent attribute should throw
        assertThrows(Exception.class, () ->
                runtimeFixture.getDao().search(entityType, DAO.QueryCustomizer.builder()
                        .filter("this.nonExistent == 'foo'").build()));
    }
}
