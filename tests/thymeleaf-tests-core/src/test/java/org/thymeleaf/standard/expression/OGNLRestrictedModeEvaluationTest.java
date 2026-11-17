/*
 * =============================================================================
 *
 *   Copyright (c) 2011-2026 Thymeleaf (http://www.thymeleaf.org)
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 * =============================================================================
 */
package org.thymeleaf.standard.expression;

import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templateresolver.StringTemplateResolver;

public class OGNLRestrictedModeEvaluationTest {

    private static final int REPETITIONS = 50;


    public static class Holder {

        public String getName() {
            return "NAME";
        }

        public jakarta.servlet.http.HttpServletRequest getRequest() {
            return (jakarta.servlet.http.HttpServletRequest) java.lang.reflect.Proxy.newProxyInstance(
                    OGNLRestrictedModeEvaluationTest.class.getClassLoader(),
                    new Class<?>[] { jakarta.servlet.http.HttpServletRequest.class },
                    (proxy, method, args) -> (method.getReturnType() == String.class ? "GET" : null));
        }

    }


    private static TemplateEngine templateEngine() {
        final TemplateEngine templateEngine = new TemplateEngine();
        templateEngine.setTemplateResolver(new StringTemplateResolver());
        return templateEngine;
    }

    private static Context context() {
        final Context context = new Context(Locale.US);
        context.setVariable("holder", new Holder());
        return context;
    }

    private static void assertForbiddenMember(final Throwable throwable) {
        Throwable t = throwable;
        while (t != null) {
            if (t.getMessage() != null && t.getMessage().contains("is forbidden for type")) {
                return;
            }
            t = t.getCause();
        }
        Assertions.fail("Expected a forbidden member error, but got: " + throwable);
    }



    @Test
    public void testSameExpressionInBothModes() {
        final TemplateEngine templateEngine = templateEngine();
        final StringBuilder template = new StringBuilder();
        final StringBuilder expected = new StringBuilder();
        for (int i = 0; i < REPETITIONS; i++) {
            template.append("<p th:text=\"${holder.name}\">..</p><p th:utext=\"${holder.name}\">..</p>");
            expected.append("<p>NAME</p><p>NAME</p>");
        }
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals(expected.toString(), templateEngine.process(template.toString(), context()));
        }
    }


    @Test
    public void testRestrictedModeAfterNormalMode() {
        final TemplateEngine templateEngine = templateEngine();
        Assertions.assertEquals("<p>NAME</p>",
                templateEngine.process("<p th:text=\"${holder.name}\">..</p>", context()));
        Assertions.assertEquals("<p>NAME</p>",
                templateEngine.process("<p th:utext=\"${holder.name}\">..</p>", context()));
        templateEngine.process("<p th:text=\"${holder.request.method}\">..</p>", context());
        assertForbiddenMember(Assertions.assertThrows(Exception.class, () ->
                templateEngine.process("<p th:utext=\"${holder.request.method}\">..</p>", context())));
        // Same expression object for both attributes
        assertForbiddenMember(Assertions.assertThrows(Exception.class, () ->
                templateEngine.process(
                        "<p th:text=\"${holder.request.method}\">..</p><p th:utext=\"${holder.request.method}\">..</p>",
                        context())));
    }


    @Test
    public void testRestrictedModeBeforeNormalMode() {
        final TemplateEngine templateEngine = templateEngine();
        assertForbiddenMember(Assertions.assertThrows(Exception.class, () ->
                templateEngine.process("<p th:utext=\"${holder.request.method}\">..</p>", context())));
        try {
            templateEngine.process("<p th:text=\"${holder.request.method}\">..</p>", context());
        } catch (final Exception ignored) {
            // The result in non-restricted mode depends on whether the expression was already parsed
        }
        assertForbiddenMember(Assertions.assertThrows(Exception.class, () ->
                templateEngine.process("<p th:utext=\"${holder.request.method}\">..</p>", context())));
    }

}
