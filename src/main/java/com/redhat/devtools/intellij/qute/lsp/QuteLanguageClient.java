/*******************************************************************************
 * Copyright (c) 2019 Red Hat, Inc.
 * Distributed under license by Red Hat, Inc. All rights reserved.
 * This program is made available under the terms of the
 * Eclipse Public License v2.0 which accompanies this distribution,
 * and is available at https://www.eclipse.org/legal/epl-v20.html
 *
 * Contributors:
 * Red Hat, Inc. - initial API and implementation
 ******************************************************************************/
package com.redhat.devtools.intellij.qute.lsp;

import com.intellij.codeInspection.InspectionProfile;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.profile.ProfileChangeAdapter;
import com.intellij.psi.PsiJavaFile;
import com.intellij.util.concurrency.AppExecutorUtil;
import com.intellij.util.messages.MessageBusConnection;
import com.redhat.devtools.intellij.lsp4mp4ij.classpath.ClasspathResourceChangedManager;
import com.redhat.devtools.intellij.lsp4mp4ij.psi.core.project.PsiMicroProfileProjectManager;
import com.redhat.devtools.intellij.lsp4mp4ij.psi.internal.core.ls.PsiUtilsLSImpl;
import com.redhat.devtools.intellij.quarkus.QuarkusPluginDisposable;
import com.redhat.devtools.intellij.qute.psi.QuteSupportForJava;
import com.redhat.devtools.intellij.qute.psi.QuteSupportForTemplate;
import com.redhat.devtools.intellij.qute.psi.utils.PsiQuteProjectUtils;
import com.redhat.devtools.intellij.qute.settings.QuteInspectionsInfo;
import com.redhat.devtools.intellij.qute.settings.UserDefinedQuteSettings;
import com.redhat.devtools.lsp4ij.LSPIJUtils;
import com.redhat.devtools.lsp4ij.client.CoalesceByKey;
import com.redhat.devtools.lsp4ij.client.IndexAwareLanguageClient;
import com.redhat.qute.commons.*;
import com.redhat.qute.commons.binary.BinaryTemplateInfo;
import com.redhat.qute.commons.binary.QuteBinaryTemplateParams;
import com.redhat.qute.commons.datamodel.*;
import com.redhat.qute.ls.api.QuteLanguageClientAPI;
import com.redhat.qute.ls.api.QuteLanguageServerAPI;
import org.eclipse.lsp4j.*;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

/**
 * Qute language client.
 */
public class QuteLanguageClient extends IndexAwareLanguageClient implements QuteLanguageClientAPI, ClasspathResourceChangedManager.Listener, ProfileChangeAdapter {
    private final MessageBusConnection connection;

    private QuteInspectionsInfo inspectionsInfo;

    public QuteLanguageClient(Project project) {
        super(project);
        Disposer.register(QuarkusPluginDisposable.getInstance(project), this);
        connection = project.getMessageBus().connect(QuarkusPluginDisposable.getInstance(project));
        connection.subscribe(ClasspathResourceChangedManager.TOPIC, this);
        inspectionsInfo = QuteInspectionsInfo.getQuteInspectionsInfo(project);
        connection.subscribe(ProfileChangeAdapter.TOPIC, this);
        var quteSettings = UserDefinedQuteSettings.getInstance(project);
        if (quteSettings != null) {
            quteSettings.addChangeHandler(getDidChangeConfigurationListener());
        }
    }

    @Override
    public void dispose() {
        super.dispose();
        if (connection != null) {
            connection.disconnect();
        }
        var quteSettings = UserDefinedQuteSettings.getInstance(getProject());
        if (quteSettings != null) {
            quteSettings.removeChangeHandler(getDidChangeConfigurationListener());
        }
    }

    /**
     * Send the notification qute/dataModelChanged with the project Uris to
     * refresh data model used in Qute Template.
     *
     * @param projectChangeInfos the project change info where the data model must be refreshed.
     */
    private void notifyQuteDataModelChanged(Set<JavaDataModelChangeEvent.ProjectChangeInfo> projectChangeInfos) {
        QuteLanguageServerAPI server = (QuteLanguageServerAPI) getLanguageServer();
        if (server != null) {
            JavaDataModelChangeEvent event = new JavaDataModelChangeEvent();
            event.setProjects(projectChangeInfos);
            server.dataModelChanged(event);
        }
    }

    @Override
    protected Object createSettings() {
        var quteSettings = UserDefinedQuteSettings.getInstance(getProject());
        return quteSettings != null ? quteSettings.toSettingsForQuteLS() : new HashMap<>();
    }

    @Override
    public void profileChanged(@NotNull InspectionProfile profile) {
        // Track Qute inspections settings (declared in Editor/Inspection/Qute UI settings) changed,
        // convert them to matching Qute configuration and push them via 'workspace/didChangeConfiguration'.
        QuteInspectionsInfo newInspectionState = QuteInspectionsInfo.getQuteInspectionsInfo(getProject());
        if (!Objects.equals(newInspectionState, inspectionsInfo)) {
            inspectionsInfo = newInspectionState;
            ApplicationManager.getApplication().invokeLater(() -> {
                new Task.Backgroundable(getProject(), "Updating Qute LS configuration...", true) {
                    @Override
                    public void run(@NotNull ProgressIndicator progressIndicator) {
                        triggerChangeConfiguration();
                    }
                }.queue();
            }, ModalityState.defaultModalityState(), getProject().getDisposed());
        }
    }

    @Override
    public void librariesChanged() {
        if (isDisposed()) {
            // The language client has been disposed, ignore changes in libraries
            return;
        }
        Set<JavaDataModelChangeEvent.ProjectChangeInfo> projectChangeInfo = new HashSet<>();
        projectChangeInfo.add(new JavaDataModelChangeEvent.ProjectChangeInfo(PsiQuteProjectUtils.getProjectURI(getProject())));
        notifyQuteDataModelChanged(projectChangeInfo);
    }

    @Override
    public void sourceFilesChanged(Set<Pair<VirtualFile, Module>> sources) {
        if (isDisposed()) {
            // The language client has been disposed, ignore changes in Java source files
            return;
        }

        // Send 'qute/dataModelChanged' event:
        /* [Trace - 18:42:01] Sending notification 'qute/dataModelChanged'
            Params: {
              "projects": [
                {
                  "uri": "code-with-quarkus2",
                  "sources": [
                    "org.acme.SomePage"
                  ]
                }
              ]
            } */
        final var finalSources = new HashSet<>(sources);
        ReadAction.nonBlocking((Callable<Void>) () -> {
                    Map<Module, JavaDataModelChangeEvent.ProjectChangeInfo> projectChangeInfos = new HashMap<>();
                    for (var source : finalSources) {
                        var file = source.getFirst();
                        // qute/dataModelChanged must be sent only if there are some Java files which are changed
                        if (PsiMicroProfileProjectManager.isJavaFile(file)) {
                            var module = source.getSecond();
                            var projectInfo = projectChangeInfos.get(module);
                            if (projectInfo == null) {
                                projectInfo = new JavaDataModelChangeEvent.ProjectChangeInfo(PsiUtilsLSImpl.getProjectURI(module));
                                projectChangeInfos.put(module, projectInfo);
                                projectInfo.setSources(new HashSet<>());
                            }
                            var psiFile = LSPIJUtils.getPsiFile(file, module.getProject());
                            if (psiFile instanceof PsiJavaFile javaFile) {
                                var classes = javaFile.getClasses();
                                for (var psiClass : classes) {
                                    var className = psiClass.getQualifiedName();
                                    if (className != null) {
                                        projectInfo.getSources().add(className);
                                    }
                                }
                            }
                        }
                    }
                    if (!projectChangeInfos.isEmpty()) {
                        notifyQuteDataModelChanged(new HashSet<>(projectChangeInfos.values()));
                    }
                    return null;
                })
                .submit(AppExecutorUtil.getAppExecutorService());


    }

    @Override
    public CompletableFuture<Collection<ProjectInfo>> getProjects() {
        Project project = getProject();
        var coalesceBy = new CoalesceByKey("qute/template/projects");
        return runAsBackground("Load Qute projects", monitor -> QuteSupportForTemplate.getInstance().getProjects(project, PsiUtilsLSImpl.getInstance(project), monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<ProjectInfo> getProjectInfo(QuteProjectParams params) {
        var coalesceBy = new CoalesceByKey("qute/template/project", params.getTemplateFileUri());
        return runAsBackground("getProjectInfo", monitor -> QuteSupportForTemplate.getInstance().getProjectInfo(params, PsiUtilsLSImpl.getInstance(getProject()), monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<DataModelProject<DataModelTemplate<DataModelParameter>>> getDataModelProject(
            QuteDataModelProjectParams params) {
        var coalesceBy = new CoalesceByKey("qute/template/projectDataModel", params.getProjectUri());
        return runAsBackground("getDataModel", monitor -> QuteSupportForTemplate.getInstance().getDataModelProject(params, PsiUtilsLSImpl.getInstance(getProject()),
                monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<List<JavaTypeInfo>> getJavaTypes(QuteJavaTypesParams params) {
        var coalesceBy = new CoalesceByKey("qute/template/javaTypes", params.getProjectUri(), params.getPattern());
        return runAsBackground("getJavaTypes", monitor -> QuteSupportForTemplate.getInstance().getJavaTypes(params, PsiUtilsLSImpl.getInstance(getProject()),
                monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<ResolvedJavaTypeInfo> getResolvedJavaType(QuteResolvedJavaTypeParams params) {
        var coalesceBy = new CoalesceByKey("qute/template/resolvedJavaType", params.getProjectUri(), params.getClassName());
        return runAsBackground("getResolvedJavaType", monitor -> QuteSupportForTemplate.getInstance().getResolvedJavaType(params, PsiUtilsLSImpl.getInstance(getProject()),
                monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<Location> getJavaDefinition(QuteJavaDefinitionParams params) {
        var coalesceBy = new CoalesceByKey("qute/java/definition", params);
        return runAsBackground("getJavaDefinition", monitor -> QuteSupportForTemplate.getInstance().getJavaDefinition(params, PsiUtilsLSImpl.getInstance(getProject()),
                monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<List<? extends CodeLens>> getJavaCodelens(QuteJavaCodeLensParams javaParams) {
        var coalesceBy = new CoalesceByKey("qute/java/codeLens", javaParams.getUri());
        return runAsBackground("getJavaCodelens", monitor -> QuteSupportForJava.getInstance().codeLens(javaParams, PsiUtilsLSImpl.getInstance(getProject()),
                monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<List<PublishDiagnosticsParams>> getJavaDiagnostics(QuteJavaDiagnosticsParams javaParams) {
        // When project is indexing and user types a lot of characters in the Java editor, the MicroProfile language server
        // validates the Java document and consumes a 'microprofile/java/diagnostics' for each typed character.
        // The response of 'microprofile/java/diagnostics' are blocked (or takes some times) and we have
        // "Too many non-blocking read actions submitted at once in". To avoid having this error, we create a coalesceBy key
        // managed by IJ ReadAction.nonBlocking() to cancel the previous request.
        var coalesceBy = new CoalesceByKey("qute/java/diagnostics", javaParams.getUris());
        return runAsBackground("getJavaDiagnostics", monitor -> QuteSupportForJava.getInstance().diagnostics(javaParams, PsiUtilsLSImpl.getInstance(getProject()), monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<List<DocumentLink>> getJavaDocumentLink(QuteJavaDocumentLinkParams javaParams) {
        var coalesceBy = new CoalesceByKey("qute/java/documentLink", javaParams.getUri());
        return runAsBackground("getJavaDocumentLink", monitor -> QuteSupportForJava.getInstance().documentLink(javaParams, PsiUtilsLSImpl.getInstance(getProject()),
                monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<List<BinaryTemplateInfo>> getBinaryTemplates(QuteBinaryTemplateParams params) {
        var coalesceBy = new CoalesceByKey("qute/template/binaryTemplates", params.getProjectUri());
        return runAsBackground("getUserTags", monitor -> QuteSupportForTemplate.getInstance().getBinaryTemplates(params, PsiUtilsLSImpl.getInstance(getProject()),
                monitor), coalesceBy);
    }

    @Override
    public CompletableFuture<WorkspaceEdit> generateMissingJavaMember(GenerateMissingJavaMemberParams params) {
        return runAsBackground("generateMissingJavaMember", monitor -> QuteSupportForTemplate.getInstance()
                .generateMissingJavaMember(params, PsiUtilsLSImpl.getInstance(getProject()), monitor));
    }

    @Override
    public CompletableFuture<String> getJavadoc(QuteJavadocParams params) {
        var coalesceBy = new CoalesceByKey("qute/template/javadoc", params.getProjectUri(), params.getSourceType(), params.getMemberName(), params.getSignature());
        return runAsBackground("getJavadoc", monitor -> QuteSupportForTemplate.getInstance()
                .getJavadoc(params, PsiUtilsLSImpl.getInstance(getProject()), monitor), coalesceBy);
    }
}
