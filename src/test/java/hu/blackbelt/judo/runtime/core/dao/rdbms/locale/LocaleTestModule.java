package hu.blackbelt.judo.runtime.core.dao.rdbms.locale;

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

import com.google.inject.AbstractModule;
import hu.blackbelt.judo.runtime.core.security.LocaleResolutionLevel;
import hu.blackbelt.judo.runtime.core.security.PrincipalLocaleConfig;

/**
 * Guice module used by the locale-provider integration tests to rebind
 * {@link PrincipalLocaleConfig} with a scenario-specific
 * {@link LocaleResolutionLevel} ceiling (and, optionally, custom
 * {@code principalLocaleAttribute} / {@code supportedLanguages} values).
 *
 * <p>Applied via {@code JudoRuntimeFixture.setExtraModule(...)} which wraps
 * this module in {@code Modules.override(judoDefaultModule).with(this)} so
 * the fresh {@code PrincipalLocaleConfig} binding wins over the default one.
 */
class LocaleTestModule extends AbstractModule {

    private final LocaleResolutionLevel level;
    private final String principalLocaleAttribute;
    private final String supportedLanguages;
    private final String defaultLanguage;

    LocaleTestModule(LocaleResolutionLevel level) {
        this(level, "locale", "en-US,hu-HU,de-DE", "en-US");
    }

    LocaleTestModule(LocaleResolutionLevel level,
                     String principalLocaleAttribute,
                     String supportedLanguages,
                     String defaultLanguage) {
        this.level = level;
        this.principalLocaleAttribute = principalLocaleAttribute;
        this.supportedLanguages = supportedLanguages;
        this.defaultLanguage = defaultLanguage;
    }

    @Override
    protected void configure() {
        bind(PrincipalLocaleConfig.class).toInstance(PrincipalLocaleConfig.builder()
                .principalLocaleAttribute(principalLocaleAttribute)
                .supportedLanguages(supportedLanguages)
                .defaultLanguage(defaultLanguage)
                .localeResolutionLevel(level)
                .build());
    }
}
