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
package org.thymeleaf.standard.processor;

import java.util.Collections;
import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;


public class StandardSwitchTagProcessorTest {


    public static final class Counter {

        private int count = 0;

        public int next() {
            return ++this.count;
        }

        public int getCount() {
            return this.count;
        }

    }


    public static final class Item {

        private final String type;

        public Item(final String type) {
            this.type = type;
        }

        public String getType() {
            return this.type;
        }

    }


    private static String process(final String template, final String name, final Object value) {
        final TemplateEngine engine = new TemplateEngine();
        return engine.process(
                new TemplateSpec(template, TemplateMode.HTML),
                new Context(Locale.ENGLISH, Collections.<String,Object>singletonMap(name, value)));
    }



    @Test
    public void testSwitchExpressionEvaluatedOnce() {
        final Counter counter = new Counter();
        Assertions.assertEquals(
                "<div><p>one</p></div>",
                process(
                        "<div th:switch=\"${counter.next()}\">" +
                        "<p th:case=\"5\">five</p><p th:case=\"6\">six</p><p th:case=\"1\">one</p>" +
                        "<p th:case=\"*\">other</p></div>",
                        "counter", counter));
        Assertions.assertEquals(1, counter.getCount());
    }


    @Test
    public void testSwitchExpressionNotEvaluatedWithoutCases() {
        final Counter counter = new Counter();
        Assertions.assertEquals(
                "<div><p>other</p></div>",
                process(
                        "<div th:switch=\"${counter.next()}\"><p th:case=\"*\">other</p></div>",
                        "counter", counter));
        Assertions.assertEquals(0, counter.getCount());
    }


    @Test
    public void testSwitchExpressionEvaluatedForEachIteration() {
        final Counter counter = new Counter();
        Assertions.assertEquals(
                "<div><p>one</p></div><div><p>two</p></div><div><p>other</p></div>",
                process(
                        "<div th:each=\"i : ${ {1,2,3} }\" th:switch=\"${counter.next()}\">" +
                        "<p th:case=\"1\">one</p><p th:case=\"2\">two</p><p th:case=\"*\">other</p></div>",
                        "counter", counter));
        Assertions.assertEquals(3, counter.getCount());
    }


    @Test
    public void testSwitchWithLocalVariableInSameElement() {
        Assertions.assertEquals(
                "<div><p>two</p></div>",
                process(
                        "<div th:switch=\"${x}\" th:with=\"x=${value + 1}\">" +
                        "<p th:case=\"1\">one</p><p th:case=\"2\">two</p></div>",
                        "value", Integer.valueOf(1)));
    }


    @Test
    public void testSwitchWithSelectionTargetInSameElement() {
        Assertions.assertEquals(
                "<div><p>b</p></div>",
                process(
                        "<div th:switch=\"*{type}\" th:object=\"${item}\">" +
                        "<p th:case=\"'a'\">a</p><p th:case=\"'b'\">b</p></div>",
                        "item", new Item("b")));
    }

}
