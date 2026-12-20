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

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

import ognl.Ognl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;

public class ExpressionUtilsClassLoaderTest {


    // Loads its own copy of Thymeleaf and OGNL, like a web application containing them
    private static final class ApplicationClassLoader extends URLClassLoader {

        ApplicationClassLoader() {
            super(new URL[] {
                    TemplateEngine.class.getProtectionDomain().getCodeSource().getLocation(),
                    Ognl.class.getProtectionDomain().getCodeSource().getLocation() },
                    ExpressionUtilsClassLoaderTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
            if (!name.startsWith("org.thymeleaf.") && !name.startsWith("ognl.")) {
                return super.loadClass(name, resolve);
            }
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) {
                    loaded = findClass(name);
                }
                return loaded;
            }
        }

    }


    private interface Application {
        void run(final ClassLoader classLoader) throws Exception;
    }


    private static WeakReference<ClassLoader> runAndClose(final Application application) throws Exception {
        try (final ApplicationClassLoader classLoader = new ApplicationClassLoader()) {
            application.run(classLoader);
            return new WeakReference<>(classLoader);
        }
    }


    private static void assertCollected(final WeakReference<ClassLoader> classLoader) throws Exception {
        for (int i = 0; i < 100 && classLoader.get() != null; i++) {
            System.gc();
            Thread.sleep(20L);
        }
        Assertions.assertNull(classLoader.get(), "Class loader has not been collected");
    }


    private static void checkMembers(final ClassLoader classLoader) throws Exception {
        final Class<?> expressionUtils = classLoader.loadClass("org.thymeleaf.util.ExpressionUtils");
        Assertions.assertNotSame(ExpressionUtils.class, expressionUtils);
        final Method isMemberForbidden = expressionUtils.getMethod("isMemberForbidden", Object.class, String.class);
        Assertions.assertEquals(Boolean.FALSE, isMemberForbidden.invoke(null, "text", "length"));
        Assertions.assertEquals(Boolean.FALSE, isMemberForbidden.invoke(null, Collections.emptyMap(), "size"));
        Assertions.assertEquals(Boolean.TRUE, isMemberForbidden.invoke(null, Thread.currentThread(), "getName"));
        final Method isMemberAccessForbidden =
                expressionUtils.getMethod("isMemberAccessForbiddenInRestrictedMode", Object.class);
        Assertions.assertEquals(Boolean.FALSE, isMemberAccessForbidden.invoke(null, "text"));
    }


    private static void processTemplate(final ClassLoader classLoader) throws Exception {
        final Class<?> templateEngineClass = classLoader.loadClass("org.thymeleaf.TemplateEngine");
        final Class<?> contextInterface = classLoader.loadClass("org.thymeleaf.context.IContext");
        final Object context =
                classLoader.loadClass("org.thymeleaf.context.Context")
                        .getConstructor(Locale.class, Map.class)
                        .newInstance(Locale.US, Collections.singletonMap("text", "some text"));
        Assertions.assertEquals(
                "<p>SOME TEXT</p><p>9</p>",
                templateEngineClass.getMethod("process", String.class, contextInterface)
                        .invoke(
                                templateEngineClass.getConstructor().newInstance(),
                                "<p th:text=\"${text.toUpperCase()}\">a</p><p th:utext=\"${text.length()}\">b</p>", context));
    }




    @Test
    public void memberChecksTest() throws Exception {
        assertCollected(runAndClose(ExpressionUtilsClassLoaderTest::checkMembers));
    }


    @Test
    public void templateEngineTest() throws Exception {
        assertCollected(runAndClose(ExpressionUtilsClassLoaderTest::processTemplate));
    }


}
