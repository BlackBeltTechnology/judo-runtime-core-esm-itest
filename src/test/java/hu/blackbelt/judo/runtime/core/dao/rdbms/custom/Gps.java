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

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;

@Getter
@Builder
@EqualsAndHashCode
public class Gps {

    private final double latitude;

    private final double longitude;

    @Override
    public String toString() {
        return latitude + "," + longitude;
    }

    public static Gps parseString(final String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        } else {
            final String[] parts = value.split(",");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid GPS: " + value);
            } else {
                return Gps.builder().latitude(Double.parseDouble(parts[0])).longitude(Double.parseDouble(parts[1])).build();
            }
        }
    }

    public static String asString(final String value) {
        Gps gps = parseString(value);
        return gps != null ? gps.toString() : null;
    }
}
