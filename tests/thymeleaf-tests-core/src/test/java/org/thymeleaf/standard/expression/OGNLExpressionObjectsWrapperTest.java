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

import java.util.Collections;
import java.util.Set;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.ExpressionContext;
import org.thymeleaf.expression.IExpressionObjects;

public class OGNLExpressionObjectsWrapperTest {

    private static final TemplateEngine TEMPLATE_ENGINE = new TemplateEngine();
    private static final String CONVERSIONS = StandardExpressionObjectFactory.CONVERSIONS_EXPRESSION_OBJECT_NAME;


    @Test
    public void testRestrictedVariantIsUsedInRestrictedMode() {

        final IExpressionObjects expressionObjects =
                new ExpressionContext(TEMPLATE_ENGINE.getConfiguration()).getExpressionObjects();
        final Object normalConversions = expressionObjects.getObject(CONVERSIONS);
        final Object restrictedConversions = expressionObjects.getObject(CONVERSIONS + IExpressionObjects.RESTRICTED_NAME_MODIFIER);

        final OGNLExpressionObjectsWrapper restricted = new OGNLExpressionObjectsWrapper(expressionObjects, true);
        // The restriction must not depend on the contents of the map
        restricted.remove(OGNLContextPropertyAccessor.RESTRICT_EXPRESSION_OBJECTS);
        Assertions.assertTrue(restricted.containsKey(CONVERSIONS));
        Assertions.assertSame(restrictedConversions, restricted.get(CONVERSIONS));
        Assertions.assertThrows(Exception.class,
                () -> restricted.get(StandardExpressionObjectFactory.CONTEXT_EXPRESSION_OBJECT_NAME));

        final OGNLExpressionObjectsWrapper normal = new OGNLExpressionObjectsWrapper(expressionObjects, false);
        normal.put(OGNLContextPropertyAccessor.RESTRICT_EXPRESSION_OBJECTS, OGNLContextPropertyAccessor.RESTRICT_EXPRESSION_OBJECTS);
        Assertions.assertSame(normalConversions, normal.get(CONVERSIONS));

    }


    @Test
    public void testNotAvailableInRestrictedModeIfNoRestrictedVariant() {

        final Object customConversions = new Object();
        final IExpressionObjects expressionObjects = new IExpressionObjects() {
            public int size() { return 1; }
            public boolean containsObject(final String name) { return CONVERSIONS.equals(name); }
            public Set<String> getObjectNames() { return Collections.singleton(CONVERSIONS); }
            public Object getObject(final String name) { return (CONVERSIONS.equals(name) ? customConversions : null); }
        };

        final OGNLExpressionObjectsWrapper restricted = new OGNLExpressionObjectsWrapper(expressionObjects, true);
        Assertions.assertFalse(restricted.containsKey(CONVERSIONS));
        Assertions.assertNull(restricted.get(CONVERSIONS));

        final OGNLExpressionObjectsWrapper normal = new OGNLExpressionObjectsWrapper(expressionObjects, false);
        Assertions.assertSame(customConversions, normal.get(CONVERSIONS));

    }

}
