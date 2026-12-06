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

import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.util.ExpressionUtils;

public class ExpressionDefaultLocaleTest {

    // In Turkish, the lower case of 'I' is a dotless 'i'
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");


    private static String processWithDefaultLocale(final Locale locale, final String template) {
        final Locale defaultLocale = Locale.getDefault();
        Locale.setDefault(locale);
        try {
            // A new engine each time, so that no parsed expressions are reused
            final TemplateEngine templateEngine = new TemplateEngine();
            return templateEngine.process(new TemplateSpec(template, TemplateMode.HTML), new Context(Locale.ENGLISH));
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }



    @Test
    public void testUpperCaseTextualOperatorsWithTurkishDefaultLocale() {
        Assertions.assertEquals("<p>2</p>", processWithDefaultLocale(TURKISH, "<p th:text=\"6 DIV 3\">..</p>"));
        Assertions.assertEquals("<p>2</p>", processWithDefaultLocale(TURKISH, "<p th:text=\"${6} DIV ${3}\">..</p>"));
        Assertions.assertEquals("<p>1</p>", processWithDefaultLocale(TURKISH, "<p th:text=\"7 MOD 3\">..</p>"));
    }


    @Test
    public void testTextualOperators() {
        Assertions.assertEquals("<p>2</p>", processWithDefaultLocale(TURKISH, "<p th:text=\"6 div 3\">..</p>"));
        Assertions.assertEquals("<p>2</p>", processWithDefaultLocale(Locale.ENGLISH, "<p th:text=\"6 DIV 3\">..</p>"));
        Assertions.assertEquals("<p>2</p>", processWithDefaultLocale(Locale.ENGLISH, "<p th:text=\"${6} DIV ${3}\">..</p>"));
    }


    @Test
    public void testNormalizeCaseWithTurkishDefaultLocale() {
        final Locale defaultLocale = Locale.getDefault();
        Locale.setDefault(TURKISH);
        try {
            Assertions.assertEquals("div i", ExpressionUtils.normalize("DIV I", true));
            Assertions.assertEquals("DIV I", ExpressionUtils.normalize("DIV I", false));
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }

}
