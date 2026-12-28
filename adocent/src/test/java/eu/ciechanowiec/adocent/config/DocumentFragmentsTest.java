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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DocumentFragmentsTest {

    /*
     * A configuration file declares the adocent it is written for, so the declaration is written here
     * rather than by every test. What a test writes is only the part that test is about.
     */
    private static final String DECLARED = "version: " + new JarVersion().reported() + "\n";

    private static final String DEPRECATED = "The document.%s required document fragment names the deprecated address "
        + "ciechanowiec.eu/linux_mantra. Write ciechanowiec.eu/adocent there and in every document of the project";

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

    /*
     * Each configuration is valid once the address is current, so the refusal is owed to the address alone.
     */
    @ParameterizedTest
    @CsvSource({"htmlPreamble, ''", "htmlFooter, ''", "htmlPreamble, languages.pl", "htmlFooter, languages.pl"})
    @SneakyThrows
    void refusesTheDeprecatedAddressOfTheDefaultFiles(String key, String language, @TempDir Path workspace) {
        String written = """
            document:
              %s: |-
                ifdef::backend-html5[]
                ++++
                <script src="https://www.ciechanowiec.eu/linux_mantra/adoc-docinfo-footer.js"></script>
                ++++
                endif::[]
            """.formatted(key);
        String placed = language.isEmpty() ? written : "languages:\n  pl:\n" + written.indent(4);
        configured(workspace, placed);
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        assertEquals(DEPRECATED.formatted(key), failure.getMessage());
        configured(workspace, placed.replace("linux_mantra", "adocent"));
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @Test
    @SneakyThrows
    void refusesTheDeprecatedAddressInTheHeader(@TempDir Path workspace) {
        String header = new BuiltInDefaults().fragment("header").orElseThrow();
        configured(
            workspace,
            "document:\n  header: |-\n" + header.replace("ciechanowiec.eu/adocent", "ciechanowiec.eu/linux_mantra")
                .indent(4)
        );
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        assertEquals(DEPRECATED.formatted("header"), failure.getMessage());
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
