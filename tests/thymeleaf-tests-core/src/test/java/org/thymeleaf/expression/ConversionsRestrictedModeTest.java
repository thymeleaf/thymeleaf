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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.context.ExpressionContext;
import org.thymeleaf.standard.expression.FragmentExpression;
import org.thymeleaf.standard.expression.IStandardExpressionParser;
import org.thymeleaf.standard.expression.StandardExpressionObjectFactory;
import org.thymeleaf.standard.expression.StandardExpressions;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.util.ExpressionUtils;

public class ConversionsRestrictedModeTest {

    // Existing class, not in the expression blocklist, but not a allowlisted conversion target either
    private static final String NON_ALLOWLISTED_TYPE = "org.thymeleaf.context.Context";
    private static final String RESTRICTED_MESSAGE = "in a restricted expression execution context";

    private static final TemplateEngine TEMPLATE_ENGINE = new TemplateEngine();


    private static String process(final String template, final TemplateMode templateMode) {
        return TEMPLATE_ENGINE.process(new TemplateSpec(template, templateMode), new Context());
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
    public void testNormalModeIsNotRestrictedToAllowlist() {
        // th:text in HTML executes in NORMAL mode: the allowlist does not apply (the blocklist does)
        final Exception e = Assertions.assertThrows(Exception.class, () ->
                process("<p th:text=\"${#conversions.convert('x','" + NON_ALLOWLISTED_TYPE + "')}\">..</p>", TemplateMode.HTML));
        Assertions.assertFalse(String.valueOf(rootMessage(e)).contains(RESTRICTED_MESSAGE));
        Assertions.assertEquals("<p>23</p>", process("<p th:text=\"${#conversions.convert(23,'String')}\">..</p>", TemplateMode.HTML));
    }


    @Test
    public void testNormalModeBlocklistStillApplies() {
        final Exception e = Assertions.assertThrows(Exception.class, () ->
                process("<p th:text=\"${#conversions.convert('x','java.io.FileOutputStream')}\">..</p>", TemplateMode.HTML));
        Assertions.assertTrue(String.valueOf(rootMessage(e)).contains("is forbidden"));
    }


    @Test
    public void testNormalModeBlocklistAppliesToArrayComponentTypes() {
        final Exception e = Assertions.assertThrows(Exception.class, () ->
                process("<p th:text=\"${#conversions.convert('x','[Ljava.lang.StringBuilder;')}\">..</p>", TemplateMode.HTML));
        Assertions.assertTrue(String.valueOf(rootMessage(e)).contains("is forbidden"));
        final Exception e2 = Assertions.assertThrows(Exception.class, () ->
                process("<p th:text=\"${#conversions.convert('x','[[Ljava.lang.StringBuilder;')}\">..</p>", TemplateMode.HTML));
        Assertions.assertTrue(String.valueOf(rootMessage(e2)).contains("is forbidden"));
    }


    @Test
    public void testRestrictedTextModeAllowsAllowlisted() {
        Assertions.assertEquals("23", process("[[${#conversions.convert(23,'String')}]]", TemplateMode.TEXT).trim());
        Assertions.assertEquals("23", process("[[${#conversions.convert(23,'java.lang.String')}]]", TemplateMode.TEXT).trim());
    }


    @Test
    public void testRestrictedTextModeRefusesNonAllowlisted() {
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                process("[[${#conversions.convert('x','" + NON_ALLOWLISTED_TYPE + "')}]]", TemplateMode.TEXT)));
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                process("[[${#conversions.convert('x','java.io.FileOutputStream')}]]", TemplateMode.TEXT)));
    }


    @Test
    public void testRestrictedGenericAttributeRefusesNonAllowlisted() {
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                process("<div th:data-x=\"${#conversions.convert('x','" + NON_ALLOWLISTED_TYPE + "')}\">..</div>", TemplateMode.HTML)));
    }


    @Test
    public void testRestrictedFragmentOnNonEngineContext() {
        // View-name fragment expressions are executed on non-engine expression contexts (e.g. WebExpressionContext)
        final ExpressionContext context = new ExpressionContext(TEMPLATE_ENGINE.getConfiguration());
        final IStandardExpressionParser parser = StandardExpressions.getExpressionParser(TEMPLATE_ENGINE.getConfiguration());
        final FragmentExpression fragmentExpression =
                (FragmentExpression) parser.parseExpression(
                        context, "~{home :: ${#conversions.convert('x','" + NON_ALLOWLISTED_TYPE + "')}}");
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                FragmentExpression.createExecutedFragmentExpression(context, fragmentExpression)));
    }


    @Test
    public void testRestrictedVariantProvidedByExpressionObjects() {
        final IExpressionObjects expressionObjects =
                new ExpressionContext(TEMPLATE_ENGINE.getConfiguration()).getExpressionObjects();
        final String restrictedName =
                StandardExpressionObjectFactory.CONVERSIONS_EXPRESSION_OBJECT_NAME + IExpressionObjects.RESTRICTED_NAME_MODIFIER;
        Assertions.assertTrue(expressionObjects.containsObject(restrictedName));
        final Conversions normal = (Conversions) expressionObjects.getObject(StandardExpressionObjectFactory.CONVERSIONS_EXPRESSION_OBJECT_NAME);
        final Conversions restricted = (Conversions) expressionObjects.getObject(restrictedName);
        Assertions.assertNotSame(normal, restricted);
        Assertions.assertSame(restricted, expressionObjects.getObject(restrictedName)); // cached
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () -> restricted.convert("x", NON_ALLOWLISTED_TYPE)));
        assertNotRestrictedRefusal(() -> normal.convert("x", NON_ALLOWLISTED_TYPE));
    }


    @Test
    public void testRestrictedAllowlistMatchesExactNames() {
        // Allowed interfaces and java.time classes are allowlisted by their exact name...
        assertNotRestrictedRefusal(() -> process("[[${#conversions.convert('a','java.util.List')}]]", TemplateMode.TEXT));
        assertNotRestrictedRefusal(() -> process("[[${#conversions.convert('2026-09-29','java.time.LocalDate')}]]", TemplateMode.TEXT));
        // ...but other implementations of an allowed interface are not
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                process("[[${#conversions.convert('a','java.util.Vector')}]]", TemplateMode.TEXT)));
    }


    @Test
    public void testRestrictedAllowlistIsExact() {
        Assertions.assertTrue(ExpressionUtils.isTypeAllowedForRestrictedInstantiation("java.lang.String"));
        Assertions.assertTrue(ExpressionUtils.isTypeAllowedForRestrictedInstantiation("java.util.List"));
        Assertions.assertTrue(ExpressionUtils.isTypeAllowedForRestrictedInstantiation("java.time.LocalDate"));
        // Simple names are only resolved by #conversions itself, never matched by the allowlist
        Assertions.assertFalse(ExpressionUtils.isTypeAllowedForRestrictedInstantiation("String"));
        Assertions.assertFalse(ExpressionUtils.isTypeAllowedForRestrictedInstantiation("java.util.Vector"));
        Assertions.assertFalse(ExpressionUtils.isTypeAllowedForRestrictedInstantiation("[Ljava.lang.String;"));
        Assertions.assertFalse(ExpressionUtils.isTypeAllowedForRestrictedInstantiation("java.time.chrono.JapaneseDate"));
    }


    @Test
    public void testUnknownClassNames() {
        // NORMAL mode
        assertCannotConvert("com.example.Missing",
                () -> process("<p th:text=\"${#conversions.convert('x','com.example.Missing')}\">..</p>", TemplateMode.HTML));
        assertCannotConvert("Missing",
                () -> process("<p th:text=\"${#conversions.convert('x','Missing')}\">..</p>", TemplateMode.HTML));
        assertCannotConvert("String[]",
                () -> process("<p th:text=\"${#conversions.convert('x','String[]')}\">..</p>", TemplateMode.HTML));
        assertCannotConvert("java.lang.String[]",
                () -> process("<p th:text=\"${#conversions.convert('x','java.lang.String[]')}\">..</p>", TemplateMode.HTML));
        // RESTRICTED mode: simple names are resolved before being checked
        assertCannotConvert("Missing",
                () -> process("[[${#conversions.convert('x','Missing')}]]", TemplateMode.TEXT));
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                process("[[${#conversions.convert('x','com.example.Missing')}]]", TemplateMode.TEXT)));
    }


    @Test
    public void testSimpleNamesResolvedAsJavaLang() {
        Assertions.assertEquals("<p>23</p>", process("<p th:text=\"${#conversions.convert(23,'String')}\">..</p>", TemplateMode.HTML));
        Assertions.assertEquals("23", process("[[${#conversions.convert(23,'String')}]]", TemplateMode.TEXT).trim());
        // The resolved class is checked by its full name
        final Exception e = Assertions.assertThrows(Exception.class, () ->
                process("<p th:text=\"${#conversions.convert('x','StringBuilder')}\">..</p>", TemplateMode.HTML));
        Assertions.assertTrue(String.valueOf(rootMessage(e)).contains("\"java.lang.StringBuilder\" cannot be used"), rootMessage(e));
        Assertions.assertTrue(String.valueOf(rootMessage(e)).contains("is forbidden"), rootMessage(e));
        assertRestrictedRefusal(Assertions.assertThrows(Exception.class, () ->
                process("[[${#conversions.convert('x','StringBuilder')}]]", TemplateMode.TEXT)));
    }


    private static void assertCannotConvert(final String className, final Runnable runnable) {
        final Exception e = Assertions.assertThrows(Exception.class, runnable::run);
        Throwable t = e;
        while (t != null && !(t instanceof IllegalArgumentException)) {
            t = t.getCause();
        }
        Assertions.assertNotNull(t, "Expected IllegalArgumentException, but got: " + rootMessage(e));
        Assertions.assertEquals("Cannot convert to class '" + className + "'", t.getMessage());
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

}
