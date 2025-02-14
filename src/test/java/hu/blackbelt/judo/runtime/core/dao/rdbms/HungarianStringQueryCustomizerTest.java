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
import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import org.eclipse.emf.ecore.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.*;
import java.util.stream.Collectors;

import static hu.blackbelt.judo.dao.api.Payload.map;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@EnabledIfSystemProperty(named = "dialect", matches = "postgresql")
public class HungarianStringQueryCustomizerTest {

    public static final String MODEL_NAME = "demo";

    public static final String DTO_PACKAGE = MODEL_NAME + "." + "_default_transferobjecttypes";

    public static final String TESTER_NAME = "Tester";
    public static final String TESTER_FQNAME = DTO_PACKAGE + ".entities." + TESTER_NAME;

    public static final String RELATION_TARGET_NAME = "RelationTarget";
    public static final String RELATION_TARGET_FQNAME = DTO_PACKAGE + ".entities." + RELATION_TARGET_NAME;

    public static final String RELATION_TARGET_REFERENCE_NAME = "relationTargets";
    public static final String PREFIX = "List_";
    public static final String RELATION_TARGET_ATTRIBUTE_NAME = "name";

    @AfterEach
    void purgeDatabase(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    void testHungarianStringQueryCustomizer(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        PsmTestModelBuilder modelBuilder = new PsmTestModelBuilder();

        modelBuilder.addEntity(RELATION_TARGET_NAME)
                    .withAttribute("String", RELATION_TARGET_ATTRIBUTE_NAME);
        modelBuilder.addEntity(TESTER_NAME)
                    .withRelation(RELATION_TARGET_NAME, RELATION_TARGET_REFERENCE_NAME, PsmTestModelBuilder.Cardinality.cardinality(0, -1));

        runtimeFixture.init(modelBuilder.build(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");

        EClass testerEClass = runtimeFixture.getAsmClassOpt(TESTER_FQNAME).orElseThrow();
        EClass relationTargetEClass = runtimeFixture.getAsmClassOpt(RELATION_TARGET_FQNAME).orElseThrow();

        List<String> names = List.of("a", "A", "á", "Á", "b", "B", "c", "C", "cs", "cS", "Cs", "CS", "d", "D", "dz", "dZ", "Dz", "DZ", "dzs",
                                     "dzS", "dZs", "Dzs", "DzS", "DZs", "DZS", "e", "E", "é", "É", "f", "F", "g", "G", "gy", "gY", "Gy", "GY",
                                     "h", "H", "i", "I", "í", "Í", "j", "J", "k", "K", "l", "L", "ly", "lY", "Ly", "LY", "m", "M", "n", "N",
                                     "ny", "nY", "Ny", "NY", "o", "O", "ó", "Ó", "ö", "Ö", "ő", "Ő", "p", "P", "q", "Q", "r", "R", "s", "S",
                                     "sz", "sZ", "Sz", "SZ", "t", "T", "ty", "tY", "Ty", "TY", "u", "U", "ú", "Ú", "ü", "Ü", "ű", "Ű", "v",
                                     "V", "w", "W", "x", "X", "y", "Y", "Z", "zs", "zS", "Zs", "ZS");
        names = names.stream().map(n -> PREFIX + n).collect(Collectors.toList());

        DAO<java.io.Serializable> dao = runtimeFixture.getDao();
        Payload testerPayload = dao.create(testerEClass, map(
                RELATION_TARGET_REFERENCE_NAME, names.stream().map(n -> map(RELATION_TARGET_ATTRIBUTE_NAME, n)).collect(Collectors.toList())
        ), DAO.QueryCustomizer.<java.io.Serializable>builder().build());

        UUID testerID = testerPayload.getAs(runtimeFixture.getIdProvider().getType(), runtimeFixture.getIdProvider().getName());
        EReference relationTargetsEReference = runtimeFixture.getAsmReferenceOf(testerEClass, RELATION_TARGET_REFERENCE_NAME).orElseThrow();
        EAttribute nameEAttribute = runtimeFixture.getAsmAttributeOf(relationTargetEClass, RELATION_TARGET_ATTRIBUTE_NAME).orElseThrow();

        // ASC
        List<String> relationTargetNames = dao.searchNavigationResultAt(testerID,
                                                                        relationTargetsEReference,
                                                                        DAO.QueryCustomizer.<java.io.Serializable>builder()
                                                                                           .orderBy(DAO.OrderBy.builder().attribute(nameEAttribute).build())
                                                                                           .build()).stream()
                                              .map(p -> p.getAs(String.class, RELATION_TARGET_ATTRIBUTE_NAME))
                                              .collect(Collectors.toList());
        assertThat(relationTargetNames, equalTo(names));

        // DESC
        List<String> relationTargetNamesDescending = dao.searchNavigationResultAt(testerID,
                                                                                  relationTargetsEReference,
                                                                                  DAO.QueryCustomizer.<java.io.Serializable>builder()
                                                                                                     .orderBy(DAO.OrderBy.builder().attribute(nameEAttribute).descending(true).build())
                                                                                                     .build()).stream()
                                                        .map(p -> p.getAs(String.class, RELATION_TARGET_ATTRIBUTE_NAME))
                                                        .collect(Collectors.toList());
        List<String> namesReversed = new ArrayList<>(names);
        Collections.reverse(namesReversed);
        assertThat(relationTargetNamesDescending, equalTo(namesReversed));

        // filter
        List<String> relationTargetNamesFiltered = dao.searchNavigationResultAt(testerID,
                                                                                relationTargetsEReference,
                                                                                DAO.QueryCustomizer.<java.io.Serializable>builder()
                                                                                                   .orderBy(DAO.OrderBy.builder().attribute(nameEAttribute).build())
                                                                                                   .filter(String.format("'%sa' <= this.%s and this.%s <= '%sÁ'", PREFIX, RELATION_TARGET_ATTRIBUTE_NAME, RELATION_TARGET_ATTRIBUTE_NAME, PREFIX))
                                                                                                   .build()).stream()
                                                      .map(p -> p.getAs(String.class, RELATION_TARGET_ATTRIBUTE_NAME))
                                                      .collect(Collectors.toList());
        assertThat(relationTargetNamesFiltered, equalTo(names.subList(0, 4)));

        // ilike
        List<String> relationTargetNamesIlike = dao.searchNavigationResultAt(testerID,
                                                                             relationTargetsEReference,
                                                                             DAO.QueryCustomizer.<java.io.Serializable>builder()
                                                                                                .orderBy(DAO.OrderBy.builder().attribute(nameEAttribute).build())
                                                                                                .filter("this." + RELATION_TARGET_ATTRIBUTE_NAME + "!ilike('%ű')")
                                                                                                .build()).stream()
                                                   .map(p -> p.getAs(String.class, RELATION_TARGET_ATTRIBUTE_NAME))
                                                   .collect(Collectors.toList());
        int indexOfuuu = names.indexOf(PREFIX + "ű");
        assertThat(relationTargetNamesIlike, equalTo(names.subList(indexOfuuu, indexOfuuu + 2)));

        // page
        List<String> relationTargetNamesPaged = dao.searchNavigationResultAt(testerID,
                                                                             relationTargetsEReference,
                                                                             DAO.QueryCustomizer.<java.io.Serializable>builder()
                                                                                                .orderBy(DAO.OrderBy.builder().attribute(nameEAttribute).build())
                                                                                                .seek(DAO.Seek.builder()
                                                                                                              .limit(10)
                                                                                                              .offset(10)
                                                                                                              .build())
                                                                                                .build()).stream()
                                                   .map(p -> p.getAs(String.class, RELATION_TARGET_ATTRIBUTE_NAME))
                                                   .collect(Collectors.toList());
        assertThat(relationTargetNamesPaged, equalTo(names.subList(10, 20)));
    }

}
