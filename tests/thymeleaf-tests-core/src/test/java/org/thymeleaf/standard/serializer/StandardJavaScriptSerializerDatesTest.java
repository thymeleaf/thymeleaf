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
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


public class StandardJavaScriptSerializerDatesTest {


    private static String serialize(final Locale defaultLocale, final String defaultTimeZone, final Object object) {
        final Locale previousLocale = Locale.getDefault();
        final TimeZone previousTimeZone = TimeZone.getDefault();
        try {
            // The date format is created by the constructor of the serializer
            Locale.setDefault(defaultLocale);
            TimeZone.setDefault(TimeZone.getTimeZone(defaultTimeZone));
            final StringWriter writer = new StringWriter();
            new StandardJavaScriptSerializer(true).serializeValue(object, writer);
            return writer.toString();
        } finally {
            Locale.setDefault(previousLocale);
            TimeZone.setDefault(previousTimeZone);
        }
    }

    private static Calendar calendar(final int year) {
        final Calendar calendar = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        calendar.clear();
        calendar.set(year, Calendar.MAY, 28, 14, 5, 9);
        calendar.set(Calendar.MILLISECOND, 123);
        return calendar;
    }



    @Test
    public void testDatesWithDefaultLocale() {
        final Calendar calendar = calendar(2026);
        final Date date = calendar.getTime();
        final Locale[] locales = {
                Locale.ROOT, Locale.US, Locale.GERMANY, new Locale("es", "ES"), new Locale("tr", "TR"),
                new Locale("th", "TH"), Locale.forLanguageTag("th-TH-u-nu-thai"), new Locale("ja", "JP", "JP"),
                new Locale("ar", "EG"), new Locale("fa", "IR"), new Locale("hi", "IN"), new Locale("bn", "BD") };
        for (final Locale locale : locales) {
            Assertions.assertEquals(
                    "\"2026-05-28T14:05:09.123+00:00\"", serialize(locale, "UTC", date), locale.toString());
            Assertions.assertEquals(
                    "\"2026-05-28T16:05:09.123+02:00\"", serialize(locale, "Europe/Madrid", date), locale.toString());
            Assertions.assertEquals(
                    "\"2026-05-28T11:35:09.123-02:30\"", serialize(locale, "America/St_Johns", date), locale.toString());
            Assertions.assertEquals(
                    "\"2026-05-28T14:05:09.123+00:00\"", serialize(locale, "UTC", calendar), locale.toString());
            Assertions.assertEquals(
                    "{\"date\":\"2026-05-28T14:05:09.123+00:00\"}",
                    serialize(locale, "UTC", Collections.singletonMap("date", date)), locale.toString());
        }
    }


    @Test
    public void testDatesYears() {
        Assertions.assertEquals(
                "\"9999-05-28T14:05:09.123+00:00\"", serialize(Locale.US, "UTC", calendar(9999).getTime()));
        Assertions.assertEquals(
                "\"10000-05-28T14:05:09.123+00:00\"", serialize(Locale.US, "UTC", calendar(10000).getTime()));
    }

}
