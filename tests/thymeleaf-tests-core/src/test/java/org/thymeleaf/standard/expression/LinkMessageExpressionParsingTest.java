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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class LinkMessageExpressionParsingTest {


    private static String literalValue(final IStandardExpression expression) {
        Assertions.assertTrue(expression instanceof TextLiteralExpression, String.valueOf(expression));
        return ((TextLiteralExpression) expression).getValue().getValue();
    }


    private static void checkMessage(final String input, final String key, final String... parameterValues) {
        final MessageExpression expression = MessageExpression.parseMessageExpression(input);
        Assertions.assertNotNull(expression, input);
        Assertions.assertEquals(key, expression.getBase().getStringRepresentation());
        Assertions.assertEquals(parameterValues.length, expression.getParameters().size());
        for (int i = 0; i < parameterValues.length; i++) {
            Assertions.assertEquals(parameterValues[i], literalValue(expression.getParameters().getExpressions().get(i)));
        }
    }


    private static void checkMessageRepresentations(final String input, final String key, final String... parameters) {
        final MessageExpression expression = MessageExpression.parseMessageExpression(input);
        Assertions.assertNotNull(expression, input);
        Assertions.assertEquals(key, expression.getBase().getStringRepresentation());
        Assertions.assertEquals(parameters.length, expression.getParameters().size());
        for (int i = 0; i < parameters.length; i++) {
            Assertions.assertEquals(parameters[i], expression.getParameters().getExpressions().get(i).getStringRepresentation());
        }
    }


    private static void checkLink(final String input, final String base, final String parameterName, final String parameterValue) {
        final LinkExpression expression = LinkExpression.parseLinkExpression(input);
        Assertions.assertNotNull(expression, input);
        Assertions.assertEquals(base, expression.getBase().getStringRepresentation());
        Assertions.assertEquals(1, expression.getParameters().size());
        final Assignation assignation = expression.getParameters().getAssignations().get(0);
        Assertions.assertEquals(parameterName, assignation.getLeft().getStringRepresentation());
        Assertions.assertEquals(parameterValue, literalValue(assignation.getRight()));
    }



    @Test
    public void testMessageParametersWithParentheses() {
        checkMessage("#{key('a', 'b')}", "key", "a", "b");
        checkMessage("#{key('a)b')}", "key", "a)b");
        checkMessage("#{key('a(b')}", "key", "a(b");
        checkMessage("#{key('(c) 2026', 'x')}", "key", "(c) 2026", "x");
        checkMessage("#{key('a\\'(b')}", "key", "a'(b");
        checkMessage("#{ key('a\\'(b')}", "key", "a'(b");
    }


    @Test
    public void testMessageParametersWithBackslashes() {
        checkMessage("#{key('a\\\\')}", "key", "a\\");
        checkMessage("#{key('a\\\\', 'b)')}", "key", "a\\", "b)");
    }


    @Test
    public void testMessageParametersWithNestedExpressions() {
        checkMessageRepresentations("#{key(${v})}", "key", "${v}");
        checkMessageRepresentations("#{key(${\"it's\"})}", "key", "${\"it's\"}");
        checkMessageRepresentations("#{key(${v + \"'\"}, 'a)')}", "key", "${v + \"'\"}", "'a)'");
        checkMessageRepresentations("#{key(${\"a)\"}, ${m['(']})}", "key", "${\"a)\"}", "${m['(']}");
    }


    @Test
    public void testMessageParametersWithLiteralSubstitutions() {
        checkMessage("#{key(|it's|)}", "key", "it's");
        checkMessage("#{key(|it's|, 'x')}", "key", "it's", "x");
        checkMessage("#{key('x', |it's|)}", "key", "x", "it's");
        checkMessage("#{key(|don't|, |won't|)}", "key", "don't", "won't");
        checkMessage("#{key(|(a) it's|)}", "key", "(a) it's");
        checkMessageRepresentations("#{key(|it's ${v}|, ${w})}", "key", "'it\\'s ' + ${v}", "${w}");
        checkMessageRepresentations("#{key(|(${v}) it's|)}", "key", "('(' + ${v}) + ') it\\'s'");
        checkMessageRepresentations("#{key(#{other(|it's|)})}", "key", "#{other('it\\'s')}");
        checkMessageRepresentations("#{'a(b'(|it's|)}", "'a(b'", "'it\\'s'");
        checkMessage("#{key(|(it's|, '|', |it's)|)}", "key", "(it's", "|", "it's)");
        checkMessage("#{key(|a } it's|)}", "key", "a } it's");
        checkMessageRepresentations("#{key(|${m['|']} it's|)}", "key", "${m['|']} + ' it\\'s'");
    }


    @Test
    public void testMessageKeysWithQuotesOrVerticalBars() {
        checkMessage("#{it's('x')}", "'it\\'s'", "x");
        checkMessage("#{it's(|it's|)}", "'it\\'s'", "it's");
        checkMessage("#{a|b('x')}", "'a|b'", "x");
        checkMessage("#{a|b(|it's|)}", "'a|b'", "it's");
        checkMessage("#{a|b|c('x')}", "'a|b|c'", "x");
        checkMessage("#{a|b|c(|it's|)}", "'a|b|c'", "it's");
        checkMessage("#{|it's|(|it's|)}", "'it\\'s'", "it's");
        Assertions.assertEquals("#{'a|b'}", MessageExpression.parseMessageExpression("#{a|b}").getStringRepresentation());
    }


    @Test
    public void testLinkParametersWithNestedExpressions() {
        final LinkExpression expression = LinkExpression.parseLinkExpression("@{p(a=${\"it's (here)\"})}");
        Assertions.assertNotNull(expression);
        Assertions.assertEquals("p", expression.getBase().getStringRepresentation());
        Assertions.assertEquals("a=${\"it's (here)\"}", expression.getParameters().getStringRepresentation());
    }


    @Test
    public void testLinkParametersWithEscapedQuotes() {
        checkLink("@{p(a='x(')}", "p", "a", "x(");
        checkLink("@{p(a='x\\'(')}", "p", "a", "x'(");
        checkLink("@{ p(a='x\\'(')}", "p", "a", "x'(");
        checkLink("@{  p(a='x\\'(')}", "p", "a", "x'(");
    }


    @Test
    public void testLinkParametersWithLiteralSubstitutions() {
        checkLink("@{p(a=|it's|)}", "p", "a", "it's");
        checkLink("@{p(a=|(a) it's|)}", "p", "a", "(a) it's");
        checkLink("@{p(a=|it's (|)}", "p", "a", "it's (");
        checkLink("@{a|b(a=|x|)}", "'a|b'", "a", "x");
        checkLink("@{a|b(a='|')}", "'a|b'", "a", "|");
        checkLink("@{a|b(a='|)')}", "'a|b'", "a", "|)");
        checkLink("@{a|b|c(a='x')}", "'a|b|c'", "a", "x");
        checkLink("@{a|b|c(a=|it's|)}", "'a|b|c'", "a", "it's");
        final LinkExpression expression = LinkExpression.parseLinkExpression("@{p(a='\\'', b=|it's|, c=${v})}");
        Assertions.assertNotNull(expression);
        Assertions.assertEquals("a='\\'',b='it\\'s',c=${v}", expression.getParameters().getStringRepresentation());
    }


    @Test
    public void testLinkParametersWithBackslashes() {
        checkLink("@{p(a='x\\\\')}", "p", "a", "x\\");
        checkLink("@{p(a='x\\\\(')}", "p", "a", "x\\(");
    }

}
