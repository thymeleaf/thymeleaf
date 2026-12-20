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
package org.thymeleaf.standard.expression;

import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import ognl.ASTCtor;
import ognl.ASTEval;
import ognl.ASTMap;
import ognl.ASTStaticField;
import ognl.ASTStaticMethod;
import ognl.ASTVarRef;
import ognl.AbstractMemberAccess;
import ognl.ClassResolver;
import ognl.MemberAccess;
import ognl.Node;
import ognl.OgnlContext;
import ognl.OgnlException;
import ognl.OgnlRuntime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.thymeleaf.IEngineConfiguration;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.IContext;
import org.thymeleaf.context.IExpressionContext;
import org.thymeleaf.context.ITemplateContext;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.standard.util.StandardExpressionUtils;
import org.thymeleaf.util.ExpressionUtils;

/**
 * <p>
 *   Evaluator for variable expressions ({@code ${...}}) in Thymeleaf Standard Expressions, using the
 *   OGNL expression language.
 * </p>
 * <p>
 *   Note a class with this name existed since 2.0.9, but it was completely reimplemented
 *   in Thymeleaf 3.0
 * </p>
 *
 * @author Daniel Fern&aacute;ndez
 * 
 * @since 3.0.0
 *
 */
public final class OGNLVariableExpressionEvaluator
        implements IStandardVariableExpressionEvaluator {
    
    
    private static final Logger logger = LoggerFactory.getLogger(OGNLVariableExpressionEvaluator.class);

    private static final String EXPRESSION_CACHE_TYPE_OGNL = "ognl";


    private static final Map<String,Object> CONTEXT_VARIABLES_MAP_NOEXPOBJECTS_RESTRICTIONS =
            (Map<String,Object>) (Map<?,?>)Collections.singletonMap(
                    OGNLContextPropertyAccessor.RESTRICT_EXPRESSION_OBJECTS,
                    OGNLContextPropertyAccessor.RESTRICT_EXPRESSION_OBJECTS);

    private static final MemberAccess MEMBER_ACCESS = new ThymeleafACLMemberAccess();
    private static final ThymeleafACLClassResolver CLASS_RESOLVER = new ThymeleafACLClassResolver();

    private final boolean applyOGNLShortcuts;




    public OGNLVariableExpressionEvaluator(final boolean applyOGNLShortcuts) {

        super();

        this.applyOGNLShortcuts = applyOGNLShortcuts;

        /*
         * INITIALIZE AND REGISTER THE PROPERTY ACCESSOR
         */
        final OGNLContextPropertyAccessor accessor = new OGNLContextPropertyAccessor();
        OgnlRuntime.setPropertyAccessor(IContext.class, accessor);

    }




    public final Object evaluate(
            final IExpressionContext context,
            final IStandardVariableExpression expression,
            final StandardExpressionExecutionContext expContext) {
        return evaluate(context, expression, expContext, this.applyOGNLShortcuts);
    }




    private static Object evaluate(
        final IExpressionContext context,
        final IStandardVariableExpression expression,
        final StandardExpressionExecutionContext expContext,
        final boolean applyOGNLShortcuts) {

        final IEngineConfiguration configuration = context.getConfiguration();

        final String exp = expression.getExpression();
        final boolean useSelectionAsRoot = expression.getUseSelectionAsRoot();

        if (exp == null) {
            throw new TemplateProcessingException("Expression content is null, which is not allowed");
        }

        ComputedOGNLExpression parsedExpression;
        try {
            parsedExpression =
                    obtainComputedOGNLExpression(configuration, expression, exp, expContext, applyOGNLShortcuts);
            if (parsedExpression.isShortcut()
                    && (expContext.getRestrictVariableAccess() || expContext.getRestrictExternalAccess())) {
                parsedExpression = parsedExpression.getNonShortcutExpression(exp);
            }
        } catch (final OgnlException e) {
            throw new TemplateProcessingException(
                    "Exception evaluating OGNL expression: \"" + expression.getExpression() + "\"", e);
        }

        if (expContext.getRestrictVariableAccess()) {
            checkRestrictedVariables(parsedExpression.expression);
        }
        if (expContext.getRestrictExternalAccess()) {
            checkExternalAccess(parsedExpression.expression);
        }

        try {

            if (logger.isTraceEnabled()) {
                logger.trace("[THYMELEAF][{}] OGNL expression: evaluating expression \"{}\" on target", TemplateEngine.threadIndex(), expression.getExpression());
            }

            final Map<String,Object> contextVariablesMap;
            if (parsedExpression.mightNeedExpressionObjects) {

                // The IExpressionObjects implementation returned by processing contexts that include the Standard
                // Dialects will be lazy in the creation of expression objects (i.e. they won't be created until really
                // needed). And in order for this behaviour to be accepted by OGNL, we will be wrapping this object
                // inside an implementation of Map<String,Object>, which will afterwards be fed to the constructor
                // of an OgnlContext object.

                // Note this will never happen with shortcut expressions, as the '#' character with which all
                // expression object names start is not allowed by the OGNLShortcutExpression parser.

                contextVariablesMap =
                        new OGNLExpressionObjectsWrapper(context.getExpressionObjects(), expContext.getRestrictVariableAccess());

                // We might need to apply restrictions on the request parameters. In the case of OGNL, the only way we
                // can actually communicate with the PropertyAccessor, (OGNLVariablesMapPropertyAccessor), which is the
                // agent in charge of applying such restrictions, is by adding a context variable that the property accessor
                // can later lookup during evaluation.
                if (expContext.getRestrictVariableAccess()) {
                    contextVariablesMap.put(OGNLContextPropertyAccessor.RESTRICT_EXPRESSION_OBJECTS, OGNLContextPropertyAccessor.RESTRICT_EXPRESSION_OBJECTS);
                }

            } else {

                if (expContext.getRestrictVariableAccess()) {
                    contextVariablesMap = CONTEXT_VARIABLES_MAP_NOEXPOBJECTS_RESTRICTIONS;
                } else {
                    contextVariablesMap = Collections.EMPTY_MAP;
                }

            }


            // The root object on which we will evaluate expressions will depend on whether a selection target is
            // active or not...
            final ITemplateContext templateContext = (context instanceof ITemplateContext ? (ITemplateContext) context : null);
            final Object evaluationRoot =
                    (useSelectionAsRoot && templateContext != null && templateContext.hasSelectionTarget()? templateContext.getSelectionTarget() : templateContext);

            // Execute the expression!
            Object result;
            try {
                result = executeExpression(
                        configuration, parsedExpression.expression, contextVariablesMap, evaluationRoot,
                        expContext.getRestrictVariableAccess());
            } catch (final OGNLShortcutExpression.OGNLShortcutExpressionNotApplicableException notApplicable) {
                // We tried to apply shortcuts, but it is not possible for this expression even if it parsed OK,
                // so we need to replace it in the cache with the same expression parsed by OGNL (non-shortcut), so that
                // this exception is not thrown again. And then let OGNL evaluate only the levels not evaluated yet. Note
                // the expression for these remaining levels is not cached.
                invalidateComputedOGNLExpression(configuration, expression, exp);
                obtainComputedOGNLExpression(configuration, expression, exp, expContext, false);
                result = executeOGNLExpression(
                        ognl.Ognl.parseExpression(notApplicable.getRemainingExpression()), contextVariablesMap,
                        evaluationRoot, notApplicable.getTarget(), expContext.getRestrictVariableAccess());
            }

            if (!expContext.getPerformTypeConversion()) {
                return result;
            }

            final IStandardConversionService conversionService =
                    StandardExpressions.getConversionService(configuration);

            return conversionService.convert(context, result, String.class);
            
        } catch (final Exception e) {
            throw new TemplateProcessingException(
                    "Exception evaluating OGNL expression: \"" + expression.getExpression() + "\"", e);
        }
        
    }



    
    private static ComputedOGNLExpression obtainComputedOGNLExpression(
            final IEngineConfiguration configuration,
            final IStandardVariableExpression expression, final String exp,
            final StandardExpressionExecutionContext expContext,
            final boolean applyOGNLShortcuts) throws OgnlException {

        // If restrictions apply, we want to avoid applying shortcuts so that we delegate to OGNL validation
        // of method calls and references to allowed classes.
        final boolean doApplyOGNLShortcuts =
                applyOGNLShortcuts &&
                        !expContext.getRestrictVariableAccess() && !expContext.getRestrictExternalAccess();

        if (expContext.getRestrictExternalAccess()
                && StandardExpressionUtils.containsExternalAccess(exp)
                && OGNLExpressionRestrictions.containsExternalAccessOutsideStringLiterals(configuration, exp)) {
            throw new TemplateProcessingException(
                "Instantiation of new objects and access to static classes or parameters is forbidden in this context");
        }

        if (expression instanceof VariableExpression) {

            final VariableExpression vexpression = (VariableExpression) expression;

            Object cachedExpression = vexpression.getCachedExpression();
            if (cachedExpression != null && cachedExpression instanceof ComputedOGNLExpression) {
                return (ComputedOGNLExpression) cachedExpression;
            }
            cachedExpression = parseComputedOGNLExpression(configuration, exp, doApplyOGNLShortcuts);
            if (cachedExpression != null) {
                vexpression.setCachedExpression(cachedExpression);
            }
            return (ComputedOGNLExpression) cachedExpression;

        }

        if (expression instanceof SelectionVariableExpression) {

            final SelectionVariableExpression vexpression = (SelectionVariableExpression) expression;

            Object cachedExpression = vexpression.getCachedExpression();
            if (cachedExpression != null && cachedExpression instanceof ComputedOGNLExpression) {
                return (ComputedOGNLExpression) cachedExpression;
            }
            cachedExpression = parseComputedOGNLExpression(configuration, exp, doApplyOGNLShortcuts);
            if (cachedExpression != null) {
                vexpression.setCachedExpression(cachedExpression);
            }
            return (ComputedOGNLExpression) cachedExpression;

        }

        return parseComputedOGNLExpression(configuration, exp, doApplyOGNLShortcuts);

    }


    private static ComputedOGNLExpression parseComputedOGNLExpression(
            final IEngineConfiguration configuration,
            final String exp, final boolean applyOGNLShortcuts)
            throws OgnlException {

        ComputedOGNLExpression parsedExpression =
                (ComputedOGNLExpression) ExpressionCache.getFromCache(configuration, exp, EXPRESSION_CACHE_TYPE_OGNL);
        if (parsedExpression != null) {
            return parsedExpression;
        }
        // The result of parsing might be an OGNL expression AST or a ShortcutOGNLExpression (for simple cases)
        parsedExpression = parseExpression(exp, applyOGNLShortcuts);
        ExpressionCache.putIntoCache(configuration, exp, parsedExpression, EXPRESSION_CACHE_TYPE_OGNL);
        return parsedExpression;

    }


    private static void invalidateComputedOGNLExpression(
            final IEngineConfiguration configuration, final IStandardVariableExpression expression, final String exp) {

        if (expression instanceof VariableExpression) {
            final VariableExpression vexpression = (VariableExpression) expression;
            vexpression.setCachedExpression(null);
        } else if (expression instanceof SelectionVariableExpression) {
            final SelectionVariableExpression vexpression = (SelectionVariableExpression) expression;
            vexpression.setCachedExpression(null);
        }
        ExpressionCache.removeFromCache(configuration, exp, EXPRESSION_CACHE_TYPE_OGNL);

    }
    
    
    
    
    @Override
    public String toString() {
        return "OGNL";
    }








    private static ComputedOGNLExpression parseExpression(
            final String expression, final boolean applyOGNLShortcuts)
            throws OgnlException {

        final boolean mightNeedExpressionObjects = StandardExpressionUtils.mightNeedExpressionObjects(expression);

        if (applyOGNLShortcuts) {
            final String[] parsedExpression = OGNLShortcutExpression.parse(expression);
            if (parsedExpression != null) {
                return new ComputedOGNLExpression(new OGNLShortcutExpression(parsedExpression), mightNeedExpressionObjects);
            }
        }

        return new ComputedOGNLExpression(ognl.Ognl.parseExpression(expression), mightNeedExpressionObjects);
        
    }



    private static Object executeExpression(
            final IEngineConfiguration configuration, final Object parsedExpression,
            final Map<String,Object> context, final Object root, final boolean restrictVariableAccess)
            throws Exception {

        if (parsedExpression instanceof OGNLShortcutExpression) {
            return ((OGNLShortcutExpression) parsedExpression).evaluate(configuration, root);
        }

        return executeOGNLExpression(parsedExpression, context, root, root, restrictVariableAccess);

    }


    private static Object executeOGNLExpression(
            final Object parsedExpression, final Map<String,Object> context,
            final Object root, final Object target, final boolean restrictVariableAccess)
            throws Exception {

        // The context variables map must not be copied into the OgnlContext (see ThymeleafOGNLContext)
        final OgnlContext ognlContext =
                new ThymeleafOGNLContext(MEMBER_ACCESS, CLASS_RESOLVER, context, restrictVariableAccess);
        // OGNL 3.4.9 to 3.4.12 ignore the root passed to Ognl.getValue(...) if the context does not define one
        ognlContext.setRoot(root);
        return ognl.Ognl.getValue(parsedExpression, ognlContext, target);

    }


    private static void checkRestrictedVariables(final Object parsedExpression) {
        if (parsedExpression instanceof Node) {
            checkRestrictedVariables((Node) parsedExpression);
        }
    }


    private static void checkRestrictedVariables(final Node node) {
        if (node instanceof ASTVarRef) {
            final String varName = node.toString();
            // All OGNL variable references start with '#'
            if (varName.length() > 1) {
                final String name = varName.substring(1);
                if (OGNLExpressionObjectsWrapper.isRestricted(name)) {
                    throw new TemplateProcessingException(
                            String.format("Access to variable '%s' is forbidden in this context.", varName));
                }
            }
        }
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            checkRestrictedVariables(node.jjtGetChild(i));
        }
    }


    static void checkExternalAccess(final Object parsedExpression) {
        if (parsedExpression instanceof Node) {
            checkExternalAccess((Node) parsedExpression);
        }
    }


    private static void checkExternalAccess(final Node node) {
        // Maps with a specified class (#@SomeMap@{...}) are instantiated from that class
        if (node instanceof ASTCtor || node instanceof ASTStaticMethod || node instanceof ASTStaticField
                || node instanceof ASTEval
                || (node instanceof ASTMap && node.toString().startsWith("#@"))) {
            throw new TemplateProcessingException(
                    "Instantiation of new objects and access to static classes or parameters is forbidden in this context");
        }
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            checkExternalAccess(node.jjtGetChild(i));
        }
    }




    private static final class ComputedOGNLExpression {

        final Object expression;
        final boolean mightNeedExpressionObjects;
        private volatile ComputedOGNLExpression nonShortcutExpression = null;

        ComputedOGNLExpression(final Object expression, final boolean mightNeedExpressionObjects) {
            super();
            this.expression = expression;
            this.mightNeedExpressionObjects = mightNeedExpressionObjects;
        }

        boolean isShortcut() {
            return this.expression instanceof OGNLShortcutExpression;
        }

        ComputedOGNLExpression getNonShortcutExpression(final String exp) throws OgnlException {
            ComputedOGNLExpression computedExpression = this.nonShortcutExpression;
            if (computedExpression == null) {
                computedExpression = parseExpression(exp, false);
                this.nonShortcutExpression = computedExpression;
            }
            return computedExpression;
        }


    }


    static final class ThymeleafACLClassResolver implements ClassResolver {

        private final ClassResolver classResolver;

        public ThymeleafACLClassResolver() {
            super();
            this.classResolver = new ThymeleafDefaultClassResolver();
        }

        @Override
        public <T> Class<T> classForName(final String className, final OgnlContext context) throws ClassNotFoundException {
            if (ExpressionUtils.isTypeForbidden(className)) {
                throw new TemplateProcessingException(
                        String.format(
                                "Access is forbidden for type '%s' in this expression context.", className));

            }
            return this.classResolver.classForName(className, context);
        }

    }


    /*
     * We need to implement this instead of directly using OGNL's DefaultClassResolver because OGNL's
     * prepends "java.lang." to class names it cannot find, which is not wanted here.
     * Other than that, the code in this class is the same as "ognl.DefaultClassResolver".
     */
    static final class ThymeleafDefaultClassResolver implements ClassResolver {

        private final ConcurrentHashMap<String, Class<?>> classes = new ConcurrentHashMap<>(101);

        ThymeleafDefaultClassResolver() {
            super();
        }

        @SuppressWarnings("unchecked")
        public <T> Class<T> classForName(final String className, final OgnlContext context) throws ClassNotFoundException {
            Class<?> result = this.classes.get(className);
            if (result != null) {
                return (Class<T>) result;
            }
            result = toClassForName(className);
            this.classes.putIfAbsent(className, result);
            return (Class<T>) result;
        }

        private Class<?> toClassForName(String className) throws ClassNotFoundException {
            return Class.forName(className);
        }

    }


    static final class ThymeleafACLMemberAccess extends AbstractMemberAccess {

        ThymeleafACLMemberAccess() {
            super();
        }

        @Override
        public boolean isAccessible(final OgnlContext context, final Object target, final Member member, final String propertyName) {
            int modifiers = member.getModifiers();
            if (!Modifier.isPublic(modifiers)) {
                return false;
            }
            final boolean restricted =
                    !(context instanceof ThymeleafOGNLContext) || ((ThymeleafOGNLContext) context).restrictVariableAccess;
            if (target instanceof IContext && restricted) {
                throw new TemplateProcessingException(
                        String.format(
                                "Accessing member '%s' of the context object is forbidden in this context.",
                                member.getName()));
            }
            if (restricted && ExpressionUtils.isMemberForbiddenInRestrictedMode(target, member.getName())) {
                throw new TemplateProcessingException(
                        String.format(
                                "Accessing member '%s' is forbidden for type '%s' in this context.",
                                member.getName(), target.getClass()));
            }
            if (member instanceof Method || member instanceof Field) {
                if (ExpressionUtils.isMemberForbidden(target, member.getName())) {
                    throw new TemplateProcessingException(
                            String.format(
                                    "Accessing member '%s' is forbidden for type '%s' in this expression context.",
                                    member.getName(), target.getClass()));
                }
            }
            return true;
        }
    }


    /*
     * Since OGNL 3.4, initial values can only be copied into an OgnlContext's internal map. Copying the context
     * variables map would create all (lazily created) expression objects at each evaluation, fail in restricted mode
     * for restricted expression objects even if not used, and replace OGNL's root and current object with the "root"
     * and "this" expression objects (reserved keys in OgnlContext). So the context variables map is queried directly
     * instead, in the same order as in previous OGNL versions: OGNL reserved keys, then context variables, then any
     * variables set during evaluation.
     */
    static final class ThymeleafOGNLContext extends OgnlContext {

        // Keys whose value is computed by OgnlContext itself (see OgnlContext#get)
        private static final Set<String> OGNL_RESERVED_KEYS =
                Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
                        "root", "this", "_traceEvaluations", "_lastEvaluation", "_keepLastEvaluation", "_ignoreReadMethods")));

        private final Map<String,Object> contextVariables;
        private final boolean restrictVariableAccess;

        ThymeleafOGNLContext(
                final MemberAccess memberAccess, final ClassResolver classResolver,
                final Map<String,Object> contextVariables, final boolean restrictVariableAccess) {
            super(memberAccess, classResolver, null, null);
            this.contextVariables = contextVariables;
            this.restrictVariableAccess = restrictVariableAccess;
        }

        @Override
        public Object get(final Object key) {
            if (key != null && !OGNL_RESERVED_KEYS.contains(key.toString()) && this.contextVariables.containsKey(key)) {
                return this.contextVariables.get(key);
            }
            return super.get(key);
        }

        @Override
        public Object put(final String key, final Object value) {
            if (key != null && !OGNL_RESERVED_KEYS.contains(key) && this.contextVariables.containsKey(key)) {
                // Will fail for expression objects (see OGNLExpressionObjectsWrapper#put()), as with previous OGNL versions
                return this.contextVariables.put(key, value);
            }
            return super.put(key, value);
        }

        @Override
        public boolean containsKey(final Object key) {
            return (key != null && this.contextVariables.containsKey(key)) || super.containsKey(key);
        }

    }

}
