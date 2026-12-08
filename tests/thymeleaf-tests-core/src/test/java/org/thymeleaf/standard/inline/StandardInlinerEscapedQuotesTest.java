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

import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

public class StandardInlinerEscapedQuotesTest {


    private static TemplateEngine[] templateEngines() {
        final TemplateEngine standard = new TemplateEngine();
        standard.setTemplateResolver(new StringTemplateResolver());
        // The additional text processors make the inliners process the inlined expressions, instead of
        // converting them into th:text/th:utext at parsing time
        final TemplateEngine withTextProcessor = new TemplateEngine();
        withTextProcessor.setTemplateResolver(new StringTemplateResolver());
        withTextProcessor.addDialect(new StandardInlinerExecutionModeTest.TextProcessorDialect());
        return new TemplateEngine[] { standard, withTextProcessor };
    }

    private static String process(
            final TemplateEngine templateEngine, final TemplateMode templateMode, final String template) {
        return templateEngine.process(new TemplateSpec(template, templateMode), new Context(Locale.US));
    }

    private static void assertProcessed(
            final TemplateMode templateMode, final String template, final String expected) {
        for (final TemplateEngine templateEngine : templateEngines()) {
            Assertions.assertEquals(expected, process(templateEngine, templateMode, template), template);
        }
    }

    private static void assertInlined(
            final TemplateMode templateMode, final String template, final String expression, final String value) {
        assertProcessed(
                templateMode,
                template.replace("X", expression),
                template.replace("[(X)]", value)
                        .replace(" th:inline=\"javascript\"", "").replace(" th:inline=\"css\"", ""));
    }

    private static String escapeForJavaScript(final String expression) {
        return expression.replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"");
    }

    private static void assertInlined(final String expression, final String value) {
        // In these template modes, backslashes are not unescaped before parsing the inlined expressions
        assertInlined(TemplateMode.HTML, "<p>[(X)]</p>", expression, value);
        assertInlined(TemplateMode.HTML, "<!-- [(X)] -->", expression, value);
        assertInlined(TemplateMode.HTML, "<div><![CDATA[ [(X)] ]]></div>", expression, value);
        assertInlined(TemplateMode.HTML, "<script>var a = '[(X)]';</script>", expression, value);
        assertInlined(TemplateMode.XML, "<a>[(X)]</a>", expression, value);
        assertInlined(TemplateMode.TEXT, "a [(X)] b", expression, value);
        // In these, inlined expressions are JavaScript or CSS-unescaped before parsing, so they are written escaped
        final String escapedExpression = escapeForJavaScript(expression);
        assertInlined(TemplateMode.JAVASCRIPT, "var a = '[(X)]';", escapedExpression, value);
        assertInlined(TemplateMode.CSS, "a { content: '[(X)]'; }", escapedExpression, value);
        assertInlined(
                TemplateMode.HTML, "<script th:inline=\"javascript\">var a = '[(X)]';</script>",
                escapedExpression, value);
        assertInlined(
                TemplateMode.HTML, "<style th:inline=\"css\">a { content: '[(X)]'; }</style>",
                escapedExpression, value);
    }



    @Test
    public void testEscapedApostrophe() {
        assertInlined("${'it\\'s'}", "it's");
        assertInlined("${'xa\\')]'}", "xa')]");
        assertInlined("${'\\''}", "'");
        assertInlined("${'\\'xa'}", "'xa");
        assertInlined("${'xa\\''}", "xa'");
        assertInlined("${'\\'\\''}", "''");
        assertInlined("'\\''", "'");
        assertInlined("'it\\'s'", "it's");
    }


    @Test
    public void testEscapedBackslashes() {
        assertInlined("${'xa\\\\'}", "xa\\");
        assertInlined("${'xa\\\\\\\\'}", "xa\\\\");
        assertInlined("${'xa\\\\' + ')]'}", "xa\\)]");
        assertInlined("${'\\\\'}", "\\");
        assertInlined("${'\\\\\\\\'}", "\\\\");
        assertInlined("'\\\\'", "\\");
    }


    @Test
    public void testEscapedBackslashesAndApostrophe() {
        assertInlined("${'xa\\\\\\'yb'}", "xa\\'yb");
        assertInlined("${'xa\\\\\\\\\\'yb'}", "xa\\\\'yb");
        assertInlined("${'\\\\\\''}", "\\'");
        assertInlined("${'\\'\\\\'}", "'\\");
    }


    @Test
    public void testEscapedDoubleQuote() {
        assertInlined("${\"xa\\\"yb\"}", "xa\"yb");
        assertInlined("${\"xa\\\\\" + ')]'}", "xa\\)]");
        assertInlined("${\"\\\"\"}", "\"");
        assertInlined("${\"\\\\\"}", "\\");
        assertInlined("${'\\'' + \"\\\"\"}", "'\"");
    }


    @Test
    public void testSeveralInlinedExpressions() {
        final String[] expressions = { "${'\\''}", "${'\\\\'}", "${'\\''}" };
        final StringBuilder template = new StringBuilder();
        final StringBuilder escapedTemplate = new StringBuilder();
        for (final String expression : expressions) {
            template.append("[(").append(expression).append(")]");
            escapedTemplate.append("[(").append(escapeForJavaScript(expression)).append(")]");
        }
        assertProcessed(TemplateMode.HTML, "<p>" + template + "</p>", "<p>'\\'</p>");
        assertProcessed(TemplateMode.XML, "<a>" + template + "</a>", "<a>'\\'</a>");
        assertProcessed(TemplateMode.TEXT, template.toString(), "'\\'");
        assertProcessed(TemplateMode.JAVASCRIPT, escapedTemplate.toString(), "'\\'");
        assertProcessed(TemplateMode.CSS, escapedTemplate.toString(), "'\\'");
    }


    @Test
    public void testEscapedInlining() {
        assertProcessed(TemplateMode.HTML, "<p>[[${'it\\'s'}]]</p>", "<p>it&#39;s</p>");
        assertProcessed(TemplateMode.HTML, "<p>[[${'xa\\']]'}]]</p>", "<p>xa&#39;]]</p>");
        assertProcessed(TemplateMode.TEXT, "[[${'it\\'s'}]]", "it&#39;s");
        assertProcessed(TemplateMode.JAVASCRIPT, "var a = [[${\\'it\\\\\\'s\\'}]];", "var a = \"it's\";");
        assertProcessed(
                TemplateMode.HTML, "<script th:inline=\"javascript\">var a = [[${\\'it\\\\\\'s\\'}]];</script>",
                "<script>var a = \"it's\";</script>");
    }


    @Test
    public void testUnescapedDelimitersInJavaScriptAndCSS() {
        // Only the escaped apostrophe is written escaped: after unescaping, \\\' is \'
        assertProcessed(TemplateMode.JAVASCRIPT, "var a = [(${'it\\\\\\'s'})];", "var a = it's;");
        assertProcessed(TemplateMode.CSS, "a { content: [(${'it\\\\\\'s'})]; }", "a { content: it's; }");
        assertProcessed(
                TemplateMode.HTML, "<script th:inline=\"javascript\">var a = [[${'it\\\\\\'s'}]];</script>",
                "<script>var a = \"it's\";</script>");
    }

}
