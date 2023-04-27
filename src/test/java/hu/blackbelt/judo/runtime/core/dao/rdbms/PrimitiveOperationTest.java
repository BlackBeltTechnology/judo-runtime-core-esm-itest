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

import hu.blackbelt.judo.dao.api.*;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.ModelBuilder;
import hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.structure.util.builder.*;
import hu.blackbelt.judo.meta.esm.type.*;
import hu.blackbelt.judo.meta.esm.type.util.builder.*;
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.meta.psm.namespace.Model;
import hu.blackbelt.judo.runtime.core.UUIDIdentifierProvider;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.Class;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.dao.api.Payload.empty;
import static hu.blackbelt.judo.dao.api.Payload.map;
import static hu.blackbelt.judo.meta.esm.measure.DurationType.MILLISECOND;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.DERIVED;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newNumericTypeBuilder;
import static hu.blackbelt.judo.meta.psm.measure.util.builder.MeasureBuilders.newMeasureBuilder;
import static hu.blackbelt.judo.meta.psm.measure.util.builder.MeasureBuilders.newUnitBuilder;
import static hu.blackbelt.judo.meta.psm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.psm.namespace.util.builder.NamespaceBuilders.useModel;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class PrimitiveOperationTest {
    public static final String ENTITY_NAME = "Entity";
    public static final String MODEL_NAME = "demo";
    public static final String DTO_PACKAGE = MODEL_NAME + "." + "_default_transferobjecttypes";
    public static final String FQNAME = DTO_PACKAGE + ".entities." + ENTITY_NAME;

    @AfterEach
    void purgeDatabase(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    void testDateComparison(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                //ATTRIBUTES
                .withAttribute("Date", "date1")
                .withAttribute("Date", "date2")
                .withAttribute("Date", "date3")
                .withAttribute("Date", "date4")
                .withAttribute("Date", "dateUndefined")

                //PROPERTIES: true scenarios
                .withProperty("Boolean", "isLower", "self.date2 < self.date3")
                .withProperty("Boolean", "isHigher", "self.date3 > self.date2")
                .withProperty("Boolean", "isEqual", "self.date2 == self.date2")
                .withProperty("Boolean", "isNotEqual", "self.date2 != self.date3")
                .withProperty("Boolean", "isLowerOrEqual", "self.date2 <= self.date3")
                .withProperty("Boolean", "isLowerOrEqual2", "self.date2 <= self.date2")
                .withProperty("Boolean", "isHigherOrEqual", "self.date3 >= self.date2")
                .withProperty("Boolean", "isHigherOrEqual2", "self.date3 >= self.date3")

                //PROPERTIES: false scenarios
                .withProperty("Boolean", "notLower", "self.date2 < self.date2")
                .withProperty("Boolean", "notHigher", "self.date3 > self.date3")
                .withProperty("Boolean", "notEqual", "self.date2 == self.date3")
                .withProperty("Boolean", "notNotEqual", "self.date2 != self.date2")
                .withProperty("Boolean", "notLowerOrEqual", "self.date2 <= self.date1")
                .withProperty("Boolean", "notHigherOrEqual", "self.date3 >= self.date4")

                //PROPERTIES: undefined scenarios
                .withProperty("Boolean", "isLowerUndefined", "self.date2 < self.dateUndefined")
                .withProperty("Boolean", "isHigherUndefined", "self.date3 > self.dateUndefined")
                .withProperty("Boolean", "isEqualUndefined", "self.date2 == self.dateUndefined")
                .withProperty("Boolean", "isNotEqualUndefined", "self.date2 != self.dateUndefined")
                .withProperty("Boolean", "isLowerOrEqualUndefined", "self.date2 <= self.dateUndefined")
                .withProperty("Boolean", "isHigherUndefinedOrEqualUndefined", "self.date3 >= self.dateUndefined");


        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "date1", LocalDate.of(2020, 1, 1),
                        "date2", LocalDate.of(2020, 2, 1),
                        "date3", LocalDate.of(2020, 3, 1),
                        "date4", LocalDate.of(2020, 4, 1)
                ),
                null
        );

        assertTrue((Boolean) result.get("isLower"));
        assertTrue((Boolean) result.get("isHigher"));
        assertTrue((Boolean) result.get("isEqual"));
        assertTrue((Boolean) result.get("isNotEqual"));
        assertTrue((Boolean) result.get("isLowerOrEqual"));
        assertTrue((Boolean) result.get("isLowerOrEqual2"));
        assertTrue((Boolean) result.get("isHigherOrEqual"));
        assertTrue((Boolean) result.get("isHigherOrEqual2"));

        assertFalse((Boolean) result.get("notLower"));
        assertFalse((Boolean) result.get("notHigher"));
        assertFalse((Boolean) result.get("notEqual"));
        assertFalse((Boolean) result.get("notNotEqual"));
        assertFalse((Boolean) result.get("notLowerOrEqual"));
        assertFalse((Boolean) result.get("notHigherOrEqual"));

        assertNull(result.get("isLowerUndefined"));
        assertNull(result.get("isHigherUndefinedUndefined"));
        assertNull(result.get("isEqualUndefined"));
        assertNull(result.get("isNotEqualUndefined"));
        assertNull(result.get("isLowerOrEqualUndefined"));
        assertNull(result.get("isHigherUndefinedOrEqualUndefined"));
    }

    @Test
    void testTimestampComparison(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                //ATTRIBUTES
                .withAttribute("Timestamp", "ts8")
                .withAttribute("Timestamp", "ts9")
                .withAttribute("Timestamp", "ts10")
                .withAttribute("Timestamp", "ts11")
                .withAttribute("Timestamp", "tsUndefined")

                //PROPERTIES: true scenarios
                .withProperty("Boolean", "isLower", "self.ts9 < self.ts10")
                .withProperty("Boolean", "isHigher", "self.ts10 > self.ts9")
                .withProperty("Boolean", "isEqual", "self.ts9 == self.ts9")
                .withProperty("Boolean", "isNotEqual", "self.ts9 != self.ts10")
                .withProperty("Boolean", "isLowerOrEqual", "self.ts9 <= self.ts10")
                .withProperty("Boolean", "isLowerOrEqual2", "self.ts9 <= self.ts9")
                .withProperty("Boolean", "isHigherOrEqual", "self.ts10 >= self.ts9")
                .withProperty("Boolean", "isHigherOrEqual2", "self.ts10 >= self.ts10")

                //PROPERTIES: false scenarios
                .withProperty("Boolean", "notLower", "self.ts9 < self.ts9")
                .withProperty("Boolean", "notHigher", "self.ts10 > self.ts10")
                .withProperty("Boolean", "notEqual", "self.ts9 == self.ts10")
                .withProperty("Boolean", "notNotEqual", "self.ts9 != self.ts9")
                .withProperty("Boolean", "notLowerOrEqual", "self.ts9 <= self.ts8")
                .withProperty("Boolean", "notHigherOrEqual", "self.ts10 >= self.ts11")

                //PROPERTIES: undefined scenarios
                .withProperty("Boolean", "isLowerUndefined", "self.ts9 < self.tsUndefined")
                .withProperty("Boolean", "isHigherUndefined", "self.ts10 > self.tsUndefined")
                .withProperty("Boolean", "isEqualUndefined", "self.ts9 == self.tsUndefined")
                .withProperty("Boolean", "isNotEqualUndefined", "self.ts9 != self.tsUndefined")
                .withProperty("Boolean", "isLowerOrEqualUndefined", "self.ts9 <= self.tsUndefined")
                .withProperty("Boolean", "isHigherOrEqualUndefined", "self.ts10 >= self.tsUndefined");

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "ts8", OffsetDateTime.of(2020, 1, 1, 8, 11, 12, 0, ZoneOffset.ofHours(1)),
                        "ts9", OffsetDateTime.of(2020, 1, 1, 9, 11, 12, 0, ZoneOffset.ofHours(1)),
                        "ts10", OffsetDateTime.of(2020, 1, 1, 10, 11, 12, 0, ZoneOffset.ofHours(1)),
                        "ts11", OffsetDateTime.of(2020, 1, 1, 11, 11, 12, 0, ZoneOffset.ofHours(1))
                ),
                null
        );

        assertTrue((Boolean) result.get("isLower"));
        assertTrue((Boolean) result.get("isHigher"));
        assertTrue((Boolean) result.get("isEqual"));
        assertTrue((Boolean) result.get("isNotEqual"));
        assertTrue((Boolean) result.get("isLowerOrEqual"));
        assertTrue((Boolean) result.get("isLowerOrEqual2"));
        assertTrue((Boolean) result.get("isHigherOrEqual"));
        assertTrue((Boolean) result.get("isHigherOrEqual2"));

        assertFalse((Boolean) result.get("notLower"));
        assertFalse((Boolean) result.get("notHigher"));
        assertFalse((Boolean) result.get("notEqual"));
        assertFalse((Boolean) result.get("notNotEqual"));
        assertFalse((Boolean) result.get("notLowerOrEqual"));
        assertFalse((Boolean) result.get("notHigherOrEqual"));

        assertNull(result.get("isLowerUndefined"));
        assertNull(result.get("isHigherUndefined"));
        assertNull(result.get("isEqualUndefined"));
        assertNull(result.get("isNotEqualUndefined"));
        assertNull(result.get("isLowerOrEqualUndefined"));
        assertNull(result.get("isHigherOrEqualUndefined"));
    }

    @Test
    void testLogicalOperators(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {

        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("Boolean", "boolTrue")
                .withAttribute("Boolean", "boolFalse")
                .withAttribute("Boolean", "boolUndefined")
                //AND
                .withProperty("Boolean", "trueAndTrue", "self.boolTrue and self.boolTrue")
                .withProperty("Boolean", "trueAndFalse", "self.boolTrue and self.boolFalse")
                .withProperty("Boolean", "falseAndTrue", "self.boolFalse and self.boolTrue")
                .withProperty("Boolean", "falseAndFalse", "self.boolFalse and self.boolFalse")

                .withProperty("Boolean", "trueAndUndefined", "self.boolTrue and self.boolUndefined")
                .withProperty("Boolean", "undefinedAndTrue", "self.boolUndefined and self.boolTrue")
                .withProperty("Boolean", "undefinedAndFalse", "self.boolUndefined and self.boolFalse")
                .withProperty("Boolean", "falseAndUndefined", "self.boolUndefined and self.boolFalse")
                .withProperty("Boolean", "undefinedAndUndefined", "self.boolUndefined and self.boolUndefined")
                //XOR
                .withProperty("Boolean", "trueXorTrue", "self.boolTrue xor self.boolTrue")
                .withProperty("Boolean", "trueXorFalse", "self.boolTrue xor self.boolFalse")
                .withProperty("Boolean", "falseXorTrue", "self.boolFalse xor self.boolTrue")
                .withProperty("Boolean", "falseXorFalse", "self.boolFalse xor self.boolFalse")

                .withProperty("Boolean", "trueXorUndefined", "self.boolTrue xor self.boolUndefined")
                .withProperty("Boolean", "falseXorUndefined", "self.boolFalse xor self.boolUndefined")
                .withProperty("Boolean", "undefinedXorUndefined", "self.boolUndefined xor self.boolUndefined")
                .withProperty("Boolean", "undefinedXorTrue", "self.boolUndefined xor self.boolTrue")
                .withProperty("Boolean", "undefinedXorFalse", "self.boolUndefined xor self.boolFalse")
                //OR
                .withProperty("Boolean", "trueOrTrue", "self.boolTrue or self.boolTrue")
                .withProperty("Boolean", "trueOrFalse", "self.boolTrue or self.boolFalse")
                .withProperty("Boolean", "falseOrTrue", "self.boolFalse or self.boolTrue")
                .withProperty("Boolean", "falseOrFalse", "self.boolFalse or self.boolFalse")

                .withProperty("Boolean", "trueOrUndefined", "self.boolTrue or self.boolUndefined")
                .withProperty("Boolean", "undefinedOrTrue", "self.boolUndefined or self.boolTrue")
                .withProperty("Boolean", "undefinedOrUndefined", "self.boolUndefined or self.boolUndefined")
                .withProperty("Boolean", "falseOrUndefined", "self.boolFalse or self.boolUndefined")
                .withProperty("Boolean", "undefinedOrFalse", "self.boolUndefined or self.boolFalse")
                //IMPLIES
                .withProperty("Boolean", "trueImpliesTrue", "self.boolTrue implies self.boolTrue")
                .withProperty("Boolean", "trueImpliesFalse", "self.boolTrue implies self.boolFalse")
                .withProperty("Boolean", "falseImpliesTrue", "self.boolFalse implies self.boolTrue")
                .withProperty("Boolean", "falseImpliesFalse", "self.boolFalse implies self.boolFalse")

                .withProperty("Boolean", "undefinedImpliesFalse", "self.boolUndefined implies self.boolFalse")
                .withProperty("Boolean", "undefinedImpliesTrue", "self.boolUndefined implies self.boolTrue")
                .withProperty("Boolean", "undefinedImpliesUndefined", "self.boolUndefined implies self.boolUndefined")
                .withProperty("Boolean", "falseImpliesUndefined", "self.boolFalse implies self.boolUndefined")
                .withProperty("Boolean", "trueImpliesUndefined", "self.boolTrue implies self.boolUndefined")
                //NOT
                .withProperty("Boolean", "notTrue", "not self.boolTrue")
                .withProperty("Boolean", "notFalse", "not self.boolFalse")
                .withProperty("Boolean", "notUndefined", "not self.boolUndefined")
        ;

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "boolTrue", "true",
                        "boolFalse", "false"
                ),
                null
        );

        //AND
        assertTrue((Boolean) result.get("trueAndTrue"));
        assertFalse((Boolean) result.get("trueAndFalse"));
        assertFalse((Boolean) result.get("falseAndTrue"));
        assertFalse((Boolean) result.get("falseAndFalse"));

        assertNull(result.get("trueAndUndefined"));
        assertFalse((Boolean) result.get("undefinedAndFalse"));
        assertNull(result.get("undefinedAndUndefined"));
        assertNull(result.get("undefinedAndTrue"));
        assertFalse((Boolean) result.get("falseAndUndefined"));
        //XOR
        assertFalse((Boolean) result.get("trueXorTrue"));
        assertTrue((Boolean) result.get("trueXorFalse"));
        assertTrue((Boolean) result.get("falseXorTrue"));
        assertFalse((Boolean) result.get("falseXorFalse"));

        assertNull(result.get("trueXorUndefined"));
        assertNull(result.get("undefinedXorFalse"));
        assertNull(result.get("undefinedXorUndefined"));
        assertNull(result.get("undefinedXorTrue"));
        assertNull(result.get("falseXorUndefined"));
        //OR
        assertTrue((Boolean) result.get("trueOrTrue"));
        assertTrue((Boolean) result.get("trueOrFalse"));
        assertTrue((Boolean) result.get("falseOrTrue"));
        assertFalse((Boolean) result.get("falseOrFalse"));

        assertTrue((Boolean) result.get("trueOrUndefined"));
        assertNull(result.get("undefinedOrFalse"));
        assertNull(result.get("undefinedOrUndefined"));
        assertTrue((Boolean) result.get("undefinedOrTrue"));
        assertNull(result.get("falseOrUndefined"));
        //IMPLIES
        assertTrue((Boolean) result.get("trueImpliesTrue"));
        assertFalse((Boolean) result.get("trueImpliesFalse"));
        assertTrue((Boolean) result.get("falseImpliesTrue"));
        assertTrue((Boolean) result.get("falseImpliesFalse"));

        assertNull(result.get("trueImpliesUndefined"));
        assertNull(result.get("undefinedImpliesFalse"));
        assertNull(result.get("undefinedImpliesUndefined"));
        assertTrue((Boolean) result.get("undefinedImpliesTrue"));
        assertTrue((Boolean) result.get("falseImpliesUndefined"));
        //NOT
        assertFalse((Boolean) result.get("notTrue"));
        assertTrue((Boolean) result.get("notFalse"));
        assertNull(result.get("notUndefined"));
    }

    @Test
    void testEnumComparison(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("Country", "enum1")
                .withAttribute("Country", "enum1_2")
                .withAttribute("Country", "enum2")
                .withAttribute("Country", "enum3")
                .withProperty("Boolean", "enumLess", "self.enum1 < self.enum2")
                .withProperty("Boolean", "enumGreater", "self.enum1 > self.enum2")
                .withProperty("Boolean", "enumLessOrEqual", "self.enum1 <= self.enum2")
                .withProperty("Boolean", "enumGreaterOrEqual", "self.enum1 >= self.enum2")
                .withProperty("Boolean", "enumEquals", "self.enum1 == self.enum1_2")
                .withProperty("Boolean", "enumNotEquals", "self.enum2 != self.enum3")
        ;

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "enum1", "1", //demo::types::Countries#HU
                        "enum1_2", "1", //demo::types::Countries#HU
                        "enum2", "2", //demo::types::Countries#SK
                        "enum3", "3" //demo::types::Countries#RO
                ),
                null
        );

        assertTrue(result.getAs(Boolean.class, "enumLess"));
        assertFalse(result.getAs(Boolean.class, "enumGreater"));
        assertTrue(result.getAs(Boolean.class, "enumLessOrEqual"));
        assertFalse(result.getAs(Boolean.class, "enumGreaterOrEqual"));
        assertTrue(result.getAs(Boolean.class, "enumEquals"));
        assertTrue(result.getAs(Boolean.class, "enumNotEquals"));
    }

    @Test
    void testStringOperations(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("String", "name")
                .withAttribute("String", "undefined")
                .withAttribute("Integer", "intUndefined")
                .withAttribute("String", "smallApple")
                .withAttribute("String", "bigApple")
                .withAttribute("String", "tree")
                //equal, not equal
                .withProperty("Boolean", "nameEquals", "self.name == self.smallApple")
                .withProperty("Boolean", "nameEqualsFalse", "self.name == self.bigApple")
                .withProperty("Boolean", "nameNotEquals", "self.name != self.tree")
                .withProperty("Boolean", "nameEqualsUndefinedNull", "self.name == self.undefined")
                .withProperty("Boolean", "nameNotEqualsUndefinedNull", "self.name != self.undefined")
                .withProperty("Boolean", "undefinedEqualsUndefined", "self.undefined == self.undefined")
                //before, after (lexicographically)
                .withProperty("Boolean", "aheadFalse", "self.name < self.name")
                .withProperty("Boolean", "aheadUndefined", "self.name < self.undefined")
                .withProperty("Boolean", "ahead", "self.name < 'pear'")
                // TODO - test collation
                .withProperty("Boolean", "behind", "'apricot' > self.name")
                .withProperty("Boolean", "behindUndefined", "self.undefined > self.name")
                .withProperty("Boolean", "behindFalse", "self.name > self.name")
                //concat
                .withProperty("String", "concat", "self.name + self.tree")
                .withProperty("String", "concatUndefined", "self.name + self.undefined")
                .withProperty("String", "concatEmpty", "'' + self.name")
                //length
                .withProperty("Integer", "length", "self.name!length()")
                .withProperty("Integer", "lengthEmpty", "''!length()")
                .withProperty("Integer", "lengthUndefined", "self.undefined!length()")
                .withProperty("Boolean", "lengthTrue", "self.name!length()!isDefined()")
                .withProperty("Boolean", "lengthFalse", "self.name!length()!isUndefined()")
                .withProperty("Boolean", "lengthUndefinedFalse", "self.undefined!length()!isDefined()")
                .withProperty("Boolean", "lengthUndefinedTrue", "self.undefined!length()!isUndefined()")
                //first, last
                .withProperty("String", "first2", "self.name!first(2)")
                .withProperty("String", "first2Empty", "'  apple'!first(2)")
                .withProperty("String", "first6", "self.name!first(6)")
                .withProperty("String", "last1", "self.name!last(1)")
                .withProperty("String", "last6", "self.name!last(6)")
                .withProperty("String", "lastUndefined", "self.name!last(self.intUndefined)")
                //position
                .withProperty("Integer", "positionValid", "self.name!position('p')")
                .withProperty("Integer", "positionNotFound", "self.name!position('o')")
                .withProperty("Integer", "positionOnUndefined", "self.undefined!position('o')")
                .withProperty("Integer", "positionOfUndefined", "self.name!position(self.undefined)")
                //lowercase, uppercase
                .withProperty("String", "lowerCase", "self.bigApple!lowerCase()")
                .withProperty("String", "lowerCaseEmpty", "''!lowerCase()")
                .withProperty("String", "lowerCaseUndefined", "self.undefined!lowerCase()")
                .withProperty("String", "upperCase", "self.smallApple!upperCase()")
                .withProperty("String", "upperCaseEmpty", "''!upperCase()")
                .withProperty("String", "upperCaseUndefined", "self.undefined!upperCase()")
                //lower, upper
                .withProperty("String", "lower", "self.bigApple!lower()")
                .withProperty("String", "lowerEmpty", "''!lower()")
                .withProperty("String", "lowerUndefined", "self.undefined!lower()")
                .withProperty("String", "upper", "self.smallApple!upper()")
                .withProperty("String", "upperEmpty", "''!upper()")
                .withProperty("String", "upperUndefined", "self.undefined!upper()")
                //capitalize
                .withProperty("String", "capitalize", "self.bigApple!capitalize()")
                .withProperty("String", "capitalizeEmpty", "''!capitalize()")
                .withProperty("String", "capitalizeUndefined", "self.undefined!capitalize()")
                //matches
                .withProperty("Boolean", "matches", "self.name!matches('.*pl.')")
                .withProperty("Boolean", "matchesFalse", "self.name!matches('.*qwe.*')")
                .withProperty("Boolean", "matchesWithUndefined", "self.name!matches(self.undefined)")
                .withProperty("Boolean", "matchesOnUndefined", "self.undefined!matches('.*qwe.*')")
                //like
                .withProperty("Boolean", "like", "self.name!like('%pl_')")
                .withProperty("Boolean", "likeFalse", "self.name!like('%qwe%')")
                .withProperty("Boolean", "likeOnUndefined", "self.undefined!like('%qwe%')")
                .withProperty("Boolean", "ilike", "self.name!ilike('%pL_')")
                .withProperty("Boolean", "ilikeFalse", "self.name!ilike('%qWE%')")
                .withProperty("Boolean", "ilikeOnUndefined", "self.undefined!ilike('%qWE%')")
                //replace
                .withProperty("String", "replace", "self.name!replace('le', 'endix')")
                .withProperty("String", "replaceSubstringNotPresent", "self.name!replace('qwe', 'endix')")
                .withProperty("String", "replaceOnUndefined", "self.undefined!replace('le', 'endix')")
                .withProperty("String", "replaceDefinedWithUndefined", "self.name!replace('pl', self.undefined)")
                .withProperty("String", "replaceUndefinedWithDefined", "self.name!replace(self.undefined, 'endix')")
                .withProperty("String", "replaceUndefinedWithUndefined", "self.name!replace(self.undefined, self.undefined)")
                //trim
                .withProperty("String", "trim", "'    apple   '!trim()")
                .withProperty("String", "trimWithoutWhitespace", "'apple'!trim()")
                .withProperty("String", "trimEmpty", "''!trim()")
                .withProperty("String", "trimWhitespace", "'    '!trim()")
                .withProperty("String", "trimUndefined", "self.undefined!trim()")
                //ltrim
                .withProperty("String", "ltrim", "'    apple   '!ltrim()")
                .withProperty("String", "ltrimWithoutWhitespace", "'apple'!ltrim()")
                .withProperty("String", "ltrimEmpty", "''!ltrim()")
                .withProperty("String", "ltrimWhitespace", "'    '!ltrim()")
                .withProperty("String", "ltrimUndefined", "self.undefined!ltrim()")
                //rtrim
                .withProperty("String", "rtrim", "'    apple   '!rtrim()")
                .withProperty("String", "rtrimWithoutWhitespace", "'apple'!rtrim()")
                .withProperty("String", "rtrimEmpty", "''!rtrim()")
                .withProperty("String", "rtrimWhitespace", "'    '!rtrim()")
                .withProperty("String", "rtrimUndefined", "self.undefined!rtrim()")
                //lpad
                .withProperty("String", "lpad", "'apple'!lpad(10)")
                .withProperty("String", "lpad1", "'apple'!lpad(10, '*')")
                .withProperty("String", "lpad2", "'apple'!lpad(2)")
                .withProperty("String", "lpad3", "'apple'!lpad(2, '*')")
                .withProperty("String", "lpad4", "''!lpad(5)")
                .withProperty("String", "lpad5", "''!lpad(5, '*')")
                .withProperty("String", "lpad6", "self.undefined!lpad(5)")
                .withProperty("String", "lpad7", "self.undefined!lpad(5, '*')")
                //rpad
                .withProperty("String", "rpad", "'apple'!rpad(10)")
                .withProperty("String", "rpad1", "'apple'!rpad(10, '*')")
                .withProperty("String", "rpad2", "'apple'!rpad(2)")
                .withProperty("String", "rpad3", "'apple'!rpad(2, '*')")
                .withProperty("String", "rpad4", "''!rpad(5)")
                .withProperty("String", "rpad5", "''!rpad(5, '*')")
                .withProperty("String", "rpad6", "self.undefined!rpad(5)")
                .withProperty("String", "rpad7", "self.undefined!rpad(5, '*')")
        ;

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "tree", "tree",
                        "name", "apple",
                        "smallApple", "apple",
                        "bigApple", "APPLE"
                ),
                null
        );

        //equal, not equal
        assertTrue((Boolean) result.get("nameEquals"));
        assertFalse((Boolean) result.get("nameEqualsFalse"));
        assertTrue((Boolean) result.get("nameNotEquals"));
        assertNull(result.get("nameEqualsUndefinedNull"));
        assertNull(result.get("nameNotEqualsUndefinedNull"));
        assertNull(result.get("undefinedEqualsUndefined"));
        //before, after (lexicographically)
        assertTrue((Boolean) result.get("ahead"));
        assertFalse((Boolean) result.get("aheadFalse"));
        assertNull(result.get("aheadUndefined"));
        assertTrue((Boolean) result.get("behind"));
        assertFalse((Boolean) result.get("behindFalse"));
        assertNull(result.get("behindUndefined"));
        //concat
        assertEquals("appletree", result.get("concat"));
        assertNull(result.get("concatUndefined"));
        assertEquals("apple", result.get("concatEmpty"));
        //length
        assertEquals(5, result.get("length"));
        assertEquals(0, result.get("lengthEmpty"));
        assertNull(result.get("lengthUndefined"));
        assertTrue((Boolean) result.get("lengthTrue"));
        assertFalse((Boolean) result.get("lengthFalse"));
        assertFalse((Boolean) result.get("lengthUndefinedFalse"));
        assertTrue((Boolean) result.get("lengthUndefinedTrue"));
        //first, last
        assertEquals("ap", result.get("first2"));
        assertEquals("  ", result.get("first2Empty"));
        assertEquals("apple", result.get("first6"));
        assertEquals("e", result.get("last1"));
        assertEquals("apple", result.get("last6"));
        assertNull(result.get("lastUndefined"));
        //position
        assertEquals(2, result.get("positionValid"));
        assertEquals(0, result.get("positionNotFound"));
        assertNull(result.get("positionOnUndefined"));
        assertNull(result.get("positionOfUndefined"));
        //lowercase, uppercase
        assertEquals("apple", result.get("lowerCase"));
        assertEquals("", result.get("lowerCaseEmpty"));
        assertNull(result.get("lowerCaseUndefined"));
        assertEquals("APPLE", result.get("upperCase"));
        assertEquals("", result.get("upperCaseEmpty"));
        assertNull(result.get("upperCaseUndefined"));
        //lower, upper
        assertEquals("apple", result.get("lower"));
        assertEquals("", result.get("lowerEmpty"));
        assertNull(result.get("lowerUndefined"));
        assertEquals("APPLE", result.get("upper"));
        assertEquals("", result.get("upperEmpty"));
        assertNull(result.get("upperUndefined"));
        //capitalize
        assertEquals("Apple", result.get("capitalize"));
        assertEquals("", result.get("capitalizeEmpty"));
        assertNull(result.get("capitalizeUndefined"));
        //matches
        assertTrue((Boolean) result.get("matches"));
        assertFalse((Boolean) result.get("matchesFalse"));
        assertNull(result.get("matchesWithUndefined"));
        assertNull(result.get("matchesOnUndefined"));
        //like
        assertTrue((Boolean) result.get("like"));
        assertFalse((Boolean) result.get("likeFalse"));
        assertNull(result.get("likeOnUndefined"));
        assertTrue((Boolean) result.get("ilike"));
        assertFalse((Boolean) result.get("ilikeFalse"));
        assertNull(result.get("ilikeOnUndefined"));
        //replace
        assertEquals("appendix", result.get("replace"));
        assertEquals("apple", result.get("replaceSubstringNotPresent"));
        assertNull(result.get("replaceOnUndefined"));
        assertNull(result.get("replaceDefinedWithUndefined"));
        assertNull(result.get("replaceUndefinedWithDefined"));
        assertNull(result.get("replaceUndefinedWithUndefined"));
        //trim
        assertEquals("apple", result.get("trim"));
        assertEquals("apple", result.get("trimWithoutWhitespace"));
        assertNull(result.get("trimUndefined"));
        assertEquals("", result.get("trimEmpty"));
        assertEquals("", result.get("trimWhitespace"));
        //ltrim
        assertEquals("apple   ", result.get("ltrim"));
        assertEquals("apple", result.get("ltrimWithoutWhitespace"));
        assertNull(result.get("ltrimUndefined"));
        assertEquals("", result.get("ltrimEmpty"));
        assertEquals("", result.get("ltrimWhitespace"));
        //rtrim
        assertEquals("    apple", result.get("rtrim"));
        assertEquals("apple", result.get("rtrimWithoutWhitespace"));
        assertNull(result.get("rtrimUndefined"));
        assertEquals("", result.get("rtrimEmpty"));
        assertEquals("", result.get("rtrimWhitespace"));
        //lpad
        assertEquals("     apple", result.get("lpad"));
        assertEquals("*****apple", result.get("lpad1"));
        assertEquals("ap", result.get("lpad2"));
        assertEquals("ap", result.get("lpad3"));
        assertEquals("     ", result.get("lpad4"));
        assertEquals("*****", result.get("lpad5"));
        assertNull(result.get("lpad6"));
        assertNull(result.get("lpad7"));
        //rpad
        assertEquals("apple     ", result.get("rpad"));
        assertEquals("apple*****", result.get("rpad1"));
        assertEquals("ap", result.get("rpad2"));
        assertEquals("ap", result.get("rpad3"));
        assertEquals("     ", result.get("rpad4"));
        assertEquals("*****", result.get("rpad5"));
        assertNull(result.get("rpad6"));
        assertNull(result.get("rpad7"));
    }

    public static void main(String[] args) {
        List<String> characters = List.of("a", "A", "b", "B");
        List<String> operators = List.of("<", ">", ">=", "<=", "==", "!=");

//        for (String left : characters) {
//            for (String operator : operators) {
//                for (String right : characters) {
//                    System.out.printf(".withProperty(\"Boolean\", \"%s_%s_%s\", \"'%s' %s '%s'\")\n", toName(left), operatorToName(operator), toName(right), left, operator, right);
//                }
//            }
//        }
        for (String left : characters) {
            for (String operator : operators) {
                for (String right : characters) {
                    System.out.printf("assert" + compare(left, operator, right) + "(result.getAs(Boolean.class, \"%s_%s_%s\"));\n", toName(left), operatorToName(operator), toName(right));
                }
            }
        }
    }

    static String toName(String c) {
        if (c.equals(c.toUpperCase())) { // is lower case
            return (c + c).toLowerCase();
        }
        return c;
    }

    static String operatorToName(String op) {
        switch (op) {
            case "<": return "lt";
            case ">": return "gt";
            case "<=": return "le";
            case ">=": return "ge";
            case "==": return "eq";
            case "!=": return "ne";
        }
        return null;
    }

    static String compare(String left, String op, String right) {
        int res = left.compareTo(right);
        switch (op) {
            case "<": return booleanToString(res < 0);
            case ">": return booleanToString(res > 0);
            case "<=": return booleanToString(res < 0 || res == 0);
            case ">=": return booleanToString(res > 0 || res == 0);
            case "==": return booleanToString(res == 0);
            case "!=": return booleanToString(res != 0);
        }
        return null;
    }

    static String booleanToString(Boolean b) {
        if (b == null) {
            return "null";
        }
        return b.toString().substring(0, 1).toUpperCase() + b.toString().substring(1);
    }

    @Test
    @EnabledIfSystemProperty(named = "dialect", matches = "postgresql")
    void testLowerAndUpperStringComparison(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                    .withProperty("Boolean", "a_lt_a", "'a' < 'a'")
                    .withProperty("Boolean", "a_lt_aa", "'a' < 'A'")
                    .withProperty("Boolean", "a_lt_b", "'a' < 'b'")
                    .withProperty("Boolean", "a_lt_bb", "'a' < 'B'")
                    .withProperty("Boolean", "a_gt_a", "'a' > 'a'")
                    .withProperty("Boolean", "a_gt_aa", "'a' > 'A'")
                    .withProperty("Boolean", "a_gt_b", "'a' > 'b'")
                    .withProperty("Boolean", "a_gt_bb", "'a' > 'B'")
                    .withProperty("Boolean", "a_ge_a", "'a' >= 'a'")
                    .withProperty("Boolean", "a_ge_aa", "'a' >= 'A'")
                    .withProperty("Boolean", "a_ge_b", "'a' >= 'b'")
                    .withProperty("Boolean", "a_ge_bb", "'a' >= 'B'")
                    .withProperty("Boolean", "a_le_a", "'a' <= 'a'")
                    .withProperty("Boolean", "a_le_aa", "'a' <= 'A'")
                    .withProperty("Boolean", "a_le_b", "'a' <= 'b'")
                    .withProperty("Boolean", "a_le_bb", "'a' <= 'B'")
                    .withProperty("Boolean", "a_eq_a", "'a' == 'a'")
                    .withProperty("Boolean", "a_eq_aa", "'a' == 'A'")
                    .withProperty("Boolean", "a_eq_b", "'a' == 'b'")
                    .withProperty("Boolean", "a_eq_bb", "'a' == 'B'")
                    .withProperty("Boolean", "a_ne_a", "'a' != 'a'")
                    .withProperty("Boolean", "a_ne_aa", "'a' != 'A'")
                    .withProperty("Boolean", "a_ne_b", "'a' != 'b'")
                    .withProperty("Boolean", "a_ne_bb", "'a' != 'B'")
                    .withProperty("Boolean", "aa_lt_a", "'A' < 'a'")
                    .withProperty("Boolean", "aa_lt_aa", "'A' < 'A'")
                    .withProperty("Boolean", "aa_lt_b", "'A' < 'b'")
                    .withProperty("Boolean", "aa_lt_bb", "'A' < 'B'")
                    .withProperty("Boolean", "aa_gt_a", "'A' > 'a'")
                    .withProperty("Boolean", "aa_gt_aa", "'A' > 'A'")
                    .withProperty("Boolean", "aa_gt_b", "'A' > 'b'")
                    .withProperty("Boolean", "aa_gt_bb", "'A' > 'B'")
                    .withProperty("Boolean", "aa_ge_a", "'A' >= 'a'")
                    .withProperty("Boolean", "aa_ge_aa", "'A' >= 'A'")
                    .withProperty("Boolean", "aa_ge_b", "'A' >= 'b'")
                    .withProperty("Boolean", "aa_ge_bb", "'A' >= 'B'")
                    .withProperty("Boolean", "aa_le_a", "'A' <= 'a'")
                    .withProperty("Boolean", "aa_le_aa", "'A' <= 'A'")
                    .withProperty("Boolean", "aa_le_b", "'A' <= 'b'")
                    .withProperty("Boolean", "aa_le_bb", "'A' <= 'B'")
                    .withProperty("Boolean", "aa_eq_a", "'A' == 'a'")
                    .withProperty("Boolean", "aa_eq_aa", "'A' == 'A'")
                    .withProperty("Boolean", "aa_eq_b", "'A' == 'b'")
                    .withProperty("Boolean", "aa_eq_bb", "'A' == 'B'")
                    .withProperty("Boolean", "aa_ne_a", "'A' != 'a'")
                    .withProperty("Boolean", "aa_ne_aa", "'A' != 'A'")
                    .withProperty("Boolean", "aa_ne_b", "'A' != 'b'")
                    .withProperty("Boolean", "aa_ne_bb", "'A' != 'B'")
                    .withProperty("Boolean", "b_lt_a", "'b' < 'a'")
                    .withProperty("Boolean", "b_lt_aa", "'b' < 'A'")
                    .withProperty("Boolean", "b_lt_b", "'b' < 'b'")
                    .withProperty("Boolean", "b_lt_bb", "'b' < 'B'")
                    .withProperty("Boolean", "b_gt_a", "'b' > 'a'")
                    .withProperty("Boolean", "b_gt_aa", "'b' > 'A'")
                    .withProperty("Boolean", "b_gt_b", "'b' > 'b'")
                    .withProperty("Boolean", "b_gt_bb", "'b' > 'B'")
                    .withProperty("Boolean", "b_ge_a", "'b' >= 'a'")
                    .withProperty("Boolean", "b_ge_aa", "'b' >= 'A'")
                    .withProperty("Boolean", "b_ge_b", "'b' >= 'b'")
                    .withProperty("Boolean", "b_ge_bb", "'b' >= 'B'")
                    .withProperty("Boolean", "b_le_a", "'b' <= 'a'")
                    .withProperty("Boolean", "b_le_aa", "'b' <= 'A'")
                    .withProperty("Boolean", "b_le_b", "'b' <= 'b'")
                    .withProperty("Boolean", "b_le_bb", "'b' <= 'B'")
                    .withProperty("Boolean", "b_eq_a", "'b' == 'a'")
                    .withProperty("Boolean", "b_eq_aa", "'b' == 'A'")
                    .withProperty("Boolean", "b_eq_b", "'b' == 'b'")
                    .withProperty("Boolean", "b_eq_bb", "'b' == 'B'")
                    .withProperty("Boolean", "b_ne_a", "'b' != 'a'")
                    .withProperty("Boolean", "b_ne_aa", "'b' != 'A'")
                    .withProperty("Boolean", "b_ne_b", "'b' != 'b'")
                    .withProperty("Boolean", "b_ne_bb", "'b' != 'B'")
                    .withProperty("Boolean", "bb_lt_a", "'B' < 'a'")
                    .withProperty("Boolean", "bb_lt_aa", "'B' < 'A'")
                    .withProperty("Boolean", "bb_lt_b", "'B' < 'b'")
                    .withProperty("Boolean", "bb_lt_bb", "'B' < 'B'")
                    .withProperty("Boolean", "bb_gt_a", "'B' > 'a'")
                    .withProperty("Boolean", "bb_gt_aa", "'B' > 'A'")
                    .withProperty("Boolean", "bb_gt_b", "'B' > 'b'")
                    .withProperty("Boolean", "bb_gt_bb", "'B' > 'B'")
                    .withProperty("Boolean", "bb_ge_a", "'B' >= 'a'")
                    .withProperty("Boolean", "bb_ge_aa", "'B' >= 'A'")
                    .withProperty("Boolean", "bb_ge_b", "'B' >= 'b'")
                    .withProperty("Boolean", "bb_ge_bb", "'B' >= 'B'")
                    .withProperty("Boolean", "bb_le_a", "'B' <= 'a'")
                    .withProperty("Boolean", "bb_le_aa", "'B' <= 'A'")
                    .withProperty("Boolean", "bb_le_b", "'B' <= 'b'")
                    .withProperty("Boolean", "bb_le_bb", "'B' <= 'B'")
                    .withProperty("Boolean", "bb_eq_a", "'B' == 'a'")
                    .withProperty("Boolean", "bb_eq_aa", "'B' == 'A'")
                    .withProperty("Boolean", "bb_eq_b", "'B' == 'b'")
                    .withProperty("Boolean", "bb_eq_bb", "'B' == 'B'")
                    .withProperty("Boolean", "bb_ne_a", "'B' != 'a'")
                    .withProperty("Boolean", "bb_ne_aa", "'B' != 'A'")
                    .withProperty("Boolean", "bb_ne_b", "'B' != 'b'")
                    .withProperty("Boolean", "bb_ne_bb", "'B' != 'B'")
        ;

        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(runtimeFixture.getAsmClassOpt(FQNAME).orElseThrow(), empty(), DAO.QueryCustomizer.<UUID>builder().build());

        assertFalse(result.getAs(Boolean.class, "a_lt_a"));
        assertTrue(result.getAs(Boolean.class, "a_lt_aa"));
        assertTrue(result.getAs(Boolean.class, "a_lt_b"));
        assertTrue(result.getAs(Boolean.class, "a_lt_bb"));
        assertFalse(result.getAs(Boolean.class, "a_gt_a"));
        assertTrue(result.getAs(Boolean.class, "a_gt_aa"));
        assertFalse(result.getAs(Boolean.class, "a_gt_b"));
        assertTrue(result.getAs(Boolean.class, "a_gt_bb"));
        assertTrue(result.getAs(Boolean.class, "a_ge_a"));
        assertTrue(result.getAs(Boolean.class, "a_ge_aa"));
        assertFalse(result.getAs(Boolean.class, "a_ge_b"));
        assertTrue(result.getAs(Boolean.class, "a_ge_bb"));
        assertTrue(result.getAs(Boolean.class, "a_le_a"));
        assertFalse(result.getAs(Boolean.class, "a_le_aa"));
        assertTrue(result.getAs(Boolean.class, "a_le_b"));
        assertFalse(result.getAs(Boolean.class, "a_le_bb"));
        assertTrue(result.getAs(Boolean.class, "a_eq_a"));
        assertFalse(result.getAs(Boolean.class, "a_eq_aa"));
        assertFalse(result.getAs(Boolean.class, "a_eq_b"));
        assertFalse(result.getAs(Boolean.class, "a_eq_bb"));
        assertFalse(result.getAs(Boolean.class, "a_ne_a"));
        assertTrue(result.getAs(Boolean.class, "a_ne_aa"));
        assertTrue(result.getAs(Boolean.class, "a_ne_b"));
        assertTrue(result.getAs(Boolean.class, "a_ne_bb"));
        assertTrue(result.getAs(Boolean.class, "aa_lt_a"));
        assertFalse(result.getAs(Boolean.class, "aa_lt_aa"));
        assertTrue(result.getAs(Boolean.class, "aa_lt_b"));
        assertTrue(result.getAs(Boolean.class, "aa_lt_bb"));
        assertFalse(result.getAs(Boolean.class, "aa_gt_a"));
        assertFalse(result.getAs(Boolean.class, "aa_gt_aa"));
        assertFalse(result.getAs(Boolean.class, "aa_gt_b"));
        assertFalse(result.getAs(Boolean.class, "aa_gt_bb"));
        assertFalse(result.getAs(Boolean.class, "aa_ge_a"));
        assertTrue(result.getAs(Boolean.class, "aa_ge_aa"));
        assertFalse(result.getAs(Boolean.class, "aa_ge_b"));
        assertFalse(result.getAs(Boolean.class, "aa_ge_bb"));
        assertTrue(result.getAs(Boolean.class, "aa_le_a"));
        assertTrue(result.getAs(Boolean.class, "aa_le_aa"));
        assertTrue(result.getAs(Boolean.class, "aa_le_b"));
        assertTrue(result.getAs(Boolean.class, "aa_le_bb"));
        assertFalse(result.getAs(Boolean.class, "aa_eq_a"));
        assertTrue(result.getAs(Boolean.class, "aa_eq_aa"));
        assertFalse(result.getAs(Boolean.class, "aa_eq_b"));
        assertFalse(result.getAs(Boolean.class, "aa_eq_bb"));
        assertTrue(result.getAs(Boolean.class, "aa_ne_a"));
        assertFalse(result.getAs(Boolean.class, "aa_ne_aa"));
        assertTrue(result.getAs(Boolean.class, "aa_ne_b"));
        assertTrue(result.getAs(Boolean.class, "aa_ne_bb"));
        assertFalse(result.getAs(Boolean.class, "b_lt_a"));
        assertFalse(result.getAs(Boolean.class, "b_lt_aa"));
        assertFalse(result.getAs(Boolean.class, "b_lt_b"));
        assertFalse(result.getAs(Boolean.class, "b_lt_bb"));
        assertTrue(result.getAs(Boolean.class, "b_gt_a"));
        assertTrue(result.getAs(Boolean.class, "b_gt_aa"));
        assertFalse(result.getAs(Boolean.class, "b_gt_b"));
        assertTrue(result.getAs(Boolean.class, "b_gt_bb"));
        assertTrue(result.getAs(Boolean.class, "b_ge_a"));
        assertTrue(result.getAs(Boolean.class, "b_ge_aa"));
        assertTrue(result.getAs(Boolean.class, "b_ge_b"));
        assertTrue(result.getAs(Boolean.class, "b_ge_bb"));
        assertFalse(result.getAs(Boolean.class, "b_le_a"));
        assertFalse(result.getAs(Boolean.class, "b_le_aa"));
        assertTrue(result.getAs(Boolean.class, "b_le_b"));
        assertFalse(result.getAs(Boolean.class, "b_le_bb"));
        assertFalse(result.getAs(Boolean.class, "b_eq_a"));
        assertFalse(result.getAs(Boolean.class, "b_eq_aa"));
        assertTrue(result.getAs(Boolean.class, "b_eq_b"));
        assertFalse(result.getAs(Boolean.class, "b_eq_bb"));
        assertTrue(result.getAs(Boolean.class, "b_ne_a"));
        assertTrue(result.getAs(Boolean.class, "b_ne_aa"));
        assertFalse(result.getAs(Boolean.class, "b_ne_b"));
        assertTrue(result.getAs(Boolean.class, "b_ne_bb"));
        assertTrue(result.getAs(Boolean.class, "bb_lt_a"));
        assertFalse(result.getAs(Boolean.class, "bb_lt_aa"));
        assertTrue(result.getAs(Boolean.class, "bb_lt_b"));
        assertFalse(result.getAs(Boolean.class, "bb_lt_bb"));
        assertFalse(result.getAs(Boolean.class, "bb_gt_a"));
        assertTrue(result.getAs(Boolean.class, "bb_gt_aa"));
        assertFalse(result.getAs(Boolean.class, "bb_gt_b"));
        assertFalse(result.getAs(Boolean.class, "bb_gt_bb"));
        assertFalse(result.getAs(Boolean.class, "bb_ge_a"));
        assertTrue(result.getAs(Boolean.class, "bb_ge_aa"));
        assertFalse(result.getAs(Boolean.class, "bb_ge_b"));
        assertTrue(result.getAs(Boolean.class, "bb_ge_bb"));
        assertTrue(result.getAs(Boolean.class, "bb_le_a"));
        assertFalse(result.getAs(Boolean.class, "bb_le_aa"));
        assertTrue(result.getAs(Boolean.class, "bb_le_b"));
        assertTrue(result.getAs(Boolean.class, "bb_le_bb"));
        assertFalse(result.getAs(Boolean.class, "bb_eq_a"));
        assertFalse(result.getAs(Boolean.class, "bb_eq_aa"));
        assertFalse(result.getAs(Boolean.class, "bb_eq_b"));
        assertTrue(result.getAs(Boolean.class, "bb_eq_bb"));
        assertTrue(result.getAs(Boolean.class, "bb_ne_a"));
        assertTrue(result.getAs(Boolean.class, "bb_ne_aa"));
        assertTrue(result.getAs(Boolean.class, "bb_ne_b"));
        assertFalse(result.getAs(Boolean.class, "bb_ne_bb"));
    }

    @Test
    void testStringLikeOperations(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = TypeBuilders.newStringTypeBuilder().withName("String").withMaxLength(255).build();
        BooleanType booleanType = TypeBuilders.newBooleanTypeBuilder().withName("Boolean").build();

        EntityType helper = newEntityTypeBuilder()
                .withName("Helper")
                .withAttributes(newDataMemberBuilder()
                                        .withName("name")
                                        .withRequired(true)
                                        .withMemberType(STORED)
                                        .withDataType(stringType)
                                        .build())
                .build();
        helper.setMappedEntity(helper);

        EntityType tester = newEntityTypeBuilder()
                .withName("Tester")
                .withAttributes(
                        newDataMemberBuilder()
                                .withName("name")
                                .withRequired(true)
                                .withMemberType(STORED)
                                .withDataType(stringType)
                                .build(),
                        newDataMemberBuilder()
                                .withName("like")
                                .withMemberType(DERIVED)
                                .withDataType(booleanType).withGetterExpression("Helper!any().name!like('%pl_')")
                                .build()
                )
                .build();
        tester.setMappedEntity(tester);

        tester.getRelations().add(newOneWayRelationMemberBuilder()
                                          .withName("helperAny")
                                          .withTarget(helper)
                                          .withMemberType(DERIVED)
                                          .withLower(0).withUpper(1)
                                          .withGetterExpression("Helper!any()")
                                          .withRelationKind(RelationKind.AGGREGATION)
                                          .build());

        hu.blackbelt.judo.meta.esm.namespace.Model model =
                ModelBuilder.create()
                            .withName(MODEL_NAME)
                            .withElements(helper, tester, stringType, booleanType)
                            .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass helperEClass = runtimeFixture.getAsmClass(DTO_PACKAGE + ".Helper");
        EClass testerEClass = runtimeFixture.getAsmClass(DTO_PACKAGE + ".Tester");
        EReference likeeEReference = testerEClass.getEReferences().stream().filter(r -> r.getName().equals("helperAny")).findAny().orElseThrow();

        UUID helperId = dao.create(helperEClass, Payload.map(
                "name", "apple"
        ), DAO.QueryCustomizer.<UUID>builder().build()).getAs(idType, idName);

        Payload testerInstance = dao.create(testerEClass, Payload.map(
                "name", "t"
        ), DAO.QueryCustomizer.<UUID>builder().build());
        UUID testerID = testerInstance.getAs(idType, idName);

        List<Payload> navigationResultAt = dao.getNavigationResultAt(testerID, likeeEReference);
        assertEquals(1, navigationResultAt.size());
        assertEquals(helperId, navigationResultAt.get(0).getAs(idType, idName));

        assertTrue(testerInstance.getAs(Boolean.class, "like"));
    }

    @Test
    void testAsString(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("Gps", "location")
                .withProperty("String", "integerAsString", "123!asString()")
                .withProperty("String", "decimalAsString", "3.1415!asString()")
                .withProperty("String", "stringAsString", "'apple'!asString()")
                .withProperty("String", "dateAsString", "`2021-02-26`!asString()")
                .withProperty("String", "timeAsString", "`23:15:59`!asString()")
                .withProperty("String", "timestampAsString", "`2019-01-02T03:04:05.678+06:00`!asString()")
                .withProperty("String", "timestampAsString1", "`2019-01-02T03:04:05.678-06:00`!asString()")
                .withProperty("String", "timestampAsString2", "`2019-01-02T03:04:05+06:00`!asString()")
                .withProperty("String", "timestampAsString3", "`2019-01-02T03:04:05-06:00`!asString()")
                .withProperty("String", "timestampAsString4", "`2019-01-02T03:04:05-06:50`!asString()")
                .withProperty("String", "timestampAsString5", "`2019-01-02T03:04:05-06:05`!asString()")
                .withProperty("String", "timestampAsString6", "`2019-01-02T03:04:05+00:05`!asString()")
                .withProperty("String", "timestampAsString7", "`2019-01-02T03:04:05-00:05`!asString()")
                .withProperty("String", "timestampAsString8", "`2019-01-02T03:04:05Z`!asString()")
                .withProperty("String", "timestampAsString9", "`2019-01-02T03:04:05`!asString()")
                .withProperty("String", "timestampAsString10", "`2019-01-02T03:04:05.678`!asString()")
                .withProperty("String", "booleanAsString", "true!asString()")
                .withProperty("String", "enumAsString", "demo::types::Countries#RO!asString()")
                .withProperty("String", "customAsString", "self.location!asString()")
                .withProperty("String", "measuredAsString", "20 [m]!asString()")
                .withProperty("String", "measured2AsString", "6.28318530718 [m]!asString()")
        ;
        Model model = modelBuilder.build();
        useModel(model)
                .withElements(newMeasureBuilder()
                        .withName("Length")
                        .withUnits(newUnitBuilder()
                                .withName("metre")
                                .withSymbol("m")
                                .withRateDividend(1.0)
                                .withRateDivisor(1.0)
                                .build())
                        .build())
                .build();
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.empty(),
                null
        );
        assertEquals("123", result.get("integerAsString"));
        assertEquals("3.1415", result.get("decimalAsString"));
        assertEquals("apple", result.get("stringAsString"));
        assertEquals("2021-02-26", result.get("dateAsString"));
        assertEquals("23:15:59", result.get("timeAsString"));
        assertEquals("2019-01-01T21:04:05.678", result.get("timestampAsString"));
        assertEquals("2019-01-02T09:04:05.678", result.get("timestampAsString1"));
        assertEquals("2019-01-01T21:04:05", result.get("timestampAsString2"));
        assertEquals("2019-01-02T09:04:05", result.get("timestampAsString3"));
        assertEquals("2019-01-02T09:54:05", result.get("timestampAsString4"));
        assertEquals("2019-01-02T09:09:05", result.get("timestampAsString5"));
        assertEquals("2019-01-02T02:59:05", result.get("timestampAsString6"));
        assertEquals("2019-01-02T03:09:05", result.get("timestampAsString7"));
        assertEquals("2019-01-02T03:04:05", result.get("timestampAsString8"));
        assertEquals("2019-01-02T03:04:05", result.get("timestampAsString9"));
        assertEquals("2019-01-02T03:04:05.678", result.get("timestampAsString10"));
        assertEquals("true", result.getAs(String.class, "booleanAsString").toLowerCase());
        assertEquals("RO", result.get("enumAsString"));
        //assertEquals("123,456", result.get("customAsString"));
        assertEquals("20", new BigDecimal((String) result.get("measuredAsString")).stripTrailingZeros().toPlainString());
        assertEquals("6.28318530718", new BigDecimal((String) result.get("measured2AsString")).stripTrailingZeros().toPlainString());
    }

    @Test
    void testMetricMass(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("MassStoredInKilograms", "kilograms")
                .withAttribute("MassStoredInGrams", "grams")
                .withProperty("Double", "differentUnitsRatio", "30[kg]/500[g]")
                .withProperty("Boolean", "massLessThan", "self.grams < self.kilograms")
                .withProperty("Boolean", "massEquals", "self.kilograms * 30 == self.grams")
                .withProperty("Boolean", "massEquals2", "self.kilograms == self.grams / 30 * 1000")
                .withProperty("Boolean", "massEqualsLiteral", "self.kilograms * 30 == 30000[g]");

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "kilograms", "1", //[demo::measures::Mass#kg]
                        "grams", "30" //[demo::measures::Mass#g]
                ),
                null
        );

        assertFalse(result.getAs(Boolean.class, "massEquals"));
        assertTrue(result.getAs(Boolean.class, "massEquals2"));
        assertTrue(result.getAs(Boolean.class, "massLessThan"));
        assertTrue(result.getAs(Boolean.class, "massEqualsLiteral"));
        assertThat(result.getAs(Double.class, "differentUnitsRatio"), is(60.0));
    }

    @Test
    public void testPrecedence(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("Double", "value3")
                .withAttribute("Double", "value7")
                .withAttribute("String", "string")
                .withAttribute("String", "apple")
                .withProperty("Double", "normalPrecedent", "self.value3 + self.value7 * self.value3")
                .withProperty("Double", "withParentheses", "(self.value3 + self.value7) * self.value3")
                .withProperty("String", "concatTrim", "(self.apple + (' ' + self.string))!trim()")
                .withProperty("Boolean", "impliesOrXorAnd", "true implies false or false xor true and true")
        ;

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "value3", 3,
                        "value7", 7,
                        "string", "string",
                        "apple", "apple"
                ),
                null
        );

        assertEquals(24.0, result.get("normalPrecedent"));
        assertEquals(30.0, result.get("withParentheses"));
        assertEquals("apple string", result.get("concatTrim"));
        assertTrue((Boolean) result.get("impliesOrXorAnd"));
    }

    @Test
    void testNumericOperations(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("Integer", "one")
                .withAttribute("Integer", "ten")
                .withAttribute("Integer", "undefined")
                .withAttribute("Double", "tenPointOne")
                .withAttribute("Double", "doubleUndefined")
                //homogeneous relations
                .withProperty("Boolean", "lesserThan", "self.one < self.ten")
                .withProperty("Boolean", "lesserThanUndefined", "self.one < self.undefined")
                .withProperty("Boolean", "lesserThanUndefinedFalse", "(self.one < self.undefined)!isDefined()")
                .withProperty("Boolean", "lesserThanUndefinedTrue", "(self.one < self.undefined)!isUndefined()")
                .withProperty("Boolean", "greaterThanFalse", "0 > self.one")
                .withProperty("Boolean", "greaterThanFalseTrue", "(0 > self.one)!isDefined()")
                .withProperty("Boolean", "greaterThanFalseFalse", "(0 > self.one)!isUndefined()")
                .withProperty("Boolean", "greaterThanUndefined", "0 > self.undefined")
                .withProperty("Boolean", "numericEquals", "1.0 == self.one")
                .withProperty("Boolean", "numericEqualsUndefined", "self.one == self.undefined")
                .withProperty("Boolean", "numericUndefinedEqualsUndefined", "self.undefined == self.undefined")
                .withProperty("Boolean", "numericUndefinedNotEqualsUndefined", "self.undefined != self.undefined")
                .withProperty("Boolean", "numericNotEquals", "0.9999 != self.one")
                .withProperty("Boolean", "numericNotEqualsUndefined", "self.one != self.undefined")
                .withProperty("Boolean", "lesserOrEqualsFalse", "9 <= 8")
                .withProperty("Boolean", "lesserOrEquals", "self.ten <= self.ten")
                .withProperty("Boolean", "lesserOrEqualsUndefined", "self.undefined <= self.undefined")
                .withProperty("Boolean", "greaterOrEqualsUndefined", "self.undefined >= self.undefined")
                .withProperty("Boolean", "greaterOrEqualsFalse", "self.one >= self.ten")
                //arithmetic
                .withProperty("Integer", "addition", "self.one + 2")
                .withProperty("Integer", "additionUndefined", "self.one + self.undefined")
                .withProperty("Boolean", "additionUndefinedFalse", "(self.one + self.undefined)!isDefined()")
                .withProperty("Boolean", "additionUndefinedTrue", "(self.one + self.undefined)!isUndefined()")
                .withProperty("Integer", "subtraction", "2 - 3")
                .withProperty("Boolean", "subtractionTrue", "(2 - 3)!isDefined()")
                .withProperty("Boolean", "subtractionFalse", "(2 - 3)!isUndefined()")
                .withProperty("Integer", "subtractionUndefined", "self.undefined - 3")
                .withProperty("Double", "multiplication", "2 * 2 * 3.14")
                .withProperty("Double", "multiplicationUndefined", "self.undefined * 2 * 3.14")
                .withProperty("Double", "division", "9.0 / 2")
                .withProperty("Double", "divisionScale4", "1.0000 / 3")
                .withProperty("Double", "divisionOfUndefined", "self.doubleUndefined / 2")
                .withProperty("Double", "divisionByUndefined", "9.0 / self.undefined")
                .withProperty("Integer", "div", "9 div 2")
                .withProperty("Integer", "divOfUndefined", "self.undefined div 2")
                .withProperty("Integer", "divByUndefined", "9 div self.undefined")
                .withProperty("Integer", "mod", "9 mod 2")
                .withProperty("Integer", "modOfUndefined", "self.undefined mod self.one")
                .withProperty("Integer", "modByUndefined", "self.ten mod self.undefined")
                .withProperty("Integer", "opposite", "self.ten + -self.ten")
                .withProperty("Integer", "oppositeOfZero", "0 + -0")
                .withProperty("Integer", "oppositeOfUndefined", "-self.undefined")
                .withProperty("Integer", "oneModOne", "1 mod 1")
                .withProperty("Double", "oneModOnePointNine", "1 mod 1.9")
                .withProperty("Double", "onePointNineModOnePointNine", "1.9 mod 1.9")
                .withProperty("Double", "onePointNineModOne", "1.9 mod 1")
                .withProperty("Integer", "oneDivOne", "1 div 1")
                .withProperty("Double", "oneDivOnePointNine", "1 div 1.9")
                .withProperty("Double", "onePointNineDivOnePointNine", "1.9 div 1.9")
                .withProperty("Double", "onePointNineDivOne", "1.9 div 1")
                //ROUND
                .withProperty("Integer", "roundZero", "0.0!round()")
                .withProperty("Integer", "round1", "1.23!round()")
                .withProperty("Integer", "round2", "7.89!round()")
                .withProperty("Integer", "round3", "2.50!round()")
                .withProperty("Integer", "round4", "-2.5!round()")
                .withProperty("Integer", "round5", "-1.23!round()")
                .withProperty("Integer", "round6", "-7.83!round()")
                .withProperty("Integer", "round7", "5!round()")
                .withProperty("Boolean", "round7True", "(5!round())!isDefined()")
                .withProperty("Boolean", "round7False", "(5!round())!isUndefined()")
                .withProperty("Integer", "round8", "(-5)!round()")
                .withProperty("Integer", "round9", "self.tenPointOne!round()")
                .withProperty("Boolean", "round9True", "(self.tenPointOne!round())!isDefined()")
                .withProperty("Boolean", "round9False", "(self.tenPointOne!round())!isUndefined()")
                .withProperty("Integer", "roundUndefined", "self.doubleUndefined!round()")
                .withProperty("Boolean", "roundUndefinedFalse", "(self.doubleUndefined!round())!isDefined()")
                .withProperty("Boolean", "roundUndefinedTrue", "(self.doubleUndefined!round())!isUndefined()")
                //ROUND with scale
                .withProperty("Double", "roundZeroScaled", "0.0!round(1)")
                .withProperty("Double", "round1Scaled", "1.23!round(1)")
                .withProperty("Double", "round2Scaled", "7.89!round(1)")
                .withProperty("Double", "round3Scaled", "2.50!round(1)")
                .withProperty("Double", "round4Scaled", "-2.5!round(1)")
                .withProperty("Double", "round5Scaled", "-1.23!round(1)")
                .withProperty("Double", "round6Scaled", "-7.83!round(1)")
                .withProperty("Double", "round7Scaled", "5!round(1)")
                .withProperty("Double", "round8Scaled", "(-5)!round(1)")
                .withProperty("Double", "roundUndefinedScaled", "self.doubleUndefined!round(1)")
                .withProperty("Double", "round9Scaled", "self.tenPointOne!round(1)")
                //CEIL
                .withProperty("Integer", "ceilZero", "0.0!ceil()")
                .withProperty("Integer", "ceil1", "1.23!ceil()")
                .withProperty("Integer", "ceil2", "7.89!ceil()")
                .withProperty("Integer", "ceil3", "2.50!ceil()")
                .withProperty("Integer", "ceil4", "(-2.5)!ceil()")
                .withProperty("Integer", "ceil5", "(-1.23)!ceil()")
                .withProperty("Integer", "ceil6", "(-7.83)!ceil()")
                .withProperty("Integer", "ceilDefined", "self.doubleUndefined!ceil()")
                //FLOOR
                .withProperty("Integer", "floorZero", "0.0!floor()")
                .withProperty("Integer", "floor1", "1.23!floor()")
                .withProperty("Integer", "floor2", "7.89!floor()")
                .withProperty("Integer", "floor3", "2.50!floor()")
                .withProperty("Integer", "floor4", "(-2.5)!floor()")
                .withProperty("Integer", "floor5", "(-1.23)!floor()")
                .withProperty("Integer", "floor6", "(-7.83)!floor()")
                .withProperty("Integer", "floorDefined", "self.doubleUndefined!floor()")
                //ABS
                .withProperty("Double", "abs", "2.50!abs()")
                .withProperty("Double", "abs1", "(-2.5)!abs()")
                .withProperty("Double", "absDefined", "self.doubleUndefined!abs()")
        ;

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        Payload result = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "one", "1",
                        "ten", "10",
                        "tenPointOne", "10.1"
                ),
                null
        );

        assertTrue((Boolean) result.get("lesserThan"));
        assertNull(result.get("lesserThanUndefined"));
        assertFalse((Boolean) result.get("lesserThanUndefinedFalse"));
        assertTrue((Boolean) result.get("lesserThanUndefinedTrue"));
        assertFalse((Boolean) result.get("greaterThanFalse"));
        assertTrue((Boolean) result.get("greaterThanFalseTrue"));
        assertFalse((Boolean) result.get("greaterThanFalseFalse"));
        assertNull(result.get("greaterThanUndefined"));
        assertTrue((Boolean) result.get("numericEquals"));
        assertNull(result.get("numericEqualsUndefined"));
        assertTrue((Boolean) result.get("numericNotEquals"));
        assertNull(result.get("numericNotEqualsUndefined"));
        assertNull(result.get("numericUndefinedEqualsUndefined"));
        assertNull(result.get("numericUndefinedNotEqualsUndefined"));
        assertFalse((Boolean) result.get("lesserOrEqualsFalse"));
        assertTrue((Boolean) result.get("lesserOrEquals"));
        assertNull(result.get("lesserOrEqualsUndefined"));
        assertFalse((Boolean) result.get("greaterOrEqualsFalse"));
        assertNull(result.get("greaterOrEqualsUndefined"));

        assertEquals(3, result.get("addition"));
        assertNull(result.get("additionUndefined"));
        assertTrue((Boolean) result.get("additionUndefinedTrue"));
        assertFalse((Boolean) result.get("additionUndefinedFalse"));
        assertEquals(-1, result.get("subtraction"));
        assertTrue((Boolean) result.get("subtractionTrue"));
        assertFalse((Boolean) result.get("subtractionFalse"));
        assertNull(result.get("subtractionUndefined"));
        assertEquals(12.56, result.get("multiplication"));
        assertNull(result.get("multiplicationUndefined"));
        assertEquals(4.5, result.get("division"));
        assertEquals(0.3333, result.get("divisionScale4"));
        assertNull(result.get("divisionByUndefined"));
        assertNull(result.get("divisionOfUndefined"));
        assertEquals(4, result.get("div"));
        assertNull(result.get("divOfUndefined"));
        assertNull(result.get("divByUndefined"));
        assertEquals(1, result.get("mod"));
        assertNull(result.get("modOfUndefined"));
        assertNull(result.get("modByUndefined"));
        assertEquals(0, result.get("opposite"));
        assertEquals(0, result.get("oppositeOfZero"));
        assertNull(result.get("oppositeOfUndefined"));

        assertEquals(0, result.get("oneModOne"));
        assertEquals(1.0, result.get("oneModOnePointNine"));
        assertEquals(0.0, result.get("onePointNineModOnePointNine"));
        assertEquals(0.9, result.get("onePointNineModOne"));
        assertEquals(1, result.get("oneDivOne"));
        assertTrue(0.526 <= (double) result.get("oneDivOnePointNine"));
        assertTrue((double) result.get("oneDivOnePointNine") < 0.527);
        assertEquals(1.0, result.get("onePointNineDivOnePointNine"));
        assertEquals(1.9, result.get("onePointNineDivOne"));

        assertEquals(0, result.get("roundZero"));
        assertEquals(1, result.get("round1"));
        assertEquals(8, result.get("round2"));
        assertEquals(3, result.get("round3"));
        assertEquals(-3, result.get("round4"));
        assertEquals(-1, result.get("round5"));
        assertEquals(-8, result.get("round6"));
        assertEquals(5, result.get("round7"));
        assertTrue((Boolean) result.get("round7True"));
        assertFalse((Boolean) result.get("round7False"));
        assertEquals(-5, result.get("round8"));
        assertEquals(10, result.get("round9"));
        assertTrue((Boolean) result.get("round9True"));
        assertFalse((Boolean) result.get("round9False"));
        assertNull(result.get("roundUndefined"));
        assertTrue((Boolean) result.get("roundUndefinedTrue"));
        assertFalse((Boolean) result.get("roundUndefinedFalse"));

        assertEquals(0.0, result.get("roundZeroScaled"));
        assertEquals(1.2, result.get("round1Scaled"));
        assertEquals(7.9, result.get("round2Scaled"));
        assertEquals(2.5, result.get("round3Scaled"));
        assertEquals(-2.5, result.get("round4Scaled"));
        assertEquals(-1.2, result.get("round5Scaled"));
        assertEquals(-7.8, result.get("round6Scaled"));
        assertEquals(5.0, result.get("round7Scaled"));
        assertEquals(-5.0, result.get("round8Scaled"));
        assertEquals(10.1, result.get("round9Scaled"));
        assertNull(result.get("roundUndefinedScaled"));

        assertEquals(0, result.get("ceilZero"));
        assertEquals(2, result.get("ceil1"));
        assertEquals(8, result.get("ceil2"));
        assertEquals(3, result.get("ceil3"));
        assertEquals(-2, result.get("ceil4"));
        assertEquals(-1, result.get("ceil5"));
        assertEquals(-7, result.get("ceil6"));
        assertNull(result.get("ceilUndefined"));

        assertEquals(0, result.get("floorZero"));
        assertEquals(1, result.get("floor1"));
        assertEquals(7, result.get("floor2"));
        assertEquals(2, result.get("floor3"));
        assertEquals(-3, result.get("floor4"));
        assertEquals(-2, result.get("floor5"));
        assertEquals(-8, result.get("floor6"));
        assertNull(result.get("floorUndefined"));

        assertEquals(2.5, result.get("abs"));
        assertEquals(2.5, result.get("abs1"));
        assertNull(result.get("absUndefined"));
    }


    @Test
    void testNumericImplicitConversions(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        NumericType integer = newNumericTypeBuilder().withName("Integer").withPrecision(16).withScale(0).build();
        NumericType decimal = newNumericTypeBuilder().withName("Decimal").withPrecision(16).withScale(3).build();

        EntityType tester = newEntityTypeBuilder()
                .withName("Tester")
                .withAttributes(
                        createDerivedAttribute("int35p2", integer, "35 / 2"),
                        createDerivedAttribute("dec35p2", decimal, "35 / 2"),
                        createDerivedAttribute("int35div2", integer, "35 div 2"),
                        createDerivedAttribute("dec35div2", decimal, "35 div 2"),
                        createDerivedAttribute("int35_0p2", integer, "35.0 / 2"),
                        createDerivedAttribute("dec35_0p2", decimal, "35.0 / 2"),
                        createDerivedAttribute("int35_0div2", integer, "35.0 div 2"),
                        createDerivedAttribute("dec35_0div2", decimal, "35.0 div 2")
                )
                .build();
        tester.setMappedEntity(tester);

        hu.blackbelt.judo.meta.esm.namespace.Model model =
                NamespaceBuilders.newModelBuilder()
                                 .withName("M")
                                 .withElements(integer, decimal, tester)
                                 .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO<UUID> dao = runtimeFixture.getDao();

        EClass testEClass = runtimeFixture.getAsmClassOpt("M._default_transferobjecttypes.Tester").orElseThrow();

        Payload result = dao.create(testEClass, Payload.empty(), DAO.QueryCustomizer.<UUID>builder().build());

        assertEquals(17, result.getAs(Long.class, "int35p2"));
        assertEquals(new BigDecimal("17.5"), result.getAs(BigDecimal.class, "dec35p2").stripTrailingZeros());
        assertEquals(17, result.getAs(Long.class, "int35div2"));
        assertEquals(new BigDecimal("17"), result.getAs(BigDecimal.class, "dec35div2").stripTrailingZeros());
        assertEquals(17, result.getAs(Long.class, "int35_0p2"));
        assertEquals(new BigDecimal("17.5"), result.getAs(BigDecimal.class, "dec35_0p2").stripTrailingZeros());
        assertEquals(17, result.getAs(Long.class, "int35_0div2"));
        assertEquals(new BigDecimal("17.5"), result.getAs(BigDecimal.class, "dec35_0div2").stripTrailingZeros());
    }

    @Test
    void testSetNullValueRemovedFromPayload(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("String", "name")
                .withAttribute("String", "description")
        ;
        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        Payload savedEntity = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "name", "apple",
                        "description", "10"
                ),
                null
        );
        final UUID id = savedEntity.getAs(new UUIDIdentifierProvider().getType(), new UUIDIdentifierProvider().getName());
        savedEntity.put("description", null);

        runtimeFixture.getDao().update(
                runtimeFixture.getAsmClass(FQNAME),
                savedEntity,
                null
        );

        Payload updateEntity = runtimeFixture.getDao().getByIdentifier(runtimeFixture.getAsmClass(FQNAME), id).orElseThrow();

        assertNull(updateEntity.getAs(String.class, "description"));
    }

    @Test
    void testSetNullValueDirectly(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity(ENTITY_NAME)
                .withAttribute("String", "name")
                .withAttribute("String", "description")
        ;
        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        Payload savedEntity = runtimeFixture.getDao().create(
                runtimeFixture.getAsmClass(FQNAME),
                Payload.map(
                        "name", "apple",
                        "description", "10"
                ),
                null
        );
        final UUID id = savedEntity.getAs(new UUIDIdentifierProvider().getType(), new UUIDIdentifierProvider().getName());
        savedEntity.put("description", null);

        runtimeFixture.getDao().update(
                runtimeFixture.getAsmClass(FQNAME),
                savedEntity,
                null
        );

        Payload updateEntity = runtimeFixture.getDao().getByIdentifier(runtimeFixture.getAsmClass(FQNAME), id).orElseThrow();

        assertNull(updateEntity.getAs(String.class, "description"));
    }

    @Test
    public void testEnumAsString(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        EnumerationType enumerationType =
                EnumerationTypeBuilder.create()
                                      .withName("TestEnum")
                                      .withMembers(EnumerationMemberBuilder.create()
                                                                           .withName("Atomic")
                                                                           .withOrdinal(0)
                                                                           .build(),
                                                   EnumerationMemberBuilder.create()
                                                                           .withName("Bombastic")
                                                                           .withOrdinal(1)
                                                                           .build())
                                      .build();
        StringType stringType = StringTypeBuilder.create().withName("String").withMaxLength(255).build();

        TransferObjectType tester =
                TransferObjectTypeBuilder.create()
                                         .withName("Tester")
                                         .withAttributes(DataMemberBuilder.create()
                                                                          .withName("enumAsString")
                                                                          .withDataType(stringType)
                                                                          .withMemberType(MemberType.DERIVED)
                                                                          .withGetterExpression("M::TestEnum#Atomic!asString()")
                                                                          .build(),
                                                         DataMemberBuilder.create()
                                                                          .withName("enumAsString1")
                                                                          .withDataType(stringType)
                                                                          .withMemberType(MemberType.DERIVED)
                                                                          .withGetterExpression("M::TestEnum#Bombastic!asString()")
                                                                          .build())
                                         .build();

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create()
                                                                   .withName("M")
                                                                   .withElements(tester, stringType, enumerationType)
                                                                   .build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass testerEClass = runtimeFixture.getAsmUtils().getClassByFQName("M.Tester").orElseThrow();
        String enumAsString = runtimeFixture.getDao().getStaticFeatures(testerEClass).getAs(String.class, "enumAsString");
        assertEquals("Atomic", enumAsString);
        String enumAsString1 = runtimeFixture.getDao().getStaticFeatures(testerEClass).getAs(String.class, "enumAsString1");
        assertEquals("Bombastic", enumAsString1);

    }

    @Test
    public void testTimestampAsString(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        TimestampType timestamp = TimestampTypeBuilder.create().withName("Timestamp").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.TimeType time = TimeTypeBuilder.create().withName("Time").withBaseUnit(MILLISECOND).build();
        hu.blackbelt.judo.meta.esm.type.DateType date = DateTypeBuilder.create().withName("Date").build();
        StringType string = StringTypeBuilder.create().withName("String").withMaxLength(255).build();
        NumericType integer = NumericTypeBuilder.create().withName("Integer").withPrecision(10).withScale(0).build();

        EntityType testEntity =
                EntityTypeBuilder.create()
                                 .withName("Tester")
                                 .withAttributes(
                                         // stored
                                         createStoredAttribute("timestampUndefined", timestamp),
                                         createStoredAttribute("numberUndefined", integer),
                                         createStoredAttribute("timestampHM", timestamp),
                                         createStoredAttribute("timestampHMS", timestamp),
                                         createStoredAttribute("timestampHMSF", timestamp),

                                         // undefined
                                         createDerivedAttribute("timestampAsStringUndefined", string, "self.timestampUndefined!asString()"),
                                         createDerivedAttribute("timestampAsStringUndefined1", string, "Timestamp!of(self.numberUndefined, 9, 9, 9, 9, 9, 9)!asString()"),

                                         // self
                                         createDerivedAttribute("timestampSelfHMAsString", string, "self.timestampHM!asString()"),
                                         createDerivedAttribute("timestampSelfHMSAsString", string, "self.timestampHMS!asString()"),
                                         createDerivedAttribute("timestampSelfHMSFAsString", string, "self.timestampHMSF!asString()"),

                                         // constant
                                         createDerivedAttribute("timestampConstantHMAsString", string, "`2023-03-21T11:11`!asString()"),
                                         createDerivedAttribute("timestampConstantHMSAsString", string, "`2023-03-21T11:11:11`!asString()"),
                                         createDerivedAttribute("timestampConstantHMSFAsString", string, "`2023-03-21T11:11:11.111`!asString()"),

                                         // of
                                         createDerivedAttribute("timestampConstructorHMAsString", string, "Timestamp!of(2023, 3, 21, 11, 11)!asString()"),
                                         createDerivedAttribute("timestampConstructorHMAsString1", string, "Timestamp!of(`2023-03-21`, `11:11`)!asString()"),
                                         createDerivedAttribute("timestampConstructorHMSAsString", string, "Timestamp!of(2023, 3, 21, 11, 11, 11)!asString()"),
                                         createDerivedAttribute("timestampConstructorHMSAsString1", string, "Timestamp!of(`2023-03-21`, `11:11:11`)!asString()"),
                                         createDerivedAttribute("timestampConstructorHMSFAsString", string, "Timestamp!of(2023, 3, 21, 11, 11, 11, 111)!asString()"),
                                         createDerivedAttribute("timestampConstructorHMSFAsString1", string, "Timestamp!of(`2023-03-21`, `11:11:11.111`)!asString()")
                                 )
                                 .build();
        testEntity.setMappedEntity(testEntity);

        hu.blackbelt.judo.meta.esm.namespace.Model model = ModelBuilder.create().withName("M").withElements(time, date, timestamp, string, integer, testEntity).build();

        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        EClass testerEClass = runtimeFixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.Tester").orElseThrow();

        String localDateTimeHM = "2023-03-21T11:11";
        String localDateTimeHMS = "2023-03-21T11:11:11";
        String localDateTimeHMSF = "2023-03-21T11:11:11.111";
        Payload result = runtimeFixture.getDao().create(testerEClass, map(
                "timestampHM", localDateTimeHM,
                "timestampHMS", localDateTimeHMS,
                "timestampHMSF", localDateTimeHMSF
        ), DAO.QueryCustomizer.<UUID>builder().build());

        // undefined
        assertContainsAndNull(result, "timestampAsStringUndefined");
        assertContainsAndNull(result, "timestampAsStringUndefined1");

        // self
        assertEquals(localDateTimeHM, result.get("timestampSelfHMAsString"));
        assertEquals(localDateTimeHMS, result.get("timestampSelfHMSAsString"));
        assertEquals(localDateTimeHMSF, result.get("timestampSelfHMSFAsString"));

        // constant
        assertEquals(localDateTimeHM, result.get("timestampConstantHMAsString"));
        assertEquals(localDateTimeHMS, result.get("timestampConstantHMSAsString"));
        assertEquals(localDateTimeHMSF, result.get("timestampConstantHMSFAsString"));

        // of
        assertEquals(localDateTimeHM, result.get("timestampConstructorHMAsString"));
        assertEquals(localDateTimeHM, result.get("timestampConstructorHMAsString1"));

        assertEquals(localDateTimeHMS, result.get("timestampConstructorHMSAsString"));
        assertEquals(localDateTimeHMS, result.get("timestampConstructorHMSAsString1"));

        assertEquals(localDateTimeHMSF, result.get("timestampConstructorHMSFAsString"));
        assertEquals(localDateTimeHMSF, result.get("timestampConstructorHMSFAsString1"));
    }

    private static DataMember createStoredAttribute(String name, Primitive dataType) {
        return newDataMemberBuilder()
                .withName(name)
                .withDataType(dataType)
                .withMemberType(STORED)
                .build();
    }

    private static DataMember createDerivedAttribute(String name, Primitive type, String getterExpression) {
        return newDataMemberBuilder()
                .withName(name)
                .withDataType(type)
                .withMemberType(DERIVED)
                .withGetterExpression(getterExpression)
                .build();
    }

    private static void assertContainsAndNull(Payload payload, Object key) {
        assertTrue(payload.containsKey(key));
        assertNull(payload.get(key));
    }

}
