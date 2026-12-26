package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DocumentFragmentsTest {

    /*
     * A configuration file declares the adocent it is written for, so the declaration is written here
     * rather than by every test. What a test writes is only the part that test is about.
     */
    private static final String DECLARED = "version: " + new JarVersion().reported() + "\n";

    @ParameterizedTest
    @ValueSource(strings = {"htmlPreamble", "htmlFooter"})
    @SneakyThrows
    void acceptsAConditionalAroundOnePassthroughBlock(String key, @TempDir Path workspace) {
        configured(
            workspace,
            """
                document:
                  %s: |-
                    ifdef::backend-html5[]
                    ++++
                    <meta name="kind" content="runbook">
                    ++++
                    endif::[]
                """.formatted(key)
        );
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"backend-html5+not-env-github", "not-env-github+backend-html5"})
    @SneakyThrows
    void acceptsAConditionalNamingTheBackendBesideAnotherAttribute(
        String written, @TempDir Path workspace
    ) {
        configured(
            workspace,
            """
                document:
                  htmlPreamble: |-
                    ifdef::%s[]
                    ++++
                    <meta name="kind" content="runbook">
                    ++++
                    endif::[]
                """.formatted(written)
        );
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @Test
    @SneakyThrows
    void acceptsAConditionalNestedInsideTheBackendConditional(@TempDir Path workspace) {
        configured(
            workspace,
            """
                document:
                  htmlPreamble: |-
                    ifdef::backend-html5[]
                    ifndef::env-github[]
                    ++++
                    <meta name="kind" content="runbook">
                    ++++
                    endif::[]
                    endif::[]
                """
        );
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "document:\n  htmlPreamble: |-\n    ++++\n    <meta>\n    ++++\n",
            """
                document:
                  htmlPreamble: |-
                    ifdef::backend-html5-suffix[]
                    ++++
                    <meta>
                    ++++
                    endif::[]
                """,
            """
                document:
                  htmlPreamble: |-
                    ifdef::env-github[]
                    ++++
                    <meta>
                    ++++
                    endif::[]
                """,
            "document:\n  htmlPreamble: |-\n    ifdef::backend-html5[]\n    ++++\n    <meta>\n    ++++\n",
            "document:\n  htmlPreamble: |-\n    ifdef::backend-html5[]\n    <meta>\n    endif::[]\n"
        }
    )
    @SneakyThrows
    void refusesAConditionalThatIsNotShapedAsTheSpecificationRequires(
        CharSequence written, @TempDir Path workspace
    ) {
        configured(workspace, written);
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    @Test
    @SneakyThrows
    void acceptsAnAboutFragmentWithOneLevelOneHeading(@TempDir Path workspace) {
        configured(
            workspace, "document:\n  about: |-\n    == About\n\n    Body.\n"
        );
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @Test
    @SneakyThrows
    void refusesAnAboutFragmentThatDoesNotBeginWithItsHeading(@TempDir Path workspace) {
        configured(
            workspace, "document:\n  about: |-\n    Body first.\n\n    == About\n"
        );
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    @Test
    @SneakyThrows
    void acceptsAHeaderFragmentThatKeepsTheRequiredAttributes(@TempDir Path workspace) {
        configured(workspace, header("document", ":doctype: article", ":doctype: book"));
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"document", "languages:\n  en:\n    document", "languages:\n  pl:\n    document"})
    @SneakyThrows
    void refusesAHeaderFragmentBelowTheRequiredMinimumWhereverItIsConfigured(
        String entry, @TempDir Path workspace
    ) {
        configured(workspace, header(entry, ":toc: left", ":toc: right"));
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        assertEquals(
            "The document.header required document fragment has to declare `:toc: left` in place of `:toc: right`",
            failure.getMessage()
        );
    }

    /*
     * The built-in header with one line replaced, written under the given entry. A language entry
     * nests deeper, so the fragment is indented by the depth of the entry it follows.
     */
    private static String header(String entry, String line, String replacement) {
        String fragment = new BuiltInDefaults().fragment("header").orElseThrow().replace(line, replacement);
        int depth = Math.toIntExact(entry.lines().count()) * 2;
        return entry + ":\n" + " ".repeat(depth) + "header: |-\n" + fragment.indent(depth + 2);
    }

    @Test
    void normalizesLineEndingsAndDropsOneTrailingLineFeed() {
        assertEquals("a\nb", DocumentFragments.normalized("a\r\nb\n"));
        assertEquals("a\nb\n", DocumentFragments.normalized("a\rb\n\n"));
        assertEquals("a", DocumentFragments.normalized("a"));
    }

    @SneakyThrows
    private static void configured(Path workspace, CharSequence written) {
        Files.createDirectories(workspace.resolve(".git"));
        Files.createDirectories(workspace.resolve(".adocent"));
        Files.writeString(workspace.resolve(".adocent/adocent.yaml"), DECLARED + written);
    }
}
