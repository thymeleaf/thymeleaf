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
package org.thymeleaf.extras.springsecurity5.dialect.expression;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.thymeleaf.context.IExpressionContext;
import org.thymeleaf.expression.IExpressionObjectFactory;
import org.thymeleaf.extras.springsecurity5.auth.AuthUtils;
import org.thymeleaf.expression.IExpressionObjects;
import org.thymeleaf.extras.springsecurity5.auth.Authorization;
import org.thymeleaf.extras.springsecurity5.auth.RestrictedModeAuthorization;
import org.thymeleaf.extras.springsecurity5.util.SpringVersionSpecificUtils;

/**
 * <p>
 *   Builds the expression objects to be used by the Spring Security dialect.
 * </p>
 *
 * @author Daniel Fern&aacute;ndez
 *
 * @since 3.0.0
 *
 */
public class SpringSecurityExpressionObjectFactory implements IExpressionObjectFactory {


    /*
     * Any new objects added here should also be added to the "ALL_EXPRESSION_OBJECT_NAMES" See below.
     */

    public static final String AUTHENTICATION_EXPRESSION_OBJECT_NAME = "authentication";
    public static final String AUTHORIZATION_EXPRESSION_OBJECT_NAME = "authorization";
    /**
     * Variant of #authorization to be used by expressions executed in restricted mode.
     *
     * @since 3.1.8
     */
    public static final String RESTRICTED_AUTHORIZATION_EXPRESSION_OBJECT_NAME =
            AUTHORIZATION_EXPRESSION_OBJECT_NAME + IExpressionObjects.RESTRICTED_NAME_MODIFIER;




    protected static final Set<String> ALL_EXPRESSION_OBJECT_NAMES =
            Collections.unmodifiableSet(new LinkedHashSet<String>(java.util.Arrays.asList(
                    new String[]{
                            AUTHENTICATION_EXPRESSION_OBJECT_NAME,
                            AUTHORIZATION_EXPRESSION_OBJECT_NAME,
                            RESTRICTED_AUTHORIZATION_EXPRESSION_OBJECT_NAME
                    }
            )));




    public SpringSecurityExpressionObjectFactory() {
        super();
    }




    public Set<String> getAllExpressionObjectNames() {
        return ALL_EXPRESSION_OBJECT_NAMES;
    }



    public boolean isCacheable(final String expressionObjectName) {
        // All expression objects created by this factory are cacheable (template-scope)
        return true;
    }



    public Object buildObject(final IExpressionContext context, final String expressionObjectName) {

        if (AUTHENTICATION_EXPRESSION_OBJECT_NAME.equals(expressionObjectName)) {
            if (SpringVersionSpecificUtils.isWebContext(context)) {
                return AuthUtils.getAuthenticationObject(context);
            }
        }

        if (AUTHORIZATION_EXPRESSION_OBJECT_NAME.equals(expressionObjectName)) {
            if (SpringVersionSpecificUtils.isWebContext(context)) {

                // We retrieve it like this in order to give it the opportunity to come from cache
                final Authentication authentication =
                        (Authentication) context.getExpressionObjects().getObject(AUTHENTICATION_EXPRESSION_OBJECT_NAME);

                return new Authorization(context, authentication);

            }
            return null;
        }

        if (RESTRICTED_AUTHORIZATION_EXPRESSION_OBJECT_NAME.equals(expressionObjectName)) {
            if (SpringVersionSpecificUtils.isWebContext(context)) {

                final Authentication authentication =
                        (Authentication) context.getExpressionObjects().getObject(AUTHENTICATION_EXPRESSION_OBJECT_NAME);

                return new RestrictedModeAuthorization(context, authentication);

            }
            return null;
        }

        return null;

    }


}
