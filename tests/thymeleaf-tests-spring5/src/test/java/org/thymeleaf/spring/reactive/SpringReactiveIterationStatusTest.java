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
package org.thymeleaf.spring.reactive;

import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.spring5.SpringWebFluxTemplateEngine;
import org.thymeleaf.spring5.context.webflux.ReactiveDataDriverContextVariable;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import reactor.core.publisher.Flux;

public final class SpringReactiveIterationStatusTest {


    @Test
    public void testDataDrivenStatus() {
        for (final int bufferSizeElements : new int[] { 1, 2, 10 }) {
            Assertions.assertEquals(
                    "<div><p>a:0:1::true</p><p>b:1:2::false</p><p>c:2:3::false</p></div>",
                    process("<div><p th:each=\"e : ${items}\">" +
                            "[(${e})]:[(${eStat.index})]:[(${eStat.count})]:[(${eStat.size})]:[(${eStat.first})]" +
                            "</p></div>", bufferSizeElements));
        }
    }


    @Test
    public void testDataDrivenLast() {
        for (final int bufferSizeElements : new int[] { 1, 2, 10 }) {
            final Exception e = Assertions.assertThrows(Exception.class,
                    () -> process("<div><p th:each=\"e : ${items}\">[(${e})]:[(${eStat.last})]</p></div>",
                                  bufferSizeElements));
            assertLastNotAvailable(e);
        }
    }


    @Test
    public void testDataDrivenLastAfterFirstElement() {
        for (final int bufferSizeElements : new int[] { 1, 2, 10 }) {
            final Exception e = Assertions.assertThrows(Exception.class,
                    () -> process("<div><p th:each=\"e : ${items}\">" +
                                  "[(${e})]:[(${eStat.first} ? 'first' : ${eStat.last})]</p></div>",
                                  bufferSizeElements));
            assertLastNotAvailable(e);
        }
    }




    private static void assertLastNotAvailable(final Exception e) {
        Throwable cause = e;
        while (cause != null && !(cause instanceof TemplateProcessingException &&
                cause.getMessage().startsWith("Cannot determine whether this is the last iteration"))) {
            cause = cause.getCause();
        }
        Assertions.assertNotNull(cause, "Unexpected exception: " + e);
    }


    private static String process(final String template, final int bufferSizeElements) {

        final SpringWebFluxTemplateEngine templateEngine = new SpringWebFluxTemplateEngine();
        templateEngine.setTemplateResolver(new StringTemplateResolver());

        final Context context = new Context();
        context.setVariable("items",
                new ReactiveDataDriverContextVariable(Flux.just("a", "b", "c"), bufferSizeElements));

        final Publisher<DataBuffer> stream =
                templateEngine.processStream(
                        template, null, context, DefaultDataBufferFactory.sharedInstance,
                        MediaType.TEXT_HTML, StandardCharsets.UTF_8, 16);

        return Flux.from(stream)
                .map(buffer -> ReactiveTestUtils.bufferAsString(buffer, StandardCharsets.UTF_8))
                .collect(Collectors.joining())
                .block();

    }

}
