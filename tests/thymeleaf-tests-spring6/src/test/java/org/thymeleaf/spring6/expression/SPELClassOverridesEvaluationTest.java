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

import java.io.File;
import java.util.Collections;
import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;


public class SPELClassOverridesEvaluationTest {

    // Enough repetitions for the SpEL compiler to compile the expressions
    private static final int REPETITIONS = 300;

    private static final String VALUE = "test-value";

    private static final String[][] EXPRESSIONS = {
            { "th:text", "x['name']" },
            { "th:text", "x.name" },
            { "th:text", "x.getName()" },
            { "th:text", "new java.io.File('" + VALUE + "').getName()" },
            { "th:text", "T(java.io.File).getSimpleName()" },
            { "th:utext", "x.getName()" }
    };

    private enum EvaluationContextType { WITH_OVERRIDES, WITHOUT_OVERRIDES, NONE }


    private static StaticApplicationContext applicationContext() {
        final StaticApplicationContext applicationContext = new StaticApplicationContext();
        applicationContext.refresh();
        return applicationContext;
    }

    private static boolean evaluates(
            final SpringTemplateEngine templateEngine, final StaticApplicationContext applicationContext,
            final String attribute, final String expression, final EvaluationContextType type) {

        final Context context = new Context(Locale.US);
        context.setVariable("x", new File(VALUE));
        if (type == EvaluationContextType.WITH_OVERRIDES) {
            context.setVariable(
                    ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
                    new ThymeleafEvaluationContext(applicationContext, null, Collections.singletonList(File.class)));
        } else if (type == EvaluationContextType.WITHOUT_OVERRIDES) {
            context.setVariable(
                    ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
                    new ThymeleafEvaluationContext(applicationContext, null));
        }
        try {
            final String result = templateEngine.process("<p " + attribute + "=\"${" + expression + "}\">..</p>", context);
            return result.contains(VALUE) || result.contains("<p>File</p>");
        } catch (final Exception e) {
            return false;
        }

    }



    @Test
    public void testClassOverridesAreNotReusedInOtherEvaluationContexts() {

        final StaticApplicationContext applicationContext = applicationContext();

        for (final boolean compiler : new boolean[] { false, true }) {
            for (final String[] expression : EXPRESSIONS) {

                final SpringTemplateEngine templateEngine = new SpringTemplateEngine();
                templateEngine.setTemplateResolver(new StringTemplateResolver());
                templateEngine.setEnableSpringELCompiler(compiler);

                final String description = "compiler=" + compiler + " " + expression[0] + "=" + expression[1];

                Assertions.assertFalse(
                        evaluates(templateEngine, applicationContext, expression[0], expression[1], EvaluationContextType.WITHOUT_OVERRIDES),
                        description);
                for (int i = 0; i < REPETITIONS; i++) {
                    Assertions.assertTrue(
                            evaluates(templateEngine, applicationContext, expression[0], expression[1], EvaluationContextType.WITH_OVERRIDES),
                            description);
                }
                for (int i = 0; i < REPETITIONS; i++) {
                    Assertions.assertFalse(
                            evaluates(templateEngine, applicationContext, expression[0], expression[1], EvaluationContextType.WITHOUT_OVERRIDES),
                            description);
                    Assertions.assertFalse(
                            evaluates(templateEngine, applicationContext, expression[0], expression[1], EvaluationContextType.NONE),
                            description);
                    Assertions.assertTrue(
                            evaluates(templateEngine, applicationContext, expression[0], expression[1], EvaluationContextType.WITH_OVERRIDES),
                            description);
                }

            }
        }

    }

}
