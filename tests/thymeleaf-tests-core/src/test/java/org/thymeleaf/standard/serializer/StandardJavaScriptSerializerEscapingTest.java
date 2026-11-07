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
package org.thymeleaf.standard.serializer;

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.unbescape.javascript.JavaScriptEscape;

/*
 * Checks that the JavaScript serializers escape every char that Unbescape's JavaScriptEscape escapes (except for
 * those that only need escaping in positions that serialized literals never have), that serialized literals only
 * contain escapes valid both in JSON and in JavaScript, and that values do not change.
 */
public class StandardJavaScriptSerializerEscapingTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final char[] CHARS = {
            '<', '>', '/', '!', '-', '$', '{', '}', '`', '\'', '"', '\\', '&', '?', '=', ';', '(', ')', '[', ']', ':',
            ',', ' ', 'a', 's', '0', '9', 0x00, 0x01, '\t', '\n', '\r', 0x1F, 0x7F, 0x85, 0x9F, 0xA0, 0xE9, 0x2028,
            0x2029, 0xFEFF, 0xFFFE, 0xD83D, 0xDE00, 0xD800, 0xDC00, 0xFF1C };


    private static final StandardJavaScriptSerializer DEFAULT_SERIALIZER = new StandardJavaScriptSerializer(false);
    private static final StandardJavaScriptSerializer JACKSON_SERIALIZER = new StandardJavaScriptSerializer(true);


    private static String serialize(final boolean useJackson, final Object value) {
        final StringWriter stringWriter = new StringWriter();
        (useJackson ? JACKSON_SERIALIZER : DEFAULT_SERIALIZER).serializeValue(value, stringWriter);
        return stringWriter.toString();
    }


    private static int hex(final String str, final int offset, final int len) {
        return Integer.parseInt(str.substring(offset, offset + len), 16);
    }


    /*
     * Reads the literal starting at 'offset' (a '"'), adding its chars to 'chars' and whether each was escaped
     * to 'escaped'. Returns the offset after the closing '"'.
     */
    private static int readLiteral(
            final String output, final int offset, final StringBuilder chars, final List<Boolean> escaped) {
        int i = offset + 1;
        while (true) {
            Assertions.assertTrue(i < output.length(), output);
            final char c = output.charAt(i);
            if (c == '"') {
                return i + 1;
            }
            if (c == '\\') {
                final char e = output.charAt(i + 1);
                switch (e) {
                    case '"': chars.append('"'); break;
                    case '\\': chars.append('\\'); break;
                    case '/': chars.append('/'); break;
                    case 'b': chars.append('\b'); break;
                    case 'f': chars.append('\f'); break;
                    case 'n': chars.append('\n'); break;
                    case 'r': chars.append('\r'); break;
                    case 't': chars.append('\t'); break;
                    case 'u': chars.append((char) hex(output, i + 2, 4)); i += 4; break;
                    default: Assertions.fail("Escape not valid in JSON: " + output);
                }
                escaped.add(Boolean.TRUE);
                i += 2;
                continue;
            }
            Assertions.assertTrue(c >= 0x20 && c <= 0x7E, output);
            Assertions.assertTrue(c != '<' && c != '>' && c != '`' && c != '&', output);
            Assertions.assertFalse(c == '$' && output.charAt(i + 1) == '{', output);
            chars.append(c);
            escaped.add(Boolean.FALSE);
            i++;
        }
    }


    private static List<Boolean> unbescapeEscaped(final String text) {
        final String output = JavaScriptEscape.escapeJavaScript(text);
        final List<Boolean> escaped = new ArrayList<Boolean>();
        int i = 0;
        while (i < output.length()) {
            if (output.charAt(i) != '\\') {
                escaped.add(Boolean.FALSE);
                i++;
                continue;
            }
            final char e = output.charAt(i + 1);
            i += (e == 'x' ? 4 : (e == 'u' ? 6 : 2));
            escaped.add(Boolean.TRUE);
        }
        Assertions.assertEquals(text.length(), escaped.size(), text);
        return escaped;
    }


    private static void checkString(final String text) throws Exception {
        final List<Boolean> reference = unbescapeEscaped(text);
        for (final boolean useJackson : new boolean[] { false, true }) {
            final String output = serialize(useJackson, text);
            final StringBuilder chars = new StringBuilder();
            final List<Boolean> escaped = new ArrayList<Boolean>();
            Assertions.assertEquals('"', output.charAt(0), output);
            Assertions.assertEquals(output.length(), readLiteral(output, 0, chars, escaped), output);
            Assertions.assertEquals(text, chars.toString(), output);
            for (int i = 0; i < text.length(); i++) {
                if (reference.get(i).booleanValue() && !escaped.get(i).booleanValue()) {
                    final char c = text.charAt(i);
                    // Literals are always enclosed in '"', so these never need escaping
                    final boolean notNeeded =
                            (c == '\'') || (c == '{' && i == 0) || (c == '$' && i == text.length() - 1);
                    Assertions.assertTrue(notNeeded, "Char at " + i + " not escaped: " + output);
                }
            }
            Assertions.assertEquals(text, MAPPER.readValue(output, String.class));
        }
    }


    private static void checkStructure(final Object value, final Object expected) throws Exception {
        for (final boolean useJackson : new boolean[] { false, true }) {
            final String output = serialize(useJackson, value);
            int i = 0;
            while (i < output.length()) {
                final char c = output.charAt(i);
                if (c == '"') {
                    i = readLiteral(output, i, new StringBuilder(), new ArrayList<Boolean>());
                    continue;
                }
                Assertions.assertTrue("{}[]:,-.0123456789".indexOf(c) >= 0, output);
                i++;
            }
            Assertions.assertEquals(expected, MAPPER.readValue(output, Object.class), output);
        }
    }


    public record Pair(String a, String b) {}


    @Test
    public void testSingleChars() throws Exception {
        for (int c = 0; c <= 0xFFFF; c++) {
            checkString(String.valueOf((char) c));
            checkString("a" + (char) c + "a");
        }
    }


    @Test
    public void testCharCombinations() throws Exception {
        final StringBuilder strBuilder = new StringBuilder();
        for (final char c0 : CHARS) {
            for (final char c1 : CHARS) {
                for (final char c2 : CHARS) {
                    strBuilder.setLength(0);
                    checkString(strBuilder.append(c0).append(c1).append(c2).toString());
                }
            }
        }
    }


    @Test
    public void testRandomValues() throws Exception {
        final Random random = new Random(20261107L);
        for (int n = 0; n < 20000; n++) {
            checkString(randomText(random, true));
            if (n % 10 == 0) {
                // Lone surrogates are left out here, as the JSON parser used for checking refuses them in names
                final String text = randomText(random, false);
                final String other = randomText(random, false);
                final Map<String,Object> map = new LinkedHashMap<String,Object>();
                map.put(text, other);
                map.put(other + "k", Arrays.asList(text, other));
                checkStructure(map, map);
                checkStructure(new String[] { text, other }, Arrays.asList(text, other));
                final Map<String,Object> pair = new LinkedHashMap<String,Object>();
                pair.put("a", text);
                pair.put("b", other);
                checkStructure(new Pair(text, other), pair);
            }
        }
    }


    private static String randomText(final Random random, final boolean surrogates) {
        final StringBuilder strBuilder = new StringBuilder();
        final int len = random.nextInt(40);
        while (strBuilder.length() < len) {
            final char c = CHARS[random.nextInt(CHARS.length)];
            if (surrogates || !Character.isSurrogate(c)) {
                strBuilder.append(c);
            }
        }
        return strBuilder.toString();
    }

}
