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

public class SubjectBoundAttributeM2P implements SubjectCreator {
    private final PsmTestModelBuilder modelBuilder;

    public SubjectBoundAttributeM2P() {
        modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addEntity("Entity")
                .withAttribute("Double", "DoubleAttribute");
        modelBuilder.addMappedTransferObject("TransferEntity", "Entity")
                .withAttribute("Double", "DoubleAttribute");
    }

    @Override
    public PsmTestModelBuilder getPsmTestModelBuilder() {
        return modelBuilder;
    }

    @Override
    public String getPrep() {
        return "var demo::services::TransferEntity mto = new demo::services::TransferEntity(DoubleAttribute = 3.14)";
    }

    @Override
    public String getUse() {
        return "mto.DoubleAttribute";
    }

    @Override
    public String getName() {
        return "SubjectBoundAttributeM2P";
    }

    @Override
    public String getReturnType() {
        return "demo::types::Double";
    }
}
