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

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

public class ExpressionUtilsMissingTypesTest {


    public static class OptionalType {
        // Nothing to do, it is only the type of a field
    }


    public static class Item {

        public OptionalType optional;
        public java.io.File file;

        public String getName() {
            return "some item";
        }

        public boolean isActive() {
            return true;
        }

        public java.io.File getDocument() {
            return null;
        }

    }


    public static class SpecialItem extends Item {

        public String label = "some label";
        public java.io.File attachment;

    }


    // Loads its own copy of the classes above, with or without the type of one of the fields
    private static final class ItemClassLoader extends ClassLoader {

        private boolean optionalTypeAvailable = false;

        ItemClassLoader() {
            super(ExpressionUtilsMissingTypesTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
            if (name.equals(OptionalType.class.getName()) && !this.optionalTypeAvailable) {
                throw new ClassNotFoundException(name);
            }
            if (!name.startsWith(ExpressionUtilsMissingTypesTest.class.getName() + "$")) {
                return super.loadClass(name, resolve);
            }
            synchronized (getClassLoadingLock(name)) {
                final Class<?> loaded = findLoadedClass(name);
                return loaded != null ? loaded : defineItemClass(name);
            }
        }

        private Class<?> defineItemClass(final String name) throws ClassNotFoundException {
            try (final InputStream is = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                final byte[] bytes = new byte[32768];
                int length = 0;
                int read;
                while ((read = is.read(bytes, length, bytes.length - length)) > 0) {
                    length += read;
                }
                return defineClass(name, bytes, 0, length);
            } catch (final IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }

    }


    private static Object newItem(final ItemClassLoader classLoader, final Class<?> itemClass) throws Exception {
        final Object item = classLoader.loadClass(itemClass.getName()).getConstructor().newInstance();
        Assertions.assertNotSame(itemClass, item.getClass());
        Assertions.assertThrows(NoClassDefFoundError.class, () -> item.getClass().getFields());
        return item;
    }


    private static String process(final Object item, final String expression) {
        final Context context = new Context(Locale.US);
        context.setVariable("item", item);
        return new TemplateEngine().process("<p th:text=\"${" + expression + "}\">a</p>", context);
    }


    private static void assertForbidden(final Object item, final String expression, final String memberName) {
        Throwable t = Assertions.assertThrows(Exception.class, () -> process(item, expression));
        while (t.getCause() != null) {
            t = t.getCause();
        }
        Assertions.assertTrue(
                t.getMessage().contains("Accessing member '" + memberName + "' is forbidden for type"), t.getMessage());
    }




    @Test
    public void methodsTest() throws Exception {
        final Object item = newItem(new ItemClassLoader(), Item.class);
        Assertions.assertEquals("<p>some item</p>", process(item, "item.name"));
        Assertions.assertEquals("<p>some item</p>", process(item, "item.getName()"));
        Assertions.assertEquals("<p>true</p>", process(item, "item.active"));
        assertForbidden(item, "item.getDocument()", "getDocument");
    }


    @Test
    public void fieldsOfSubclassTest() throws Exception {
        final Object item = newItem(new ItemClassLoader(), SpecialItem.class);
        Assertions.assertEquals("<p>some item</p>", process(item, "item.name"));
        Assertions.assertEquals("<p>some label</p>", process(item, "item.label"));
        assertForbidden(item, "item.attachment", "attachment");
        assertForbidden(item, "item.getDocument()", "getDocument");
    }


    @Test
    public void typeAvailableLaterTest() throws Exception {
        final ItemClassLoader classLoader = new ItemClassLoader();
        final Object item = newItem(classLoader, Item.class);
        Assertions.assertFalse(ExpressionUtils.isMemberForbidden(item, "name"));
        Assertions.assertFalse(ExpressionUtils.isMemberForbidden(item, "file"));
        Assertions.assertTrue(ExpressionUtils.isMemberForbidden(item, "getDocument"));
        classLoader.optionalTypeAvailable = true;
        Assertions.assertEquals(2, item.getClass().getFields().length);
        Assertions.assertFalse(ExpressionUtils.isMemberForbidden(item, "name"));
        Assertions.assertTrue(ExpressionUtils.isMemberForbidden(item, "file"));
        Assertions.assertTrue(ExpressionUtils.isMemberForbidden(item, "getDocument"));
    }


}
