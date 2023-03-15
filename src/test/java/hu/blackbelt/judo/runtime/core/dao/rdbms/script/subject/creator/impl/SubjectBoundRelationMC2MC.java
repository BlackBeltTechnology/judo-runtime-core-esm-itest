package hu.blackbelt.judo.runtime.core.dao.rdbms.script.subject.creator.impl;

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

import hu.blackbelt.judo.meta.psm.PsmTestModelBuilder;
import hu.blackbelt.judo.runtime.core.dao.rdbms.script.subject.creator.SubjectCreator.SubjectCollectionCreator;

import static hu.blackbelt.judo.meta.psm.PsmTestModelBuilder.Cardinality.cardinality;

public class SubjectBoundRelationMC2MC implements SubjectCollectionCreator {
    private final PsmTestModelBuilder modelBuilder;

    public SubjectBoundRelationMC2MC() {
        modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity("Entity2");
        modelBuilder.addEntity("Entity")
                .withRelation("Entity2", "te", cardinality(0, -1));
        modelBuilder.addMappedTransferObject("TransferEntity1", "Entity2");
        modelBuilder.addMappedTransferObject("TransferEntity", "Entity")
                .withRelation("TransferEntity1", "te", cardinality(0, -1));
    }

    @Override
    public PsmTestModelBuilder getPsmTestModelBuilder() {
        return modelBuilder;
    }

    @Override
    public String getPrep() {
        return "var demo::services::TransferEntity te1 = new demo::services::TransferEntity()\n" +
                "te1.te += new demo::services::TransferEntity1()\n" +
                "te1.te += new demo::services::TransferEntity1()\n" +
                "\n" +
                "var demo::services::TransferEntity te2 = new demo::services::TransferEntity()\n" +
                "te2.te += new demo::services::TransferEntity1()\n" +
                "te2.te += new demo::services::TransferEntity1()\n" +
                "\n" +
                "var demo::services::TransferEntity[] tes = new demo::services::TransferEntity[] { te1, te2 }\n";
    }

    @Override
    public String getUse() {
        return "tes.te";
    }

    @Override
    public String getName() {
        return "SubjectBoundRelationMC2MC";
    }

    @Override
    public String getReturnType() {
        return "demo::services::TransferEntity1[]";
    }

    @Override
    public int getCollectionSize() {
        return 4;
    }
}
