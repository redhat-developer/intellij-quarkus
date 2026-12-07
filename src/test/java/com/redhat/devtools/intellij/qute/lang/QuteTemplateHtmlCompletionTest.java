/*******************************************************************************
 * Copyright (c) 2026 Red Hat Inc. and others.
 * All rights reserved. This program and the accompanying materials
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v20.html
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Red Hat Inc. - initial API and implementation
 *******************************************************************************/
package com.redhat.devtools.intellij.qute.lang;

import com.intellij.lang.Language;
import com.intellij.lang.html.HTMLLanguage;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.LanguageSubstitutor;
import com.intellij.psi.LanguageSubstitutors;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.redhat.devtools.intellij.qute.lang.psi.QuteTokenType;
import org.jetbrains.annotations.NotNull;

/**
 * In the HTML of a Qute template, completion offers the HTML tags, while a Qute expression of the template still gives
 * its Qute element (redhat-developer/lsp4ij#2523).
 */
public class QuteTemplateHtmlCompletionTest extends BasePlatformTestCase {

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        // QuteLanguageSubstitutor makes an HTML template of a module with the Qute library a Qute template, but leaves
        // the files of this light test project HTML, as it has no Qute library: make every HTML file one here instead
        LanguageSubstitutors.getInstance().addExplicitExtension(HTMLLanguage.INSTANCE, new LanguageSubstitutor() {
            @Override
            public Language getLanguage(@NotNull VirtualFile file, @NotNull Project project) {
                return QuteLanguage.INSTANCE;
            }
        }, getTestRootDisposable());
    }

    public void testTheTagsAreOfferedAfterLessThan() {
        assertTagsAreOffered("{item}\n<html><body><<caret></body></html>");
    }

    public void testTheTagsWhichStartWithThePrefixAreOffered() {
        assertTagsAreOffered("{item}\n<html><body><di<caret></body></html>");
    }

    private void assertTagsAreOffered(String text) {
        var file = myFixture.configureByText("index.html", text);
        assertTrue("the file must be a Qute template", QuteLanguage.isQuteLanguage(file.getLanguage()));

        var expression = file.findElementAt(file.getText().indexOf("item"));
        assertNotNull(expression);
        assertEquals("the element of the Qute expression must be the Qute tree's",
                QuteTokenType.QUTE_EXPRESSION_OBJECT_PART, expression.getNode().getElementType());

        var element = file.findElementAt(myFixture.getCaretOffset());
        assertNotNull(element);
        assertEquals("the element at the caret must be the HTML tree's, not an outer element of the Qute tree: "
                + element, HTMLLanguage.INSTANCE, element.getContainingFile().getLanguage());

        myFixture.completeBasic();

        var items = myFixture.getLookupElementStrings();
        assertNotNull("the completion must show the tags", items);
        assertContainsElements(items, "div");
    }
}
