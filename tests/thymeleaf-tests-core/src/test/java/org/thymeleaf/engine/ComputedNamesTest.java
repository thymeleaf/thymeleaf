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
package org.thymeleaf.engine;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.IEngineConfiguration;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.model.IModelFactory;
import org.thymeleaf.model.IOpenElementTag;
import org.thymeleaf.templatemode.TemplateMode;

/*
 * Names of elements and attributes computed by processors at run time are not stored in the name and definition
 * repositories, while names appearing in templates are.
 */
public final class ComputedNamesTest {


    @Test
    public void testComputedAttributeNamesNotStored() {

        final TemplateEngine templateEngine = new TemplateEngine();
        Assertions.assertEquals(
                "<p data-cn-a1=\"v\" cn:a2=\"w\">x</p>",
                process(templateEngine, "<p th:attr=\"${'data-cn-' + 'a1'}='v',${'cn:' + 'a2'}='w'\">x</p>"));

        final IEngineConfiguration configuration = templateEngine.getConfiguration();
        assertNotStored(configuration, TemplateMode.HTML, "data-cn-a1");
        assertNotStored(configuration, TemplateMode.HTML, "cn:a2");
        assertNotStored(configuration, TemplateMode.HTML, "data-cn-a2");

    }


    @Test
    public void testTemplateAttributeNamesStored() {

        final TemplateEngine templateEngine = new TemplateEngine();
        Assertions.assertEquals(
                "<p data-cn-b1=\"v\">x</p>", process(templateEngine, "<p data-cn-b1=\"v\">x</p>"));

        final AttributeDefinitions attributeDefinitions = templateEngine.getConfiguration().getAttributeDefinitions();
        Assertions.assertSame(
                AttributeNames.forNameWithoutStoring(TemplateMode.HTML, "data-cn-b1"),
                AttributeNames.forNameWithoutStoring(TemplateMode.HTML, "data-cn-b1"));
        final AttributeDefinition attributeDefinition =
                attributeDefinitions.forNameWithoutStoring(TemplateMode.HTML, "data-cn-b1");
        fillComputedAttributeDefinitions(attributeDefinitions, "b");
        Assertions.assertSame(
                attributeDefinition, attributeDefinitions.forNameWithoutStoring(TemplateMode.HTML, "data-cn-b1"));

    }


    @Test
    public void testComputedAttributeNamesMatchingEachOther() {

        final TemplateEngine templateEngine = new TemplateEngine();

        // Same attribute, different case
        Assertions.assertEquals(
                "<p DATA-CN-C1=\"w\">x</p>",
                process(templateEngine, "<p th:attr=\"${'data-cn-' + 'c1'}='v',${'DATA-CN-' + 'C1'}='w'\">x</p>"));
        // Same attribute, prefixed and data- forms
        Assertions.assertEquals(
                "<p data-cn-c2=\"w\">x</p>",
                process(templateEngine, "<p th:attr=\"${'cn:' + 'c2'}='v',${'data-cn-' + 'c2'}='w'\">x</p>"));
        // Different attributes
        Assertions.assertEquals(
                "<p data-cn-c3=\"v\" data-cn-c4=\"w\">x</p>",
                process(templateEngine, "<p th:attr=\"${'data-cn-' + 'c3'}='v',${'data-cn-' + 'c4'}='w'\">x</p>"));

    }


    @Test
    public void testComputedAttributeNamesMatchingTemplateAttributes() {

        final TemplateEngine templateEngine = new TemplateEngine();
        Assertions.assertEquals(
                "<p DATA-CN-D1=\"v\">x</p>",
                process(templateEngine, "<p th:attr=\"${'DATA-CN-' + 'D1'}='v'\" data-cn-d1=\"old\">x</p>"));
        Assertions.assertEquals(
                "<p cn:d2=\"v\">x</p>",
                process(templateEngine, "<p th:attr=\"${'cn:' + 'd2'}='v'\" data-cn-d2=\"old\">x</p>"));

    }


    @Test
    public void testComputedProcessorAttributes() {
        // Definitions built without storing them are still associated with their processors
        final TemplateEngine templateEngine = new TemplateEngine();
        Assertions.assertEquals(
                "<p>new</p>", process(templateEngine, "<p th:attr=\"${'th:' + 'text'}=${'new'}\">old</p>"));
        Assertions.assertEquals(
                "<b>b</b>", process(templateEngine, "<p th:attr=\"${'th:' + 'remove'}='all'\">old</p><b>b</b>"));
    }


    @Test
    public void testModelFactoryNamesNotStored() {

        final TemplateEngine templateEngine = new TemplateEngine();
        final IEngineConfiguration configuration = templateEngine.getConfiguration();
        final IModelFactory modelFactory = configuration.getModelFactory(TemplateMode.HTML);

        IOpenElementTag tag = modelFactory.createOpenElementTag("cn-e1", "data-cn-e2", "v");
        Assertions.assertEquals("cn-e1", tag.getElementCompleteName());
        Assertions.assertEquals("v", tag.getAttributeValue("DATA-CN-E2"));

        tag = modelFactory.setAttribute(tag, "cn:e3", "w");
        Assertions.assertTrue(tag.hasAttribute("data-cn-e3"));
        Assertions.assertTrue(tag.hasAttribute("cn", "e3"));
        Assertions.assertTrue(tag.hasAttribute(AttributeNames.forNameWithoutStoring(TemplateMode.HTML, "data-cn-e3")));
        Assertions.assertFalse(tag.hasAttribute("data-cn-e4"));

        tag = modelFactory.removeAttribute(tag, "DATA-CN-E3");
        Assertions.assertFalse(tag.hasAttribute("cn:e3"));
        Assertions.assertEquals("<cn-e1 data-cn-e2=\"v\">", tag.toString());

        Assertions.assertNotSame(
                ElementNames.forNameWithoutStoring(TemplateMode.HTML, "cn-e1"),
                ElementNames.forNameWithoutStoring(TemplateMode.HTML, "cn-e1"));
        final ElementDefinitions elementDefinitions = configuration.getElementDefinitions();
        final ElementDefinition elementDefinition =
                elementDefinitions.forNameWithoutStoring(TemplateMode.HTML, "cn-e1");
        Assertions.assertSame(
                elementDefinition, elementDefinitions.forNameWithoutStoring(TemplateMode.HTML, "cn-e1"));
        for (int i = 0; i < ElementDefinitions.COMPUTED_DEFINITIONS_MAX_SIZE; i++) {
            elementDefinitions.forNameWithoutStoring(TemplateMode.HTML, "cn-fill-" + i);
        }
        Assertions.assertNotSame(
                elementDefinition, elementDefinitions.forNameWithoutStoring(TemplateMode.HTML, "cn-e1"));
        assertNotStored(configuration, TemplateMode.HTML, "data-cn-e2");
        assertNotStored(configuration, TemplateMode.HTML, "data-cn-e3");
        assertNotStored(configuration, TemplateMode.HTML, "data-cn-e4");

    }



    @Test
    public void testModelFactoryEmptyElementNamesInTextModes() {
        // Text modes allow empty element names ([#...] blocks)
        final IEngineConfiguration configuration = new TemplateEngine().getConfiguration();
        final TemplateMode[] textTemplateModes = { TemplateMode.TEXT, TemplateMode.JAVASCRIPT, TemplateMode.CSS };
        for (final TemplateMode templateMode : textTemplateModes) {
            final IModelFactory modelFactory = configuration.getModelFactory(templateMode);
            Assertions.assertEquals("[#]", modelFactory.createOpenElementTag("").toString());
            Assertions.assertEquals("[/]", modelFactory.createCloseElementTag("").toString());
            Assertions.assertEquals("[#/]", modelFactory.createStandaloneElementTag("").toString());
            Assertions.assertEquals("[# cn-f1=\"v\"]", modelFactory.createOpenElementTag("", "cn-f1", "v").toString());
        }
        final IModelFactory modelFactory = configuration.getModelFactory(TemplateMode.HTML);
        Assertions.assertThrows(IllegalArgumentException.class, () -> modelFactory.createOpenElementTag(""));
    }




    private static String process(final TemplateEngine templateEngine, final String template) {
        return templateEngine.process(new TemplateSpec(template, TemplateMode.HTML), new Context());
    }


    private static void assertNotStored(
            final IEngineConfiguration configuration, final TemplateMode templateMode, final String name) {

        Assertions.assertNotSame(
                AttributeNames.forNameWithoutStoring(templateMode, name),
                AttributeNames.forNameWithoutStoring(templateMode, name),
                "Attribute name stored: " + name);

        // Definitions for computed names are kept in a bounded cache, emptied when full: once it has been filled,
        // a new definition is built for a name that is not stored
        final AttributeDefinitions attributeDefinitions = configuration.getAttributeDefinitions();
        final AttributeDefinition attributeDefinition = attributeDefinitions.forNameWithoutStoring(templateMode, name);
        Assertions.assertSame(attributeDefinition, attributeDefinitions.forNameWithoutStoring(templateMode, name));
        fillComputedAttributeDefinitions(attributeDefinitions, name.replace(':', '-'));
        Assertions.assertNotSame(
                attributeDefinition, attributeDefinitions.forNameWithoutStoring(templateMode, name),
                "Attribute definition stored: " + name);

    }


    private static void fillComputedAttributeDefinitions(
            final AttributeDefinitions attributeDefinitions, final String suffix) {
        for (int i = 0; i < AttributeDefinitions.COMPUTED_DEFINITIONS_MAX_SIZE; i++) {
            attributeDefinitions.forNameWithoutStoring(TemplateMode.HTML, "data-cn-fill-" + i + "-" + suffix);
        }
    }

}
