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
import com.intellij.psi.templateLanguages.OuterLanguageElement;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import org.jetbrains.annotations.NotNull;

/**
 * The HTML of a Qute template completes as in an HTML file: its tags are offered (redhat-developer/lsp4ij#2523).
 */
public class QuteTemplateHtmlCompletionTest extends BasePlatformTestCase {

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        // As QuteLanguageSubstitutor does for an HTML file of the templates of a Quarkus module with Qute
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
        var element = file.findElementAt(myFixture.getCaretOffset());
        assertNotNull(element);
        assertFalse("the element at the caret must be the one of the HTML, not the outer element of the Qute tree: "
                + element, element instanceof OuterLanguageElement);

        myFixture.completeBasic();

        var items = myFixture.getLookupElementStrings();
        assertNotNull("the completion must show the tags", items);
        assertContainsElements(items, "div");
    }
}
