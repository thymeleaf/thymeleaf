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
package org.thymeleaf.templateparser.text;

import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;

public class CommentProcessorTextHandlerTest {


    private static String process(final TemplateMode templateMode, final String template) {
        return new TemplateEngine().process(new TemplateSpec(template, templateMode), new Context(Locale.US));
    }

    private static void assertDefaultValueReplaced(final String defaultValue) {
        Assertions.assertEquals(
                "var a = \"v\";\nvar b = 'yb';",
                process(TemplateMode.JAVASCRIPT, "var a = /*[[${'v'}]]*/ " + defaultValue + ";\nvar b = 'yb';"),
                defaultValue);
        Assertions.assertEquals(
                "<script>var a = \"v\", b = 'yb';</script>",
                process(TemplateMode.HTML,
                        "<script th:inline=\"javascript\">var a = /*[[${'v'}]]*/ " + defaultValue + ", b = 'yb';</script>"),
                defaultValue);
        Assertions.assertEquals(
                "a { content: v; }\nb { content: 'yb'; }",
                process(TemplateMode.CSS, "a { content: /*[[${'v'}]]*/ " + defaultValue + "; }\nb { content: 'yb'; }"),
                defaultValue);
    }



    @Test
    public void testDefaultValues() {
        assertDefaultValueReplaced("'xa'");
        assertDefaultValueReplaced("\"xa\"");
        assertDefaultValueReplaced("''");
        assertDefaultValueReplaced("12");
    }


    @Test
    public void testDefaultValuesWithEndCharactersInLiterals() {
        assertDefaultValueReplaced("'a;b'");
        assertDefaultValueReplaced("'a,b)c]d}e//f'");
        assertDefaultValueReplaced("\"a;b\"");
        assertDefaultValueReplaced("'x\\';y'");
        assertDefaultValueReplaced("'x\\\\\\\\\\';y'");
        assertDefaultValueReplaced("\"x\\\";y\"");
        assertDefaultValueReplaced("'a\\\nb'");
    }


    @Test
    public void testDefaultValuesWithEscapedQuotes() {
        assertDefaultValueReplaced("'x\\'s'");
        assertDefaultValueReplaced("'\\''");
        assertDefaultValueReplaced("'x\\\\\\'s'");
        assertDefaultValueReplaced("\"x\\\"s\"");
    }


    @Test
    public void testDefaultValuesWithEscapedBackslashes() {
        assertDefaultValueReplaced("'xa\\\\'");
        assertDefaultValueReplaced("'\\\\'");
        assertDefaultValueReplaced("'xa\\\\\\\\'");
        assertDefaultValueReplaced("'\\\\\\''");
        assertDefaultValueReplaced("\"xa\\\\\"");
        assertDefaultValueReplaced("['xa\\\\', 'yb']");
        assertDefaultValueReplaced("{a: 'xa\\\\'}");
        assertDefaultValueReplaced("{'k\\\\': ['b\\\\', 'c;']}");
        assertDefaultValueReplaced("'a\"b\\\\'");
        assertDefaultValueReplaced("\"a'b\\\\\"");
        assertDefaultValueReplaced("'xa\\\\;'");
    }


    @Test
    public void testSeveralDefaultValues() {
        Assertions.assertEquals(
                "var a = \"v\", b = \"w\";\nvar c = 'yb';",
                process(TemplateMode.JAVASCRIPT,
                        "var a = /*[[${'v'}]]*/ 'xa\\\\', b = /*[[${'w'}]]*/ 'yb\\\\';\nvar c = 'yb';"));
        Assertions.assertEquals(
                "f(\"v\", 2);\nvar c = 'yb';",
                process(TemplateMode.JAVASCRIPT, "f(/*[[${'v'}]]*/ 'xa\\\\', 2);\nvar c = 'yb';"));
    }


    @Test
    public void testDefaultValueWithUnescapedInlining() {
        Assertions.assertEquals(
                "var a = v;\nvar b = 'yb';",
                process(TemplateMode.JAVASCRIPT, "var a = /*[(${'v'})]*/ 'xa\\\\';\nvar b = 'yb';"));
    }


    @Test
    public void testDefaultValueAtEndOfText() {
        Assertions.assertEquals(
                "var a = \"v\"", process(TemplateMode.JAVASCRIPT, "var a = /*[[${'v'}]]*/ 'xa\\\\'"));
    }

}
