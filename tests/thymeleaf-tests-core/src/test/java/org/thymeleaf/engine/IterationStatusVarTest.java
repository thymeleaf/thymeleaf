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
package org.thymeleaf.engine;

import java.io.StringWriter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.IThrottledTemplateProcessor;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.templatemode.TemplateMode;

public final class IterationStatusVarTest {

    private static final String TEMPLATE =
            "<div>\n" +
            "  <p th:each=\"e : ${items}\">[(${e})]:[(${eStat.index})]:[(${eStat.count})]:[(${eStat.size})]:" +
            "[(${eStat.first})]:[(${eStat.last})]</p>\n" +
            "</div>";

    private static final List<String> VALUES = Arrays.asList("a", "b", "c");




    @Test
    public void testKnownSize() {
        final String expected = expected("3", "a", "b", "c");
        check(expected, () -> VALUES);
        check(expected, () -> VALUES.toArray());
    }


    @Test
    public void testUnknownSize() {
        final String expected = expected("", "a", "b", "c");
        check(expected, () -> VALUES.iterator());
        check(expected, () -> (Iterable<String>) () -> VALUES.iterator());
        check(expected, () -> Collections.enumeration(VALUES));
        check(expected, () -> VALUES.stream());
    }


    @Test
    public void testUnknownSizeSingleElement() {
        final List<String> values = Collections.singletonList("a");
        final String expected = expected("", "a");
        check(expected, () -> values.iterator());
        check(expected, () -> (Iterable<String>) () -> values.iterator());
        check(expected, () -> Collections.enumeration(values));
        check(expected, () -> values.stream());
        check(expected("1", "a"), () -> values);
    }


    @Test
    public void testUnknownSizeNoElements() {
        final List<String> values = Collections.emptyList();
        final String expected = "<div>\n  \n</div>";
        check(expected, () -> values.iterator());
        check(expected, () -> (Iterable<String>) () -> values.iterator());
        check(expected, () -> Collections.enumeration(values));
        check(expected, () -> values.stream());
        check(expected, () -> values);
    }


    @Test
    public void testSingleObject() {
        check(expected("1", "a"), () -> "a");
    }


    @Test
    public void testLastWithoutSizeOrNextElement() {
        // Status variable of a data-driven iteration: no size, and whether there are more elements is not known
        final IterationStatusVar status = new IterationStatusVar();
        status.index = 0;
        status.current = "a";
        final TemplateProcessingException e =
                Assertions.assertThrows(TemplateProcessingException.class, status::isLast);
        Assertions.assertTrue(e.getMessage().startsWith("Cannot determine whether this is the last iteration"));
    }




    private static String expected(final String size, final String... values) {
        final StringBuilder strBuilder = new StringBuilder("<div>\n");
        for (int i = 0; i < values.length; i++) {
            strBuilder.append("  <p>").append(values[i]).append(':').append(i).append(':').append(i + 1)
                    .append(':').append(size).append(':').append(i == 0).append(':').append(i == values.length - 1)
                    .append("</p>\n");
        }
        return strBuilder.append("</div>").toString();
    }


    private static void check(final String expected, final Supplier<Object> items) {

        final TemplateEngine templateEngine = new TemplateEngine();
        final TemplateSpec templateSpec = new TemplateSpec(TEMPLATE, TemplateMode.HTML);

        final Context context = new Context();
        context.setVariable("items", items.get());
        Assertions.assertEquals(expected, templateEngine.process(templateSpec, context));

        // Throttled processing, stopping execution (and resuming it) at every possible point of each iteration
        for (int chunkSize = 1; chunkSize <= expected.length(); chunkSize++) {
            context.setVariable("items", items.get());
            final IThrottledTemplateProcessor processor = templateEngine.processThrottled(templateSpec, context);
            final StringWriter writer = new StringWriter();
            while (!processor.isFinished()) {
                processor.process(chunkSize, writer);
            }
            Assertions.assertEquals(expected, writer.toString(), "Throttled with chunk size " + chunkSize);
        }

    }

}
