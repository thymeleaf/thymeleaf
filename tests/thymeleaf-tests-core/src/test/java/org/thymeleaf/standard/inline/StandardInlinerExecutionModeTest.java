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

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.context.ITemplateContext;
import org.thymeleaf.dialect.AbstractProcessorDialect;
import org.thymeleaf.model.IText;
import org.thymeleaf.processor.IProcessor;
import org.thymeleaf.processor.text.AbstractTextProcessor;
import org.thymeleaf.processor.text.ITextStructureHandler;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

public class StandardInlinerExecutionModeTest {

    // Evaluates to true in non-restricted mode, forbidden in restricted mode
    private static final String EXP = "${#ctx != null}";
    private static final String OK_EXP = "${'aa' + 'bb'}";


    // Additional text processors prevent inlined expressions from being converted into th:text/th:utext at
    // parsing time, so that they are processed by the inliners themselves
    public static class TextProcessorDialect extends AbstractProcessorDialect {

        public TextProcessorDialect() {
            super("textprocessor", "textprocessor", 1000);
        }

        public Set<IProcessor> getProcessors(final String dialectPrefix) {
            final Set<IProcessor> processors = new HashSet<>();
            for (final TemplateMode templateMode : TemplateMode.values()) {
                if (templateMode != TemplateMode.RAW) {
                    processors.add(new AbstractTextProcessor(templateMode, 1000) {
                        @Override
                        protected void doProcess(
                                final ITemplateContext context, final IText text,
                                final ITextStructureHandler structureHandler) {
                            // Nothing to do
                        }
                    });
                }
            }
            return processors;
        }

    }


    private static TemplateEngine[] templateEngines() {
        final TemplateEngine standard = new TemplateEngine();
        standard.setTemplateResolver(new StringTemplateResolver());
        final TemplateEngine withTextProcessor = new TemplateEngine();
        withTextProcessor.setTemplateResolver(new StringTemplateResolver());
        withTextProcessor.addDialect(new TextProcessorDialect());
        return new TemplateEngine[] { standard, withTextProcessor };
    }

    private static String output(final String template, final String value) {
        return template.replace("[[X]]", value).replace("[(X)]", value);
    }

    private static String process(final TemplateEngine templateEngine, final TemplateMode templateMode, final String template) {
        return templateEngine.process(new TemplateSpec(template, templateMode), new Context(Locale.US));
    }

    private static void assertRestricted(final TemplateMode templateMode, final String template) {
        for (final TemplateEngine templateEngine : templateEngines()) {
            final Exception e = Assertions.assertThrows(Exception.class, () ->
                    process(templateEngine, templateMode, template.replace("X", EXP)));
            Throwable t = e;
            while (t != null && (t.getMessage() == null || !t.getMessage().contains("is forbidden in this context"))) {
                t = t.getCause();
            }
            Assertions.assertNotNull(t, "Expected a restricted mode error for " + template + ", but got: " + e);
            Assertions.assertEquals(output(template, "aabb"),
                    process(templateEngine, templateMode, template.replace("X", OK_EXP)));
        }
    }

    private static void assertNotRestricted(final TemplateMode templateMode, final String template) {
        for (final TemplateEngine templateEngine : templateEngines()) {
            Assertions.assertEquals(output(template, "true"),
                    process(templateEngine, templateMode, template.replace("X", EXP)));
        }
    }



    @Test
    public void testHTML() {
        assertNotRestricted(TemplateMode.HTML, "<p>[[X]]</p>");
        assertRestricted(TemplateMode.HTML, "<p>[(X)]</p>");
        assertNotRestricted(TemplateMode.HTML, "<!-- [[X]] -->");
        assertRestricted(TemplateMode.HTML, "<!-- [(X)] -->");
        assertNotRestricted(TemplateMode.HTML, "<div><![CDATA[ [[X]] ]]></div>");
        assertRestricted(TemplateMode.HTML, "<div><![CDATA[ [(X)] ]]></div>");
        assertNotRestricted(TemplateMode.HTML, "<script>var a = [[X]];</script>");
        assertRestricted(TemplateMode.HTML, "<script>var a = [(X)];</script>");
    }


    @Test
    public void testXML() {
        assertNotRestricted(TemplateMode.XML, "<a>[[X]]</a>");
        assertRestricted(TemplateMode.XML, "<a>[(X)]</a>");
        assertNotRestricted(TemplateMode.XML, "<a><!-- [[X]] --></a>");
        assertRestricted(TemplateMode.XML, "<a><!-- [(X)] --></a>");
        assertNotRestricted(TemplateMode.XML, "<a><![CDATA[ [[X]] ]]></a>");
        assertRestricted(TemplateMode.XML, "<a><![CDATA[ [(X)] ]]></a>");
    }


    @Test
    public void testText() {
        assertRestricted(TemplateMode.TEXT, "a [[X]] b");
        assertRestricted(TemplateMode.TEXT, "a [(X)] b");
    }


    @Test
    public void testLinkParameters() {
        final String link = "@{a(p=" + EXP + ")}";
        final String okLink = "@{a(p=" + OK_EXP + ")}";
        final String[][] restricted = {
                { "HTML", "<p>[(L)]</p>" }, { "HTML", "<!-- [(L)] -->" }, { "HTML", "<div><![CDATA[ [(L)] ]]></div>" },
                { "XML", "<a>[(L)]</a>" }, { "XML", "<a><!-- [(L)] --></a>" }, { "XML", "<a><![CDATA[ [(L)] ]]></a>" },
                { "TEXT", "a [[L]] b" }, { "TEXT", "a [(L)] b" },
                { "JAVASCRIPT", "var a = '[(L)]';" }, { "CSS", "a { b: '[(L)]'; }" } };
        for (final String[] c : restricted) {
            final TemplateMode templateMode = TemplateMode.valueOf(c[0]);
            final String template = c[1].replace("L", link);
            for (final TemplateEngine templateEngine : templateEngines()) {
                final Exception e = Assertions.assertThrows(Exception.class, () ->
                        process(templateEngine, templateMode, template));
                Throwable t = e;
                while (t != null && (t.getMessage() == null || !t.getMessage().contains("is forbidden in this context"))) {
                    t = t.getCause();
                }
                Assertions.assertNotNull(t, "Expected a restricted mode error for " + template + ", but got: " + e);
                Assertions.assertEquals(c[1].replace("[[L]]", "a?p=aabb").replace("[(L)]", "a?p=aabb"),
                        process(templateEngine, templateMode, c[1].replace("L", okLink)));
            }
        }
        final String[][] notRestricted = {
                { "HTML", "<p>[[L]]</p>" }, { "HTML", "<!-- [[L]] -->" }, { "XML", "<a>[[L]]</a>" } };
        for (final String[] c : notRestricted) {
            for (final TemplateEngine templateEngine : templateEngines()) {
                Assertions.assertEquals(c[1].replace("[[L]]", "a?p=true"),
                        process(templateEngine, TemplateMode.valueOf(c[0]), c[1].replace("L", link)));
            }
        }
    }


    @Test
    public void testJavaScriptAndCSS() {
        assertNotRestricted(TemplateMode.JAVASCRIPT, "var a = [[X]];");
        assertRestricted(TemplateMode.JAVASCRIPT, "var a = [(X)];");
        assertNotRestricted(TemplateMode.CSS, "a { b: [[X]]; }");
        assertRestricted(TemplateMode.CSS, "a { b: [(X)]; }");
    }

}
