package hu.blackbelt.judo.runtime.core.expression;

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

import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.asm.support.AsmModelResourceSupport;
import hu.blackbelt.judo.meta.expression.builder.jql.asm.AsmJqlExtractor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.*;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.stream.Collectors;

import static org.eclipse.emf.ecore.util.builder.EcoreBuilders.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.collection.IsCollectionWithSize.*;

@DisplayName("Relation related tests")
public class RelationTest {

    private TransferObjectTypeBindingsCollector transferObjectTypeBindingsCollector;
    private AsmUtils asmUtils;

    @BeforeEach
    public void setUp() {
        final ResourceSet resourceSet = AsmModelResourceSupport.createAsmResourceSet();
        final Resource resource = resourceSet.createResource(URI.createURI("asm:test"));

        asmUtils = new AsmUtils(resourceSet);

        final EDataType stringType = newEDataTypeBuilder()
                .withName("String")
                .withInstanceClassName("java.lang.String")
                .build();

        final EClass a = newEClassBuilder()
                .withName("A")
                .withEStructuralFeatures(newEAttributeBuilder().withName("name").withEType(stringType).build())
                .build();

        final EClass b = newEClassBuilder()
                .withName("B")
                .withEStructuralFeatures(Arrays.asList(
                        newEAttributeBuilder().withName("name").withEType(stringType).build(),
                        newEReferenceBuilder().withName("a").withEType(a).withLowerBound(0).withUpperBound(1).withContainment(true).build(),
                        newEReferenceBuilder().withName("as").withEType(a).withLowerBound(0).withUpperBound(-1).build()
                )).build();

        final EAttribute nameOfADto = newEAttributeBuilder().withName("name").withEType(stringType).build();
        final EClass aDTO = newEClassBuilder()
                .withName("ADto")
                .withEStructuralFeatures(nameOfADto)
                .build();

        final EAttribute nameOfBDto = newEAttributeBuilder().withName("name").withEType(stringType).build();
        final EReference aOfBDto = newEReferenceBuilder().withName("a").withEType(aDTO).withLowerBound(0).withUpperBound(1).withContainment(true).build();
        final EReference asOfBDto = newEReferenceBuilder().withName("aList").withEType(aDTO).withLowerBound(0).withUpperBound(-1).withContainment(true).build();
        final EClass bDTO = newEClassBuilder()
                .withName("BDto")
                .withEStructuralFeatures(Arrays.asList(nameOfBDto, aOfBDto, asOfBDto)).build();

        final EPackage root = newEPackageBuilder()
                .withName("demo")
                .withEClassifiers(Arrays.asList(stringType, a, b, aDTO, bDTO))
                .build();

        resource.getContents().add(root);

        AsmUtils.addExtensionAnnotation(a, "entity", Boolean.TRUE.toString());
        AsmUtils.addExtensionAnnotation(b, "entity", Boolean.TRUE.toString());
        AsmUtils.addExtensionAnnotation(aDTO, "mappedEntityType", AsmUtils.getClassifierFQName(a));
        AsmUtils.addExtensionAnnotation(bDTO, "mappedEntityType", AsmUtils.getClassifierFQName(b));
        AsmUtils.addExtensionAnnotation(nameOfADto, "binding", "name");
        AsmUtils.addExtensionAnnotation(nameOfBDto, "binding", "name");
        AsmUtils.addExtensionAnnotation(aOfBDto, "binding", "a");
        AsmUtils.addExtensionAnnotation(asOfBDto, "binding", "as");

        final AsmJqlExtractor extractor = new AsmJqlExtractor(resourceSet, null, URI.createURI("expression:test"));
        transferObjectTypeBindingsCollector = new TransferObjectTypeBindingsCollector(resourceSet, extractor.extractExpressions());
    }

    @AfterEach
    public void tearDown() {
        transferObjectTypeBindingsCollector = null;
        asmUtils = null;
    }

    @Test
    @DisplayName("Test containments")
    public void testContainment() {
        final EClass transferObjectType = asmUtils.getClassByFQName("demo.BDto").get();
        final MappedTransferObjectTypeBindings transferObjectGraph = transferObjectTypeBindingsCollector.getTransferObjectGraph(transferObjectType).get();

        assertThat(transferObjectGraph.getReferences().entrySet(), hasSize(2));
        assertThat(transferObjectGraph.getReferences().entrySet().stream().filter(e -> e.getKey().isContainment()).collect(Collectors.toList()), hasSize(2));
    }
}
