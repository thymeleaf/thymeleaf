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

import java.io.InputStream;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.expression.BeanFactoryResolver;
import org.springframework.context.expression.MapAccessor;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.util.ClassUtils;
import org.springframework.expression.AccessException;
import org.springframework.expression.BeanResolver;
import org.springframework.expression.ConstructorResolver;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.EvaluationException;
import org.springframework.expression.MethodExecutor;
import org.springframework.expression.MethodResolver;
import org.springframework.expression.PropertyAccessor;
import org.springframework.expression.TypeLocator;
import org.springframework.expression.TypedValue;
import org.springframework.expression.spel.support.ReflectiveMethodResolver;
import org.springframework.expression.spel.support.ReflectivePropertyAccessor;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.expression.spel.support.StandardTypeConverter;
import org.springframework.expression.spel.support.StandardTypeLocator;
import org.thymeleaf.context.IContext;
import org.thymeleaf.expression.IExpressionObjects;
import org.thymeleaf.spring6.view.ThymeleafView;
import org.thymeleaf.standard.expression.StandardExpressionObjectFactory;
import org.thymeleaf.util.ExpressionUtils;
import org.thymeleaf.util.Validate;

/**
 * <p>
 *   Thymeleaf's basic implementation of the {@link IThymeleafEvaluationContext} interface, which in turn extends
 *   from Spring's {@link org.springframework.expression.EvaluationContext} interface.
 * </p>
 * <p>
 *   This implementation adds Thymeleaf's own property accessors
 *   (see {@link org.springframework.expression.PropertyAccessor}) for accessing
 *   the {@link org.thymeleaf.context.IContext} object in which variables are stored.
 * </p>
 * <p>
 *   Also, this evaluation context (which is usually instanced at the
 *   {@link ThymeleafView} initialization) links the execution of expressions
 *   with the available {@link BeanFactory} and {@link ConversionService} instances, used during evaluation.
 * </p>
 * <p>
 *   Before executing a Spring EL expression using this evaluation context, it should be enriched with the
 *   variables to be made accessible (like {@code #variableName}), using a
 *   {@link ThymeleafEvaluationContextWrapper} object.
 * </p>
 *
 * @author Daniel Fern&aacute;ndez
 *
 * @since 3.0.3
 *
 */
public final class ThymeleafEvaluationContext
            extends StandardEvaluationContext
            implements IThymeleafEvaluationContext {

    public static final String THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME = "thymeleaf::EvaluationContext";

    static final Set<String> RESTRICTED_VARIABLE_NAMES =
            Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
                    StandardExpressionObjectFactory.CONTEXT_EXPRESSION_OBJECT_NAME,
                    StandardExpressionObjectFactory.VARIABLES_EXPRESSION_OBJECT_NAME,
                    StandardExpressionObjectFactory.ROOT_EXPRESSION_OBJECT_NAME,
                    StandardExpressionObjectFactory.THIS_EXPRESSION_OBJECT_NAME,
                    StandardExpressionObjectFactory.EXECUTION_INFO_OBJECT_NAME)));

    private static final ReflectivePropertyAccessor REFLECTIVE_PROPERTY_ACCESSOR_INSTANCE =
            new ThymeleafEvaluationContextACLPropertyAccessor();
    private static final MapAccessor MAP_ACCESSOR_INSTANCE = new MapAccessor();
    private static final TypeLocator TYPE_LOCATOR = new ThymeleafEvaluationContextACLTypeLocator();
    private static final List<MethodResolver> METHOD_RESOLVERS =
            Collections.singletonList(new ThymeleafEvaluationContextACLMethodResolver());


    private final ApplicationContext applicationContext;
    private final Set<Class<?>> allowedClassOverridesForViews;
    private final String allowedClassOverridesKey;
    private final SimpleEvaluationContext restrictedModeContext;

    private IExpressionObjects expressionObjects = null;
    private boolean variableAccessRestricted = false;



    public ThymeleafEvaluationContext(final ApplicationContext applicationContext, final ConversionService conversionService) {
        this(applicationContext, conversionService, null);
    }


    public ThymeleafEvaluationContext(final ApplicationContext applicationContext,
                                      final ConversionService conversionService,
                                      final Collection<Class<?>> allowedClassOverridesForViews) {

        super();

        Validate.notNull(applicationContext, "Application Context cannot be null");
        // ConversionService CAN be null

        this.applicationContext = applicationContext;
        this.allowedClassOverridesForViews =
                (allowedClassOverridesForViews != null && !allowedClassOverridesForViews.isEmpty()) ?
                        Collections.unmodifiableSet(new HashSet<>(allowedClassOverridesForViews)) : Collections.emptySet();
        this.allowedClassOverridesKey =
                (this.allowedClassOverridesForViews.isEmpty() ?
                        null :
                        this.allowedClassOverridesForViews.stream().map(Class::getName).sorted().collect(Collectors.joining(",")));

        this.setBeanResolver(new ThymeleafBeanResolver(new BeanFactoryResolver(applicationContext)));
        if (conversionService != null) {
            this.setTypeConverter(new StandardTypeConverter(conversionService));
        }

        final List<PropertyAccessor> propertyAccessors = new ArrayList<>(5);
        propertyAccessors.add(SPELContextPropertyAccessor.INSTANCE);
        propertyAccessors.add(MAP_ACCESSOR_INSTANCE);

        // Depending on whether custom class overrides are allowed, we will establish a custom type locator in order to
        // forbid access to certain dangerous classes in expressions, as well as matching method resolver and property
        // accessor instances.
        final List<MethodResolver> aclMethodResolvers;
        if (!this.allowedClassOverridesForViews.isEmpty()) {
            propertyAccessors.add(new ThymeleafEvaluationContextACLPropertyAccessor(this.allowedClassOverridesForViews));
            this.setTypeLocator(new ThymeleafEvaluationContextACLTypeLocator(this.allowedClassOverridesForViews));
            aclMethodResolvers = Collections.singletonList(new ThymeleafEvaluationContextACLMethodResolver(this.allowedClassOverridesForViews));
        } else {
            propertyAccessors.add(REFLECTIVE_PROPERTY_ACCESSOR_INSTANCE);
            this.setTypeLocator(TYPE_LOCATOR);
            aclMethodResolvers = METHOD_RESOLVERS;
        }
        this.setMethodResolvers(aclMethodResolvers);
        this.setPropertyAccessors(propertyAccessors);

        // Build the SimpleEvaluationContext used in restricted mode: an empty evaluation context. This is because
        // resolution of property accessors and ACL method resolvers will be delegated to the superclass to allow for
        // customization by devs, and at the same time providing no constructor resolution at all, no type
        // references (T(...)) and no bean references (@bean), all of which are already blocked by the
        // expression-level checks but will also be blocked here, at the evaluation-context level.
        this.restrictedModeContext = SimpleEvaluationContext.forPropertyAccessors().build();

    }


    public ApplicationContext getApplicationContext() {
        return this.applicationContext;
    }


    /**
     * <p>
     *   Returns the classes that will be allowed to be used in SpEL expressions in views,
     *   explicitly overriding the standard set of forbidden classes.
     * </p>
     *
     * @return the classes that will be allowed to be used in expressions in views even if forbidden by default.
     *
     * @since 3.1.4
     */
    public Collection<Class<?>> getAllowedClassOverridesForViews() {
        return this.allowedClassOverridesForViews;
    }


    /*
     * Identifies the set of allowed class overrides (null if none), so that parsed expressions are only shared
     * between evaluation contexts that allow the same classes.
     */
    String getAllowedClassOverridesKey() {
        return this.allowedClassOverridesKey;
    }




    static Object lookupRestrictedVariant(final IExpressionObjects expressionObjects, final String name) {
        final String restrictedName = name + IExpressionObjects.RESTRICTED_NAME_MODIFIER;
        return (expressionObjects != null && expressionObjects.containsObject(restrictedName) ?
                    expressionObjects.getObject(restrictedName) : null);
    }


    @Override
    public Object lookupVariable(final String name) {
        if (this.variableAccessRestricted) {
            if (RESTRICTED_VARIABLE_NAMES.contains(name)) {
                throw new EvaluationException(
                        String.format("Access to variable '%s' is forbidden in this context.", name));
            }
            if (ExpressionUtils.isRestrictedVariantRequired(name)) {
                return lookupRestrictedVariant(this.expressionObjects, name);
            }
        }
        if (this.expressionObjects != null && this.expressionObjects.containsObject(name)) {
            final Object result = this.expressionObjects.getObject(name);
            if (result != null) {
                return result;
            }
        }
        // fall back to superclass
        return super.lookupVariable(name);
    }




    public boolean isVariableAccessRestricted() {
        return this.variableAccessRestricted;
    }

    public void setVariableAccessRestricted(final boolean restricted) {
        this.variableAccessRestricted = restricted;
    }

    public IExpressionObjects getExpressionObjects() {
        return this.expressionObjects;
    }

    public void setExpressionObjects(final IExpressionObjects expressionObjects) {
        this.expressionObjects = expressionObjects;
    }


    @Override
    public List<ConstructorResolver> getConstructorResolvers() {
        if (this.variableAccessRestricted) {
            return this.restrictedModeContext.getConstructorResolvers();
        }
        return super.getConstructorResolvers();
    }

    @Override
    public List<MethodResolver> getMethodResolvers() {
        // We are not checking for variable access restrictions here as they are
        // already handled at the expression level, and we need to allow method resolvers
        // to be customizable.
        return super.getMethodResolvers();
    }

    @Override
    public List<PropertyAccessor> getPropertyAccessors() {
        // We are not checking for variable access restrictions here as they are
        // already handled at the expression level, and we need to allow property accessors
        // to be customizable.
        return super.getPropertyAccessors();
    }

    @Override
    public TypeLocator getTypeLocator() {
        if (this.variableAccessRestricted) {
            return this.restrictedModeContext.getTypeLocator();
        }
        return super.getTypeLocator();
    }

    @Override
    public BeanResolver getBeanResolver() {
        if (this.variableAccessRestricted) {
            return this.restrictedModeContext.getBeanResolver();
        }
        return super.getBeanResolver();
    }


    // System properties (e.g. the "systemProperties" bean) are made available to expressions as a read-only copy
    static final class ThymeleafBeanResolver implements BeanResolver {

        private final BeanResolver beanResolver;

        ThymeleafBeanResolver(final BeanResolver beanResolver) {
            super();
            this.beanResolver = beanResolver;
        }

        @Override
        public Object resolve(final EvaluationContext context, final String beanName) throws AccessException {
            final Object bean = this.beanResolver.resolve(context, beanName);
            if (bean != null && bean == System.getProperties()) {
                return new ReadOnlyProperties((Properties) bean);
            }
            return bean;
        }

    }


    static final class ReadOnlyProperties extends Properties {

        private static final long serialVersionUID = 1L;

        ReadOnlyProperties(final Properties properties) {
            super();
            synchronized (properties) {
                for (final Map.Entry<Object,Object> entry : properties.entrySet()) {
                    super.put(entry.getKey(), entry.getValue());
                }
            }
        }

        private static UnsupportedOperationException readOnly() {
            return new UnsupportedOperationException("System properties cannot be modified from expressions");
        }

        @Override public synchronized Object setProperty(final String key, final String value) { throw readOnly(); }
        @Override public synchronized Object put(final Object key, final Object value) { throw readOnly(); }
        @Override public synchronized void putAll(final Map<?,?> t) { throw readOnly(); }
        @Override public synchronized Object remove(final Object key) { throw readOnly(); }
        @Override public synchronized boolean remove(final Object key, final Object value) { throw readOnly(); }
        @Override public synchronized void clear() { throw readOnly(); }
        @Override public synchronized Object putIfAbsent(final Object key, final Object value) { throw readOnly(); }
        @Override public synchronized Object replace(final Object key, final Object value) { throw readOnly(); }
        @Override public synchronized boolean replace(final Object key, final Object oldValue, final Object newValue) { throw readOnly(); }
        @Override public synchronized void replaceAll(final BiFunction<? super Object,? super Object,?> function) { throw readOnly(); }
        @Override public synchronized Object compute(final Object key, final BiFunction<? super Object,? super Object,?> f) { throw readOnly(); }
        @Override public synchronized Object computeIfAbsent(final Object key, final Function<? super Object,?> f) { throw readOnly(); }
        @Override public synchronized Object computeIfPresent(final Object key, final BiFunction<? super Object,? super Object,?> f) { throw readOnly(); }
        @Override public synchronized Object merge(final Object key, final Object value, final BiFunction<? super Object,? super Object,?> f) { throw readOnly(); }
        @Override public synchronized void load(final Reader reader) { throw readOnly(); }
        @Override public synchronized void load(final InputStream inStream) { throw readOnly(); }
        @Override public synchronized void loadFromXML(final InputStream in) { throw readOnly(); }

    }



    private static boolean isRestricted(final EvaluationContext context) {
        return !(context instanceof IThymeleafEvaluationContext)
                || ((IThymeleafEvaluationContext) context).isVariableAccessRestricted();
    }



    // The headers, cookies, parameters and attribute maps that requests, responses, web exchanges and web sessions
    // return are made available to expressions as read-only views or copies
    static final class ReadOnlyValues {

        private static final boolean WEB_PRESENT =
                ClassUtils.isPresent(
                        "org.springframework.web.server.ServerWebExchange", ThymeleafEvaluationContext.class.getClassLoader());
        private static final boolean SERVLET_PRESENT =
                ClassUtils.isPresent(
                        "jakarta.servlet.http.HttpServletResponse", ThymeleafEvaluationContext.class.getClassLoader());
        private static final Set<String> PROPERTY_NAMES =
                Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
                        "headers", "cookies", "attributes", "headernames",
                        "getheaders", "getcookies", "getattributes", "getheadernames")));
        // The values of attributes are objects of the application
        private static final Set<String> ATTRIBUTE_VALUE_METHOD_NAMES =
                Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
                        "getAttribute", "getAttributeOrDefault", "getRequiredAttribute")));

        static TypedValue of(final Object target, final String name, final TypedValue value) {
            if (target == null || value == null || value.getValue() == null || ATTRIBUTE_VALUE_METHOD_NAMES.contains(name)) {
                return value;
            }
            Object readOnlyValue = value.getValue();
            if (WEB_PRESENT) {
                readOnlyValue = WebValues.toReadOnly(target, readOnlyValue);
            }
            if (SERVLET_PRESENT) {
                readOnlyValue = ServletValues.toReadOnly(target, readOnlyValue);
            }
            return (readOnlyValue == value.getValue() ? value : new TypedValue(readOnlyValue));
        }

        // Accessors are cached in parsed expressions and can be later applied to targets of other types, so
        // properties are also selected by name
        static boolean isReadOnlyValueProperty(final Object target, final String name) {
            if (target == null || name == null || (!WEB_PRESENT && !SERVLET_PRESENT)) {
                return false;
            }
            return PROPERTY_NAMES.contains(name.toLowerCase(Locale.ROOT))
                    || (WEB_PRESENT && WebValues.isTarget(target)) || (SERVLET_PRESENT && ServletValues.isTarget(target));
        }

        private static Object toReadOnly(final Object value) {
            if (value instanceof List) {
                return Collections.unmodifiableList((List<?>) value);
            }
            if (value instanceof Set) {
                return Collections.unmodifiableSet((Set<?>) value);
            }
            if (value instanceof Collection) {
                return Collections.unmodifiableCollection((Collection<?>) value);
            }
            if (value instanceof Map) {
                final Map<?,?> map = (Map<?,?>) value;
                for (final Object mapValue : map.values()) {
                    if (mapValue instanceof Object[]) {
                        return toReadOnlyArrayValueMap(map);
                    }
                }
                return Collections.unmodifiableMap(map);
            }
            if (value instanceof Object[]) {
                return ((Object[]) value).clone();
            }
            return value;
        }

        private static Map<Object,Object> toReadOnlyArrayValueMap(final Map<?,?> map) {
            final Map<Object,Object> copy = new LinkedHashMap<>(map.size() + 1, 1.0f);
            for (final Map.Entry<?,?> entry : map.entrySet()) {
                final Object entryValue = entry.getValue();
                copy.put(entry.getKey(), (entryValue instanceof Object[] ? ((Object[]) entryValue).clone() : entryValue));
            }
            return Collections.unmodifiableMap(copy);
        }

        private ReadOnlyValues() {
            super();
        }

        // Only loaded when Spring Web is present
        private static final class WebValues {

            static boolean isTarget(final Object target) {
                return target instanceof org.springframework.http.server.reactive.ServerHttpRequest
                        || target instanceof org.springframework.http.server.reactive.ServerHttpResponse
                        || target instanceof org.springframework.web.server.ServerWebExchange
                        || target instanceof org.springframework.web.server.WebSession;
            }

            @SuppressWarnings("unchecked")
            static Object toReadOnly(final Object target, final Object value) {
                if (!isTarget(target)) {
                    return value;
                }
                if (value instanceof org.springframework.http.HttpHeaders) {
                    return org.springframework.http.HttpHeaders.readOnlyHttpHeaders(
                            (org.springframework.http.HttpHeaders) value);
                }
                if (value instanceof org.springframework.util.MultiValueMap) {
                    return org.springframework.util.CollectionUtils.unmodifiableMultiValueMap(
                            (org.springframework.util.MultiValueMap<Object,Object>) value);
                }
                return ReadOnlyValues.toReadOnly(value);
            }

            private WebValues() {
                super();
            }

        }

        // Only loaded when the Servlet API is present
        private static final class ServletValues {

            static boolean isTarget(final Object target) {
                return target instanceof jakarta.servlet.ServletRequest || target instanceof jakarta.servlet.ServletResponse;
            }

            static Object toReadOnly(final Object target, final Object value) {
                return (isTarget(target) ? ReadOnlyValues.toReadOnly(value) : value);
            }

            private ServletValues() {
                super();
            }

        }

    }


    static final class ReadOnlyValuePropertyAccessor implements PropertyAccessor {

        private final PropertyAccessor accessor;

        ReadOnlyValuePropertyAccessor(final PropertyAccessor accessor) {
            super();
            this.accessor = accessor;
        }

        @Override
        public Class<?>[] getSpecificTargetClasses() {
            return this.accessor.getSpecificTargetClasses();
        }

        @Override
        public boolean canRead(final EvaluationContext context, final Object target, final String name) throws AccessException {
            return this.accessor.canRead(context, target, name);
        }

        @Override
        public TypedValue read(final EvaluationContext context, final Object target, final String name) throws AccessException {
            return ReadOnlyValues.of(target, name, this.accessor.read(context, target, name));
        }

        @Override
        public boolean canWrite(final EvaluationContext context, final Object target, final String name) throws AccessException {
            return this.accessor.canWrite(context, target, name);
        }

        @Override
        public void write(
                final EvaluationContext context, final Object target, final String name, final Object newValue)
                throws AccessException {
            this.accessor.write(context, target, name, newValue);
        }

    }



    static final class ThymeleafEvaluationContextACLTypeLocator implements TypeLocator {

        private final TypeLocator typeLocator;
        private final boolean usesDynamicClassLoaderResolution;
        private final Set<String> allowedClassOverridesForViews;

        ThymeleafEvaluationContextACLTypeLocator() {
            this(new StandardTypeLocator(), null);
        }

        ThymeleafEvaluationContextACLTypeLocator(final Set<Class<?>> allowedClassOverridesForViews) {
            this(new StandardTypeLocator(), allowedClassOverridesForViews);
        }

        ThymeleafEvaluationContextACLTypeLocator(final TypeLocator typeLocator) {
            this(typeLocator, null);
        }

        ThymeleafEvaluationContextACLTypeLocator(final TypeLocator typeLocator, final Set<Class<?>> allowedClassOverridesForViews) {
            super();
            // When wrapping a StandardTypeLocator, we bypass it at findType() time and resolve types using the
            // thread's current context classloader instead. This avoids capturing a stale classloader at
            // construction time, which may cause issues with environments providing dynamic class loading.
            this.usesDynamicClassLoaderResolution = (typeLocator instanceof StandardTypeLocator);
            this.typeLocator = this.usesDynamicClassLoaderResolution ? null : typeLocator;
            this.allowedClassOverridesForViews =
                    (allowedClassOverridesForViews == null || allowedClassOverridesForViews.isEmpty())?
                            null : allowedClassOverridesForViews.stream().map(Class::getName).collect(Collectors.toSet());
        }

        @Override
        public Class<?> findType(final String typeName) throws EvaluationException {
            if (isTypeForbidden(typeName)) {
                throw new EvaluationException(
                        String.format("Access is forbidden for type '%s' in this expression context.", typeName));
            }
            if (this.usesDynamicClassLoaderResolution) {
                try {
                    return ClassUtils.forName(typeName, Thread.currentThread().getContextClassLoader());
                } catch (final ClassNotFoundException e) {
                    throw new EvaluationException("Type cannot be found '" + typeName + "'", e);
                }
            }
            if (this.typeLocator == null) {
                throw new EvaluationException("Type could not be located (no type locator configured): " + typeName);
            }
            return this.typeLocator.findType(typeName);
        }

        private boolean isTypeForbidden(final String typeName) {
            if (!ExpressionUtils.isTypeForbidden(typeName)) {
                return false;
            }
            if (this.allowedClassOverridesForViews == null) {
                return true;
            }
            return !this.allowedClassOverridesForViews.contains(typeName);
        }

    }



    static final class ThymeleafEvaluationContextACLPropertyAccessor extends ReflectivePropertyAccessor {

        private final ReflectivePropertyAccessor propertyAccessor;
        private final Set<Class<?>> allowedClassOverridesForViews;

        ThymeleafEvaluationContextACLPropertyAccessor() {
            this(null, null);
        }

        ThymeleafEvaluationContextACLPropertyAccessor(final Set<Class<?>> allowedClassOverridesForViews) {
            this(null, allowedClassOverridesForViews);
        }

        ThymeleafEvaluationContextACLPropertyAccessor(final ReflectivePropertyAccessor propertyAccessor) {
            this(propertyAccessor, null);
        }

        ThymeleafEvaluationContextACLPropertyAccessor(final ReflectivePropertyAccessor propertyAccessor,
                                                      final Set<Class<?>> allowedClassOverridesForViews) {
            super(false); // allowWrite = false
            // propertyAccessor CAN be null
            this.propertyAccessor = propertyAccessor;
            this.allowedClassOverridesForViews =
                    allowedClassOverridesForViews == null || allowedClassOverridesForViews.isEmpty() ?
                            null : allowedClassOverridesForViews;
        }


        @Override
        public boolean canRead(final EvaluationContext context, final Object targetObject, final String name) throws AccessException {

            final boolean canRead;
            if (this.propertyAccessor != null) {
                canRead =  this.propertyAccessor.canRead(context, targetObject, name);
            } else {
                canRead = super.canRead(context, targetObject, name);
            }

            if (canRead) {
                checkReadAllowed(context, targetObject, name);
            }

            return canRead;

        }

        @Override
        public TypedValue read(final EvaluationContext context, final Object target, final String name) throws AccessException {
            checkReadAllowed(context, target, name);
            return ReadOnlyValues.of(target, name, super.read(context, target, name));
        }

        @Override
        public PropertyAccessor createOptimalAccessor(final EvaluationContext context, final Object target, final String name) {
            final PropertyAccessor accessor = super.createOptimalAccessor(context, target, name);
            if (ReadOnlyValues.isReadOnlyValueProperty(target, name)) {
                return new ReadOnlyValuePropertyAccessor(accessor);
            }
            return accessor;
        }

        private void checkReadAllowed(final EvaluationContext context, final Object targetObject, final String name) {
            // We need to perform the check on the getter equivalent to the member being called
            final String methodEquiv =
                    ("empty".equals(name) || "blank".equals(name)) ?
                        "is" + Character.toUpperCase(name.charAt(0)) + name.substring(1) :
                        "get" + Character.toUpperCase(name.charAt(0)) + name.substring(1);

            if ((isMemberForbidden(targetObject, methodEquiv) && !isAllowedBooleanProperty(targetObject, name))
                    || (isMemberForbidden(targetObject, name) && isPublicFieldOrMethod(targetObject, name))) {
                throw new EvaluationException(
                        String.format(
                                "Accessing member '%s' is forbidden for type '%s' in this expression context.",
                                name, targetObject.getClass()));
            }
            if ((ExpressionUtils.isMemberForbiddenInRestrictedMode(targetObject, methodEquiv)
                    || ExpressionUtils.isMemberForbiddenInRestrictedMode(targetObject, name)) && isRestricted(context)) {
                throw new EvaluationException(
                        String.format(
                                "Accessing member '%s' is forbidden for type '%s' in this context.",
                                name, targetObject.getClass()));
            }
        }

        // Properties whose only getter is an "is" method are checked by the name of that method
        private boolean isAllowedBooleanProperty(final Object target, final String name) {
            if (target == null || target instanceof Class<?> || name.isEmpty()) {
                return false;
            }
            final String capitalizedName = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            final String getterName = "is" + capitalizedName;
            boolean getterFound = false;
            for (final Method method : target.getClass().getMethods()) {
                if (method.getParameterCount() == 0) {
                    final String methodName = method.getName();
                    if (methodName.equals("get" + capitalizedName) || methodName.equals("get" + name)) {
                        return false;
                    }
                    getterFound = getterFound || methodName.equals(getterName);
                }
            }
            return getterFound && !isMemberForbidden(target, getterName);
        }

        // Properties can also be read from public fields and from methods with the name of the property, which
        // are checked by their own names
        private static boolean isPublicFieldOrMethod(final Object target, final String name) {
            if (target == null || target instanceof Class<?>) {
                return false;
            }
            for (final Method method : target.getClass().getMethods()) {
                if (method.getParameterCount() == 0 && method.getName().equals(name)) {
                    return true;
                }
            }
            for (final Field field : target.getClass().getFields()) {
                if (field.getName().equals(name)) {
                    return true;
                }
            }
            return false;
        }

        private boolean isMemberForbidden(final Object target, final String memberName) {
            if (target == null || !ExpressionUtils.isMemberForbidden(target, memberName)) {
                return false;
            }
            if (this.allowedClassOverridesForViews == null) {
                return true;
            }
            for (final Class<?> clazz : this.allowedClassOverridesForViews) {
                if (clazz.isInstance(target) || (target instanceof Class<?> && clazz.equals(target))) {
                    return false;
                }
            }
            return true;
        }

    }



    static final class ThymeleafEvaluationContextACLMethodResolver extends ReflectiveMethodResolver {

        private final ReflectiveMethodResolver methodResolver;
        private final Set<Class<?>> allowedClassOverridesForViews;

        ThymeleafEvaluationContextACLMethodResolver() {
            this(null, null);
        }

        ThymeleafEvaluationContextACLMethodResolver(final Set<Class<?>> allowedClassOverridesForViews) {
            this(null, allowedClassOverridesForViews);
        }

        ThymeleafEvaluationContextACLMethodResolver(final ReflectiveMethodResolver methodResolver) {
            this(methodResolver, null);
        }

        ThymeleafEvaluationContextACLMethodResolver(final ReflectiveMethodResolver methodResolver,
                                                    final Set<Class<?>> allowedClassOverridesForViews) {
            super();
            // methodResolver CAN be null
            this.methodResolver = methodResolver;
            this.allowedClassOverridesForViews =
                    allowedClassOverridesForViews == null || allowedClassOverridesForViews.isEmpty() ?
                            null : allowedClassOverridesForViews;
        }

        @Override
        public MethodExecutor resolve(
                final EvaluationContext context, final Object targetObject,
                final String name, final List<TypeDescriptor> argumentTypes) throws AccessException {

            final MethodExecutor methodExecutor;
            if (this.methodResolver != null) {
                methodExecutor = this.methodResolver.resolve(context, targetObject, name, argumentTypes);
            } else {
                methodExecutor = super.resolve(context, targetObject, name, argumentTypes);
            }

            if (methodExecutor != null) {
                if (isMemberForbidden(targetObject, name)) {
                    throw new EvaluationException(
                            String.format(
                                    "Calling method '%s' is forbidden for type '%s' in this expression context.",
                                    name, targetObject.getClass()));
                }
                if (targetObject instanceof IContext
                        || ExpressionUtils.isMemberForbiddenInRestrictedMode(targetObject, name)) {
                    checkMemberCallAllowed(context, targetObject, name);
                    // Resolved executors are cached in parsed expressions, which can be executed in different modes
                    return new ContextMethodExecutor(methodExecutor, name);
                }
            }

            return methodExecutor;

        }

        private static void checkMemberCallAllowed(final EvaluationContext context, final Object target, final String name) {
            if (!isRestricted(context)) {
                return;
            }
            if (target instanceof IContext) {
                throw new EvaluationException(
                        String.format(
                                "Calling method '%s' of the context object is forbidden in this context.", name));
            }
            throw new EvaluationException(
                    String.format(
                            "Calling method '%s' is forbidden for type '%s' in this context.", name, target.getClass()));
        }

        private static final class ContextMethodExecutor implements MethodExecutor {

            private final MethodExecutor methodExecutor;
            private final String name;

            ContextMethodExecutor(final MethodExecutor methodExecutor, final String name) {
                super();
                this.methodExecutor = methodExecutor;
                this.name = name;
            }

            @Override
            public TypedValue execute(
                    final EvaluationContext context, final Object target, final Object... arguments) throws AccessException {
                checkMemberCallAllowed(context, target, this.name);
                return ReadOnlyValues.of(target, this.name, this.methodExecutor.execute(context, target, arguments));
            }

        }

        private boolean isMemberForbidden(final Object target, final String memberName) {
            if (target == null || !ExpressionUtils.isMemberForbidden(target, memberName)) {
                return false;
            }
            if (this.allowedClassOverridesForViews == null) {
                return true;
            }
            for (final Class<?> clazz : this.allowedClassOverridesForViews) {
                if (clazz.isInstance(target) || (target instanceof Class<?> && clazz.equals(target))) {
                    return false;
                }
            }
            return true;
        }

    }

}
