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
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 *
 * @author Gregory Fouquet
 *
 */
public class StandardJavaScriptSerializerTest {

    private static final String VALUE0 = "</script>&#22;";


    public static enum SimpleEnum {
        FIRST(true);
        private final boolean odd;

        private SimpleEnum(boolean odd) {
            this.odd = odd;
        }

        public boolean isOdd() {
            return odd;
        }
    }


    public record PersonRecord(String name, int age) {}


    public static enum AnonymousEnum {
        FIRST {
            @Override
            public boolean isOdd() {
                return true;
            }
        };
        public abstract boolean isOdd();
    }

    public StandardJavaScriptSerializerTest() {
        super();
    }



    @Test
    public void testPrintTestEnumDefaultJS01() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(false);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(SimpleEnum.FIRST, stringWriter);
        Assertions.assertEquals("\"FIRST\"", stringWriter.toString());

    }


    @Test
    public void testPrintTestEnumJacksonJS01() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(true);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(SimpleEnum.FIRST, stringWriter);
        Assertions.assertEquals("\"FIRST\"", stringWriter.toString());

    }


    @Test
    public void testPrintAnonymousEnumDefaultJS01() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(false);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(AnonymousEnum.FIRST, stringWriter);
        Assertions.assertEquals("\"FIRST\"", stringWriter.toString());

    }


    @Test
    public void testPrintAnonymousEnumJacksonJS01() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(true);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(AnonymousEnum.FIRST, stringWriter);
        Assertions.assertEquals("\"FIRST\"", stringWriter.toString());

    }




    @Test
    public void testPrintTestEnumDefaultJS02() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(false);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(VALUE0, stringWriter);
        Assertions.assertEquals("\"\\u003C\\/script\\u003E\\u0026#22;\"", stringWriter.toString());

    }


    @Test
    public void testPrintTestEnumJacksonJS02() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(true);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(VALUE0, stringWriter);
        Assertions.assertEquals("\"\\u003C\\/script\\u003E\\u0026#22;\"", stringWriter.toString());

    }


    @Test
    public void testPrintAnonymousEnumDefaultJS02() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(false);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(VALUE0, stringWriter);
        Assertions.assertEquals("\"\\u003C\\/script\\u003E\\u0026#22;\"", stringWriter.toString());

    }


    @Test
    public void testPrintAnonymousEnumJacksonJS02() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(true);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(VALUE0, stringWriter);
        Assertions.assertEquals("\"\\u003C\\/script\\u003E\\u0026#22;\"", stringWriter.toString());

    }




    @Test
    public void testPrintRecordDefaultJS01() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(false);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(new PersonRecord("Alice", 30), stringWriter);
        Assertions.assertEquals("{\"name\":\"Alice\",\"age\":30}", stringWriter.toString());

    }


    @Test
    public void testPrintRecordJacksonJS01() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(true);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(new PersonRecord("Alice", 30), stringWriter);
        Assertions.assertEquals("{\"name\":\"Alice\",\"age\":30}", stringWriter.toString());

    }


    @Test
    public void testPrintRecordWithSpecialCharsDefaultJS01() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(false);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(new PersonRecord("</script>&", 0), stringWriter);
        Assertions.assertEquals("{\"name\":\"\\u003C\\/script\\u003E\\u0026\",\"age\":0}", stringWriter.toString());

    }


    @Test
    public void testPrintRecordWithSpecialCharsJacksonJS01() {

        final IStandardJavaScriptSerializer serializer = new StandardJavaScriptSerializer(true);

        final StringWriter stringWriter = new StringWriter();
        serializer.serializeValue(new PersonRecord("</script>&", 0), stringWriter);
        Assertions.assertEquals("{\"name\":\"\\u003C\\/script\\u003E\\u0026\",\"age\":0}", stringWriter.toString());

    }



    private static final String VALUE1 = "1 < 2 > 0 `t` ${v} $w {x} $";


    private static String serialize(final boolean useJackson, final Object value) {
        final StringWriter stringWriter = new StringWriter();
        new StandardJavaScriptSerializer(useJackson).serializeValue(value, stringWriter);
        return stringWriter.toString();
    }


    private static void checkEscapedOutput(final String output, final Object expectedValue) throws Exception {
        Assertions.assertEquals(-1, output.indexOf('<'), output);
        Assertions.assertEquals(-1, output.indexOf('>'), output);
        Assertions.assertEquals(-1, output.indexOf('`'), output);
        Assertions.assertEquals(-1, output.indexOf("${"), output);
        Assertions.assertEquals(expectedValue, new ObjectMapper().readValue(output, Object.class));
    }


    @Test
    public void testEscapedCharsDefaultJS() throws Exception {
        final String output = serialize(false, VALUE1);
        Assertions.assertEquals(
                "\"1 \\u003C 2 \\u003E 0 \\u0060t\\u0060 \\u0024{v} $w {x} $\"", output);
        checkEscapedOutput(output, VALUE1);
    }


    @Test
    public void testEscapedCharsJacksonJS() throws Exception {
        final String output = serialize(true, VALUE1);
        Assertions.assertEquals(
                "\"1 \\u003C 2 \\u003E 0 \\u0060t\\u0060 \\u0024{v} \\u0024w {x} \\u0024\"", output);
        checkEscapedOutput(output, VALUE1);
    }


    @Test
    public void testEscapedCharsInMapDefaultJS() throws Exception {
        final Map<String,Object> map = new LinkedHashMap<String,Object>();
        map.put("<k>`${k}`", VALUE1);
        map.put("n", Integer.valueOf(1));
        final String output = serialize(false, map);
        Assertions.assertEquals(
                "{\"\\u003Ck\\u003E\\u0060\\u0024{k}\\u0060\":\"1 \\u003C 2 \\u003E 0 \\u0060t\\u0060 \\u0024{v} $w {x} $\",\"n\":1}",
                output);
        checkEscapedOutput(output, map);
    }


    @Test
    public void testEscapedCharsInMapJacksonJS() throws Exception {
        final Map<String,Object> map = new LinkedHashMap<String,Object>();
        map.put("<k>`${k}`", VALUE1);
        map.put("n", Integer.valueOf(1));
        final String output = serialize(true, map);
        Assertions.assertEquals(
                "{\"\\u003Ck\\u003E\\u0060\\u0024{k}\\u0060\":\"1 \\u003C 2 \\u003E 0 \\u0060t\\u0060 \\u0024{v} \\u0024w {x} \\u0024\",\"n\":1}",
                output);
        checkEscapedOutput(output, map);
    }


    @Test
    public void testEscapedCharsInRecord() throws Exception {
        for (final boolean useJackson : new boolean[] { false, true }) {
            final String output = serialize(useJackson, new PersonRecord("a < b > c", 0));
            Assertions.assertEquals("{\"name\":\"a \\u003C b \\u003E c\",\"age\":0}", output);
        }
    }


    @Test
    public void testNoAdditionalEscapes() throws Exception {
        final String value = "Plain text: a/b, {c}, $5, 'd', \"e\" & f";
        Assertions.assertEquals("\"Plain text: a/b, {c}, $5, 'd', \\\"e\\\" \\u0026 f\"", serialize(false, value));
        Assertions.assertEquals("\"Plain text: a\\/b, {c}, \\u00245, 'd', \\\"e\\\" \\u0026 f\"", serialize(true, value));
        Assertions.assertEquals(value, new ObjectMapper().readValue(serialize(false, value), Object.class));
        Assertions.assertEquals(value, new ObjectMapper().readValue(serialize(true, value), Object.class));
    }



    @Test
    public void testEscapedControlAndNonAsciiChars() throws Exception {
        final String value = "a\u00001\u007Fb\u00E9\u2028\u2029\uD83D\uDE00";
        for (final boolean useJackson : new boolean[] { false, true }) {
            final String output = serialize(useJackson, value);
            Assertions.assertEquals(
                    "\"a\\u00001\\u007Fb\\u00E9\\u2028\\u2029\\uD83D\\uDE00\"", output);
            checkEscapedOutput(output, value);
        }
    }

}