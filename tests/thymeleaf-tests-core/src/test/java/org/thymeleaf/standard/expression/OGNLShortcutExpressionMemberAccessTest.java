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

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templateresolver.StringTemplateResolver;


/*
 * In these expressions, "box.value" cannot be evaluated with shortcuts (there is no get* method), so the rest of the
 * expression is evaluated by OGNL.
 */
public class OGNLShortcutExpressionMemberAccessTest {


    @ParameterizedTest
    @ValueSource(strings = {
            "holder.request.reader", "holder.box.value.reader", "holder.box.value.inputStream", "holder.box.value.parts",
            "holder.box.value.reader.lines"
    })
    public void testForbiddenMembers(final String expression) {
        final List<String> calls = new ArrayList<>();
        final TemplateEngine templateEngine = templateEngine();
        for (int i = 0; i < 3; i++) {
            assertForbidden(templateEngine, "<p th:text=\"${" + expression + "}\">..</p>", calls);
            assertForbidden(templateEngine, "<p th:object=\"${holder}\" th:text=\"*{" + expression.substring(7) + "}\">..</p>", calls);
            assertForbidden(templateEngine, "<p th:utext=\"${" + expression + "}\">..</p>", calls);
        }
        Assertions.assertEquals(Collections.emptyList(), calls);
    }


    @ParameterizedTest
    @ValueSource(strings = { "holder.request.method", "holder.box.value.method" })
    public void testRestrictedModeAfterNormalMode(final String expression) {
        final List<String> calls = new ArrayList<>();
        final TemplateEngine templateEngine = templateEngine();
        final String normal = "<p th:text=\"${" + expression + "}\">..</p>";
        final String restricted = "<p th:utext=\"${" + expression + "}\">..</p>";
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals("<p>GET</p>", templateEngine.process(normal, context(calls)));
            Assertions.assertEquals(Collections.singletonList("getMethod"), calls);
            calls.clear();
            assertForbidden(templateEngine, restricted, calls);
            assertForbidden(templateEngine, "<p th:text=\"__${" + expression + "}__\">..</p>", calls);
            Assertions.assertEquals(Collections.emptyList(), calls);
        }
        // Both modes in the same template
        assertForbidden(templateEngine, normal + restricted, calls);
        Assertions.assertEquals(Collections.singletonList("getMethod"), calls);
    }


    @ParameterizedTest
    @ValueSource(strings = { "holder.request.method", "holder.box.value.method" })
    public void testRestrictedModeBeforeNormalMode(final String expression) {
        final List<String> calls = new ArrayList<>();
        final TemplateEngine templateEngine = templateEngine();
        for (int i = 0; i < 3; i++) {
            assertForbidden(templateEngine, "<p th:utext=\"${" + expression + "}\">..</p>", calls);
            Assertions.assertEquals(Collections.emptyList(), calls);
            Assertions.assertEquals("<p>GET</p>",
                    templateEngine.process("<p th:text=\"${" + expression + "}\">..</p>", context(calls)));
            Assertions.assertEquals(Collections.singletonList("getMethod"), calls);
            calls.clear();
        }
    }


    @ParameterizedTest
    @ValueSource(strings = { "holder.request.queryString", "holder.box.value.queryString" })
    public void testRestrictedModeAfterFailure(final String expression) {
        final List<String> calls = new ArrayList<>();
        final TemplateEngine templateEngine = templateEngine();
        for (int i = 0; i < 3; i++) {
            final Exception e = Assertions.assertThrows(Exception.class,
                    () -> templateEngine.process("<p th:text=\"${" + expression + "}\">..</p>", context(calls)));
            Assertions.assertTrue(messages(e).contains("query string not available"), messages(e));
            Assertions.assertEquals(Collections.singletonList("getQueryString"), calls);
            calls.clear();
            assertForbidden(templateEngine, "<p th:utext=\"${" + expression + "}\">..</p>", calls);
            Assertions.assertEquals(Collections.emptyList(), calls);
        }
    }


    @Test
    public void testRestrictedVariables() {
        final List<String> calls = new ArrayList<>();
        final TemplateEngine templateEngine = templateEngine();
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals("<p>value</p>",
                    templateEngine.process("<p th:text=\"${param.box.value}\">..</p>", context(calls)));
            final Exception e = Assertions.assertThrows(Exception.class,
                    () -> templateEngine.process("<p th:utext=\"${param.box.value}\">..</p>", context(calls)));
            Assertions.assertTrue(messages(e).contains("access to static classes or parameters is forbidden in this context"), messages(e));
        }
    }




    private static void assertForbidden(final TemplateEngine templateEngine, final String template, final List<String> calls) {
        final Exception e = Assertions.assertThrows(Exception.class, () -> templateEngine.process(template, context(calls)));
        Assertions.assertTrue(messages(e).contains("is forbidden for type"), messages(e));
    }


    private static String messages(final Throwable throwable) {
        final StringBuilder strBuilder = new StringBuilder();
        for (Throwable t = throwable; t != null; t = t.getCause()) {
            strBuilder.append(t.getMessage()).append('\n');
        }
        return strBuilder.toString();
    }


    private static TemplateEngine templateEngine() {
        final TemplateEngine templateEngine = new TemplateEngine();
        templateEngine.setTemplateResolver(new StringTemplateResolver());
        return templateEngine;
    }


    private static Context context(final List<String> calls) {
        final HttpServletRequest request =
                (HttpServletRequest) Proxy.newProxyInstance(
                        OGNLShortcutExpressionMemberAccessTest.class.getClassLoader(),
                        new Class<?>[] { HttpServletRequest.class },
                        (proxy, method, args) -> {
                            calls.add(method.getName());
                            if ("getQueryString".equals(method.getName())) {
                                throw new IllegalStateException("query string not available");
                            }
                            return (method.getReturnType() == String.class ? "GET" : null);
                        });
        final Context context = new Context(Locale.US);
        context.setVariable("holder", new Holder(request));
        context.setVariable("param", Collections.singletonMap("box", new Box("value")));
        return context;
    }




    public static final class Holder {

        private final HttpServletRequest request;

        Holder(final HttpServletRequest request) {
            this.request = request;
        }

        public HttpServletRequest getRequest() {
            return this.request;
        }

        public Box getBox() {
            return new Box(this.request);
        }

    }


    public static final class Box {

        private final Object value;

        Box(final Object value) {
            this.value = value;
        }

        public Object value() {
            return this.value;
        }

    }


}
