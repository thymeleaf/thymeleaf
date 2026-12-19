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

import java.io.ByteArrayOutputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.IThrottledTemplateProcessor;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.context.ITemplateContext;
import org.thymeleaf.dialect.AbstractProcessorDialect;
import org.thymeleaf.model.IModel;
import org.thymeleaf.model.ITemplateEnd;
import org.thymeleaf.model.ITemplateStart;
import org.thymeleaf.processor.IProcessor;
import org.thymeleaf.processor.templateboundaries.AbstractTemplateBoundariesProcessor;
import org.thymeleaf.processor.templateboundaries.ITemplateBoundariesStructureHandler;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;


public final class ThrottledTemplateProcessorTest {

    private static final String TEMPLATE = "<div th:with=\"a=${name}\"><p th:text=\"${a}\">...</p></div>";
    private static final String TEMPLATE_RESULT = "<div><p>World</p></div>";

    private static final String INSERTED =
            "<ul th:with=\"b=${name}\"><li th:each=\"item : ${items}\" th:text=\"${b + item}\">...</li></ul><hr>";
    private static final String INSERTED_RESULT = "<ul><li>World1</li><li>World2</li></ul><hr>";



    @Test
    public void testNoInsertion() {
        check(null, false, false, false, TEMPLATE_RESULT);
    }


    @Test
    public void testTextInsertedAtTemplateEnd() {
        check("some text", false, false, true, TEMPLATE_RESULT + "some text");
    }


    @Test
    public void testModelInsertedAtTemplateEnd() {
        check(INSERTED, true, false, true, TEMPLATE_RESULT + INSERTED_RESULT);
    }


    @Test
    public void testModelInsertedAtTemplateStart() {
        check(INSERTED, true, true, false, INSERTED_RESULT + TEMPLATE_RESULT);
    }


    @Test
    public void testModelInsertedAtTemplateStartAndEnd() {
        check(INSERTED, true, true, true, INSERTED_RESULT + TEMPLATE_RESULT + INSERTED_RESULT);
    }




    private static void check(
            final String inserted, final boolean asModel, final boolean atStart, final boolean atEnd,
            final String expected) {

        final StringTemplateResolver templateResolver = new StringTemplateResolver();
        templateResolver.setTemplateMode(TemplateMode.HTML);

        final TemplateEngine templateEngine = new TemplateEngine();
        templateEngine.setTemplateResolver(templateResolver);
        templateEngine.addDialect(new InsertionDialect(inserted, asModel, atStart, atEnd));

        final Context context = new Context();
        context.setVariable("name", "World");
        context.setVariable("items", Arrays.asList(Integer.valueOf(1), Integer.valueOf(2)));

        Assertions.assertEquals(expected, templateEngine.process(TEMPLATE, context));

        for (int limit = 1; limit <= expected.length() + 1; limit++) {

            final int maxCalls = (expected.length() / limit) + 1;

            final StringWriter writer = new StringWriter();
            IThrottledTemplateProcessor processor = templateEngine.processThrottled(TEMPLATE, context);
            int calls = 0;
            while (!processor.isFinished() && calls <= maxCalls) {
                Assertions.assertTrue(processor.process(limit, writer) <= limit);
                calls++;
            }
            Assertions.assertTrue(processor.isFinished(), "Not finished with limit " + limit);
            Assertions.assertEquals(expected, writer.toString(), "Chars, limit " + limit);

            final ByteArrayOutputStream stream = new ByteArrayOutputStream();
            processor = templateEngine.processThrottled(TEMPLATE, context);
            calls = 0;
            while (!processor.isFinished() && calls <= maxCalls) {
                Assertions.assertTrue(processor.process(limit, stream, StandardCharsets.UTF_8) <= limit);
                calls++;
            }
            Assertions.assertTrue(processor.isFinished(), "Not finished with limit " + limit);
            Assertions.assertEquals(
                    expected, new String(stream.toByteArray(), StandardCharsets.UTF_8), "Bytes, limit " + limit);

        }

    }




    private static final class InsertionDialect extends AbstractProcessorDialect {

        private final IProcessor processor;

        InsertionDialect(final String inserted, final boolean asModel, final boolean atStart, final boolean atEnd) {
            super("insertion", "insertion", 1000);
            this.processor = new InsertionProcessor(inserted, asModel, atStart, atEnd);
        }

        public Set<IProcessor> getProcessors(final String dialectPrefix) {
            return Collections.singleton(this.processor);
        }

    }


    private static final class InsertionProcessor extends AbstractTemplateBoundariesProcessor {

        private final String inserted;
        private final boolean asModel;
        private final boolean atStart;
        private final boolean atEnd;

        InsertionProcessor(final String inserted, final boolean asModel, final boolean atStart, final boolean atEnd) {
            super(TemplateMode.HTML, 1000);
            this.inserted = inserted;
            this.asModel = asModel;
            this.atStart = atStart;
            this.atEnd = atEnd;
        }

        @Override
        public void doProcessTemplateStart(
                final ITemplateContext context, final ITemplateStart templateStart,
                final ITemplateBoundariesStructureHandler structureHandler) {
            if (this.atStart) {
                insert(context, structureHandler);
            }
        }

        @Override
        public void doProcessTemplateEnd(
                final ITemplateContext context, final ITemplateEnd templateEnd,
                final ITemplateBoundariesStructureHandler structureHandler) {
            if (this.atEnd) {
                insert(context, structureHandler);
            }
        }

        private void insert(final ITemplateContext context, final ITemplateBoundariesStructureHandler structureHandler) {
            if (this.asModel) {
                final IModel model =
                        context.getModelFactory().parse(context.getTemplateData(), this.inserted);
                structureHandler.insert(model, true);
            } else {
                structureHandler.insert(this.inserted, false);
            }
        }

    }

}
