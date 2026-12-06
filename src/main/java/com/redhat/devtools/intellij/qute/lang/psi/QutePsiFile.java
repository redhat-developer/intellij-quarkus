/*******************************************************************************
 * Copyright (c) 2022 Red Hat, Inc.
 * Distributed under license by Red Hat, Inc. All rights reserved.
 * This program is made available under the terms of the
 * Eclipse Public License v2.0 which accompanies this distribution,
 * and is available at http://www.eclipse.org/legal/epl-v20.html
 *
 * Contributors:
 * Red Hat, Inc. - initial API and implementation
 ******************************************************************************/
package com.redhat.devtools.intellij.qute.lang.psi;

import com.intellij.extapi.psi.PsiFileBase;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.psi.FileViewProvider;
import com.intellij.psi.PsiElement;
import com.intellij.psi.templateLanguages.OuterLanguageElement;
import com.redhat.devtools.intellij.qute.lang.QuteFileType;
import com.redhat.devtools.intellij.qute.lang.QuteLanguage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Qute Psi file.
 */
public class QutePsiFile extends PsiFileBase {
    public QutePsiFile(FileViewProvider viewProvider) {
        super(viewProvider, QuteLanguage.INSTANCE);
    }

    @Override
    public @NotNull FileType getFileType() {
        return QuteFileType.QUTE;
    }

    @Override
    public @Nullable PsiElement findElementAt(int offset) {
        // A Qute expression or section is found in the Qute tree, which spans the whole file
        FileViewProvider viewProvider = getViewProvider();
        PsiElement quteElement = viewProvider.findElementAt(offset, QuteLanguage.INSTANCE);
        if (quteElement != null && !(quteElement instanceof OuterLanguageElement)) {
            return quteElement;
        }

        // The template data (HTML...) is only an outer element of the Qute tree: give the element of its own tree, so
        // that its language's features, such as completion, apply there (redhat-developer/lsp4ij#2523). Template data
        // which is Qute itself, as for an extension with no language of its own, has no other tree: give the outer
        // element then
        PsiElement element = super.findElementAt(offset);
        return element != null ? element : quteElement;
    }
}
