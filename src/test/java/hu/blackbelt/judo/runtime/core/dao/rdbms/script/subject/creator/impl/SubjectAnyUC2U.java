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

public class SubjectAnyUC2U implements SubjectCreator {
    private final PsmTestModelBuilder modelBuilder;

    public SubjectAnyUC2U() {
        modelBuilder = new PsmTestModelBuilder();
        modelBuilder.addUnmappedTransferObject("TransferObject");
    }

    @Override
    public PsmTestModelBuilder getPsmTestModelBuilder() {
        return modelBuilder;
    }

    @Override
    public String getPrep() {
        return "var demo::services::TransferObject[] utos = new demo::services::TransferObject[] " +
                "{ new demo::services::TransferObject(), new demo::services::TransferObject() }";
    }

    @Override
    public String getUse() {
        return "utos!any()";
    }

    @Override
    public String getName() {
        return "SubjectAnyUC2U";
    }

    @Override
    public String getReturnType() {
        return "demo::services::TransferObject";
    }
}
