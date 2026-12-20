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

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.GregorianCalendar;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import javax.sql.DataSource;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.commons.util.ClassLoaderUtils;
import org.thymeleaf.TemplateEngine;

import static org.thymeleaf.util.ExpressionUtils.*;


public final class ExpressionUtilsTest {

    @TempDir
    Path folder;



    @Test
    public void typeBlockedForAllPurposesTest() {
        Assertions.assertFalse(isTypeBlockedForAllPurposes("org.thymeleaf.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("org.springframework.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("org.springframework.cglib.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("org.springframework.aot.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("org.springframework.javapoet.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("net.bytebuddy.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("ognl.Ognl"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("es.whatever.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("de.whatever.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("net.whatever.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("org.whatever.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("java.lang.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("java.lang.Runtime"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("java.time.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("javax.servlet.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("jakarta.servlet.X"));
        Assertions.assertFalse(isTypeBlockedForAllPurposes("com.whatever.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("com.sun.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("sun.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("jdk.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("org.ietf.jgss.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("org.omg.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("org.w3c.dom.X"));
        Assertions.assertTrue(isTypeBlockedForAllPurposes("org.xml.sax.X"));
    }

    @Test
    public void typeBlockedForTypeReferenceTest() {
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.thymeleaf.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.springframework.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.springframework.cglib.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.springframework.aot.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.springframework.javapoet.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("net.bytebuddy.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("ognl.Ognl"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("ognl.OgnlContext"));
        Assertions.assertFalse(isTypeBlockedForTypeReference("es.whatever.X"));
        Assertions.assertFalse(isTypeBlockedForTypeReference("de.whatever.X"));
        Assertions.assertFalse(isTypeBlockedForTypeReference("net.whatever.X"));
        Assertions.assertFalse(isTypeBlockedForTypeReference("org.whatever.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("java.lang.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("java.lang.Runtime"));
        Assertions.assertFalse(isTypeBlockedForTypeReference("java.time.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("javax.servlet.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("jakarta.servlet.X"));
        Assertions.assertFalse(isTypeBlockedForTypeReference("com.whatever.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("com.sun.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("sun.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("jdk.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.ietf.jgss.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.omg.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.w3c.dom.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.xml.sax.X"));

        Assertions.assertTrue(isTypeBlockedForTypeReference("com.squareup.javapoet.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("com.zaxxer.hikari.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("com.fasterxml.jackson.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("tools.jackson.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("groovy.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("io.netty.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("javassist.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("javax0.geci.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("kotlin.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("net.sf.cglib.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.tomcat.jdbc.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.dbcp2.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.lang.reflect.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.lang3.reflect.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.bcel.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.logging.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.aspectj.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.codehaus.groovy.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.eclipse.jetty.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.glassfish.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.javassist.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.jboss.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.jetbrains.kotlin.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.jruby.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.junit.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.mockito.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.mortbay.jetty.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.objectweb.asm.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.objenesis.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.python.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("scala.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("com.microsoft.sqlserver.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("com.mysql.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("oracle.jdbc.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.tomcat.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.catalina.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.coyote.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.el.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.naming.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.io.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.text.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.derby.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.h2.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.hibernate.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.hsqldb.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.mariadb.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.postgresql.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.yaml.snakeyaml.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.lang.ClassUtils"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.lang3.ClassUtils"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.lang.SerializationUtils"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.lang3.SerializationUtils"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.beanutils.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.beanutils2.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.collections.functors.X"));
        Assertions.assertTrue(isTypeBlockedForTypeReference("org.apache.commons.collections4.functors.X"));
    }

    @Test
    public void typeAllowedTest() {
        Assertions.assertFalse(!isTypeForbidden("org.thymeleaf.X"));
        Assertions.assertFalse(!isTypeForbidden("org.springframework.X"));
        Assertions.assertFalse(!isTypeForbidden("org.springframework.cglib.X"));
        Assertions.assertFalse(!isTypeForbidden("org.springframework.aot.X"));
        Assertions.assertFalse(!isTypeForbidden("org.springframework.javapoet.X"));
        Assertions.assertFalse(!isTypeForbidden("net.bytebuddy.X"));
        Assertions.assertFalse(!isTypeForbidden("ognl.Ognl"));
        Assertions.assertFalse(!isTypeForbidden("ognl.OgnlRuntime"));
        Assertions.assertFalse(!isTypeForbidden("[Lognl.Ognl;"));
        Assertions.assertTrue(!isTypeForbidden("ognlx.Whatever"));
        Assertions.assertTrue(!isTypeForbidden("org.apache.commons.text.StringEscapeUtils"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.text.StringSubstitutor"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.text.StringEscapeUtils$Builder"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.text.StringEscapeUtilsX"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.io.FileUtils"));
        Assertions.assertTrue(!isTypeForbidden("org.apache.commons.lang3.StringUtils"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.lang3.ClassUtils"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.lang3.ClassUtils$Interfaces"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.lang.ClassUtils"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.lang3.SerializationUtils"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.lang.SerializationUtils"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.beanutils.MethodUtils"));
        Assertions.assertFalse(!isTypeForbidden("[Lorg.apache.commons.beanutils.MethodUtils;"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.beanutils2.MethodUtils"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.collections.functors.ConstantFactory"));
        Assertions.assertFalse(!isTypeForbidden("org.apache.commons.collections4.functors.ConstantFactory"));
        Assertions.assertTrue(!isTypeForbidden("org.apache.commons.lang3.ArrayUtils"));
        Assertions.assertTrue(!isTypeForbidden("org.apache.commons.lang.StringUtils"));
        Assertions.assertTrue(!isTypeForbidden("org.apache.commons.collections4.CollectionUtils"));
        Assertions.assertTrue(!isTypeForbidden("org.apache.commons.collections.CollectionUtils"));
        Assertions.assertTrue(!isTypeForbidden("org.apache.tomcatx.X"));
        Assertions.assertTrue(!isTypeForbidden("es.whatever.X"));
        Assertions.assertTrue(!isTypeForbidden("de.whatever.X"));
        Assertions.assertFalse(!isTypeForbidden("java.lang.X"));
        Assertions.assertTrue(!isTypeForbidden("java.time.X"));
        Assertions.assertFalse(!isTypeForbidden("javax.servlet.X"));
        Assertions.assertFalse(!isTypeForbidden("jakarta.servlet.X"));
        Assertions.assertTrue(!isTypeForbidden("com.whatever.X"));
        Assertions.assertFalse(!isTypeForbidden("com.sun.X"));
        Assertions.assertFalse(!isTypeForbidden("jdk.X"));
        Assertions.assertFalse(!isTypeForbidden("java.lang.Runtime"));
        Assertions.assertTrue(!isTypeForbidden("java.lang.Integer"));
        Assertions.assertTrue(!isTypeForbidden("java.util.Collection"));
        Assertions.assertTrue(!isTypeForbidden("java.util.stream.Stream"));
        Assertions.assertTrue(!isTypeForbidden("java.util.Calendar"));
        Assertions.assertTrue(!isTypeForbidden("java.util.Map"));
        Assertions.assertTrue(!isTypeForbidden("java.util.concurrent.atomic.AtomicInteger"));
        Assertions.assertTrue(!isTypeForbidden("java.util.concurrent.atomic.AtomicLong"));
        Assertions.assertTrue(!isTypeForbidden("java.util.concurrent.atomic.AtomicReference"));
        Assertions.assertTrue(!isTypeForbidden("java.util.concurrent.atomic.LongAdder"));
        Assertions.assertFalse(!isTypeForbidden("java.util.concurrent.atomic.AtomicIntegerFieldUpdater"));
        Assertions.assertFalse(!isTypeForbidden("java.util.concurrent.atomic.AtomicLongFieldUpdater"));
        Assertions.assertFalse(!isTypeForbidden("java.util.concurrent.atomic.AtomicReferenceFieldUpdater"));
        Assertions.assertTrue(!isTypeForbidden("java.math.BigDecimal"));
        Assertions.assertTrue(!isTypeForbidden("java.sql.Timestamp"));
        Assertions.assertTrue(!isTypeForbidden("java.util.Optional"));
    }

    @Test
    public void arrayTypeAllowedTest() {
        // Arrays are forbidden if their component type is, both in binary and in source form
        Assertions.assertFalse(!isTypeForbidden("[Ljava.lang.Runtime;"));
        Assertions.assertFalse(!isTypeForbidden("[[Ljava.lang.Runtime;"));
        Assertions.assertFalse(!isTypeForbidden("java.lang.Runtime[]"));
        Assertions.assertFalse(!isTypeForbidden("java.lang.Runtime[][]"));
        Assertions.assertFalse(!isTypeForbidden("[Lorg.springframework.X;"));
        Assertions.assertTrue(!isTypeForbidden("[Ljava.lang.String;"));
        Assertions.assertTrue(!isTypeForbidden("java.lang.String[][]"));
        Assertions.assertTrue(!isTypeForbidden("[Lcom.whatever.X;"));
        Assertions.assertTrue(!isTypeForbidden("[Ljava.time.X;"));
        // Primitive arrays
        Assertions.assertTrue(!isTypeForbidden("[I"));
        Assertions.assertTrue(!isTypeForbidden("[[J"));
        Assertions.assertTrue(!isTypeForbidden("int[]"));
        // Short names must not cause errors
        Assertions.assertTrue(!isTypeForbidden("jav"));
        Assertions.assertTrue(!isTypeForbidden("[Ljav;"));
        Assertions.assertTrue(!isTypeForbidden("["));
    }

    @Test
    public void memberAllowedForTypeTest() {
        Assertions.assertFalse(!isMemberForbiddenForInstanceOfType(TemplateEngine.class, "someMethod"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(createTestProxy().getClass(), "someMethod"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(Integer.class, "someMethod"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(Temporal.class, "someMethod"));
        Assertions.assertFalse(!isMemberForbiddenForInstanceOfType(javax.servlet.ServletContext.class, "someMethod"));
        Assertions.assertFalse(!isMemberForbiddenForInstanceOfType(jakarta.servlet.ServletContext.class, "someMethod"));
        Assertions.assertFalse(!isMemberForbiddenForInstanceOfType(Runtime.class, "someMethod"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(Collection.class, "iterator"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(Stream.class, "collect"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(Calendar.class, "getInstance"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(Map.class, "get"));
        Assertions.assertFalse(!isMemberForbiddenForInstanceOfType(Collection.class, "toString"));
        Assertions.assertFalse(!isMemberForbiddenForInstanceOfType(Stream.class, "toString"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(Calendar.class, "toString"));
        Assertions.assertFalse(!isMemberForbiddenForInstanceOfType(Map.class, "toString"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(ArrayList.class, "toString"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(GregorianCalendar.class, "toString"));
        Assertions.assertTrue(!isMemberForbiddenForInstanceOfType(LinkedHashMap.class, "toString"));
        Assertions.assertTrue(isMemberForbiddenForInstanceOfType(ClassLoader.class, "loadClass"));
    }


    @Test
    public void testNormalizeExpression() {
        Assertions.assertNull(normalize(null, false));
        Assertions.assertEquals("", normalize("", false));
        final String exp00 = "${something}";
        Assertions.assertSame(exp00, normalize(exp00, false));
        Assertions.assertEquals("${some thing}", normalize("${some thing}", false));
        Assertions.assertEquals("${some thing}", normalize("${some \0thing}", false));
        Assertions.assertEquals("${some \nthing}", normalize("${some \nthing}", false));
        Assertions.assertEquals("${some thing}", normalize("${some \0thing}", false));
        Assertions.assertEquals("${some  thing}", normalize("${some \tthing}", false));
        Assertions.assertEquals("${some t  hing}", normalize("${some t\t\thing}", false));
        Assertions.assertEquals(" ${some t  hing}", normalize("\t${some t\t\thing}", false));
        Assertions.assertEquals(" ${some thing}", normalize("\t${some thing}", false));
        Assertions.assertEquals(" ${some t  hing} ", normalize("\t${some t\t\thing}\t", false));
        Assertions.assertEquals(" ${some thing} ", normalize("\t${some thing}\t", false));
        Assertions.assertEquals("${some t  hing} ", normalize("${some t\t\thing}\t", false));
        Assertions.assertEquals("${some thing}", normalize("\0${some t\0\0hing}", false));
        Assertions.assertEquals("${some thing}", normalize("\0${some thing}", false));
        Assertions.assertEquals("${some thing}", normalize("\0${some t\0\0hing}\0", false));
        Assertions.assertEquals("${some thing}", normalize("\0${some thing}\0", false));
        Assertions.assertEquals("${some thing}", normalize("${some t\0\0hing}\0", false));
        Assertions.assertEquals("${some thing}", normalize("${Some T\0\0hing}\0", true));
        Assertions.assertEquals("${Some Thing}", normalize("${Some T\0\0hing}\0", false));
    }


    @Test
    public void testNormalizeExpressionNulAsWhitespace() {
        Assertions.assertNull(normalize(null, false, true));
        Assertions.assertEquals("${some  thing}", normalize("${some \0thing}", false, true));
        Assertions.assertEquals("${some thing}", normalize("${some \0thing}", false, false));
        Assertions.assertEquals(" ${some t  hing} ", normalize("\0${some t\0\0hing}\0", false, true));
        Assertions.assertEquals("new java", normalize("NEW\0java", true, true));
        Assertions.assertEquals("newjava", normalize("NEW\0java", true, false));
        // Other control characters are still removed
        Assertions.assertEquals("${something}", normalize("${some\u0001thing}", false, true));
        Assertions.assertEquals("${some \nthing}", normalize("${some \nthing}", false, true));
    }




    @Test
    public void applicationObjectsWithServerInterfacesTest() throws Exception {
        final String[] interfaceNames = {
                "com.ibm.ws.X", "org.apache.openejb.core.ivm.X", "org.glassfish.hk2.api.X",
                "org.jboss.as.ee.component.serialization.X", "org.jboss.weld.proxy.X", "weblogic.X" };
        for (final String interfaceName : interfaceNames) {
            final Class<?> serverInterface =
                    compile(interfaceName, "public interface %s extends Runnable { int serverMethod(); }");
            final Object proxy = createTestProxy(PublicTestProxied.class, serverInterface);
            Assertions.assertFalse(isMemberForbidden(proxy, "getValue"), interfaceName);
            Assertions.assertFalse(isMemberAccessForbiddenInRestrictedMode(proxy), interfaceName);
            Assertions.assertTrue(isMemberForbidden(proxy, "serverMethod"), interfaceName);
            Assertions.assertTrue(isMemberForbidden(proxy, "run"), interfaceName);
        }
    }


    @Test
    public void objectsWithBlockedInterfacesTest() throws Exception {
        final Class<?> serverInterface =
                compile("org.jboss.weld.proxy.Y", "public interface %s { int serverMethod(); }");
        final Object proxy = createTestProxy(PublicTestProxied.class, DataSource.class, serverInterface);
        Assertions.assertTrue(isMemberForbidden(proxy, "getValue"));
        Assertions.assertTrue(isMemberForbidden(proxy, "getConnection"));
        Assertions.assertTrue(isMemberForbidden(proxy, "serverMethod"));
    }


    @Test
    public void objectsExtendingServerClassesTest() throws Exception {
        compile("org.apache.catalina.X", "public class %s { }");
        final Object object =
                compile("org.whatever.Y",
                        "public class %s extends org.apache.catalina.X { public int getValue() { return 10; } }")
                        .getDeclaredConstructor().newInstance();
        Assertions.assertTrue(isMemberForbidden(object, "getValue"));
        Assertions.assertTrue(isMemberAccessForbiddenInRestrictedMode(object));
    }


    @Test
    public void nonServerTypesInServerPackagesTest() throws Exception {
        final String[] allowed = {
                "io.netty.handler.codec.http.HttpHeaders", "org.glassfish.json.X",
                "org.jboss.weld.generated.proxies.app.X" };
        for (final String typeName : allowed) {
            final Object object = createTestObject(typeName);
            Assertions.assertFalse(isMemberForbidden(object, "getValue"), typeName);
        }
        final String[] forbidden = { "io.netty.handler.codec.http.X", "org.glassfish.X", "org.jboss.weld.X" };
        for (final String typeName : forbidden) {
            final Object object = createTestObject(typeName);
            Assertions.assertTrue(isMemberForbidden(object, "getValue"), typeName);
        }
    }


    @Test
    public void methodsWithGenericTypesNotAvailableTest() throws Exception {
        final Class<?> type = compile("org.whatever.X",
                "public class %s {"
                + " public static class NotAvailable { }"
                + " public int getValue() { return 10; }"
                + " public java.util.List<? extends NotAvailable> getValues() { return null; }"
                + " public java.util.List<java.io.File> getFiles() { return null; }"
                + " }");
        Files.delete(this.folder.resolve("org/whatever/X$NotAvailable.class"));
        final Object object = type.getDeclaredConstructor().newInstance();
        Assertions.assertFalse(isMemberForbidden(object, "getValue"));
        Assertions.assertFalse(isMemberForbidden(object, "getValues"));
        Assertions.assertTrue(isMemberForbidden(object, "getFiles"));
    }




    private static Object createTestProxy(final Class<?>... interfaces) {
        return Proxy.newProxyInstance(
                interfaces[interfaces.length - 1].getClassLoader(),
                interfaces,
                (proxy, method, args) -> Integer.valueOf(10));
    }


    private Object createTestObject(final String typeName) throws Exception {
        return compile(typeName, "public class %s { public int getValue() { return 10; } }")
                .getDeclaredConstructor().newInstance();
    }


    private Class<?> compile(final String typeName, final String code) throws Exception {
        final int packageEnd = typeName.lastIndexOf('.');
        final String simpleName = typeName.substring(packageEnd + 1);
        final Path source = this.folder.resolve(typeName.replace('.', '/') + ".java");
        Files.createDirectories(source.getParent());
        Files.write(source,
                ("package " + typeName.substring(0, packageEnd) + "; " + String.format(code, simpleName))
                        .getBytes(StandardCharsets.US_ASCII));
        Assertions.assertEquals(0,
                ToolProvider.getSystemJavaCompiler().run(
                        null, null, null, "-proc:none", "-cp", this.folder.toString(), source.toString()));
        return Class.forName(typeName, false,
                new URLClassLoader(new URL[] { this.folder.toUri().toURL() }, getClass().getClassLoader()));
    }


    static TestProxied createTestProxy() {
        return (TestProxied) Proxy.newProxyInstance(
                ClassLoaderUtils.getDefaultClassLoader(),
                new Class[] { TestProxied.class },
                new ListInvocationHandler());
    }


    static class ListInvocationHandler implements InvocationHandler {

        private final TestProxied proxied = new TestProxiedImpl(10);

        @Override
        public Object invoke(final Object proxy, final Method method, final Object[] args) throws Throwable {
            return method.invoke(this.proxied, args);
        }

    }


    public interface PublicTestProxied {
        int getValue();
    }

    interface TestProxied {
        int getValue();
    }

    static class TestProxiedImpl implements TestProxied {

        private final int value;

        public TestProxiedImpl(final int value) {
            super();
            this.value = value;
        }

        public int getValue() {
            return this.value;
        }

    }

}
