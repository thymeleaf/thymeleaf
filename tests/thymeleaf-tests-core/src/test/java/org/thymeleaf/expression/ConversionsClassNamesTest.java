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
package org.thymeleaf.expression;

import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templateresolver.StringTemplateResolver;

public class ConversionsClassNamesTest {


    private static String process(final String expression) {
        final TemplateEngine templateEngine = new TemplateEngine();
        templateEngine.setTemplateResolver(new StringTemplateResolver());
        try {
            return templateEngine.process("<p th:text=\"${" + expression + "}\">..</p>", new Context(Locale.US));
        } catch (final Exception e) {
            Throwable cause = e;
            while (cause.getCause() != null) {
                cause = cause.getCause();
            }
            return "ERROR: " + cause.getMessage();
        }
    }



    @Test
    public void testValidClassNames() {
        Assertions.assertTrue(Conversions.isValidClassName("java.lang.String"));
        Assertions.assertTrue(Conversions.isValidClassName("String"));
        Assertions.assertTrue(Conversions.isValidClassName("java.util.Map$Entry"));
        Assertions.assertTrue(Conversions.isValidClassName("com.example.\u00f1and\u00fa.Value"));
        Assertions.assertTrue(Conversions.isValidClassName("_x.$y"));
        Assertions.assertTrue(Conversions.isValidClassName("[Ljava.lang.String;"));
        Assertions.assertTrue(Conversions.isValidClassName("[[Ljava.lang.String;"));
        Assertions.assertTrue(Conversions.isValidClassName("[I"));
        Assertions.assertTrue(Conversions.isValidClassName("[[J"));
    }


    @Test
    public void testInvalidClassNames() {
        for (final String name : new String[] {
                null, "", ".", "java..lang.String", ".String", "String.", "java.lang.String ", " String",
                "java/lang/String", "java.lang.1String", "jar:file:/tmp/x.jar", "file:x", "a-b", "a b",
                "java.lang.Str\u0000ing", "java.lang.Str\u200bing", "java.lang.String[]", "String[]",
                "[", "[]", "[L;", "[Ljava.lang.String", "[Ljava.lang.String;[]", "[X", "[V", "I[", "[Ljava..String;" }) {
            Assertions.assertFalse(Conversions.isValidClassName(name), String.valueOf(name));
        }
    }


    @Test
    public void testConvert() {
        Assertions.assertEquals("<p>12</p>", process("#conversions.convert(12, 'java.lang.String')"));
        Assertions.assertEquals("<p>12</p>", process("#conversions.convert(12, 'String')"));
        Assertions.assertEquals(
                "ERROR: Cannot convert to class 'jar:file:/tmp/x.jar'",
                process("#conversions.convert(12, 'jar:file:/tmp/x.jar')"));
        Assertions.assertEquals(
                "ERROR: Cannot convert to class 'java..lang.String'",
                process("#conversions.convert(12, 'java..lang.String')"));
        Assertions.assertTrue(
                process("#conversions.convert(12, 'com.example.Missing')").startsWith(
                        "ERROR: com.example.Missing"),
                process("#conversions.convert(12, 'com.example.Missing')"));
    }

}
