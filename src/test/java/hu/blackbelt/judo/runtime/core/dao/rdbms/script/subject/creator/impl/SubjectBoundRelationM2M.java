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
import hu.blackbelt.judo.runtime.core.dao.rdbms.script.subject.creator.SubjectCreator;

import static hu.blackbelt.judo.meta.psm.PsmTestModelBuilder.Cardinality.cardinality;

public class SubjectBoundRelationM2M implements SubjectCreator {
    private final PsmTestModelBuilder modelBuilder;

    public SubjectBoundRelationM2M() {
        modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity("Entity1");
        modelBuilder.addEntity("Entity")
                .withRelation("Entity1", "e", cardinality(0, 1));
        modelBuilder.addMappedTransferObject("TransferEntity1", "Entity1");
        modelBuilder.addMappedTransferObject("TransferEntity", "Entity")
                .withRelation("TransferEntity1", "te", cardinality(0, 1));
    }

    @Override
    public PsmTestModelBuilder getPsmTestModelBuilder() {
        return modelBuilder;
    }

    @Override
    public String getPrep() {
        return "var demo::services::TransferEntity mto = new demo::services::TransferEntity(te = new demo::services::TransferEntity1())\n";
    }

    @Override
    public String getUse() {
        return "mto.te";
    }

    @Override
    public String getName() {
        return "SubjectBoundRelationM2M";
    }

    @Override
    public String getReturnType() {
        return "demo::services::TransferEntity1";
    }
}
