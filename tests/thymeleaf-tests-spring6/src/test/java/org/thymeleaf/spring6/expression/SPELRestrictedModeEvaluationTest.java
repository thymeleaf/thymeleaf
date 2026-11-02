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
package org.thymeleaf.spring6.expression;

import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.expression.AccessException;
import org.thymeleaf.context.Context;
import org.thymeleaf.context.IContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;

public class SPELRestrictedModeEvaluationTest {

    private static final int REPETITIONS = 300;


    public static class Holder {

        private final IContext context;

        public Holder(final IContext context) {
            super();
            this.context = context;
        }

        public IContext getContext() {
            return this.context;
        }

    }


    private static SpringTemplateEngine templateEngine(final boolean compiler) {
        final SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(new StringTemplateResolver());
        templateEngine.setEnableSpringELCompiler(compiler);
        return templateEngine;
    }

    private static Context context() {
        final Context context = new Context(Locale.US);
        context.setVariable("param", "PARAM-VALUE");
        context.setVariable("value", "VALUE");
        context.setVariable("holder", new Holder(context));
        return context;
    }

    private static void assertForbidden(final Throwable throwable) {
        Throwable t = throwable;
        while (t != null) {
            if (t.getMessage() != null && t.getMessage().contains("forbidden")) {
                return;
            }
            t = t.getCause();
        }
        Assertions.fail("Expected a forbidden access error, but got: " + throwable);
    }

    private static String normalModeTemplate(final String expression) {
        return "<p th:each=\"i : ${#numbers.sequence(1," + REPETITIONS + ")}\" th:text=\"${" + expression + "}\">..</p>";
    }

    private static String restrictedModeTemplate(final String expression) {
        return "<p th:utext=\"${" + expression + "}\">..</p>";
    }



    @Test
    public void testSameExpressionInBothModes() {
        for (final boolean compiler : new boolean[] { false, true }) {
            final SpringTemplateEngine templateEngine = templateEngine(compiler);
            final StringBuilder template = new StringBuilder();
            final StringBuilder expected = new StringBuilder();
            for (int i = 0; i < REPETITIONS; i++) {
                template.append("<p th:text=\"${'a' + value}\">..</p><p th:utext=\"${'a' + value}\">..</p>");
                expected.append("<p>aVALUE</p><p>aVALUE</p>");
            }
            Assertions.assertEquals(expected.toString(), templateEngine.process(template.toString(), context()));
        }
    }


    @Test
    public void testLiteralsInRestrictedMode() {
        for (final boolean compiler : new boolean[] { false, true }) {
            final SpringTemplateEngine templateEngine = templateEngine(compiler);
            Assertions.assertEquals(
                    "<img src=\"/img/new.png\"><img src=\"VALUE/new.svg\">" +
                    "<a href=\"/news/whats-new.html\">..</a><p>Brand new. Try it</p>",
                    templateEngine.process(
                            "<img th:src=\"${'/img/new.png'}\"><img th:src=\"${value + '/new.svg'}\">" +
                            "<a th:href=\"${'/news/whats-new.html'}\">..</a><p th:utext=\"${'Brand new. Try it'}\">..</p>",
                            context()));
        }
    }


    @Test
    public void testContextPropertyAfterNormalMode() {
        final String expression = "holder.context.param";
        for (final boolean compiler : new boolean[] { false, true }) {
            final SpringTemplateEngine templateEngine = templateEngine(compiler);
            Assertions.assertTrue(
                    templateEngine.process(normalModeTemplate(expression), context()).contains("<p>PARAM-VALUE</p>"));
            assertForbidden(Assertions.assertThrows(Exception.class, () ->
                    templateEngine.process(restrictedModeTemplate(expression), context())));
        }
    }


    @Test
    public void testConstructorAfterNormalMode() {
        for (final String expression : new String[] { "new java.lang.String('abc')", "new.java.lang.String('abc')" }) {
            for (final boolean compiler : new boolean[] { false, true }) {
                final SpringTemplateEngine templateEngine = templateEngine(compiler);
                Assertions.assertTrue(
                        templateEngine.process(normalModeTemplate(expression), context()).contains("<p>abc</p>"));
                Assertions.assertThrows(Exception.class, () ->
                        templateEngine.process(restrictedModeTemplate(expression), context()));
            }
        }
    }


    @Test
    public void testMemberAccessWithCompilerInRestrictedMode() {
        final List<Object> objects = new ArrayList<>();
        for (int i = 0; i < REPETITIONS; i++) {
            objects.add(new Properties());
        }
        objects.add(Security.getProviders()[0]);
        final SpringTemplateEngine templateEngine = templateEngine(true);
        final Context context = context();
        context.setVariable("objects", objects);
        assertForbidden(Assertions.assertThrows(Exception.class, () ->
                templateEngine.process("<p th:each=\"o : ${objects}\" th:utext=\"${o.contains('a')}\">..</p>", context)));
    }


    @Test
    public void testContextPropertyAccessorRead() throws Exception {
        final StaticApplicationContext applicationContext = new StaticApplicationContext();
        applicationContext.refresh();
        final ThymeleafEvaluationContext evaluationContext = new ThymeleafEvaluationContext(applicationContext, null);
        final Context context = context();
        evaluationContext.setVariableAccessRestricted(false);
        Assertions.assertEquals("PARAM-VALUE",
                SPELContextPropertyAccessor.INSTANCE.read(evaluationContext, context, "param").getValue());
        evaluationContext.setVariableAccessRestricted(true);
        Assertions.assertThrows(AccessException.class, () ->
                SPELContextPropertyAccessor.INSTANCE.read(evaluationContext, context, "param"));
        Assertions.assertEquals(context.getVariable("holder"),
                SPELContextPropertyAccessor.INSTANCE.read(evaluationContext, context, "holder").getValue());
    }

}
