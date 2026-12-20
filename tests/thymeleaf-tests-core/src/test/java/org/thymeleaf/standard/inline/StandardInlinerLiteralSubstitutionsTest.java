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
package org.thymeleaf.standard.inline;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.messageresolver.StandardMessageResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

public class StandardInlinerLiteralSubstitutionsTest {


    private static final TemplateEngine[] TEMPLATE_ENGINES = templateEngines();


    private static TemplateEngine[] templateEngines() {
        // The additional text processors make the inliners process the inlined expressions, instead of
        // converting them into th:text/th:utext at parsing time
        final TemplateEngine withTextProcessor = templateEngine();
        withTextProcessor.addDialect(new StandardInlinerExecutionModeTest.TextProcessorDialect());
        return new TemplateEngine[] { templateEngine(), withTextProcessor };
    }

    private static TemplateEngine templateEngine() {
        final StandardMessageResolver messageResolver = new StandardMessageResolver();
        messageResolver.addDefaultMessage("msg", "message {0}");
        final TemplateEngine templateEngine = new TemplateEngine();
        templateEngine.setTemplateResolver(new StringTemplateResolver());
        templateEngine.setMessageResolver(messageResolver);
        return templateEngine;
    }

    private static Context context() {
        final Context context = new Context(Locale.US);
        context.setVariable("a", "A");
        context.setVariable("b", Boolean.TRUE);
        context.setVariable("list", Arrays.asList("zero", "one"));
        context.setVariable("indexes", Arrays.asList(1, 0));
        context.setVariable("map", Collections.singletonMap("k", "value"));
        return context;
    }

    private static String process(
            final TemplateEngine templateEngine, final TemplateMode templateMode, final String template) {
        return templateEngine.process(new TemplateSpec(template, templateMode), context());
    }

    private static void assertProcessed(
            final TemplateMode templateMode, final String template, final String expected) {
        for (final TemplateEngine templateEngine : TEMPLATE_ENGINES) {
            Assertions.assertEquals(expected, process(templateEngine, templateMode, template), template);
        }
    }

    private static String escapeForAttribute(final String expression) {
        return expression.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;");
    }

    private static String escapeForJavaScript(final String expression) {
        return expression.replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"");
    }

    // Inlined expressions should give the same result as in an attribute, wherever they are and whatever surrounds them
    private static void assertInlined(final String expression, final String value) {

        Assertions.assertEquals(
                "<p>" + value + "</p>",
                process(
                        TEMPLATE_ENGINES[0], TemplateMode.HTML,
                        "<p th:utext=\"" + escapeForAttribute(expression) + "\">x</p>"),
                expression);

        for (final String[] surroundings : new String[][] {
                { "", "" }, { "a ", " b" }, { "it's ", "" }, { "", " it's" }, { "\"", "\"" }, { "a | ", " | b" },
                { "", " | it's | b" }, { "[ ", " ]" }, { "{", "}" } }) {
            final String text = surroundings[0] + "[(" + expression + ")]" + surroundings[1];
            final String result = surroundings[0] + value + surroundings[1];
            assertProcessed(TemplateMode.HTML, "<p>" + text + "</p>", "<p>" + result + "</p>");
            assertProcessed(TemplateMode.HTML, "<!-- " + text + " -->", "<!-- " + result + " -->");
            assertProcessed(TemplateMode.XML, "<a>" + text + "</a>", "<a>" + result + "</a>");
            assertProcessed(TemplateMode.TEXT, text, result);
        }

        assertProcessed(
                TemplateMode.HTML, "<p>[(" + expression + ")] and [(" + expression + ")] and [(${a})]</p>",
                "<p>" + value + " and " + value + " and A</p>");

        final String escapedExpression = escapeForJavaScript(expression);
        assertProcessed(TemplateMode.JAVASCRIPT, "var a = '[(" + escapedExpression + ")]';", "var a = '" + value + "';");
        assertProcessed(
                TemplateMode.CSS, "a { content: '[(" + escapedExpression + ")]'; }", "a { content: '" + value + "'; }");
        assertProcessed(
                TemplateMode.HTML, "<script th:inline=\"javascript\">var a = '[(" + escapedExpression + ")]';</script>",
                "<script>var a = '" + value + "';</script>");

    }

    private static void assertNotChanged(final TemplateMode templateMode, final String template) {
        assertProcessed(templateMode, template, template);
    }

    private static void assertNotParseable(final String expression) {
        for (final TemplateEngine templateEngine : TEMPLATE_ENGINES) {
            Throwable t =
                    Assertions.assertThrows(
                            Exception.class,
                            () -> process(templateEngine, TemplateMode.HTML, "<p>[(" + expression + ")] [(${a})]</p>"));
            while (t.getCause() != null) {
                t = t.getCause();
            }
            Assertions.assertTrue(
                    t.getMessage().contains("Could not parse as expression: \"" + expression + "\""), t.getMessage());
        }
    }



    @Test
    public void testQuotesInLiteralSubstitutions() {
        assertInlined("|it's|", "it's");
        assertInlined("|'|", "'");
        assertInlined("|it's ${a}|", "it's A");
        assertInlined("|${a}'s|", "A's");
        assertInlined("|a \" b|", "a \" b");
        assertInlined("|${a}\"|", "A\"");
        assertInlined("|it's \" ${a}|", "it's \" A");
        assertInlined("|'a' it's|", "'a' it's");
        assertInlined("|${a}'${a}\"${a}|", "A'A\"A");
    }


    @Test
    public void testQuotesInLiteralSubstitutionsWithOtherExpressions() {
        assertInlined("|it's | + ${a}", "it's A");
        assertInlined("|it's | + 'b'", "it's b");
        assertInlined("'b ' + |it's|", "b it's");
        assertInlined("|it's | + 'it\\'s'", "it's it's");
        assertInlined("${b} ? |it's| : 'no'", "it's");
        assertInlined("${!b} ? 'no' : |it's|", "it's");
        assertInlined("${!b} ?: |it's|", "false");
        assertInlined("(|it's | + (|${a}|))", "it's A");
        assertInlined("|it's ${a + ' isn\\'t'}|", "it's A isn't");
        assertInlined("|it's ${'|'} ${\"|\"}|", "it's | |");
        assertInlined("|it's ${b || !b}|", "it's true");
        assertInlined("|it's ${1 | 2}|", "it's 3");
        assertInlined("|it's ${map.k}|", "it's value");
        assertInlined("|it's ${{a}}|", "it's A");
        assertInlined("|it's #{msg('x')}|", "it's message x");
        assertInlined("|it's @{http://h/x(q='y')}|", "it's http://h/x?q=y");
        assertInlined("|it's | + |${a}\"|", "it's A\"");
    }


    @Test
    public void testSeveralInlinedExpressions() {
        assertProcessed(
                TemplateMode.HTML, "<p>[[|it's|]] and [[|that's|]]</p>", "<p>it&#39;s and that&#39;s</p>");
        assertProcessed(
                TemplateMode.HTML, "<p>[[|it's|]] [(${a})] [[|\"|]] [(|it's|)]</p>", "<p>it&#39;s A &quot; it's</p>");
        assertProcessed(
                TemplateMode.HTML, "<p>[(|it's|)]\n  [(|it's|)]\n  [(${a})]</p>", "<p>it's\n  it's\n  A</p>");
        assertProcessed(
                TemplateMode.JAVASCRIPT, "var a = /*[[|it's ${a}|]]*/ 'x'; var b = /*[[${a}]]*/ 'y';",
                "var a = \"it's A\"; var b = \"A\";");
    }


    @Test
    public void testClosingCharactersInOtherExpressions() {
        assertProcessed(TemplateMode.HTML, "<p>[[${b} ? |it's| : ~{x :: p[a[0]]}]]</p>", "<p>it&#39;s</p>");
        assertProcessed(TemplateMode.HTML, "<p>[[|it's | + ${list[indexes[0]]}]]</p>", "<p>it&#39;s one</p>");
        assertProcessed(TemplateMode.HTML, "<p>[[|it's ]] ${list[indexes[0]]}|]]</p>", "<p>it&#39;s ]] one</p>");
    }


    // Everything in this test already worked before quotes in literal substitutions were supported in inlined expressions
    @Test
    public void testOtherValidExpressions() {

        // Literal substitutions with paired or escaped quotes, and with the characters that end structures
        assertInlined("|a|", "a");
        assertInlined("|${a} b|", "A b");
        assertInlined("|${a}| + |${a}|", "AA");
        assertInlined("|'a'|", "'a'");
        assertInlined("|\"a\"|", "\"a\"");
        assertInlined("|a ')]' b|", "a ')]' b");
        assertInlined("|a ' ${a} )] ' b|", "a ' A )] ' b");
        assertInlined("|a ' ${'x'} )] ' b|", "a ' x )] ' b");
        assertInlined("|it's| + |)] it's|", "it's)] it's");
        assertInlined("|a \" b| + |)] \" c|", "a \" b)] \" c");
        assertInlined("|it's| + ${list[(0)]} + |'|", "it'szero'");
        assertInlined("|\\'|", "\\'");
        assertInlined("|${a}", "A");

        // Quotes in literal substitutions at different levels
        assertInlined("|a\"| + @{http://h/x(q=|\"|)}", "a\"http://h/x?q=%22");
        assertInlined("@{http://h/x(q=|'|,r=|'|)}", "http://h/x?q='&r='");
        assertInlined("@{http://h/x(q='y',r=|z|)}", "http://h/x?q=y&r=z");

        // Vertical bars which do not delimit literal substitutions
        assertInlined("'|'", "|");
        assertInlined("'a|b' + |c|", "a|bc");
        assertInlined("${'|'}", "|");
        assertInlined("${\"|\"} + |c|", "|c");
        assertInlined("${b || !b}", "true");
        assertInlined("${b || !b} ? 'x' : |y|", "x");
        assertInlined("${!b || !b} ? 'x' : 'it\\'s |'", "it's |");
        assertInlined("${'|' + \"'\"}", "|'");
        assertInlined("@{http://h/x(q='a|b')}", "http://h/x?q=a%7Cb");

        // Braces
        assertInlined("${'{ }'} + '|\\''", "{ }|'");
        assertInlined("${'{ }'} + |a|", "{ }a");
        assertInlined("|{ ${a} }|", "{ A }");
        assertInlined("|} ${a} {|", "} A {");
        assertInlined("|$ { # @|", "$ { # @");

        // Literals and other expressions
        assertInlined("'a )] b'", "a )] b");
        assertInlined("'\"'", "\"");
        assertInlined("${\"'\"}", "'");
        assertInlined("${\"')]\"} + 'a'", "')]a");
        assertInlined("${'\\')]'}", "')]");
        assertInlined("${list[0]} + ${map[\"k\"]}", "zerovalue");
        assertInlined("#{msg('it\\'s')}", "message it's");
        assertInlined("#{msg(${a})}", "message A");
        assertInlined("${b} ? 'it\\'s' : 'isn\\'t'", "it's");
        assertInlined("1 + 2", "3");

    }


    @Test
    public void testCombinations() {

        // Both the expressions and their values, none of them with more than one operand
        final String[][] operands = {
                { "'x'", "x" }, { "'it\\'s'", "it's" }, { "'|'", "|" }, { "'\"'", "\"" }, { "${a}", "A" },
                { "${a + '|'}", "A|" }, { "${'{ }'}", "{ }" }, { "${b || !b}", "true" }, { "|y|", "y" },
                { "|it's|", "it's" }, { "|\"${a}|", "\"A" }, { "|'${a + 'z'}'|", "'Az'" }, { "|${a}{'|", "A{'" },
                { "#{msg('w')}", "message w" } };

        final List<String[]> expressions = new ArrayList<>();
        for (final String[] first : operands) {
            for (final String[] second : operands) {
                expressions.add(new String[] { first[0] + " + " + second[0], first[1] + second[1] });
                expressions.add(new String[] { "${b} ? " + first[0] + " : " + second[0], first[1] });
                expressions.add(new String[] { "(${!b} ? " + first[0] + " : " + second[0] + ")", second[1] });
                for (final String[] third : operands) {
                    expressions.add(
                            new String[] {
                                    first[0] + " + " + second[0] + " + " + third[0], first[1] + second[1] + third[1] });
                }
            }
        }

        for (final String[] expression : expressions) {
            final String inlined = "[(" + expression[0] + ")]";
            assertProcessed(
                    TemplateMode.TEXT, "it's " + inlined + " | " + inlined + " it's [(${a})]",
                    "it's " + expression[1] + " | " + expression[1] + " it's A");
        }

    }


    @Test
    public void testExpressionsNotValid() {
        assertNotParseable("|a");
        assertNotParseable("a | b");
        assertNotParseable("||");
        assertNotParseable("|it's| it");
        assertNotParseable("|it's| + 'a");
        assertNotChanged(TemplateMode.HTML, "<p>[(|it's)]</p>");
        assertNotChanged(TemplateMode.HTML, "<p>[('a)]</p>");
        assertNotChanged(TemplateMode.HTML, "<p>[(|it's|</p>");
        assertNotChanged(TemplateMode.HTML, "<p>[(|it's|]]</p>");
        assertNotChanged(TemplateMode.TEXT, "[[page|it's here]] and more");
    }


    private static String errorLocation(
            final TemplateEngine templateEngine, final TemplateMode templateMode, final String template) {
        Throwable t =
                Assertions.assertThrows(Exception.class, () -> process(templateEngine, templateMode, template));
        while (t.getCause() != null) {
            t = t.getCause();
        }
        Assertions.assertTrue(t.getMessage().startsWith("Could not parse as expression: \"a | b\""), t.getMessage());
        return t.getMessage().substring(t.getMessage().lastIndexOf(" - line "));
    }


    @Test
    public void testErrorLocation() {
        final String template = "<p>a\n[(|it's\n b|)]\n  [(|it's|)] [(a | b)]</p>";
        for (final TemplateEngine templateEngine : TEMPLATE_ENGINES) {
            for (final TemplateMode templateMode :
                    new TemplateMode[] { TemplateMode.HTML, TemplateMode.XML, TemplateMode.TEXT }) {
                final String location = errorLocation(templateEngine, templateMode, template);
                Assertions.assertTrue(location.contains("line 4,"), location);
                Assertions.assertEquals(
                        errorLocation(templateEngine, templateMode, template.replace("it's", "itXs")), location);
            }
        }
    }

}
