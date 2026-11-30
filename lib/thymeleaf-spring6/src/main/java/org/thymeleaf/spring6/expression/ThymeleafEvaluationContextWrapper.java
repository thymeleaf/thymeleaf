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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.context.expression.MapAccessor;
import org.springframework.expression.BeanResolver;
import org.springframework.expression.ConstructorResolver;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.EvaluationException;
import org.springframework.expression.MethodResolver;
import org.springframework.expression.OperatorOverloader;
import org.springframework.expression.PropertyAccessor;
import org.springframework.expression.TypeComparator;
import org.springframework.expression.TypeConverter;
import org.springframework.expression.TypeLocator;
import org.springframework.expression.TypedValue;
import org.springframework.expression.spel.support.ReflectiveMethodResolver;
import org.springframework.expression.spel.support.ReflectivePropertyAccessor;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.thymeleaf.context.IExpressionContext;
import org.thymeleaf.expression.IExpressionObjects;
import org.thymeleaf.standard.expression.StandardExpressionObjectFactory;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext.ThymeleafEvaluationContextACLMethodResolver;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext.ThymeleafEvaluationContextACLPropertyAccessor;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext.ThymeleafEvaluationContextACLTypeLocator;
import org.thymeleaf.util.ExpressionUtils;
import org.thymeleaf.util.Validate;

/**
 * <p>
 *   Implementation of Thymeleaf's {@link IThymeleafEvaluationContext} interface designed to wrap around a
 *   delegated implementation of {@link EvaluationContext}, adding the
 *   Thymeleaf-required {@link PropertyAccessor} implementations and (optionally)
 *   a series of variables to be accessed like {@code #variableName} during expression evaluation.
 * </p>
 * <p>
 *   Note a class with this name existed since 2.1.0, but it was completely reimplemented
 *   in Thymeleaf 3.0
 * </p>
 *
 * @author Daniel Fern&aacute;ndez
 *
 * @since 3.0.3
 *
 */
public final class ThymeleafEvaluationContextWrapper implements IThymeleafEvaluationContext {


    private static final MapAccessor MAP_ACCESSOR_INSTANCE = new MapAccessor();


    private final EvaluationContext delegate;
    private final List<PropertyAccessor> propertyAccessors; // can be initialized to null if we can delegate
    private final TypeLocator typeLocator;                  // can be initialized to null if we can delegate
    private final List<MethodResolver> methodResolvers;     // can be initialized to null if we can delegate
    private final SimpleEvaluationContext restrictedModeContext;
    // Only for wrappers created for restricted mode, which cannot leave it
    private final IExpressionContext restrictedModeExpressionContext;

    private IExpressionObjects expressionObjects = null;
    private boolean variableAccessRestricted = false;
    private Map<String,Object> additionalVariables = null;




    public ThymeleafEvaluationContextWrapper(final EvaluationContext delegate) {
        this(delegate, null);
    }


    private ThymeleafEvaluationContextWrapper(
            final EvaluationContext delegate, final IExpressionContext restrictedModeExpressionContext) {

        super();

        Validate.notNull(delegate, "Evaluation context delegate cannot be null");

        this.delegate = delegate;
        this.restrictedModeExpressionContext = restrictedModeExpressionContext;
        if (restrictedModeExpressionContext != null) {
            this.expressionObjects = restrictedModeExpressionContext.getExpressionObjects();
            this.variableAccessRestricted = true;
        }

        if (this.delegate instanceof ThymeleafEvaluationContext) {

            this.propertyAccessors = null; // No need to initialize our own property accessors
            this.typeLocator = null;       // No need to initialize our own type locator
            this.methodResolvers = null;   // No need to initialize our own method resolvers

        } else {

            // We need to wrap any reflective method resolvers in order to forbid calling methods on any of the blocked classes
            this.propertyAccessors =
                    Stream.concat(
                            Stream.of(SPELContextPropertyAccessor.INSTANCE, MAP_ACCESSOR_INSTANCE),
                            this.delegate.getPropertyAccessors().stream()
                                    .map(pa -> (pa instanceof ReflectivePropertyAccessor) ?
                                            new ThymeleafEvaluationContextACLPropertyAccessor((ReflectivePropertyAccessor) pa) : pa))
                        .collect(Collectors.toList());

            // We need to establish a custom type locator in order to forbid access to certain dangerous classes in expressions
            this.typeLocator =
                    new ThymeleafEvaluationContextACLTypeLocator(this.delegate.getTypeLocator());

            // We need to wrap any reflective method resolvers in order to forbid calling methods on any of the blocked classes
            this.methodResolvers =
                    this.delegate.getMethodResolvers().stream()
                        .map(mr -> (mr instanceof ReflectiveMethodResolver) ?
                                new ThymeleafEvaluationContextACLMethodResolver((ReflectiveMethodResolver) mr) : mr)
                        .collect(Collectors.toList());

        }

        // Build the SimpleEvaluationContext used in restricted mode: an empty evaluation context. This is because
        // resolution of property accessors and ACL method resolvers will be delegated to the superclass to allow for
        // customization by devs, and at the same time providing no constructor resolution at all, no type
        // references (T(...)) and no bean references (@bean), all of which are already blocked by the
        // expression-level checks but will also be blocked here, at the evaluation-context level.
        this.restrictedModeContext = SimpleEvaluationContext.forPropertyAccessors().build();

    }


    /**
     * <p>
     *   Creates a wrapper that evaluates expressions in restricted mode, which cannot be disabled afterwards. The
     *   expression objects of the specified expression context are made available to expressions, and its variables
     *   through {@code #vars}, both with the same restrictions that apply to restricted-mode Thymeleaf expressions.
     * </p>
     *
     * @param delegate the evaluation context to be wrapped.
     * @param expressionContext the expression context whose expression objects and variables are made available.
     * @return the wrapper.
     * @since 3.1.8
     */
    public static ThymeleafEvaluationContextWrapper forRestrictedMode(
            final EvaluationContext delegate, final IExpressionContext expressionContext) {
        Validate.notNull(expressionContext, "Expression context cannot be null");
        return new ThymeleafEvaluationContextWrapper(delegate, expressionContext);
    }


    public TypedValue getRootObject() {
        return this.delegate.getRootObject();
    }

    public List<ConstructorResolver> getConstructorResolvers() {
        if (this.variableAccessRestricted) {
            return this.restrictedModeContext.getConstructorResolvers();
        }
        return this.delegate.getConstructorResolvers();
    }

    public List<MethodResolver> getMethodResolvers() {
        // We are not checking for variable access restrictions here as they are
        // already handled at the expression level, and we need to allow method resolvers
        // to be customizable.
        return this.methodResolvers == null ? this.delegate.getMethodResolvers() : this.methodResolvers;
    }

    public List<PropertyAccessor> getPropertyAccessors() {
        // We are not checking for variable access restrictions here as they are
        // already handled at the expression level, and we need to allow property accessors
        // to be customizable.
        return this.propertyAccessors == null ? this.delegate.getPropertyAccessors() : this.propertyAccessors;
    }

    public TypeLocator getTypeLocator() {
        if (this.variableAccessRestricted) {
            return this.restrictedModeContext.getTypeLocator();
        }
        return this.typeLocator == null ? this.delegate.getTypeLocator() : this.typeLocator;
    }

    public TypeConverter getTypeConverter() {
        return this.delegate.getTypeConverter();
    }

    public TypeComparator getTypeComparator() {
        return this.delegate.getTypeComparator();
    }

    public OperatorOverloader getOperatorOverloader() {
        return this.delegate.getOperatorOverloader();
    }

    public BeanResolver getBeanResolver() {
        if (this.variableAccessRestricted) {
            return this.restrictedModeContext.getBeanResolver();
        }
        final BeanResolver beanResolver = this.delegate.getBeanResolver();
        if (beanResolver == null || beanResolver instanceof ThymeleafEvaluationContext.ThymeleafBeanResolver) {
            return beanResolver;
        }
        return new ThymeleafEvaluationContext.ThymeleafBeanResolver(beanResolver);
    }

    public void setVariable(final String name, final Object value) {
        if (this.additionalVariables == null) {
            this.additionalVariables = new HashMap<String, Object>(5, 1.0f);
        }
        this.additionalVariables.put(name, value);
    }

    public Object lookupVariable(final String name) {

        if (this.variableAccessRestricted) {
            if (this.restrictedModeExpressionContext != null
                    && StandardExpressionObjectFactory.VARIABLES_EXPRESSION_OBJECT_NAME.equals(name)) {
                return new SPELContextMapWrapper(this.restrictedModeExpressionContext, this);
            }
            if (ThymeleafEvaluationContext.RESTRICTED_VARIABLE_NAMES.contains(name)) {
                throw new EvaluationException(
                        String.format("Access to variable '%s' is forbidden in this context.", name));
            }
            if (ExpressionUtils.isRestrictedVariantRequired(name)) {
                return ThymeleafEvaluationContext.lookupRestrictedVariant(this.expressionObjects, name);
            }
        }

        if (this.expressionObjects != null && this.expressionObjects.containsObject(name)) {
            final Object result = this.expressionObjects.getObject(name);
            if (result != null) {
                return result;
            }
        }

        if (this.additionalVariables != null && this.additionalVariables.containsKey(name)) {
            final Object result = this.additionalVariables.get(name);
            if (result != null) {
                return result;
            }
        }

        // fall back to delegate
        return this.delegate.lookupVariable(name);

    }


    public boolean isVariableAccessRestricted() {
        return this.variableAccessRestricted;
    }

    public void setVariableAccessRestricted(final boolean restricted) {
        if (this.restrictedModeExpressionContext != null && !restricted) {
            throw new IllegalStateException("Restricted mode cannot be disabled for this evaluation context");
        }
        this.variableAccessRestricted = restricted;
    }

    public IExpressionObjects getExpressionObjects() {
        return this.expressionObjects;
    }

    public void setExpressionObjects(final IExpressionObjects expressionObjects) {
        if (this.restrictedModeExpressionContext != null) {
            throw new IllegalStateException("Expression objects cannot be modified for this evaluation context");
        }
        this.expressionObjects = expressionObjects;
    }


}
