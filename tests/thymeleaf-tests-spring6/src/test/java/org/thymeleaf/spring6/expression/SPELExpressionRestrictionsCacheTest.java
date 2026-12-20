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
package org.thymeleaf.spring6.expression;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.thymeleaf.cache.AbstractCacheManager;
import org.thymeleaf.cache.ExpressionCacheKey;
import org.thymeleaf.cache.ICache;
import org.thymeleaf.cache.ICacheEntryValidityChecker;
import org.thymeleaf.cache.ICacheManager;
import org.thymeleaf.cache.TemplateCacheKey;
import org.thymeleaf.context.ExpressionContext;
import org.thymeleaf.engine.TemplateModel;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.standard.expression.StandardExpressionExecutionContext;
import org.thymeleaf.standard.expression.VariableExpression;


/*
 * The result of checking whether an expression is only matched inside its string literals is remembered, but only for
 * the expressions that are allowed, and only for the execution of exactly the same expression in restricted mode.
 */
public class SPELExpressionRestrictionsCacheTest {

    private static final String CACHE_TYPE = "spelsl";
    private static final String FORBIDDEN_MESSAGE =
            "Instantiation of new objects and access to static classes or parameters is forbidden in this context";


    @Test
    public void testAllowedExpressions() {
        final TestCacheManager cacheManager = new TestCacheManager();
        final SpringTemplateEngine templateEngine = templateEngine(cacheManager);
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals("new item", restricted(templateEngine, "'new item'"));
            Assertions.assertEquals("a param", restricted(templateEngine, "'a param'"));
        }
        Assertions.assertEquals(setOf("'new item'", "'a param'"), cacheManager.expressions());
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "new java.util.ArrayList()", "'new item' + new java.util.ArrayList()", "'new item' + param.x", "param.x",
            "'new item' + T(java.lang.Math).abs(1)", "'new item' +", "'new item"
    })
    public void testForbiddenExpressions(final String expression) {
        final TestCacheManager cacheManager = new TestCacheManager();
        final SpringTemplateEngine templateEngine = templateEngine(cacheManager);
        for (int i = 0; i < 3; i++) {
            assertForbidden(templateEngine, expression);
            Assertions.assertEquals("new item", restricted(templateEngine, "'new item'"));
        }
        Assertions.assertEquals(setOf("'new item'"), cacheManager.expressions());
    }


    @Test
    public void testForbiddenExpressionsAllowedInNormalMode() {
        final TestCacheManager cacheManager = new TestCacheManager();
        final SpringTemplateEngine templateEngine = templateEngine(cacheManager);
        final String expression = "'new item' + new java.util.ArrayList().size()";
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals("new item0", normal(templateEngine, expression));
            assertForbidden(templateEngine, expression);
        }
        // Same expression object in both modes
        final VariableExpression variableExpression = new VariableExpression(expression);
        for (int i = 0; i < 3; i++) {
            Assertions.assertEquals("new item0",
                    evaluate(templateEngine, variableExpression, StandardExpressionExecutionContext.NORMAL));
            assertForbidden(() -> evaluate(templateEngine, variableExpression, StandardExpressionExecutionContext.RESTRICTED));
        }
        Assertions.assertEquals(Collections.emptySet(), cacheManager.expressions());
    }


    @Test
    public void testNormalModeIsNotRemembered() {
        final TestCacheManager cacheManager = new TestCacheManager();
        final SpringTemplateEngine templateEngine = templateEngine(cacheManager);
        Assertions.assertEquals("new item", normal(templateEngine, "'new item'"));
        Assertions.assertEquals(Collections.emptySet(), cacheManager.expressions());
        Assertions.assertEquals("new item", restricted(templateEngine, "'new item'"));
        Assertions.assertEquals(setOf("'new item'"), cacheManager.expressions());
    }


    @Test
    public void testOtherValuesInCache() {
        // The cache returns, for every expression, the value that was stored for an allowed one
        final TestCacheManager cacheManager = new TestCacheManager();
        final SpringTemplateEngine templateEngine = templateEngine(cacheManager);
        Assertions.assertEquals("new item", restricted(templateEngine, "'new item'"));
        final Object stored = cacheManager.values.get(new ExpressionCacheKey(CACHE_TYPE, "'new item'"));
        Assertions.assertNotNull(stored);
        for (final Object value : new Object[] { stored, Boolean.TRUE, "'new item' + param.x", new Object() }) {
            cacheManager.fixedValue = value;
            assertForbidden(templateEngine, "'new item' + param.x");
            assertForbidden(templateEngine, "'NEW ITEM' + new java.util.ArrayList()");
            Assertions.assertEquals("a new item", restricted(templateEngine, "'a new item'"));
        }
    }


    @Test
    public void testNoCache() {
        for (final ICacheManager cacheManager : new ICacheManager[] { null, new NoCacheManager() }) {
            final SpringTemplateEngine templateEngine = templateEngine(cacheManager);
            for (int i = 0; i < 3; i++) {
                Assertions.assertEquals("new item", restricted(templateEngine, "'new item'"));
                assertForbidden(templateEngine, "'new item' + new java.util.ArrayList()");
            }
        }
    }




    private static SpringTemplateEngine templateEngine(final ICacheManager cacheManager) {
        final SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setCacheManager(cacheManager);
        return templateEngine;
    }


    private static String normal(final SpringTemplateEngine templateEngine, final String expression) {
        return evaluate(templateEngine, new VariableExpression(expression), StandardExpressionExecutionContext.NORMAL);
    }


    private static String restricted(final SpringTemplateEngine templateEngine, final String expression) {
        return evaluate(templateEngine, new VariableExpression(expression), StandardExpressionExecutionContext.RESTRICTED);
    }


    private static String evaluate(
            final SpringTemplateEngine templateEngine, final VariableExpression expression,
            final StandardExpressionExecutionContext expContext) {
        return String.valueOf(
                SPELVariableExpressionEvaluator.INSTANCE.evaluate(
                        new ExpressionContext(templateEngine.getConfiguration(), Locale.US), expression, expContext));
    }


    private static void assertForbidden(final SpringTemplateEngine templateEngine, final String expression) {
        assertForbidden(() -> restricted(templateEngine, expression));
    }


    private static void assertForbidden(final Executable executable) {
        final Exception e = Assertions.assertThrows(Exception.class, executable);
        Assertions.assertTrue(String.valueOf(e.getMessage()).startsWith(FORBIDDEN_MESSAGE), e.getMessage());
    }


    private static Set<String> setOf(final String... values) {
        return new HashSet<>(Arrays.asList(values));
    }




    private static class NoCacheManager extends AbstractCacheManager {

        @Override
        protected ICache<TemplateCacheKey, TemplateModel> initializeTemplateCache() {
            return null;
        }

        @Override
        protected ICache<ExpressionCacheKey, Object> initializeExpressionCache() {
            return null;
        }

    }


    private static final class TestCacheManager extends NoCacheManager {

        private final Map<ExpressionCacheKey, Object> values = new ConcurrentHashMap<>();
        private Object fixedValue = null;

        Set<String> expressions() {
            final Set<String> expressions = new HashSet<>();
            for (final ExpressionCacheKey key : this.values.keySet()) {
                if (CACHE_TYPE.equals(key.getType())) {
                    expressions.add(key.getExpression0());
                }
            }
            return expressions;
        }

        @Override
        protected ICache<ExpressionCacheKey, Object> initializeExpressionCache() {
            return new ICache<ExpressionCacheKey, Object>() {

                @Override
                public void put(final ExpressionCacheKey key, final Object value) {
                    TestCacheManager.this.values.put(key, value);
                }

                @Override
                public Object get(final ExpressionCacheKey key) {
                    if (TestCacheManager.this.fixedValue != null && CACHE_TYPE.equals(key.getType())) {
                        return TestCacheManager.this.fixedValue;
                    }
                    return TestCacheManager.this.values.get(key);
                }

                @Override
                public Object get(
                        final ExpressionCacheKey key,
                        final ICacheEntryValidityChecker<? super ExpressionCacheKey, ? super Object> validityChecker) {
                    return get(key);
                }

                @Override
                public void clear() {
                    TestCacheManager.this.values.clear();
                }

                @Override
                public void clearKey(final ExpressionCacheKey key) {
                    TestCacheManager.this.values.remove(key);
                }

                @Override
                public Set<ExpressionCacheKey> keySet() {
                    return TestCacheManager.this.values.keySet();
                }

            };
        }

    }


}
