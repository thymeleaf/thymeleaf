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
package org.thymeleaf.standard.expression;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import ognl.ObjectPropertyAccessor;
import ognl.OgnlContext;
import ognl.OgnlException;
import ognl.OgnlRuntime;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.standard.StandardDialect;
import org.thymeleaf.templateresolver.StringTemplateResolver;


/*
 * Expressions that can be evaluated with shortcuts should give the same results as when evaluated by OGNL, and
 * call the same methods the same number of times, also when the shortcut cannot be used for all of their levels.
 */
public class OGNLShortcutExpressionEvaluationTest {


    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "item.child.name       | child  | getChild, getName",
            "item.child.field      | field  | getChild",
            "item.child.data.text  | data   | getChild, getData, text",
            "item.child.hidden.name | hidden | getChild, getHidden, getName",
            "item.child.type.name  | java.lang.String | getChild, getType",
            "item.child.names.size | 2      | getChild, getNames",
            "iterator.next.text    | first  | next, text",
            "enumeration.nextElement.text | first | text"
    })
    public void testResult(final String expression, final String expected, final String expectedCalls) {
        for (final boolean shortcuts : new boolean[] { true, false }) {
            final TemplateEngine templateEngine = templateEngine(shortcuts);
            for (int i = 0; i < 3; i++) {
                final List<String> calls = new ArrayList<>();
                Assertions.assertEquals(expected, process(templateEngine, "[[${" + expression + "}]]", calls));
                Assertions.assertEquals(expectedCalls, String.join(", ", calls));
            }
        }
    }


    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "child.data.text | data | getChild, getData, text",
            "child.failing   |      | getChild, getFailing"
    })
    public void testSelection(final String expression, final String expected, final String expectedCalls) {
        for (final boolean shortcuts : new boolean[] { true, false }) {
            final TemplateEngine templateEngine = templateEngine(shortcuts);
            for (int i = 0; i < 3; i++) {
                final List<String> calls = new ArrayList<>();
                final String template = "<p th:object=\"${item}\" th:text=\"*{" + expression + "}\">..</p>";
                if (expected != null) {
                    Assertions.assertEquals("<p>" + expected + "</p>", process(templateEngine, template, calls));
                } else {
                    Assertions.assertThrows(Exception.class, () -> process(templateEngine, template, calls));
                }
                Assertions.assertEquals(expectedCalls, String.join(", ", calls));
            }
        }
    }


    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "item.child.failing       | java.lang.IllegalStateException | call 1 | getChild, getFailing",
            "item.child.checked       | java.io.IOException             | call 1 | getChild, getChecked",
            "item.child.error         | java.lang.AssertionError        | call 1 | getChild, getError",
            "item.child.failing.name  | java.lang.IllegalStateException | call 1 | getChild, getFailing",
            "item.child.data.failing  | java.lang.IllegalStateException | failing | getChild, getData",
            "item.child.nothing.name  | ognl.OgnlException              | source is null for getProperty(null, \"name\") | getChild, getNothing",
            "item.child.data.nothing.name | ognl.OgnlException          | source is null for getProperty(null, \"name\") | getChild, getData",
    })
    public void testFailure(
            final String expression, final String expectedClass, final String expectedMessage, final String expectedCalls) {
        for (final boolean shortcuts : new boolean[] { true, false }) {
            final TemplateEngine templateEngine = templateEngine(shortcuts);
            for (int i = 0; i < 3; i++) {
                final List<String> calls = new ArrayList<>();
                Throwable t =
                        Assertions.assertThrows(
                                Exception.class, () -> process(templateEngine, "[[${" + expression + "}]]", calls));
                while (t.getCause() != null) {
                    t = t.getCause();
                }
                Assertions.assertEquals(expectedClass, t.getClass().getName());
                Assertions.assertEquals(expectedMessage, t.getMessage());
                Assertions.assertEquals(expectedCalls, String.join(", ", calls));
            }
        }
    }


    @ParameterizedTest
    @ValueSource(strings = { "item.child.missing", "item.child.data.missing", "item.child.missing.name", "item.child.data.not" })
    public void testNotEvaluable(final String expression) {
        final String expected = failure(templateEngine(false), expression);
        final TemplateEngine templateEngine = templateEngine(true);
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals(expected, failure(templateEngine, expression));
        }
    }




    @Test
    public void testCustomPropertyAccessor() {
        OgnlRuntime.setPropertyAccessor(Custom.class, new CustomPropertyAccessor());
        for (final boolean shortcuts : new boolean[] { true, false }) {
            final TemplateEngine templateEngine = templateEngine(shortcuts);
            for (int i = 0; i < 3; i++) {
                final List<String> calls = new ArrayList<>();
                Assertions.assertEquals("<p>one of Item</p>",
                        process(templateEngine, "<p th:object=\"${item}\" th:text=\"*{child.custom.one}\">..</p>", calls));
                Assertions.assertEquals("getChild, getCustom", String.join(", ", calls));
            }
        }
    }




    private static TemplateEngine templateEngine(final boolean shortcuts) {
        final StandardDialect dialect = new StandardDialect();
        dialect.setVariableExpressionEvaluator(new OGNLVariableExpressionEvaluator(shortcuts));
        final TemplateEngine templateEngine = new TemplateEngine();
        templateEngine.setDialect(dialect);
        templateEngine.setTemplateResolver(new StringTemplateResolver());
        return templateEngine;
    }


    private static String process(final TemplateEngine templateEngine, final String template, final List<String> calls) {
        final Context context = new Context(Locale.US);
        context.setVariable("item", new Item(calls));
        final List<Data> data = Arrays.asList(new Data("first", calls), new Data("second", calls), new Data("third", calls));
        context.setVariable("iterator", new RecordingIterator(data.iterator(), calls));
        context.setVariable("enumeration", Collections.enumeration(data));
        return templateEngine.process(template, context);
    }


    private static String failure(final TemplateEngine templateEngine, final String expression) {
        Throwable t =
                Assertions.assertThrows(
                        Exception.class, () -> process(templateEngine, "[[${" + expression + "}]]", new ArrayList<>()));
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getClass().getName() + ": " + t.getMessage();
    }




    public static final class Item {

        private final List<String> calls;

        Item(final List<String> calls) {
            this.calls = calls;
        }

        public Child getChild() {
            this.calls.add("getChild");
            return new Child(this.calls);
        }

    }


    public static final class Child {

        public final String field = "field";
        private final List<String> calls;

        Child(final List<String> calls) {
            this.calls = calls;
        }

        public String getName() {
            this.calls.add("getName");
            return "child";
        }

        public Data getData() {
            this.calls.add("getData");
            return new Data("data", this.calls);
        }

        public Hidden getHidden() {
            this.calls.add("getHidden");
            return new Hidden(this.calls);
        }

        public Class<?> getType() {
            this.calls.add("getType");
            return String.class;
        }

        public Custom getCustom() {
            this.calls.add("getCustom");
            return new Custom();
        }

        public List<String> getNames() {
            this.calls.add("getNames");
            return Arrays.asList("one", "two");
        }

        public Data getNothing() {
            this.calls.add("getNothing");
            return null;
        }

        public Data getFailing() {
            this.calls.add("getFailing");
            throw new IllegalStateException("call " + Collections.frequency(this.calls, "getFailing"));
        }

        public Data getChecked() throws IOException {
            this.calls.add("getChecked");
            throw new IOException("call " + Collections.frequency(this.calls, "getChecked"));
        }

        public Data getError() {
            this.calls.add("getError");
            throw new AssertionError("call " + Collections.frequency(this.calls, "getError"));
        }

    }


    // Properties without a getter method (get*) can be evaluated by OGNL, but not with shortcuts
    public static final class Data {

        private final String text;
        private final List<String> calls;

        Data(final String text, final List<String> calls) {
            this.text = text;
            this.calls = calls;
        }

        public String text() {
            this.calls.add("text");
            return this.text;
        }

        public Data nothing() {
            return null;
        }

        public Data failing() {
            throw new IllegalStateException("failing");
        }

    }


    public static final class Custom {
    }


    static final class CustomPropertyAccessor extends ObjectPropertyAccessor {

        @Override
        public Object getProperty(final OgnlContext context, final Object target, final Object name) throws OgnlException {
            return name + " of " + context.getRoot().getClass().getSimpleName();
        }

    }


    static final class Hidden {

        private final List<String> calls;

        Hidden(final List<String> calls) {
            this.calls = calls;
        }

        public String getName() {
            this.calls.add("getName");
            return "hidden";
        }

    }


    public static final class RecordingIterator implements java.util.Iterator<Data> {

        private final java.util.Iterator<Data> iterator;
        private final List<String> calls;

        RecordingIterator(final java.util.Iterator<Data> iterator, final List<String> calls) {
            this.iterator = iterator;
            this.calls = calls;
        }

        public boolean hasNext() {
            return this.iterator.hasNext();
        }

        public Data next() {
            this.calls.add("next");
            return this.iterator.next();
        }

    }


}
