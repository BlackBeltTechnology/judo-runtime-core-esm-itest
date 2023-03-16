package hu.blackbelt.judo.runtime.core.dao.rdbms.fixture;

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

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.extension.*;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class JudoRuntimeExtension implements ParameterResolver, BeforeEachCallback, AfterEachCallback {

    private Map<String, JudoRuntimeFixture> fixtureMap = new ConcurrentHashMap<>();

    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
        return parameterContext.getParameter().getType().isAssignableFrom(JudoRuntimeFixture.class);
    }

    @Override
    public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
        Optional<ExtensionContext> ctx = Optional.of(extensionContext);
        JudoRuntimeFixture fixture = null;
        String name = "";
        while (fixture == null && ctx.isPresent()) {
            if (ctx.get().getParent().isPresent()) {
                name = ctx.get().getDisplayName().replaceAll(" ", "") + (name.equals("") ? "" : ".") + name;
            }
            fixture = fixtureMap.get(ctx.get().getDisplayName());
            ctx = ctx.get().getParent();
        }
        if (fixture == null) {
            fixture = new JudoRuntimeFixture(sanitizeFileName(name));
            fixtureMap.put(extensionContext.getDisplayName(), fixture);
        }
        return fixture;
    }

    private String sanitizeFileName(String name) {
        String result = name.replaceAll("\\(.*\\)", "");
        result = result.replaceAll("[^\\w-\\[\\]\\.]", "_");
        return result;
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        log.info("Running test: {}", context.getTestClass().map(c -> c.getSimpleName()).orElse("") + context.getTestMethod().map(m -> "#" + m.getName()).orElse(""));
    }

    @Override
    public void afterEach(ExtensionContext context) throws Exception {
        Optional<ExtensionContext> ctx = Optional.of(context);
        if (ctx.isPresent()) {
            JudoRuntimeFixture fixture = fixtureMap.get(context.getDisplayName());
            if (fixture != null) {
                fixtureMap.remove(context.getDisplayName());
            }
        }

        log.info("Completed test: {}", context.getTestClass().map(c -> c.getSimpleName()).orElse("") + context.getTestMethod().map(m -> "#" + m.getName()).orElse(""));
    }
}
