package com.redhat.devtools.intellij.qute.lang.psi;

import com.intellij.lang.LanguageASTFactory;
import com.intellij.lang.LanguageParserDefinitions;
import com.intellij.lang.ParserDefinition;
import com.intellij.mock.MockSmartPointerManager;
import com.intellij.openapi.application.ex.PathManagerEx;
import com.intellij.psi.LanguageFileViewProviders;
import com.intellij.psi.SmartPointerManager;
import com.intellij.testFramework.ParsingTestCase;
import com.redhat.devtools.intellij.qute.lang.QuteLanguage;
import com.redhat.devtools.intellij.qute.lang.QuteParserDefinition;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;

public class QuteParsingTestCase extends ParsingTestCase  {

    public QuteParsingTestCase() {
        super("psi", "qute", new QuteParserDefinitionForTest());
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        project.registerService(SmartPointerManager.class, new MockSmartPointerManager());
        forgetTheFileViewProviderAndTheASTFactory();
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            // while this test's application still answers for the extension points that clearing them reads
            forgetTheFileViewProviderAndTheASTFactory();
        } finally {
            super.tearDown();
        }
    }

    /**
     * The Qute language keeps the file view provider and the AST factory it was given first in its user data, for the
     * whole JVM. ParsingTestCase forgets the parser definition but not these, so without this, these tests got the
     * platform's QuteFileViewProvider when a platform test ran before them, and the platform tests which ran after them
     * got the defaults of this test's application in place of QuteFileViewProvider and QuteASTFactory.
     */
    private static void forgetTheFileViewProviderAndTheASTFactory() {
        LanguageFileViewProviders.INSTANCE.clearCache(QuteLanguage.INSTANCE);
        LanguageASTFactory.INSTANCE.clearCache(QuteLanguage.INSTANCE);
    }

    @Override
    protected void tearDown() throws Exception {
        // This test runs against a MockApplication which does not load the Qute plugin
        // extensions (AST factory, file view provider factory). The language extensions
        // are cached statically, so they must be cleared to let the following tests,
        // which run with the real application, resolve them again.
        // Clear the caches before super.tearDown() disposes the application.
        LanguageASTFactory.INSTANCE.clearCache(QuteLanguage.INSTANCE);
        LanguageFileViewProviders.INSTANCE.clearCache(QuteLanguage.INSTANCE);
        LanguageParserDefinitions.INSTANCE.clearCache(QuteLanguage.INSTANCE);
        super.tearDown();
    }

    @Override
    protected String getTestDataPath() {
        return new File("testData/qute").getPath();
    }

    public void testHelloWorld() throws IOException { doCodeTest("<h1>Hello {http:param('name', 'Quarkus')}!</h1> "); }

    public void testSimpleText() throws IOException { doCodeTest("foo"); }

    public void testSectionWithHtml() throws IOException {
        doCodeTest("""
                <div>
                <div>
                                    {#if}
                    {#if}
                                {inject:flash.get("key")}
                <form>
                        </form>
                        {/if}
                                    {/if}
                                        </div>
                    </div>
                """);
    }

    public void testYamlFrontMatterSimple() throws IOException {
        doCodeTest("""
                ---
                title: My Page
                ---
                <h1>Hello World</h1>
                """);
    }

    public void testYamlFrontMatterWithMultipleKeys() throws IOException {
        doCodeTest("""
                ---
                title: My Page
                author: John Doe
                date: 2026-04-16
                ---
                <h1>Hello World</h1>
                """);
    }

    public void testYamlFrontMatterWithStringValues() throws IOException {
        doCodeTest("""
                ---
                title: "My Page"
                description: 'This is a description'
                ---
                <p>Content</p>
                """);
    }

    public void testYamlFrontMatterEmpty() throws IOException {
        doCodeTest("""
                ---
                ---
                <h1>Hello World</h1>
                """);
    }

    public void testYamlFrontMatterWithQuteExpressions() throws IOException {
        doCodeTest("""
                ---
                title: My Page
                ---
                <h1>{title}</h1>
                <p>{description}</p>
                """);
    }

    public void testYamlFrontMatterNotClosed() throws IOException {
        doCodeTest("""
                ---
                title: My Page
                author: John Doe
                <h1>Hello World</h1>
                """);
    }
}
