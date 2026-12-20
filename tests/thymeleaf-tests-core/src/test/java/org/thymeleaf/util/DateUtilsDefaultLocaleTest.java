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
package org.thymeleaf.util;

import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


public class DateUtilsDefaultLocaleTest {


    // The ISO8601 format is created when the class is initialized, so a separate class loader is needed
    private static String formatISO(final Locale defaultLocale, final String defaultTimeZone, final Object target)
            throws Exception {
        final Locale previousLocale = Locale.getDefault();
        final TimeZone previousTimeZone = TimeZone.getDefault();
        final URL[] urls = new URL[] { DateUtils.class.getProtectionDomain().getCodeSource().getLocation() };
        try (final URLClassLoader classLoader = new URLClassLoader(urls, null)) {
            Locale.setDefault(defaultLocale);
            TimeZone.setDefault(TimeZone.getTimeZone(defaultTimeZone));
            final Class<?> dateUtilsClass = classLoader.loadClass(DateUtils.class.getName());
            Assertions.assertNotSame(DateUtils.class, dateUtilsClass);
            final Method method = dateUtilsClass.getMethod("formatISO", Object.class);
            return (String) method.invoke(null, target);
        } finally {
            Locale.setDefault(previousLocale);
            TimeZone.setDefault(previousTimeZone);
        }
    }

    private static Date date(final int year) {
        final Calendar calendar = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        calendar.clear();
        calendar.set(year, Calendar.MAY, 28, 14, 5, 9);
        calendar.set(Calendar.MILLISECOND, 123);
        return calendar.getTime();
    }



    @Test
    public void testFormatISO() throws Exception {
        final Locale[] locales = {
                Locale.ROOT, Locale.US, Locale.GERMANY, new Locale("es", "ES"), new Locale("tr", "TR"),
                new Locale("th", "TH"), Locale.forLanguageTag("th-TH-u-nu-thai"), new Locale("ja", "JP", "JP"),
                new Locale("ar", "EG"), new Locale("fa", "IR"), new Locale("hi", "IN"), new Locale("bn", "BD") };
        for (final Locale locale : locales) {
            Assertions.assertEquals(
                    "2026-05-28T14:05:09.123+00:00", formatISO(locale, "UTC", date(2026)), locale.toString());
            Assertions.assertEquals(
                    "2026-05-28T16:05:09.123+02:00", formatISO(locale, "Europe/Madrid", date(2026)), locale.toString());
            Assertions.assertEquals(
                    "2026-05-28T11:35:09.123-02:30", formatISO(locale, "America/St_Johns", date(2026)), locale.toString());
        }
    }


    @Test
    public void testFormatISOCalendar() throws Exception {
        // This is a Buddhist calendar
        final Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), new Locale("th", "TH"));
        calendar.setTime(date(2026));
        Assertions.assertEquals(2569, calendar.get(Calendar.YEAR));
        for (final Locale locale : new Locale[] { Locale.US, new Locale("th", "TH") }) {
            Assertions.assertEquals("2026-05-28T14:05:09.123+00:00", formatISO(locale, "UTC", calendar));
        }
    }


    @Test
    public void testFormatISOYears() throws Exception {
        Assertions.assertEquals("0999-05-28T14:05:09.123+00:00", formatISO(Locale.US, "UTC", date(999)));
        Assertions.assertEquals("9999-05-28T14:05:09.123+00:00", formatISO(Locale.US, "UTC", date(9999)));
        Assertions.assertEquals("10000-05-28T14:05:09.123+00:00", formatISO(Locale.US, "UTC", date(10000)));
        Assertions.assertEquals("10000-05-28T10:05:09.123-04:00", formatISO(Locale.US, "America/New_York", date(10000)));
    }

}
