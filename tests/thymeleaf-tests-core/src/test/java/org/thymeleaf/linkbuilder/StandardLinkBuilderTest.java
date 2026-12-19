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
package org.thymeleaf.linkbuilder;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.ExpressionContext;
import org.thymeleaf.context.IExpressionContext;
import org.thymeleaf.exceptions.TemplateProcessingException;


public class StandardLinkBuilderTest {


    private static final IExpressionContext CONTEXT = new ExpressionContext(new TemplateEngine().getConfiguration());



    @ParameterizedTest
    @ValueSource(strings = {
            "javascript:void(0)",
            "JavaScript:void(0)",
            "\u0001javascript:void(0)",
            "\u0000 \u001Fjavascript:void(0)",
            "java\tscript:void(0)",
            "java\nscript:void(0)",
            "javascript\r:void(0)",
            "\tj\na\rv\ta\ns\rc\tr\ni\rp\tt\n:void(0)"
    })
    public void testJavaScriptSchemeRefused(final String base) {
        final TemplateProcessingException e =
                Assertions.assertThrows(
                        TemplateProcessingException.class,
                        () -> new StandardLinkBuilder().buildLink(CONTEXT, base, null));
        Assertions.assertTrue(e.getMessage().contains("'javascript:' is forbidden in this context"));
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "javascript",
            "javascript.html",
            "javascripts/app.js",
            "java\tscripts/app.js",
            "java script:void(0)",
            "\u000Cjava\u000Cscript:void(0)",
            "page?x=javascript:void(0)",
            "http://example.com/javascript:void(0)"
    })
    public void testOtherLinksAllowed(final String base) {
        Assertions.assertEquals(base, new StandardLinkBuilder().buildLink(CONTEXT, base, null));
    }


    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{p}             | javascript:void(0)",
            "{/p}            | javascript:void(0)",
            "{p}:void(0)     | javascript",
            "java{p}:void(0) | script",
            "{p}#x           | javascript:void(0)"
    })
    public void testJavaScriptSchemeRefusedWithVariableTemplates(final String base, final String value) {
        final TemplateProcessingException e =
                Assertions.assertThrows(
                        TemplateProcessingException.class,
                        () -> new StandardLinkBuilder().buildLink(CONTEXT, base, Collections.singletonMap("p", value)));
        Assertions.assertTrue(e.getMessage().contains("'javascript:' is forbidden in this context"));
    }


    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "~/{p}       | javascript:void(0)  | /javascript:void(0)",
            "x/{p}       | javascript:void(0)  | x/javascript:void(0)",
            "{p}/app.js  | javascripts         | javascripts/app.js",
            "{p}         | java script:void(0) | java%20script:void(0)",
            "{p}         | java\tscript:void(0) | java%09script:void(0)",
            "page?x={p}  | javascript:void(0)  | page?x=javascript:void(0)"
    })
    public void testOtherLinksWithVariableTemplatesAllowed(final String base, final String value, final String expected) {
        Assertions.assertEquals(
                expected, new StandardLinkBuilder().buildLink(CONTEXT, base, Collections.singletonMap("p", value)));
    }



    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            // Variables after the '?'
            "order/{orderId}/items?sort={sort}          | 123                  | R&D       | order/123/items?sort=R%26D",
            "order/{orderId}/items?sort={sort}          | 42                   | R&D       | order/42/items?sort=R%26D",
            "order/{orderId}/items?sort={sort}          | 42                   | C++       | order/42/items?sort=C%2B%2B",
            "order/{orderId}/items?sort={sort}          | ''                   | R&D       | order//items?sort=R%26D",
            "order/{orderId}/items?sort={sort}          | 12345678901          | R&D       | order/12345678901/items?sort=R%26D",
            "items?id={orderId}&sort={sort}             | 42                   | R&D       | items?id=42&sort=R%26D",
            // Variables before the '?'
            "{orderId}/file/{sort}?v=1                  | 42                   | what?.txt | 42/file/what%3F.txt?v=1",
            "{orderId}/file/{sort}?v=1                  | 12345678901234567890 | what?.txt | 12345678901234567890/file/what%3F.txt?v=1",
            "{/orderId}/file/{/sort}?v=1                | 42                   | a/b       | 42/file/a%2Fb?v=1",
            "{/orderId}/file/{/sort}?v=1                | 12345678901234567890 | a/b       | 12345678901234567890/file/a%2Fb?v=1",
            // Variables appearing several times
            "{orderId}/{orderId}?id={orderId}&s={sort}  | 1&2                  | R&D       | 1&2/1&2?id=1%262&s=R%26D",
            "{orderId}/{sort}/{orderId}/{sort}?s={sort} | 12345678901234567890 | a?b&c     | 12345678901234567890/a%3Fb&c/12345678901234567890/a%3Fb&c?s=a?b%26c",
            // More than one '?'
            "page?to={orderId}?s={sort}                 | a&b                  | R&D       | page?to=a%26b?s=R%26D",
            // No '?'
            "order/{orderId}/{sort}                     | 42                   | what?.txt | order/42/what%3F.txt",
            "order/{orderId}/items                      | 42                   | R&D       | order/42/items?sort=R%26D"
    })
    public void testEscapingOfVariableTemplates(
            final String base, final String orderId, final String sort, final String expected) {

        final Map<String,Object> parameters = new LinkedHashMap<>();
        parameters.put("orderId", orderId);
        parameters.put("sort", sort);
        Assertions.assertEquals(expected, new StandardLinkBuilder().buildLink(CONTEXT, base, parameters));

        // The order in which parameters are specified should make no difference
        final Map<String,Object> reversedParameters = new LinkedHashMap<>();
        reversedParameters.put("sort", sort);
        reversedParameters.put("orderId", orderId);
        Assertions.assertEquals(expected, new StandardLinkBuilder().buildLink(CONTEXT, base, reversedParameters));

    }



}
