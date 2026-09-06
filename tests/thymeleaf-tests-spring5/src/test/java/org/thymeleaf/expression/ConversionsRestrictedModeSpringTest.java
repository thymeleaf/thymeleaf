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
package org.thymeleaf.expression;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.context.ExpressionContext;
import org.thymeleaf.spring5.SpringTemplateEngine;
import org.thymeleaf.spring5.expression.IThymeleafEvaluationContext;
import org.thymeleaf.spring5.expression.ThymeleafEvaluationContext;
import org.thymeleaf.spring5.expression.ThymeleafEvaluationContextWrapper;
import org.thymeleaf.standard.expression.FragmentExpression;
import org.thymeleaf.standard.expression.IStandardExpressionParser;
import org.thymeleaf.standard.expression.StandardExpressions;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

public class ConversionsRestrictedModeSpringTest {

    // Existing class, not in the expression blocklist, but not a allowlisted conversion target either
    private static final String NON_ALLOWLISTED_TYPE = "org.thymeleaf.context.Context";
    private static final String RESTRICTED_MESSAGE = "in a restricted expression execution context";


    private static SpringTemplateEngine templateEngine() {
        final SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(new StringTemplateResolver());
        return templateEngine;
    }

    // Simulates what ThymeleafView does by putting the ThymeleafEvaluationContext in the model
    private static ThymeleafEvaluationContext evaluationContext() {
        final StaticApplicationContext applicationContext = new StaticApplicationContext();
        applicationContext.refresh();
        return new ThymeleafEvaluationContext(applicationContext, null);
    }

    private static Context context(final boolean withEvaluationContext) {
        final Context context = new Context(Locale.US);
        if (withEvaluationContext) {
            context.setVariable(ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME, evaluationContext());
        }
        return context;
    }

    private static String rootMessage(final Throwable throwable) {
        Throwable t = throwable;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage();
    }

    private static void assertRestrictedRefusal(final Throwable throwable) {
        Throwable t = throwable;
        while (t != null) {
            if (t.getMessage() != null && t.getMessage().contains(RESTRICTED_MESSAGE)) {
                return;
            }
            t = t.getCause();
        }
        Assertions.fail("Expected restricted-mode conversion refusal, but got: " + rootMessage(throwable));
    }



    @Test
    public void testRestrictedTextMode() {
        for (final boolean withEvaluationContext : new boolean[] { true, false }) {
            final SpringTemplateEngine templateEngine = templateEngine();
            Assertions.assertEquals("23",
                    templateEngine.process(new TemplateSpec("[[${#conversions.convert(23,'String')}]]", TemplateMode.TEXT),
                            context(withEvaluationContext)).trim());
            assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                    templateEngine.process(new TemplateSpec(
                            "[[${#conversions.convert('x','" + NON_ALLOWLISTED_TYPE + "')}]]", TemplateMode.TEXT),
                            context(withEvaluationContext))));
        }
    }


    @Test
    public void testNormalModeIsNotRestrictedToAllowlist() {
        final SpringTemplateEngine templateEngine = templateEngine();
        final Exception e = Assertions.assertThrows(Exception.class, () ->
                templateEngine.process(new TemplateSpec(
                        "<p th:text=\"${#conversions.convert('x','" + NON_ALLOWLISTED_TYPE + "')}\">..</p>", TemplateMode.HTML),
                        context(true)));
        Assertions.assertFalse(String.valueOf(rootMessage(e)).contains(RESTRICTED_MESSAGE));
    }


    @Test
    public void testRestrictedFragmentOnNonEngineContext() {
        // View-name fragment expressions are executed on non-engine expression contexts (see ThymeleafView)
        for (final boolean withEvaluationContext : new boolean[] { true, false }) {
            final SpringTemplateEngine templateEngine = templateEngine();
            final ExpressionContext context = new ExpressionContext(templateEngine.getConfiguration());
            if (withEvaluationContext) {
                context.setVariable(ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME, evaluationContext());
            }
            final IStandardExpressionParser parser = StandardExpressions.getExpressionParser(templateEngine.getConfiguration());
            final FragmentExpression fragmentExpression =
                    (FragmentExpression) parser.parseExpression(
                            context, "~{home :: ${#conversions.convert('x','" + NON_ALLOWLISTED_TYPE + "')}}");
            assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                    FragmentExpression.createExecutedFragmentExpression(context, fragmentExpression)));
        }
    }


    @Test
    public void testRestrictedAllowlistMatchesExactNames() {
        final SpringTemplateEngine templateEngine = templateEngine();
        // Allowed interfaces and java.time classes are allowlisted by their exact name...
        assertNotRestrictedRefusal(() -> templateEngine.process(
                new TemplateSpec("[[${#conversions.convert('a','java.util.List')}]]", TemplateMode.TEXT), context(true)));
        assertNotRestrictedRefusal(() -> templateEngine.process(
                new TemplateSpec("[[${#conversions.convert('2026-09-29','java.time.LocalDate')}]]", TemplateMode.TEXT), context(true)));
        // ...but other implementations of an allowed interface are not
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () -> templateEngine.process(
                new TemplateSpec("[[${#conversions.convert('a','java.util.Vector')}]]", TemplateMode.TEXT), context(true))));
    }


    @Test
    public void testArrayTargetsAreCheckedByComponentType() {
        final SpringTemplateEngine templateEngine = templateEngine();
        // NORMAL mode: an array of a forbidden type is also forbidden (elements would be converted to it)
        final Exception forbidden = Assertions.assertThrows(Exception.class, () -> templateEngine.process(
                new TemplateSpec("<p th:text=\"${#conversions.convert('abc','[Ljava.lang.StringBuilder;')}\">..</p>", TemplateMode.HTML),
                context(true)));
        Assertions.assertTrue(String.valueOf(rootMessage(forbidden)).contains("is forbidden"));
        // NORMAL mode: an array of a non-forbidden type is still allowed
        Assertions.assertEquals("<p>[Ljava.lang.String;</p>", templateEngine.process(
                new TemplateSpec("<p th:text=\"${#conversions.convert('a,b','[Ljava.lang.String;').getClass().getName()}\">..</p>", TemplateMode.HTML),
                context(true)));
        // RESTRICTED mode: array types are not in the allowlist
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () -> templateEngine.process(
                new TemplateSpec("[[${#conversions.convert('a,b','[Ljava.lang.String;')}]]", TemplateMode.TEXT), context(true))));
    }


    @Test
    public void testNotAvailableInRestrictedModeIfNoRestrictedVariant() {
        final String conversionsName = "conversions";
        final Object customConversions = new Object();
        final IExpressionObjects expressionObjects = new IExpressionObjects() {
            public int size() { return 1; }
            public boolean containsObject(final String name) { return conversionsName.equals(name); }
            public Set<String> getObjectNames() { return Collections.singleton(conversionsName); }
            public Object getObject(final String name) { return (conversionsName.equals(name) ? customConversions : null); }
        };
        final IThymeleafEvaluationContext[] evaluationContexts =
                new IThymeleafEvaluationContext[] {
                        evaluationContext(), new ThymeleafEvaluationContextWrapper(new StandardEvaluationContext()) };
        for (final IThymeleafEvaluationContext evaluationContext : evaluationContexts) {
            evaluationContext.setExpressionObjects(expressionObjects);
            evaluationContext.setVariableAccessRestricted(true);
            Assertions.assertNull(evaluationContext.lookupVariable(conversionsName));
            evaluationContext.setVariableAccessRestricted(false);
            Assertions.assertSame(customConversions, evaluationContext.lookupVariable(conversionsName));
        }
    }


    private static void assertNotRestrictedRefusal(final Runnable runnable) {
        try {
            runnable.run();
        } catch (final Exception e) {
            Throwable t = e;
            while (t != null) {
                Assertions.assertFalse(t.getMessage() != null && t.getMessage().contains(RESTRICTED_MESSAGE),
                        "Unexpected restricted-mode conversion refusal: " + t.getMessage());
                t = t.getCause();
            }
        }
    }


    @Test
    public void testRestrictedFlagCannotBeModifiedFromExpressions() {
        final SpringTemplateEngine templateEngine = templateEngine();
        final String evaluationContextRef = "['" + ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME + "']";
        final Exception methodCall = Assertions.assertThrows(Exception.class, () ->
                templateEngine.process(new TemplateSpec(
                        "[[${" + evaluationContextRef + ".setVariableAccessRestricted(false)}]]", TemplateMode.TEXT),
                        context(true)));
        Assertions.assertTrue(String.valueOf(rootMessage(methodCall)).contains("is forbidden"));
        final Exception propertyWrite = Assertions.assertThrows(Exception.class, () ->
                templateEngine.process(new TemplateSpec(
                        "[[${" + evaluationContextRef + ".variableAccessRestricted = false}]]", TemplateMode.TEXT),
                        context(true)));
        Assertions.assertTrue(String.valueOf(rootMessage(propertyWrite)).contains("cannot be set"));
    }

}
