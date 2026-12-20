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

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Proxy;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.AbstractMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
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
import java.util.concurrent.ConcurrentHashMap;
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

import org.thymeleaf.exceptions.TemplateProcessingException;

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
                    "org.yaml.snakeyaml.", "scala.",
                    // expression, scripting and template engines
                    "bsh.", "clojure.", "de.odysseus.el.", "freemarker.", "org.apache.commons.jexl.",
                    "org.apache.commons.jexl2.", "org.apache.commons.jexl3.", "org.apache.commons.jxpath.",
                    "org.apache.groovy.", "org.apache.ibatis.", "org.apache.velocity.", "org.codehaus.commons.",
                    "org.codehaus.janino.", "org.graalvm.", "org.mozilla.javascript.", "org.mvel2.", "org.mybatis.",
                    "org.openjdk.nashorn.",
                    // processes and files
                    "org.HdrHistogram.", "org.apache.commons.compress.", "org.apache.commons.exec.",
                    "org.apache.commons.fileupload.", "org.apache.commons.fileupload2.", "org.apache.jasper.",
                    "org.apache.juli.", "org.apache.taglibs.",
                    // HTTP clients
                    "io.micrometer.", "okhttp3.", "org.apache.hc.", "org.apache.http.", "reactor.",
                    // data access
                    "com.alibaba.druid.", "com.mchange.", "liquibase.", "org.apache.commons.dbcp.", "org.flywaydb.",
                    "org.jdbi.", "org.jooq.",
                    // serialization and XML
                    "com.alibaba.fastjson.", "com.alibaba.fastjson2.", "com.thoughtworks.xstream.", "net.sf.saxon.",
                    "org.apache.xalan.", "org.apache.xerces.", "org.codehaus.jackson.", "org.dom4j."));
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
                    "jakarta.servlet.AsyncContext",
                    "jakarta.servlet.Filter",
                    "jakarta.servlet.RequestDispatcher",
                    "jakarta.servlet.Servlet",
                    "javax.servlet.AsyncContext",
                    "javax.servlet.Filter",
                    "javax.servlet.RequestDispatcher",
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
                    "org.thymeleaf.inline.IInliner",
                    "org.thymeleaf.linkbuilder.ILinkBuilder",
                    "org.thymeleaf.messageresolver.IMessageResolver",
                    "org.thymeleaf.model.IModelFactory",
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
                    "org.springframework.boot.web.server.WebServerFactory",
                    // application events
                    "org.springframework.context.ApplicationEventPublisher",
                    "org.springframework.context.event.ApplicationEventMulticaster",
                    // data access and transactions
                    "java.sql.Connection",
                    "java.sql.Statement",
                    "javax.sql.DataSource",
                    "jakarta.persistence.EntityManager",
                    "jakarta.persistence.EntityManagerFactory",
                    "javax.persistence.EntityManager",
                    "javax.persistence.EntityManagerFactory",
                    "org.hibernate.SessionFactory",
                    "org.hibernate.SharedSessionContract",
                    "io.r2dbc.spi.ConnectionFactory",
                    "com.mongodb.client.MongoClient",
                    "com.mongodb.reactivestreams.client.MongoClient",
                    "org.springframework.jdbc.core.JdbcOperations",
                    "org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations",
                    "org.springframework.jdbc.core.simple.JdbcClient",
                    "org.springframework.r2dbc.core.DatabaseClient",
                    "org.springframework.transaction.TransactionManager",
                    "org.springframework.transaction.reactive.TransactionalOperator",
                    "org.springframework.transaction.support.TransactionOperations",
                    "org.springframework.data.elasticsearch.core.ElasticsearchOperations",
                    "org.springframework.data.mongodb.core.MongoOperations",
                    "org.springframework.data.mongodb.core.ReactiveMongoOperations",
                    "org.springframework.data.redis.connection.ReactiveRedisConnectionFactory",
                    "org.springframework.data.redis.connection.RedisConnectionFactory",
                    "org.springframework.data.redis.core.ReactiveRedisOperations",
                    "org.springframework.data.redis.core.RedisOperations",
                    // outbound HTTP, messaging, mail, caches, sessions, scheduling
                    "org.springframework.web.client.RestClient",
                    "org.springframework.web.client.RestClient$Builder",
                    "org.springframework.web.client.RestOperations",
                    "org.springframework.web.reactive.function.client.WebClient",
                    "org.springframework.web.reactive.function.client.WebClient$Builder",
                    "org.springframework.http.client.ClientHttpRequest",
                    "org.springframework.http.client.ClientHttpRequestFactory",
                    "org.springframework.http.client.ClientHttpRequestInitializer",
                    "org.springframework.http.client.reactive.ClientHttpConnector",
                    "org.springframework.boot.web.client.RestTemplateBuilder",
                    "org.springframework.boot.restclient.RestTemplateBuilder",
                    "org.springframework.jndi.JndiAccessor",
                    "org.springframework.jndi.JndiTemplate",
                    "org.springframework.amqp.core.AmqpTemplate",
                    "org.springframework.jms.core.JmsOperations",
                    "org.springframework.kafka.core.KafkaOperations",
                    "org.springframework.messaging.MessageChannel",
                    "org.springframework.messaging.core.MessageSendingOperations",
                    "org.springframework.mail.MailSender",
                    "org.springframework.cache.Cache",
                    "org.springframework.cache.CacheManager",
                    "org.springframework.session.ReactiveSessionRepository",
                    "org.springframework.session.SessionRepository",
                    "org.quartz.Scheduler",
                    "org.springframework.batch.core.launch.JobLauncher",
                    "org.springframework.batch.core.launch.JobOperator",
                    "org.springframework.batch.core.repository.JobRepository",
                    // org.springframework.security
                    "org.springframework.security.authentication.AuthenticationManager",
                    "org.springframework.security.authentication.AuthenticationProvider",
                    "org.springframework.security.authentication.ReactiveAuthenticationManager",
                    "org.springframework.security.core.session.SessionRegistry",
                    "org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager",
                    "org.springframework.security.oauth2.client.OAuth2AuthorizedClientService",
                    "org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientService",
                    "org.springframework.security.oauth2.client.registration.ClientRegistrationRepository",
                    "org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository",
                    "org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository",
                    "org.springframework.security.web.authentication.rememberme.PersistentTokenRepository",
                    "org.springframework.security.web.context.SecurityContextRepository",
                    "org.springframework.security.web.server.context.ServerSecurityContextRepository"));
    private static final Set<Class<?>> BLOCKED_MEMBER_CALL_JAVA_SUPERS;
    // Interfaces that applications usually implement in their own services, so only the members of these services
    // that come from the framework are blocked
    private static final Set<String> BLOCKED_FRAMEWORK_MEMBER_CALL_JAVA_SUPERS_NAMES =
            new HashSet<>(Arrays.asList(
                    "org.springframework.security.core.userdetails.ReactiveUserDetailsService",
                    "org.springframework.security.core.userdetails.UserDetailsPasswordService",
                    "org.springframework.security.core.userdetails.UserDetailsService"));
    private static final Set<Class<?>> BLOCKED_FRAMEWORK_MEMBER_CALL_JAVA_SUPERS;

    // Web servers and application servers, including the adapters of embedded servers
    private static final Set<String> SERVER_PACKAGE_NAME_PREFIXES =
            new HashSet<>(Arrays.asList(
                    "com.caucho.", "com.ibm.websphere.", "com.ibm.ws.", "com.ibm.wsspi.", "com.sun.enterprise.",
                    "fish.payara.", "io.helidon.", "io.netty.", "io.openliberty.", "io.undertow.",
                    "org.apache.catalina.", "org.apache.coyote.", "org.apache.openejb.", "org.apache.tomcat.",
                    "org.apache.tomee.", "org.eclipse.jetty.", "org.glassfish.", "org.jboss.",
                    "org.springframework.boot.jetty.", "org.springframework.boot.reactor.netty.",
                    "org.springframework.boot.tomcat.", "org.springframework.boot.undertow.",
                    "org.springframework.boot.web.embedded.", "org.wildfly.", "org.xnio.",
                    "reactor.netty.", "weblogic."));
    // Types in the packages above that are not server objects: JSON objects, HTTP headers and parameters, and
    // proxies of application classes without a package
    private static final Set<String> NON_SERVER_TYPE_NAME_PREFIXES =
            new HashSet<>(Arrays.asList(
                    "io.netty.handler.codec.http.HttpHeaders", "org.glassfish.json.",
                    "org.jboss.weld.generated.proxies."));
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
                    "org.springframework.web.server.WebSession",
                    // other web frameworks
                    "io.javalin.Javalin",
                    "io.javalin.http.Context",
                    "io.jooby.Context",
                    "io.jooby.Jooby",
                    "io.jooby.Session",
                    "io.ktor.server.application.Application",
                    "io.ktor.server.application.ApplicationCall",
                    "io.micronaut.context.BeanContext",
                    "io.micronaut.http.HttpRequest",
                    "io.micronaut.http.HttpResponse",
                    "io.vertx.core.Context",
                    "io.vertx.core.Vertx",
                    "io.vertx.core.http.HttpServer",
                    "io.vertx.core.http.HttpServerRequest",
                    "io.vertx.core.http.HttpServerResponse",
                    "io.vertx.ext.web.Router",
                    "io.vertx.ext.web.RoutingContext",
                    "io.vertx.ext.web.Session"));
    private static final Set<Class<?>> RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS;
    private static final ClassValue<Boolean> RESTRICTED_BLOCKED_MEMBER_CALL_TYPES =
            new ClassValue<Boolean>() {
                @Override
                protected Boolean computeValue(final Class<?> type) {
                    return Boolean.valueOf(isTypeBlockedForRestrictedMemberCalls(type));
                }
            };

    // Types (exact class names) whose instances do not allow calls to the listed methods in restricted mode
    private static final Map<String,Set<String>> RESTRICTED_BLOCKED_MEMBER_CALLS_BY_TYPE_NAME;
    static {
        final Set<String> authorizationMethods = new HashSet<>(Arrays.asList("expr", "expression", "getContext"));
        final Map<String,Set<String>> restrictedBlocked = new HashMap<>();
        restrictedBlocked.put("org.thymeleaf.extras.springsecurity5.auth.Authorization", authorizationMethods);
        restrictedBlocked.put("org.thymeleaf.extras.springsecurity6.auth.Authorization", authorizationMethods);
        RESTRICTED_BLOCKED_MEMBER_CALLS_BY_TYPE_NAME = Collections.unmodifiableMap(restrictedBlocked);
    }

    // In restricted mode, these expression objects are only available through their restricted variant (if provided
    // at all), i.e. the expression object with the same name followed by IExpressionObjects.RESTRICTED_NAME_MODIFIER
    private static final Set<String> RESTRICTED_VARIANT_EXPRESSION_OBJECT_NAMES =
            Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
                    "conversions", "object",
                    // Provided by the Spring Security integration
                    "authorization")));

    private static final Set<String> RESTRICTED_ATTRIBUTE_MAP_VARIABLE_NAMES =
            new HashSet<>(Arrays.asList("session", "application"));

    // Types whose instances only allow calls to the listed methods (plus methods of the allowed interfaces)
    private static final Map<String,Set<String>> ALLOWED_MEMBER_CALLS_BY_TYPE_NAME;
    // Types whose instances do not allow calls to the listed methods
    private static final Map<String,Set<String>> BLOCKED_MEMBER_CALLS_BY_TYPE_NAME;
    // Methods returning (also as array or type argument) one of these types cannot be called, nor public fields of these
    // types read
    private static final Set<String> BLOCKED_RETURN_TYPE_NAMES =
            new HashSet<>(Arrays.asList(
                    "java.io.File", "java.io.InputStream", "java.io.OutputStream", "java.io.RandomAccessFile",
                    "java.io.Reader", "java.io.Writer",
                    "java.lang.ClassLoader",
                    "java.nio.channels.Channel", "java.nio.file.FileSystem", "java.nio.file.Path",
                    "javax.xml.transform.Result", "javax.xml.transform.Source",
                    "org.springframework.beans.factory.BeanFactory",
                    "org.springframework.context.ApplicationContext",
                    "org.springframework.core.io.Resource",
                    "org.springframework.core.io.ResourceLoader",
                    "org.xml.sax.InputSource"));
    private static final Map<Class<?>,Set<String>> ALLOWED_MEMBER_CALLS_BY_TYPE;
    private static final Map<Class<?>,Set<String>> BLOCKED_MEMBER_CALLS_BY_TYPE;
    private static final Set<Class<?>> BLOCKED_RETURN_TYPES;
    private static final int MAX_CACHED_MEMBER_RESULTS_PER_TYPE = 256;
    // The values computed here are kept by the classes they belong to, which can outlive the class loader of this class
    // (e.g. JDK classes). So they must only contain JDK types, or they would keep that class loader from being collected
    private static final ClassValue<Map<String,Set<String>>> MEMBER_CALL_RULES =
            new ClassValue<Map<String,Set<String>>>() {
                @Override
                protected Map<String,Set<String>> computeValue(final Class<?> type) {
                    return computeMemberCallRules(type);
                }
            };
    // Results are cached per member name, up to a limit (member names come from template code)
    private static final ClassValue<ConcurrentHashMap<String,Boolean>> MEMBER_CALL_RESULTS =
            new ClassValue<ConcurrentHashMap<String,Boolean>>() {
                @Override
                protected ConcurrentHashMap<String,Boolean> computeValue(final Class<?> type) {
                    return new ConcurrentHashMap<>();
                }
            };

    // Keys of the member call rules of a type. Except for the first one, they are only present if the rule applies
    private static final String RULE_BLOCKED = "blocked";
    private static final String RULE_ALLOWED_ONLY = "allowedOnly";
    private static final String RULE_BOOT_INTERNAL = "bootInternal";
    private static final String RULE_SERVER_TYPE = "serverType";
    // Not all public fields could be read, so neither these rules nor their results can be cached
    private static final String RULE_INCOMPLETE = "incomplete";

    static {
        final Set<String> jacksonMapperMethods =
                new HashSet<>(Arrays.asList(
                        "writeValueAsString", "writeValueAsBytes", "valueToTree", "writer", "writerFor",
                        "writerWithDefaultPrettyPrinter", "writerWithView"));
        final Set<String> jacksonWriterMethods =
                new HashSet<>(Arrays.asList(
                        "writeValueAsString", "writeValueAsBytes", "forType", "withDefaultPrettyPrinter", "withView"));
        final Map<String,Set<String>> allowed = new HashMap<>();
        allowed.put("org.springframework.core.env.Environment",
                new HashSet<>(Arrays.asList(
                        "getProperty", "getRequiredProperty", "containsProperty", "resolvePlaceholders",
                        "resolveRequiredPlaceholders", "getActiveProfiles", "getDefaultProfiles", "acceptsProfiles",
                        "matchesProfiles")));
        allowed.put("com.fasterxml.jackson.databind.ObjectMapper", jacksonMapperMethods);
        allowed.put("com.fasterxml.jackson.databind.ObjectWriter", jacksonWriterMethods);
        allowed.put("com.fasterxml.jackson.databind.ObjectReader", Collections.emptySet());
        allowed.put("tools.jackson.databind.ObjectMapper", jacksonMapperMethods);
        allowed.put("tools.jackson.databind.ObjectWriter", jacksonWriterMethods);
        allowed.put("tools.jackson.databind.ObjectReader", Collections.emptySet());
        final Set<String> servletContextMethods =
                new HashSet<>(Arrays.asList(
                        "getAttribute", "getAttributeNames", "getContextPath", "getEffectiveMajorVersion",
                        "getEffectiveMinorVersion", "getInitParameter", "getInitParameterNames", "getMajorVersion",
                        "getMimeType", "getMinorVersion", "getRequestCharacterEncoding", "getResponseCharacterEncoding",
                        "getServerInfo", "getServletContextName", "getSessionTimeout", "getVirtualServerName"));
        allowed.put("org.springframework.context.MessageSource", Collections.singleton("getMessage"));
        allowed.put("com.google.gson.Gson", new HashSet<>(Arrays.asList("toJson", "toJsonTree")));
        allowed.put("jakarta.servlet.ServletContext", servletContextMethods);
        allowed.put("javax.servlet.ServletContext", servletContextMethods);
        ALLOWED_MEMBER_CALLS_BY_TYPE_NAME = Collections.unmodifiableMap(allowed);
        final Map<String,Set<String>> blocked = new HashMap<>();
        blocked.put("org.thymeleaf.web.IWebApplication",
                new HashSet<>(Arrays.asList(
                        "getResource", "getResourceAsStream", "removeAttribute", "resourceExists", "setAttributeValue")));
        blocked.put("org.thymeleaf.web.IWebSession", new HashSet<>(Arrays.asList("removeAttribute", "setAttributeValue")));
        blocked.put("org.thymeleaf.web.IWebExchange", new HashSet<>(Arrays.asList("removeAttribute", "setAttributeValue")));
        blocked.put("java.lang.AutoCloseable", Collections.singleton("close"));
        blocked.put("java.lang.Boolean", Collections.singleton("getBoolean"));
        blocked.put("java.lang.Integer", Collections.singleton("getInteger"));
        blocked.put("java.lang.Long", Collections.singleton("getLong"));
        blocked.put("java.util.Locale", Collections.singleton("setDefault"));
        blocked.put("java.util.TimeZone", Collections.singleton("setDefault"));
        blocked.put("org.springframework.beans.factory.DisposableBean", Collections.singleton("destroy"));
        blocked.put("org.springframework.beans.factory.InitializingBean", Collections.singleton("afterPropertiesSet"));
        blocked.put("org.springframework.context.Lifecycle", new HashSet<>(Arrays.asList("start", "stop")));
        blocked.put("org.springframework.context.LifecycleProcessor", new HashSet<>(Arrays.asList("onClose", "onRefresh")));
        blocked.put("org.springframework.security.core.Authentication", Collections.singleton("setAuthenticated"));
        blocked.put("org.springframework.security.core.CredentialsContainer", Collections.singleton("eraseCredentials"));
        blocked.put("org.springframework.web.multipart.MultipartFile", Collections.singleton("transferTo"));
        blocked.put("org.springframework.http.codec.multipart.Part", Collections.singleton("delete"));
        blocked.put("org.springframework.http.codec.multipart.FilePart", new HashSet<>(Arrays.asList("delete", "transferTo")));
        blocked.put("org.springframework.web.server.WebSession",
                new HashSet<>(Arrays.asList("changeSessionId", "invalidate", "save", "setMaxIdleTime", "start")));
        blocked.put("org.springframework.web.server.ServerWebExchange",
                new HashSet<>(Arrays.asList("checkNotModified", "cleanupMultipart", "getFormData", "getMultipartData", "mutate")));
        blocked.put("org.springframework.http.server.reactive.ServerHttpRequest",
                new HashSet<>(Arrays.asList("getBody", "mutate")));
        blocked.put("org.springframework.http.server.reactive.ServerHttpResponse",
                new HashSet<>(Arrays.asList(
                        "addCookie", "beforeCommit", "setComplete", "setRawStatusCode", "setStatusCode", "writeAndFlushWith",
                        "writeWith")));
        blocked.put("org.springframework.security.core.context.SecurityContext", Collections.singleton("setAuthentication"));
        blocked.put("org.springframework.http.converter.HttpMessageConverter", new HashSet<>(Arrays.asList("read", "write")));
        blocked.put("org.springframework.http.codec.HttpMessageReader", new HashSet<>(Arrays.asList("read", "readMono")));
        blocked.put("org.springframework.http.codec.HttpMessageWriter", Collections.singleton("write"));
        final Set<String> requestMethods =
                new HashSet<>(Arrays.asList(
                        "authenticate", "changeSessionId", "getInputStream", "getPart", "getParts", "getReader",
                        "getRequestDispatcher", "login", "logout", "removeAttribute", "setAttribute",
                        "setCharacterEncoding", "startAsync", "upgrade"));
        final Set<String> responseMethods =
                new HashSet<>(Arrays.asList(
                        "addCookie", "addDateHeader", "addHeader", "addIntHeader", "flushBuffer", "getOutputStream",
                        "getWriter", "reset", "resetBuffer", "sendError", "sendRedirect", "setBufferSize",
                        "setCharacterEncoding", "setContentLength", "setContentLengthLong", "setContentType",
                        "setDateHeader", "setHeader", "setIntHeader", "setLocale", "setStatus", "setTrailerFields"));
        final Set<String> sessionMethods =
                new HashSet<>(Arrays.asList(
                        "invalidate", "putValue", "removeAttribute", "removeValue", "setAttribute",
                        "setMaxInactiveInterval"));
        for (final String servletPackage : new String[] { "jakarta.servlet.", "javax.servlet." }) {
            blocked.put(servletPackage + "http.Part", new HashSet<>(Arrays.asList("delete", "write")));
            blocked.put(servletPackage + "ServletRequest", requestMethods);
            blocked.put(servletPackage + "ServletResponse", responseMethods);
            blocked.put(servletPackage + "http.HttpSession", sessionMethods);
        }
        BLOCKED_MEMBER_CALLS_BY_TYPE_NAME = Collections.unmodifiableMap(blocked);
    }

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
        BLOCKED_FRAMEWORK_MEMBER_CALL_JAVA_SUPERS = loadAvailableClasses(BLOCKED_FRAMEWORK_MEMBER_CALL_JAVA_SUPERS_NAMES);
        RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS = loadAvailableClasses(RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS_NAMES);
        ALLOWED_MEMBER_CALLS_BY_TYPE = loadAvailableClasses(ALLOWED_MEMBER_CALLS_BY_TYPE_NAME);
        BLOCKED_MEMBER_CALLS_BY_TYPE = loadAvailableClasses(BLOCKED_MEMBER_CALLS_BY_TYPE_NAME);
        BLOCKED_RETURN_TYPES = loadAvailableClasses(BLOCKED_RETURN_TYPE_NAMES);
    }


    private static Map<Class<?>,Set<String>> loadAvailableClasses(final Map<String,Set<String>> classNames) {
        final Map<Class<?>,Set<String>> result = new HashMap<>();
        for (final Class<?> type : loadAvailableClasses(classNames.keySet())) {
            result.put(type, classNames.get(type.getName()));
        }
        return Collections.unmodifiableMap(result);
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
        final String exp = (normalizeCase ? expression.toLowerCase(Locale.ROOT) : expression);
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
        // Both forms can be combined (e.g. "[Ljava.lang.String;[]"), so they are removed until none is left
        String name = typeName;
        boolean changed = true;
        while (changed) {
            changed = false;
            while (name.endsWith("[]")) {
                name = name.substring(0, name.length() - 2);
                changed = true;
            }
            int i = 0;
            while (i < name.length() && name.charAt(i) == '[') {
                i++;
            }
            if (i > 0) {
                name = name.substring(i);
                changed = true;
            }
            if (name.length() > 2 && name.charAt(0) == 'L' && name.charAt(name.length() - 1) == ';') {
                name = name.substring(1, name.length() - 1);
                changed = true;
            }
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
        return BLOCKED_TYPE_REFERENCE_PACKAGE_NAME_PREFIXES.stream().anyMatch(typeName::startsWith)
                || SERVER_PACKAGE_NAME_PREFIXES.stream().anyMatch(typeName::startsWith);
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
        final ConcurrentHashMap<String,Boolean> results = MEMBER_CALL_RESULTS.get(type);
        final Boolean cached = results.get(memberName);
        if (cached != null) {
            return cached.booleanValue();
        }
        final Map<String,Set<String>> rules = MEMBER_CALL_RULES.get(type);
        final boolean result = computeMemberForbiddenForInstanceOfType(type, rules, memberName);
        if (rules.containsKey(RULE_INCOMPLETE)) {
            MEMBER_CALL_RULES.remove(type);
            return result;
        }
        if (results.size() < MAX_CACHED_MEMBER_RESULTS_PER_TYPE) {
            results.put(memberName, Boolean.valueOf(result));
        }
        return result;
    }


    private static boolean computeMemberForbiddenForInstanceOfType(
            final Class<?> type, final Map<String,Set<String>> rules, final String memberName) {

        final String typeName = type.getName();

        if (isMemberForbiddenByRules(type, rules, memberName)) {
            return true;
        }

        final boolean blockedType = isTypeBlockedForMemberCalls(type);
        if (!blockedType && !isTypeBlockedForAllPurposes(typeName)) {
            return false;
        }

        // We know the package or the type is blocked, so whether we can actually call methods or see fields of it
        // depends on other checks like whether the class (inside the blocked package) is allowed, or whether the method
        // is declared in an allowed package or interface. Also, enums, annotations and proxies in blocked packages are
        // allowed, unless their type itself is blocked.

        if (!blockedType) {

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
            final Class<?> targetType = (Class<?>) target;
            return !ALLOWED_CLASS_METHODS.contains(normalizedMemberName) &&
                    (BLOCKED_CLASS_METHODS.contains(normalizedMemberName) || isTypeForbidden(targetType.getName())
                            || isMemberForbiddenForInstanceOfType(targetType, normalizedMemberName));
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
        return RESTRICTED_BLOCKED_MEMBER_CALL_TYPES.get(target.getClass()).booleanValue();
    }


    /**
     * <p>
     *   Determines whether access to the specified member of the target is forbidden when expressions are
     *   executed in restricted mode (i.e. with restricted variable access). This includes all the cases determined
     *   by {@link #isMemberAccessForbiddenInRestrictedMode(Object)}, and is checked in addition to
     *   {@link #isMemberForbidden(Object, String)}.
     * </p>
     *
     * @param target the target object (can be null).
     * @param memberName the name of the member (method or field).
     * @return whether access to the member of the target is forbidden in restricted mode.
     * @since 3.1.8
     */
    public static boolean isMemberForbiddenInRestrictedMode(final Object target, final String memberName) {
        Validate.notNull(memberName, "Member name cannot be null");
        if (isMemberAccessForbiddenInRestrictedMode(target)) {
            return true;
        }
        if (target == null || target instanceof Class<?>) {
            return false;
        }
        final Set<String> blockedMembers = RESTRICTED_BLOCKED_MEMBER_CALLS_BY_TYPE_NAME.get(target.getClass().getName());
        return blockedMembers != null && blockedMembers.contains(normalize(memberName, false));
    }


    /**
     * <p>
     *   Determines whether, in restricted mode, the expression object with the specified name can only be accessed
     *   through its restricted variant: the expression object with the same name followed by
     *   {@link org.thymeleaf.expression.IExpressionObjects#RESTRICTED_NAME_MODIFIER}. If no such variant is
     *   available, the expression object resolves to {@code null} in restricted mode.
     * </p>
     *
     * @param expressionObjectName the name of the expression object.
     * @return whether only the restricted variant of the expression object can be accessed in restricted mode.
     * @since 3.1.8
     */
    public static boolean isRestrictedVariantRequired(final String expressionObjectName) {
        return RESTRICTED_VARIANT_EXPRESSION_OBJECT_NAMES.contains(expressionObjectName);
    }


    static boolean isTypeBlockedForRestrictedMemberCalls(final Class<?> type) {
        if (RESTRICTED_BLOCKED_MEMBER_CALL_JAVA_SUPERS.stream().anyMatch(i -> i.isAssignableFrom(type))) {
            return true;
        }
        return isServerObjectType(type);
    }


    // Interfaces are not checked, as servers add their own to the proxies they create for application objects
    private static boolean isServerObjectType(final Class<?> type) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            if (isServerType(c)) {
                return true;
            }
        }
        return false;
    }


    private static boolean isServerType(final Class<?> type) {
        final String typeName = type.getName();
        return SERVER_PACKAGE_NAME_PREFIXES.stream().anyMatch(typeName::startsWith)
                && NON_SERVER_TYPE_NAME_PREFIXES.stream().noneMatch(typeName::startsWith);
    }


    private static boolean isServletApiType(final Class<?> type) {
        return type.getName().startsWith("jakarta.servlet.") || type.getName().startsWith("javax.servlet.");
    }


    /**
     * <p>
     *   Determines whether a variable or attribute with the specified name cannot be accessed from expressions
     *   executed in restricted mode. Names following the naming conventions of Java packages (i.e. containing
     *   a dot) are, by convention, used by web servers, web frameworks and libraries for their own request,
     *   session and application attributes.
     * </p>
     *
     * @param name the name of the variable or attribute (can be null).
     * @return whether the variable or attribute cannot be accessed in restricted mode.
     * @since 3.1.8
     */
    public static boolean isVariableNameForbiddenInRestrictedMode(final String name) {
        return name != null && name.indexOf('.') >= 0;
    }


    /**
     * <p>
     *   Returns the value of a context variable as it should be made available to expressions executed in
     *   restricted mode. The maps of session and application attributes are returned as read-only views that
     *   do not allow access to the attributes forbidden by {@link #isVariableNameForbiddenInRestrictedMode(String)}.
     * </p>
     *
     * @param name the name of the variable.
     * @param value the value of the variable (can be null).
     * @return the value to be made available in restricted mode.
     * @since 3.1.8
     */
    public static Object toRestrictedModeVariableValue(final String name, final Object value) {
        if (value instanceof Map<?,?> && RESTRICTED_ATTRIBUTE_MAP_VARIABLE_NAMES.contains(name)) {
            return new RestrictedAttributeMap((Map<?,?>) value);
        }
        return value;
    }


    private static String forbiddenVariableMessage(final Object name) {
        return "Access to variable \"" + name + "\" is forbidden in this context. Note some restrictions apply to " +
                "variable access. For example, variables and attributes whose names contain a dot, which by convention " +
                "are reserved to web servers, web frameworks and libraries, cannot be accessed in preprocessing and " +
                "unescaped expressions, in TEXT template mode, in fragment insertion specifications and " +
                "in some specific attribute processors.";
    }


    private static boolean isDeclaredInAllowedSuper(final Class<?> type, final String memberName) {
        return ALLOWED_JAVA_SUPERS.stream()
                .filter(i -> i.isAssignableFrom(type))
                .anyMatch(i -> Arrays.stream(i.getDeclaredMethods()).anyMatch(m -> memberName.equals(m.getName())));
    }


    // Spring Boot's actuator and auto-configuration classes (including their configuration properties), and
    // Spring Cloud's context management classes
    private static boolean isBootInternalTypeName(final String typeName) {
        if (typeName.startsWith("org.springframework.boot.")) {
            return typeName.startsWith("org.springframework.boot.actuate.") || typeName.contains(".autoconfigure.");
        }
        return typeName.startsWith("org.springframework.cloud.context.")
                || typeName.startsWith("org.springframework.cloud.endpoint.");
    }


    // Also actuator endpoints and the configuration properties of auto-configurations, whatever their package
    private static boolean isBootInternalType(final Class<?> type) {
        final String typeName = type.getName();
        if (isBootInternalTypeName(typeName)) {
            return true;
        }
        try {
            for (final Annotation annotation : type.getDeclaredAnnotations()) {
                final String annotationName = annotation.annotationType().getName();
                if (annotationName.startsWith("org.springframework.boot.actuate.endpoint.")) {
                    return true;
                }
                if (typeName.contains(".autoconfigure.")
                        && annotationName.equals("org.springframework.boot.context.properties.ConfigurationProperties")) {
                    return true;
                }
            }
        } catch (final RuntimeException | LinkageError e) {
            // Annotations that cannot be read are ignored
        }
        return false;
    }


    private static Set<Class<?>> allSupertypes(final Class<?> type) {
        final Set<Class<?>> supertypes = new LinkedHashSet<>();
        final Deque<Class<?>> pending = new ArrayDeque<>();
        pending.add(type);
        while (!pending.isEmpty()) {
            final Class<?> current = pending.poll();
            if (!supertypes.add(current)) {
                continue;
            }
            if (current.getSuperclass() != null) {
                pending.add(current.getSuperclass());
            }
            pending.addAll(Arrays.asList(current.getInterfaces()));
        }
        return supertypes;
    }


    private static boolean referencesBlockedReturnType(final Type type, final int depth) {
        if (depth > 5 || type == null) {
            return false;
        }
        try {
            return computeReferencesBlockedReturnType(type, depth);
        } catch (final TypeNotPresentException | LinkageError e) {
            // Types that are not available cannot be one of the blocked ones
            return false;
        }
    }


    private static boolean computeReferencesBlockedReturnType(final Type type, final int depth) {
        if (type instanceof Class<?>) {
            Class<?> component = (Class<?>) type;
            while (component.isArray()) {
                component = component.getComponentType();
            }
            final Class<?> c = component;
            return BLOCKED_RETURN_TYPES.stream().anyMatch(t -> t.isAssignableFrom(c));
        }
        if (type instanceof ParameterizedType) {
            if (referencesBlockedReturnType(((ParameterizedType) type).getRawType(), depth + 1)) {
                return true;
            }
            for (final Type argument : ((ParameterizedType) type).getActualTypeArguments()) {
                if (referencesBlockedReturnType(argument, depth + 1)) {
                    return true;
                }
            }
            return false;
        }
        if (type instanceof GenericArrayType) {
            return referencesBlockedReturnType(((GenericArrayType) type).getGenericComponentType(), depth + 1);
        }
        if (type instanceof WildcardType) {
            for (final Type bound : ((WildcardType) type).getUpperBounds()) {
                if (referencesBlockedReturnType(bound, depth + 1)) {
                    return true;
                }
            }
            return false;
        }
        if (type instanceof TypeVariable<?>) {
            for (final Type bound : ((TypeVariable<?>) type).getBounds()) {
                if (referencesBlockedReturnType(bound, depth + 1)) {
                    return true;
                }
            }
        }
        return false;
    }


    // Returns false if not all the public fields could be read
    private static boolean addPublicFields(final Class<?> type, final List<Field> fields) {
        try {
            fields.addAll(Arrays.asList(type.getFields()));
            return true;
        } catch (final LinkageError e) {
            // The type of a field is not available, which makes all the fields declared by the same class unreadable.
            // Fields declared by other classes in the hierarchy can still be read, so they are obtained class by class
            for (final Class<?> supertype : allSupertypes(type)) {
                try {
                    for (final Field field : supertype.getDeclaredFields()) {
                        if (Modifier.isPublic(field.getModifiers())) {
                            fields.add(field);
                        }
                    }
                } catch (final LinkageError ignored) {
                    // The fields of this class cannot be read by expressions either
                }
            }
            return false;
        }
    }


    private static Map<String,Set<String>> computeMemberCallRules(final Class<?> type) {

        final Map<String,Set<String>> rules = new HashMap<>();

        Set<String> allowedOnly = null;
        for (final Map.Entry<Class<?>,Set<String>> entry : ALLOWED_MEMBER_CALLS_BY_TYPE.entrySet()) {
            if (entry.getKey().isAssignableFrom(type)) {
                if (allowedOnly == null) {
                    allowedOnly = new HashSet<>(entry.getValue());
                } else {
                    allowedOnly.retainAll(entry.getValue());
                }
            }
        }
        if (allowedOnly != null) {
            rules.put(RULE_ALLOWED_ONLY, allowedOnly);
        }

        final Set<String> blocked = new HashSet<>();
        for (final Map.Entry<Class<?>,Set<String>> entry : BLOCKED_MEMBER_CALLS_BY_TYPE.entrySet()) {
            if (entry.getKey().isAssignableFrom(type)) {
                blocked.addAll(entry.getValue());
            }
        }
        for (final Method method : type.getMethods()) {
            Type returnType;
            try {
                returnType = method.getGenericReturnType();
            } catch (final RuntimeException | LinkageError e) {
                returnType = method.getReturnType();
            }
            if (referencesBlockedReturnType(returnType, 0) || referencesBlockedReturnType(method.getReturnType(), 0)) {
                blocked.add(method.getName());
            }
        }
        final List<Field> fields = new ArrayList<>();
        if (!addPublicFields(type, fields)) {
            rules.put(RULE_INCOMPLETE, Collections.emptySet());
        }
        for (final Field field : fields) {
            Type fieldType;
            try {
                fieldType = field.getGenericType();
            } catch (final RuntimeException | LinkageError e) {
                fieldType = field.getType();
            }
            if (referencesBlockedReturnType(fieldType, 0) || referencesBlockedReturnType(field.getType(), 0)) {
                blocked.add(field.getName());
            }
        }
        rules.put(RULE_BLOCKED, blocked);

        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            if (isBootInternalType(c)) {
                rules.put(RULE_BOOT_INTERNAL, Collections.emptySet());
                break;
            }
        }

        final Set<Class<?>> supertypes = allSupertypes(type);
        if (BLOCKED_FRAMEWORK_MEMBER_CALL_JAVA_SUPERS.stream().anyMatch(i -> i.isAssignableFrom(type))) {
            for (final Class<?> supertype : supertypes) {
                if (supertype.getName().startsWith("org.springframework.")) {
                    for (final Method method : supertype.getMethods()) {
                        if (method.getDeclaringClass() != Object.class) {
                            blocked.add(method.getName());
                        }
                    }
                    final List<Field> supertypeFields = new ArrayList<>();
                    addPublicFields(supertype, supertypeFields);
                    for (final Field field : supertypeFields) {
                        blocked.add(field.getName());
                    }
                }
            }
        }

        if (isServerObjectType(type)) {
            final Set<String> servletApiMethods = new HashSet<>();
            for (final Class<?> supertype : supertypes) {
                if (supertype.isInterface() && isServletApiType(supertype)) {
                    for (final Method method : supertype.getDeclaredMethods()) {
                        servletApiMethods.add(method.getName());
                    }
                }
            }
            rules.put(RULE_SERVER_TYPE, servletApiMethods);
        } else {
            for (final Class<?> supertype : supertypes) {
                if (supertype.isInterface() && isServerType(supertype)) {
                    for (final Method method : supertype.getMethods()) {
                        if (!isServletApiType(method.getDeclaringClass())
                                && !isDeclaredInAllowedSuper(type, method.getName())) {
                            blocked.add(method.getName());
                        }
                    }
                }
            }
        }

        return Collections.unmodifiableMap(rules);

    }


    private static boolean isMemberForbiddenByRules(
            final Class<?> type, final Map<String,Set<String>> rules, final String memberName) {
        if (rules.get(RULE_BLOCKED).contains(memberName)) {
            return true;
        }
        if (rules.containsKey(RULE_BOOT_INTERNAL) && !isDeclaredInAllowedSuper(type, memberName)) {
            return true;
        }
        final Set<String> allowedOnly = rules.get(RULE_ALLOWED_ONLY);
        if (allowedOnly != null && !allowedOnly.contains(memberName) && !isDeclaredInAllowedSuper(type, memberName)) {
            return true;
        }
        final Set<String> servletApiMethods = rules.get(RULE_SERVER_TYPE);
        return servletApiMethods != null && !servletApiMethods.contains(memberName)
                && !isDeclaredInAllowedSuper(type, memberName);
    }


    private static final class RestrictedAttributeMap extends AbstractMap<Object,Object> {

        private final Map<?,?> map;

        RestrictedAttributeMap(final Map<?,?> map) {
            super();
            this.map = map;
        }

        // The name is computed only once, so that the checked name and the name used for the lookup are the same
        private static Object checkedKey(final Object key) {
            if (key == null || key instanceof String) {
                if (key != null && isVariableNameForbiddenInRestrictedMode((String) key)) {
                    throw new TemplateProcessingException(forbiddenVariableMessage(key));
                }
                return key;
            }
            final String name = key.toString();
            if (isVariableNameForbiddenInRestrictedMode(name)) {
                throw new TemplateProcessingException(forbiddenVariableMessage(name));
            }
            return name;
        }

        @Override
        public Object get(final Object key) {
            return this.map.get(checkedKey(key));
        }

        @Override
        public boolean containsKey(final Object key) {
            return this.map.containsKey(checkedKey(key));
        }

        @Override
        public Set<Entry<Object,Object>> entrySet() {
            final Set<Entry<Object,Object>> entries = new LinkedHashSet<>();
            for (final Entry<?,?> entry : this.map.entrySet()) {
                if (entry.getKey() == null || !isVariableNameForbiddenInRestrictedMode(entry.getKey().toString())) {
                    entries.add(new SimpleImmutableEntry<>(entry.getKey(), entry.getValue()));
                }
            }
            return Collections.unmodifiableSet(entries);
        }

    }


    private ExpressionUtils() {
        super();
    }

}
