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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class ExpressionUtilsTypeNamesTest {


    @Test
    public void testComponentTypeNames() {
        Assertions.assertEquals("java.lang.String", ExpressionUtils.componentTypeName("java.lang.String"));
        Assertions.assertEquals("java.lang.String", ExpressionUtils.componentTypeName("java.lang.String[]"));
        Assertions.assertEquals("java.lang.String", ExpressionUtils.componentTypeName("java.lang.String[][]"));
        Assertions.assertEquals("java.lang.String", ExpressionUtils.componentTypeName("[Ljava.lang.String;"));
        Assertions.assertEquals("java.lang.String", ExpressionUtils.componentTypeName("[[Ljava.lang.String;"));
        Assertions.assertEquals("java.lang.String", ExpressionUtils.componentTypeName("[Ljava.lang.String;[]"));
        Assertions.assertEquals("java.lang.String", ExpressionUtils.componentTypeName("[L[Ljava.lang.String;;"));
        Assertions.assertEquals("java.lang.String", ExpressionUtils.componentTypeName("[Ljava.lang.String[];"));
        Assertions.assertEquals("I", ExpressionUtils.componentTypeName("[I"));
        Assertions.assertEquals("I", ExpressionUtils.componentTypeName("[I[]"));
        Assertions.assertEquals("", ExpressionUtils.componentTypeName("[]"));
    }


    @Test
    public void testMixedArrayNamesAreForbidden() {
        Assertions.assertTrue(ExpressionUtils.isTypeForbidden("[Ljava.lang.Runtime;[]"));
        Assertions.assertTrue(ExpressionUtils.isTypeForbidden("[Ljava.lang.Runtime[];"));
        Assertions.assertTrue(ExpressionUtils.isTypeForbidden("[L[Ljava.lang.Runtime;;"));
        Assertions.assertFalse(ExpressionUtils.isTypeForbidden("[Ljava.lang.String;[]"));
        Assertions.assertFalse(ExpressionUtils.isTypeForbidden("[I[]"));
        Assertions.assertFalse(ExpressionUtils.isTypeForbidden("com.example.Value[]"));
    }

}
