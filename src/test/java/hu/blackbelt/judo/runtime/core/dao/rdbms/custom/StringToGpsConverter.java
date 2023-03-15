package hu.blackbelt.judo.runtime.core.dao.rdbms.custom;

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

import hu.blackbelt.mapper.api.Converter;

public class StringToGpsConverter implements Converter<String, Gps> {

    @Override
    public Class<String> getSourceType() {
        return String.class;
    }

    @Override
    public Class<Gps> getTargetType() {
        return Gps.class;
    }

    @Override
    public Gps apply(final String s) {
        return Gps.parseString(s);
    }
}
