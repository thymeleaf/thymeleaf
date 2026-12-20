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
package org.thymeleaf.spring6.expression;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.spring6.SpringTemplateEngine;


public class SPELServerObjectPropertiesTest {

    @TempDir
    Path folder;


    @Test
    public void testBooleanProperties() throws Exception {
        final Object session = createServerObject("MockHttpSession");
        assertValue("true", "object.new", session);
        assertValue("true", "object.isNew()", session);
        final Object request = createServerObject("MockHttpServletRequest");
        assertValue("false", "object.secure", request);
        assertValue("false", "object.asyncStarted", request);
        assertValue("false", "object.requestedSessionIdFromURL", request);
        final Object response = createServerObject("MockHttpServletResponse");
        assertValue("false", "object.committed", response);
    }


    @Test
    public void testOtherProperties() throws Exception {
        final Object request = createServerObject("MockHttpServletRequest");
        assertValue("http", "object.scheme", request);
        assertForbidden("object.inputStream", request);
        assertForbidden("object.active", request);
        assertForbidden("object.serverValue", request);
        assertForbidden("object.serverFlag", request);
        assertForbidden("object.isServerFlag()", request);
        assertForbidden("object.mixed", request);
    }


    private Object createServerObject(final String mockName) throws Exception {
        final String code =
                "package org.apache.catalina;\n" +
                "public class X extends org.springframework.mock.web." + mockName + " {\n" +
                "    public String getServerValue() { return \"value\"; }\n" +
                "    public boolean isServerFlag() { return true; }\n" +
                "    public String getMixed() { return \"value\"; }\n" +
                "    public boolean isMixed() { return true; }\n" +
                "}\n";
        final Path output = Files.createDirectories(this.folder.resolve(mockName));
        final Path source = output.resolve("X.java");
        Files.write(source, code.getBytes(StandardCharsets.US_ASCII));
        Assertions.assertEquals(
                0,
                ToolProvider.getSystemJavaCompiler().run(
                        null, null, null, "-proc:none", "-cp", System.getProperty("java.class.path"),
                        "-d", output.toString(), source.toString()));
        final ClassLoader classLoader =
                new URLClassLoader(new URL[] { output.toUri().toURL() }, getClass().getClassLoader());
        return classLoader.loadClass("org.apache.catalina.X").getDeclaredConstructor().newInstance();
    }


    private static String process(final String expression, final Object object) {
        return new SpringTemplateEngine().process(
                "<p th:text=\"${" + expression + "}\"></p>",
                new Context(null, Collections.singletonMap("object", object)));
    }


    private static void assertValue(final String expected, final String expression, final Object object) {
        Assertions.assertEquals("<p>" + expected + "</p>", process(expression, object));
    }


    private static void assertForbidden(final String expression, final Object object) {
        Throwable cause =
                Assertions.assertThrows(TemplateProcessingException.class, () -> process(expression, object));
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        Assertions.assertTrue(cause.getMessage().contains("is forbidden for type"), cause.getMessage());
    }

}
