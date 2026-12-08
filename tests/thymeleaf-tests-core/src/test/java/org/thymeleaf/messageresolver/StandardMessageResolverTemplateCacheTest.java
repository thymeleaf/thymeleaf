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
package org.thymeleaf.messageresolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.FileTemplateResolver;
import org.thymeleaf.templateresource.ITemplateResource;


public class StandardMessageResolverTemplateCacheTest {


    private static final String TEMPLATE =
            "<div th:fragment=\"frag\"><p th:text=\"#{greeting}\">x</p></div>";


    private static final class CountingMessageResolver extends StandardMessageResolver {

        private final AtomicInteger loads = new AtomicInteger(0);

        @Override
        protected Map<String, String> resolveMessagesForTemplate(
                final String template, final ITemplateResource templateResource, final Locale locale) {
            this.loads.incrementAndGet();
            return super.resolveMessagesForTemplate(template, templateResource, locale);
        }

    }


    private static TemplateEngine buildEngine(
            final Path folder, final Long cacheTTLMs, final StandardMessageResolver messageResolver) {
        final FileTemplateResolver templateResolver = new FileTemplateResolver();
        templateResolver.setPrefix(folder.toAbsolutePath().toString() + "/");
        templateResolver.setSuffix(".html");
        templateResolver.setTemplateMode(TemplateMode.HTML);
        templateResolver.setCacheable(true);
        templateResolver.setCacheTTLMs(cacheTTLMs);
        final TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(templateResolver);
        engine.setMessageResolver(messageResolver);
        return engine;
    }

    private static void writeFiles(final Path folder, final String greeting) throws IOException {
        Files.write(folder.resolve("page.html"), TEMPLATE.getBytes(StandardCharsets.UTF_8));
        Files.write(folder.resolve("page.properties"), ("greeting=" + greeting).getBytes(StandardCharsets.ISO_8859_1));
    }

    private static String process(final TemplateEngine engine) {
        return engine.process("page", new Context(Locale.ENGLISH));
    }

    private static String processFragment(final TemplateEngine engine) {
        return engine.process(
                new TemplateSpec("page", Collections.singleton("frag"), (TemplateMode) null, null),
                new Context(Locale.ENGLISH));
    }



    @Test
    public void testMessagesKeptWhileTemplateIsCached(@TempDir final Path folder) throws IOException {
        writeFiles(folder, "One");
        final TemplateEngine engine = buildEngine(folder, null, new StandardMessageResolver());
        Assertions.assertEquals("<div><p>One</p></div>", process(engine));
        writeFiles(folder, "Two");
        Assertions.assertEquals("<div><p>One</p></div>", process(engine));
    }


    @Test
    public void testMessagesReloadedAfterClearTemplateCache(@TempDir final Path folder) throws IOException {
        writeFiles(folder, "One");
        final TemplateEngine engine = buildEngine(folder, null, new StandardMessageResolver());
        Assertions.assertEquals("<div><p>One</p></div>", process(engine));
        writeFiles(folder, "Two");
        engine.clearTemplateCache();
        Assertions.assertEquals("<div><p>Two</p></div>", process(engine));
        writeFiles(folder, "Three");
        engine.clearTemplateCacheFor("page");
        Assertions.assertEquals("<div><p>Three</p></div>", process(engine));
    }


    @Test
    public void testMessagesReloadedAfterTemplateCacheTTL(@TempDir final Path folder) throws Exception {
        writeFiles(folder, "One");
        final TemplateEngine engine = buildEngine(folder, Long.valueOf(50L), new StandardMessageResolver());
        Assertions.assertEquals("<div><p>One</p></div>", process(engine));
        writeFiles(folder, "Two");
        Thread.sleep(200L);
        Assertions.assertEquals("<div><p>Two</p></div>", process(engine));
    }


    @Test
    public void testMessagesLoadedOncePerCachedTemplate(@TempDir final Path folder) throws IOException {
        writeFiles(folder, "One");
        final CountingMessageResolver messageResolver = new CountingMessageResolver();
        final TemplateEngine engine = buildEngine(folder, null, messageResolver);
        Assertions.assertEquals("<div><p>One</p></div>", process(engine));
        Assertions.assertEquals("<div><p>One</p></div>", processFragment(engine));
        final int loads = messageResolver.loads.get();
        for (int i = 0; i < 10; i++) {
            Assertions.assertEquals("<div><p>One</p></div>", process(engine));
            Assertions.assertEquals("<div><p>One</p></div>", processFragment(engine));
        }
        Assertions.assertEquals(loads, messageResolver.loads.get());
    }

}
