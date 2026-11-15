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
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Currency;
import java.util.Date;
import java.util.Deque;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Properties;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.AtomicMarkableReference;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.concurrent.atomic.AtomicStampedReference;
import java.util.concurrent.atomic.DoubleAccumulator;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAccumulator;
import java.util.concurrent.atomic.LongAdder;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ExpressionUtils {


    // NOTE these lists are hard-wired into code, so any change to these sets should be synchronized with changes
    // in the corresponding code for quickly checking the fact that a type name might be in the blocking list.
    private static final Set<String> BLOCKED_ALL_PURPOSES_PACKAGE_NAME_PREFIXES =
            new HashSet<>(Arrays.asList(
                    "java.", "javax.", "jakarta.", "jdk.",
                    "org.ietf.jgss.", "org.omg.", "org.w3c.dom.", "org.xml.sax.",
                    "com.sun.", "sun."));
    private static final Set<String> ALLOWED_ALL_PURPOSES_PACKAGE_NAME_PREFIXES =
            new HashSet<>(Arrays.asList(
                    "java.time."));
    private static final Set<String> BLOCKED_TYPE_REFERENCE_PACKAGE_NAME_PREFIXES =
            new HashSet<>(Arrays.asList(
                    "ch.qos.logback.", "com.squareup.javapoet.",
                    "com.zaxxer.hikari.", "com.fasterxml.jackson.", "tools.jackson.",
                    "com.microsoft.sqlserver.", "com.mysql.",
                    "groovy.", "io.netty.", "javassist.", "javax0.geci.", "kotlin.",
                    "net.bytebuddy.", "net.sf.cglib.", "ognl.", "oracle.jdbc.",
                    "org.apache.tomcat.", "org.apache.catalina.", "org.apache.coyote.",
                    "org.apache.el.", "org.apache.naming.", "org.apache.commons.dbcp2.",
                    "org.apache.commons.io.", "org.apache.commons.text.",
                    "org.apache.commons.lang.reflect.", "org.apache.commons.lang3.reflect.",
                    "org.apache.commons.lang.ClassUtils", "org.apache.commons.lang3.ClassUtils",
                    "org.apache.commons.lang.SerializationUtils", "org.apache.commons.lang3.SerializationUtils",
                    "org.apache.commons.beanutils.", "org.apache.commons.beanutils2.",
                    "org.apache.commons.collections.functors.", "org.apache.commons.collections4.functors.",
                    "org.apache.bcel.", "org.apache.derby.", "org.apache.logging.", "org.aspectj.",
                    "org.codehaus.groovy.", "org.eclipse.jetty.", "org.glassfish.", "org.h2.",
                    "org.hibernate.", "org.hsqldb.",
                    "org.javassist.", "org.jboss.", "org.jetbrains.kotlin.", "org.jruby.", "org.junit.",
                    "org.mariadb.", "org.mockito.", "org.mortbay.jetty.", "org.objectweb.asm.", "org.objenesis.",
                    "org.postgresql.", "org.python.", "org.slf4j.", "org.springframework.", "org.thymeleaf.",
                    "org.yaml.snakeyaml.", "scala."));
    private static final Set<String> ALLOWED_TYPE_REFERENCE_CLASS_NAMES =
            new HashSet<>(Arrays.asList(
                    "org.apache.commons.text.StringEscapeUtils",
                    // org.thymeleaf
                    "org.thymeleaf.util.AggregateUtils", "org.thymeleaf.util.ArrayUtils", "org.thymeleaf.util.DateUtils",
                    "org.thymeleaf.util.EvaluationUtils", "org.thymeleaf.util.ListUtils", "org.thymeleaf.util.MapUtils",
                    "org.thymeleaf.util.NumberPointType", "org.thymeleaf.util.NumberUtils", "org.thymeleaf.util.ObjectUtils",
                    "org.thymeleaf.util.SetUtils", "org.thymeleaf.util.StringUtils"));


    private static final Set<String> ALLOWED_JAVA_CLASS_NAMES;
    private static final Set<Class<?>> ALLOWED_JAVA_CLASSES =
            new HashSet<>(Arrays.asList(
                    // java.lang
                    Boolean.class, Byte.class, Character.class, Double.class, Enum.class, Float.class,
                    Integer.class, Long.class, Math.class, Number.class, Short.class, String.class,
                    // java.math
                    BigDecimal.class, BigInteger.class, RoundingMode.class,
                    // java.util
                    ArrayList.class, LinkedList.class, HashMap.class, LinkedHashMap.class, HashSet.class,
                    LinkedHashSet.class, Iterator.class, Enumeration.class, Deque.class, Locale.class, Properties.class,
                    Date.class, Calendar.class, Optional.class, OptionalDouble.class, OptionalInt.class,
                    OptionalLong.class, UUID.class, Currency.class,
                    // java.util.concurrent.atomic
                    AtomicBoolean.class, AtomicInteger.class, AtomicIntegerArray.class,
                    AtomicLong.class, AtomicLongArray.class,
                    AtomicMarkableReference.class, AtomicReference.class, AtomicReferenceArray.class,
                    AtomicStampedReference.class, DoubleAccumulator.class,
                    DoubleAdder.class, LongAccumulator.class, LongAdder.class,
                    // java.sql
                    java.sql.Date.class, Time.class, Timestamp.class,
                    // java.time (note java.time.* is always allowed for general expression access, but these
                    // classes also need to be here in order to be allowed as targets for restricted-mode conversions)
                    java.time.LocalDate.class, java.time.LocalTime.class, java.time.LocalDateTime.class,
                    java.time.OffsetDateTime.class, java.time.OffsetTime.class, java.time.ZonedDateTime.class,
                    java.time.Instant.class, java.time.Duration.class, java.time.Period.class,
                    java.time.Year.class, java.time.YearMonth.class, java.time.MonthDay.class,
                    java.time.DayOfWeek.class, java.time.Month.class, java.time.ZoneId.class, java.time.ZoneOffset.class));

    private static final Set<String> ALLOWED_JAVA_SUPERS_NAMES;
    private static final Set<Class<?>> ALLOWED_JAVA_SUPERS =
            new HashSet<>(Arrays.asList(
                    // java.lang
                    CharSequence.class,
                    // java.util
                    Collection.class, Iterable.class, Iterator.class, List.class, Map.class, Map.Entry.class, Set.class,
                    Calendar.class, TimeZone.class, Stream.class));

    private static final Set<String> BLOCKED_MEMBER_CALL_JAVA_SUPERS_NAMES =
            new HashSet<>(Arrays.asList(
                    // java.lang
                    "java.lang.ClassLoader",
                    // jakarta.servlet, javax.servlet
                    "jakarta.servlet.Filter",
                    "jakarta.servlet.Servlet",
                    "javax.servlet.Filter",
                    "javax.servlet.Servlet",
                    // org.thymeleaf
                    "org.thymeleaf.ITemplateEngine",
                    "org.thymeleaf.IEngineConfiguration",
                    "org.thymeleaf.cache.ICache",
                    "org.thymeleaf.cache.ICacheManager",
                    "org.thymeleaf.context.IEngineContextFactory",
                    "org.thymeleaf.dialect.IDialect",
                    "org.thymeleaf.engine.TemplateManager",
                    "org.thymeleaf.expression.IExpressionObjectFactory",
                    "org.thymeleaf.linkbuilder.ILinkBuilder",
                    "org.thymeleaf.messageresolver.IMessageResolver",
                    "org.thymeleaf.postprocessor.IPostProcessor",
                    "org.thymeleaf.preprocessor.IPreProcessor",
                    "org.thymeleaf.processor.IProcessor",
                    "org.thymeleaf.templateparser.ITemplateParser",
                    "org.thymeleaf.templateparser.markup.decoupled.IDecoupledTemplateLogicResolver",
                    "org.thymeleaf.templateresolver.ITemplateResolver",
                    "org.thymeleaf.templateresolver.TemplateResolution",
                    "org.thymeleaf.templateresource.ITemplateResource",
                    "org.thymeleaf.standard.expression.IStandardExpression",
                    "org.thymeleaf.standard.expression.IStandardVariableExpressionEvaluator",
                    "org.thymeleaf.standard.expression.IStandardExpressionParser",
                    "org.thymeleaf.standard.expression.IStandardConversionService",
                    "org.thymeleaf.spring5.context.IThymeleafRequestContext",
                    "org.thymeleaf.spring5.expression.IThymeleafEvaluationContext",
                    "org.thymeleaf.spring6.context.IThymeleafRequestContext",
                    "org.thymeleaf.spring6.expression.IThymeleafEvaluationContext",
                    // org.springframework
                    "org.springframework.beans.TypeConverter",
                    "org.springframework.beans.factory.BeanFactory",
                    "org.springframework.core.convert.ConversionService",
                    "org.springframework.core.io.ResourceLoader",
                    "org.springframework.core.task.TaskExecutor",
                    "org.springframework.expression.EvaluationContext",
                    "org.springframework.expression.Expression",
                    "org.springframework.expression.ExpressionParser",
                    "org.springframework.http.server.reactive.HttpHandler",
                    "org.springframework.scheduling.TaskScheduler",
                    "org.springframework.web.reactive.HandlerAdapter",
                    "org.springframework.web.reactive.HandlerMapping",
                    "org.springframework.web.reactive.result.view.RequestContext",
                    "org.springframework.web.reactive.result.view.View",
                    "org.springframework.web.reactive.result.view.ViewResolver",
                    "org.springframework.web.server.WebFilter",
                    "org.springframework.web.server.WebHandler",
                    "org.springframework.web.servlet.HandlerAdapter",
                    "org.springframework.web.servlet.HandlerMapping",
                    "org.springframework.web.servlet.View",
                    "org.springframework.web.servlet.ViewResolver",
                    "org.springframework.web.servlet.support.RequestContext",
                    // org.springframework.boot
                    "org.springframework.boot.web.server.WebServer",
                    "org.springframework.boot.web.server.WebServerFactory"));
    private static final Set<Class<?>> BLOCKED_MEMBER_CALL_JAVA_SUPERS;

    private static final Set<String> RESTRICTED_BLOCKED_MEMBER_CALL_PACKAGE_NAME_PREFIXES =
            new HashSet<>(Arrays.asList(
                    "io.netty.", "io.undertow.", "org.apache.catalina.", "org.apache.coyote.", "org.apache.tomcat.",
                    "org.eclipse.jetty.", "org.xnio.", "reactor.netty."));
    private static final Set<String> RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS_NAMES =
            new HashSet<>(Arrays.asList(
                    // jakarta.servlet, javax.servlet
                    "jakarta.servlet.AsyncContext",
                    "jakarta.servlet.RequestDispatcher",
                    "jakarta.servlet.ServletContext",
                    "jakarta.servlet.ServletRequest",
                    "jakarta.servlet.ServletResponse",
                    "jakarta.servlet.http.HttpSession",
                    "jakarta.servlet.http.Part",
                    "javax.servlet.AsyncContext",
                    "javax.servlet.RequestDispatcher",
                    "javax.servlet.ServletContext",
                    "javax.servlet.ServletRequest",
                    "javax.servlet.ServletResponse",
                    "javax.servlet.http.HttpSession",
                    "javax.servlet.http.Part",
                    // org.thymeleaf
                    "org.thymeleaf.web.IWebApplication",
                    "org.thymeleaf.web.IWebExchange",
                    "org.thymeleaf.web.IWebRequest",
                    "org.thymeleaf.web.IWebSession",
                    // org.springframework
                    "org.springframework.beans.factory.config.Scope",
                    "org.springframework.core.io.Resource",
                    "org.springframework.http.server.reactive.ServerHttpRequest",
                    "org.springframework.http.server.reactive.ServerHttpResponse",
                    "org.springframework.web.context.request.WebRequest",
                    "org.springframework.web.HttpRequestHandler",
                    "org.springframework.web.context.request.async.WebAsyncManager",
                    "org.springframework.web.method.HandlerMethod",
                    "org.springframework.web.server.ServerWebExchange",
                    "org.springframework.web.server.WebSession"));
    private static final Set<Class<?>> RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS;

    private static final Set<String> ALLOWED_CLASS_METHODS =
            new HashSet<>(Arrays.asList(
                    "getName", "getSimpleName", "isAssignableFrom", "isInstance",
                    "isInterface", "isPrimitive", "isRecord", "isAnnotation", "isArray", "isEnum"));
    private static final Set<String> BLOCKED_CLASS_METHODS =
            Arrays.stream(Class.class.getDeclaredMethods()).map(Method::getName).collect(Collectors.toSet());


    static {
        ALLOWED_JAVA_CLASS_NAMES = ALLOWED_JAVA_CLASSES.stream().map(Class::getName).collect(Collectors.toSet());
        ALLOWED_JAVA_SUPERS_NAMES = ALLOWED_JAVA_SUPERS.stream().map(Class::getName).collect(Collectors.toSet());
        BLOCKED_MEMBER_CALL_JAVA_SUPERS = loadAvailableClasses(BLOCKED_MEMBER_CALL_JAVA_SUPERS_NAMES);
        RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS = loadAvailableClasses(RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS_NAMES);
    }


    private static Set<Class<?>> loadAvailableClasses(final Set<String> classNames) {
        return classNames.stream().
                map(className -> {
                    // Some of these classes can be present but not loadable (e.g. classes for Spring MVC or WebFlux
                    // views in applications that only include one of them), so loading errors are also tolerated.
                    try {
                        return Optional.of(Class.forName(className, false, ExpressionUtils.class.getClassLoader()));
                    } catch (final ClassNotFoundException | LinkageError e) {
                        return Optional.<Class<?>>empty();
                    }
                }).filter(Optional::isPresent).map(Optional::get).collect(Collectors.toSet());
    }


    public static String normalize(final String expression, boolean normalizeCase) {
        return normalize(expression, normalizeCase, false);
    }


    /**
     * <p>
     *   Normalizes an expression for its text-based checks: removes control characters (except line feeds),
     *   converts all other whitespace into regular whitespace and optionally converts the expression to
     *   lower case. NUL characters can be either removed (like other control characters) or converted into
     *   regular whitespace, for expression languages that consider them token separators.
     * </p>
     *
     * @param expression the expression to be normalized.
     * @param normalizeCase whether the expression should be converted to lower case.
     * @param nulAsWhitespace whether NUL characters should be converted into whitespace instead of removed.
     * @return the normalized expression.
     * @since 3.1.7
     */
    public static String normalize(final String expression, boolean normalizeCase, boolean nulAsWhitespace) {
        if (expression == null) {
            return null;
        }
        final String exp = (normalizeCase ? expression.toLowerCase() : expression);
        StringBuilder strBuilder = null;
        final int expLen = exp.length();
        char c;
        for (int i = 0; i < expLen; i++) {
            c = exp.charAt(i);
            if (c != '\n' && (c < '\u0020' || (c >= '\u007F' && c <= '\u009F') || Character.isWhitespace(c))) {
                if (strBuilder == null) {
                    strBuilder = new StringBuilder(expLen);
                    strBuilder.append(exp, 0, i);
                }
                if (Character.isWhitespace(c) || (nulAsWhitespace && c == (char) 0)) {
                    // For whitespaces (non-linefeed), we are simplifying to a regular whitespace char
                    strBuilder.append(' ');
                }
            } else if (strBuilder != null) {
                strBuilder.append(c);
            }
        }
        return strBuilder == null ? exp : strBuilder.toString();
    }


    static boolean isJavaPackage(final String typeName) {
        return (typeName.length() > 4 && typeName.charAt(0) == 'j' && typeName.charAt(4) == '.' && typeName.charAt(1) == 'a'
                && typeName.charAt(2) == 'v' && typeName.charAt(3) == 'a');
    }


    // Array types are forbidden if their component type is: computes the (innermost) component type name of
    // array type names, both in binary form (e.g. "[[Ljava.lang.String;") and in source form ("java.lang.String[][]").
    // Primitive array descriptors (e.g. "[I") are reduced to the primitive descriptor, which is never forbidden.
    static String componentTypeName(final String typeName) {
        String name = typeName;
        if (name.length() > 0 && name.charAt(0) == '[') {
            int i = 0;
            while (i < name.length() && name.charAt(i) == '[') {
                i++;
            }
            name = name.substring(i);
            if (name.length() > 2 && name.charAt(0) == 'L' && name.charAt(name.length() - 1) == ';') {
                name = name.substring(1, name.length() - 1);
            }
        }
        while (name.endsWith("[]")) {
            name = name.substring(0, name.length() - 2);
        }
        return name;
    }

    static boolean isTypeBlockedForAllPurposes(final String typeName) {
        if (isJavaPackage(typeName) && ALLOWED_ALL_PURPOSES_PACKAGE_NAME_PREFIXES.stream().anyMatch(typeName::startsWith)) {
            return false;
        }
        return BLOCKED_ALL_PURPOSES_PACKAGE_NAME_PREFIXES.stream().anyMatch(typeName::startsWith);
    }

    static boolean isTypeBlockedForTypeReference(final String typeName) {
        if (isTypeBlockedForAllPurposes(typeName)) {
            return true;
        }
        return BLOCKED_TYPE_REFERENCE_PACKAGE_NAME_PREFIXES.stream().anyMatch(typeName::startsWith);
    }



    public static boolean isTypeForbidden(final String typeName) {

        Validate.notNull(typeName, "Type name cannot be null");

        final String normalizedTypeName = componentTypeName(normalize(typeName, false));

        if (!isTypeBlockedForTypeReference(normalizedTypeName)) {
            return false;
        }

        // We know the package is blocked, but certain classes and interfaces in blocked packages are allowed
        return !ALLOWED_JAVA_CLASS_NAMES.contains(normalizedTypeName) && !ALLOWED_JAVA_SUPERS_NAMES.contains(normalizedTypeName)
                && !ALLOWED_TYPE_REFERENCE_CLASS_NAMES.contains(normalizedTypeName);

    }


    // Allowlist of the types that can be used as instantiation targets in certain scenarios of restricted expression
    // execution mode: the allowed classes and interfaces, matched by fully qualified name, so implementations
    // of an allowed interface are not allowed unless they are allowed classes themselves.
    public static boolean isTypeAllowedForRestrictedInstantiation(final String typeName) {
        Validate.notNull(typeName, "Type name cannot be null");
        final String normalizedTypeName = normalize(typeName, false);
        return ALLOWED_JAVA_CLASS_NAMES.contains(normalizedTypeName) || ALLOWED_JAVA_SUPERS_NAMES.contains(normalizedTypeName);
    }



    static boolean isTypeBlockedForMemberCalls(final Class<?> type) {
        return BLOCKED_MEMBER_CALL_JAVA_SUPERS.stream().anyMatch(i -> i.isAssignableFrom(type));
    }


    static boolean isMemberForbiddenForInstanceOfType(final Class<?> type, final String memberName) {

        Validate.notNull(type, "Type cannot be null");

        final String typeName = type.getName();

        if (!isTypeBlockedForAllPurposes(typeName) && !isTypeBlockedForMemberCalls(type)) {
            return false;
        }

        // We know the package is blocked, so whether we can actually call methods or see fields of it depends
        // on other checks like whether the class (inside the blocked package) is allowed, or whether the method
        // is declared in an allowed package or interface. Also, enums, annotations and proxies are always allowed.

        // Enums and annotations in blocked packages are OK
        if (type.isEnum() || type.isAnnotation()) {
            return false;
        }

        // We will allow methods to be called on JDK-proxied classes. These proxied
        // classes are typically created under "jdk.proxyX" packages so calling methods
        // on them would be forbidden by default if we didn't allow this explicitly.
        if (Proxy.isProxyClass(type)) {
            return false;
        }

        if (ALLOWED_JAVA_CLASSES.contains(type)) {
            return false;
        }

        // Otherwise, we will restrict calls to methods declared in one of the allowed interfaces or superclasses
        return ALLOWED_JAVA_SUPERS.stream()
                .filter(i -> i.isAssignableFrom(type))
                .noneMatch(i -> Arrays.stream(i.getDeclaredMethods()).anyMatch(m -> memberName.equals(m.getName())));

    }



    public static boolean isMemberForbidden(final Object target, final String memberName) {

        Validate.notNull(memberName, "Member name cannot be null");

        if (target == null) {
            return false;
        }

        final String normalizedMemberName = normalize(memberName, false);

        // Calling Object#getClass() or Object#toString() will always be allowed
        if ("getClass".equals(normalizedMemberName) || "toString".equals(normalizedMemberName)) {
            return false;
        }

        // If the target itself is a class, that means we are calling a static method on it. And therefore we
        // will need to determine whether the class itself is blocked and whether the method being called is allowed.
        if (target instanceof Class<?>) {
            final String targetTypeName = ((Class<?>) target).getName();
            return !ALLOWED_CLASS_METHODS.contains(normalizedMemberName) &&
                    (BLOCKED_CLASS_METHODS.contains(normalizedMemberName) || isTypeForbidden(targetTypeName));
        }

        return isMemberForbiddenForInstanceOfType(target.getClass(), normalizedMemberName);

    }


    /**
     * <p>
     *   Determines whether access to any members of the specified target is forbidden when expressions are
     *   executed in restricted mode (i.e. with restricted variable access). This applies to objects that
     *   are part of the web server or web framework infrastructure (requests, responses, sessions, application
     *   contexts and others), and is checked in addition to {@link #isMemberForbidden(Object, String)}.
     * </p>
     *
     * @param target the target object (can be null).
     * @return whether access to members of the target is forbidden in restricted mode.
     * @since 3.1.8
     */
    public static boolean isMemberAccessForbiddenInRestrictedMode(final Object target) {
        if (target == null || target instanceof Class<?>) {
            return false;
        }
        final Class<?> type = target.getClass();
        final String typeName = type.getName();
        return RESTRICTED_BLOCKED_MEMBER_CALL_PACKAGE_NAME_PREFIXES.stream().anyMatch(typeName::startsWith)
                || RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS.stream().anyMatch(i -> i.isAssignableFrom(type));
    }


    private ExpressionUtils() {
        super();
    }

}
