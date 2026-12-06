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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


public class FragmentExpressionTest {


    public FragmentExpressionTest() {
        super();
    }



    @Test
    public void testFragmentSelection() throws Exception {
        checkFragmentSelection("template", "template", null, null);
        checkFragmentSelection("template::f", "template", "f", null);
        checkFragmentSelection("template::frag", "template", "frag", null);
        checkFragmentSelection("template :: frag", "template", "frag", null);
        checkFragmentSelection("  template :: frag   ", "template", "frag", null);
        checkFragmentSelection("   :: frag   ", null, "frag", null);
        checkFragmentSelection("::frag   ", null, "frag", null);
        checkFragmentSelection("::frag", null, "frag", null);
        checkFragmentSelection("this::frag", "this", "frag", null);
        checkFragmentSelection(" this   ::frag", "this", "frag", null);
        checkFragmentSelection(" this   :: frag", "this", "frag", null);
        checkFragmentSelection(" ${lala slatr} + 'ele'   :: 'index_' + 2 * 2", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", null);
        checkFragmentSelection(" ${lala slatr} + 'ele'   :: ('index_' + 2 * 2)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", null);
        // This is wrong but it is how it should work, as the last () are considered parameters
        checkFragmentSelection(" ${lala slatr} + 'ele'   :: 'index_' + (2 * 2)", "${lala slatr} + 'ele'", "'\\'index_\\' +'", "'_arg0'=(2 * 2)");
        checkFragmentSelection(" ${lala slatr} + 'ele'   :: ('index_' + (2 * 2)) (somePar)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "'_arg0'=somePar");
        checkFragmentSelection(" ${lala slatr} + 'ele'   :: ('index_' + (2 * 2)) (a='something')", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "a='something'");
        checkFragmentSelection(" ${lala slatr} + 'ele'   :: ('index_' + (2 * 2)) (a='something',b=4123)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "a='something',b=4123");
        checkFragmentSelection(" ${lala slatr} + 'ele'   :: ('index_' + (2 * 2)) (a=('something'),b=4123)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "a='something',b=4123");
        checkFragmentSelection(" ${lala slatr} + ('ele')   :: ('index_' + (2 * 2)) (a=('something'),b=4123)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "a='something',b=4123");
        checkFragmentSelection(" ${lala slatr} + ('ele')   :: ('index_' + (2 * 2)) (a=('something' + 23),b=4123)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "a=('something' + 23),b=4123");
        checkFragmentSelection(" ${lala slatr}+'ele'   :: ('index_'+(2*2)) (a=('something'+23),b=4123)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "a=('something' + 23),b=4123");
        checkFragmentSelection(" ${lala slatr}+'ele'   :: ('index_'+(2*2)) (${name}=('something'+23),b=4123)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "${name}=('something' + 23),b=4123");
        checkFragmentSelection(" ${lala slatr}+'ele'   :: ('index_'+(2*2)) ((${name} + 0)=('something'+23),b=4123)", "${lala slatr} + 'ele'", "'index_' + (2 * 2)", "${name} + 0=('something' + 23),b=4123");
        checkFragmentSelection("C:\\Program Files\\apps\\templates\\WEB-INF\\temp.html", "'C:\\Program Files\\apps\\templates\\WEB-INF\\temp.html'",null, null);
        checkFragmentSelection("C:\\Program Files\\apps\\templates\\WEB-INF\\temp.html :: 'fragment number one'", "'C:\\Program Files\\apps\\templates\\WEB-INF\\temp.html'","'fragment number one'", null);
        checkFragmentSelection("/home/user/apps/templates/WEB-INF/temp.html :: 'fragment number one'", "'/home/user/apps/templates/WEB-INF/temp.html'","'fragment number one'", null);
        checkFragmentSelection("home/user :: 'fragment number one'", "'home/user'","'fragment number one'", null);
        checkFragmentSelection("/some/template :: frag('test(value')", "'/some/template'", "frag", "'_arg0'='test(value'");
        checkFragmentSelection("/some/template :: frag('test)value')", "'/some/template'", "frag", "'_arg0'='test)value'");
        checkFragmentSelection("/some/template :: frag('(testvalue)')", "'/some/template'", "frag", "'_arg0'='(testvalue)'");
        checkFragmentSelection("/some/template :: frag('test\\'')", "'/some/template'", "frag", "'_arg0'='test\\''");
    }



    @Test
    public void testFragmentSelectionWithNestedExpressionParameters() throws Exception {
        checkFragmentSelection("/some/template :: frag(${\"its\"})", "'/some/template'", "frag", "'_arg0'=${\"its\"}");
        checkFragmentSelection("/some/template :: frag(${\"it's\"})", "'/some/template'", "frag", "'_arg0'=${\"it's\"}");
        checkFragmentSelection("/some/template :: frag(${\"(\"}, ${\"x)\"})", "'/some/template'", "frag", "'_arg0'=${\"(\"},'_arg1'=${\"x)\"}");
        checkFragmentSelection("/some/template :: frag(a=${\"it's\"},b='c)')", "'/some/template'", "frag", "a=${\"it's\"},b='c)'");
        checkFragmentSelection("/some/template :: frag(@{/a(p=${\"(\"})})", "'/some/template'", "frag", "'_arg0'=@{'/a'(p=${\"(\"})}");
        checkFragmentSelection("${t} :: ${f}(${m['(']})", "${t}", "${f}", "'_arg0'=${m['(']}");
    }




    private static void checkFragmentSelection(final String fragmentSelectionSpec,
            final String templateExpression, final String fragmentExpression, final String parametersExpression) {

        doCheckFragmentSelection(
                FragmentExpression.parseFragmentExpressionContent(fragmentSelectionSpec), templateExpression, fragmentExpression, parametersExpression);
        doCheckFragmentSelection(
                FragmentExpression.parseFragmentExpression("~{" + fragmentSelectionSpec + "}"), templateExpression, fragmentExpression, parametersExpression);
        doCheckFragmentSelection(
                FragmentExpression.parseFragmentExpression("  ~{  " + fragmentSelectionSpec + "\n  }"), templateExpression, fragmentExpression, parametersExpression);

    }




    private static void doCheckFragmentSelection(
            final FragmentExpression modelExpression, final String templateExpression, final String fragmentExpression, final String parametersExpression) {

        final IStandardExpression parsedTemplateExpression = modelExpression.getTemplateName();
        final IStandardExpression parsedFragmentExpression = modelExpression.getFragmentSelector();
        final AssignationSequence parsedParameters = modelExpression.getParameters();

        final String parsedTempalteExpressionStr =
                (parsedTemplateExpression == null? null : parsedTemplateExpression.getStringRepresentation());
        final String parsedFragmentExpressionStr =
                (parsedFragmentExpression == null? null : parsedFragmentExpression.getStringRepresentation());
        final String parsedParametersStr =
                (parsedParameters == null? null : parsedParameters.getStringRepresentation());

        Assertions.assertEquals(templateExpression, parsedTempalteExpressionStr);
        Assertions.assertEquals(fragmentExpression, parsedFragmentExpressionStr);
        Assertions.assertEquals(parametersExpression, parsedParametersStr);

    }


}
