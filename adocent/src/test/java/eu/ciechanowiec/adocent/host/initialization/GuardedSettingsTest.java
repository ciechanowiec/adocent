package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.Checkout;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * What a project needs of its attributes and its editor settings is an effect, so every test here asks
 * the program that applies them rather than comparing lines.
 */
class GuardedSettingsTest {

    private static final String ATTRIBUTES = ".gitattributes";

    private static final String EDITOR = ".editorconfig";

    private static final String OWN_ATTRIBUTES = "* text=auto eol=lf\n*.pdf binary\n";

    private static final String OWN_EDITOR_SETTINGS = """
        [*]
        end_of_line = LF
        insert_final_newline = true
        charset = utf-8
        trim_trailing_whitespace = true
        indent_style = space
        indent_size = 4
        max_line_length = 120
        [*.{yaml,yml,json}]
        indent_size = 2
        [*.md]
        max_line_length = off
        [Makefile]
        indent_style = tab
        [*.java]
        indent_size = 8
        max_line_length = 200
        """;

    private static final Map<String, String> HEADINGS = Map.of(
        ATTRIBUTES, "# Attributes every adocent project has", EDITOR, "# Settings every adocent project has"
    );

    /*
     * A line that names no document and no file of adocent would govern the code of the project.
     */
    @ParameterizedTest
    @ValueSource(strings = {ATTRIBUTES, EDITOR})
    @SneakyThrows
    void createsAFileThatGovernsNothingElse(String file, @TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        assertEquals(
            Synchronization.Change.CREATED, GuardedProject.change(
                GuardedProject.initialized(workspace), workspace.resolve(file)
            )
        );
        List<String> lines = Files.readAllLines(workspace.resolve(file));
        assertTrue(lines.getFirst().startsWith(HEADINGS.get(file)), lines.getFirst());
        String governing = ATTRIBUTES.equals(file) ? "" : "[";
        assertEquals(
            List.of(),
            lines.stream().skip(1).filter(line -> !line.isEmpty() && line.startsWith(governing))
                .filter(line -> !line.startsWith(governing + "*.adoc") && !line.startsWith(governing + ".adocent/"))
                .toList()
        );
        assertDoesNotThrow(() -> GuardedProject.at(workspace).verified());
    }

    /*
     * Airness holds a project to the bytes of these two files, so a project governed by both needs them to
     * have every setting adocent requires.
     */
    @Test
    @SneakyThrows
    void acceptsTheFilesAirnessPins(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.copy(Checkout.resolved(ATTRIBUTES), workspace.resolve(ATTRIBUTES));
        Files.copy(Checkout.resolved(EDITOR), workspace.resolve(EDITOR));
        Synchronization synchronization = GuardedProject.initialized(workspace);
        assertEquals(
            Synchronization.Change.UNCHANGED, GuardedProject.change(synchronization, workspace.resolve(ATTRIBUTES))
        );
        assertEquals(
            Synchronization.Change.UNCHANGED, GuardedProject.change(synchronization, workspace.resolve(EDITOR))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {ATTRIBUTES, EDITOR})
    @SneakyThrows
    void keepsWhatTheFileHoldsAndAddsWhatItLacks(String file, @TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        String own = ATTRIBUTES.equals(file) ? "*.java text eol=crlf" : "[*.java]\nindent_size = 8";
        Files.writeString(workspace.resolve(file), own);
        assertThrows(FailedRunException.class, () -> GuardedProject.at(workspace).verified());
        assertEquals(
            Synchronization.Change.UPDATED, GuardedProject.change(
                GuardedProject.initialized(workspace), workspace.resolve(file)
            )
        );
        String supplemented = Files.readString(workspace.resolve(file));
        assertTrue(supplemented.startsWith(own + "\n\n" + HEADINGS.get(file)), supplemented);
        assertDoesNotThrow(() -> GuardedProject.at(workspace).verified());
        assertEquals(
            Synchronization.Change.UNCHANGED, GuardedProject.change(
                GuardedProject.initialized(workspace), workspace.resolve(file)
            )
        );
        assertEquals(supplemented, Files.readString(workspace.resolve(file)));
    }

    /*
     * The project's own rules for its code differ from the ones adocent carries, and a marked archive or
     * a file kept in large file storage is still never converted.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "* text=auto eol=lf\n*.pdf binary\n*.java text eol=crlf\n",
            "*.adoc eol=lf\n.adocent/** text=auto eol=lf\n*.pdf binary\n",
            "* text=auto\n*.adoc text eol=lf\n.adocent/** text=auto eol=lf\n*.pdf -text\n",
            "* text=auto eol=lf\n*.png filter=lfs diff=lfs merge=lfs -text\n*.pdf filter=lfs diff=lfs merge=lfs -text\n"
        }
    )
    @SneakyThrows
    void acceptsAttributesInOtherWords(String own, @TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(workspace.resolve(ATTRIBUTES), own);
        assertEquals(
            Synchronization.Change.UNCHANGED, GuardedProject.change(
                GuardedProject.initialized(workspace), workspace.resolve(ATTRIBUTES)
            )
        );
        assertEquals(own, Files.readString(workspace.resolve(ATTRIBUTES)));
    }

    @Test
    @SneakyThrows
    void acceptsEditorSettingsInOtherWords(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(workspace.resolve(EDITOR), OWN_EDITOR_SETTINGS);
        assertEquals(
            Synchronization.Change.UNCHANGED, GuardedProject.change(
                GuardedProject.initialized(workspace), workspace.resolve(EDITOR)
            )
        );
        assertEquals(OWN_EDITOR_SETTINGS, Files.readString(workspace.resolve(EDITOR)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "* text=auto|eol of README.adoc is unspecified rather than lf",
            "* text=auto eol=crlf|eol of README.adoc is crlf rather than lf",
            "* -text|text of README.adoc is unset rather than auto or set",
            "* text eol=lf|text of .adocent/resources/visuals/diagram.png is set rather than auto or unset",
            "* text=auto eol=lf|text of .adocent/resources/sources/source.pdf is auto rather than unset"
        }
    )
    @SneakyThrows
    void namesTheAttributeAProjectLacks(String own, String named, @TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        Files.writeString(workspace.resolve(ATTRIBUTES), own + "\n");
        String reason = GuardedProject.refusal(() -> GuardedProject.at(workspace).verified());
        assertTrue(reason.contains(named), reason);
        assertTrue(reason.contains("Run 'adocent init' in " + workspace), reason);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "[*.adoc]~charset = latin1|charset of README.adoc is latin1 rather than utf-8",
            "[docs/**]~end_of_line = crlf|end_of_line of docs/manual.adoc is crlf rather than lf",
            "[**/*.adoc]~indent_size = 2|indent_size of README.adoc is 2 rather than 4",
            "[*.yaml]~indent_size = 4|indent_size of .adocent/adocent.yaml is 4 rather than 2",
            "[*.md]~max_line_length = 80|max_line_length of .adocent/resources/sources/source.md is 80 rather than off"
        }
    )
    @SneakyThrows
    void namesTheEditorSettingAProjectLacks(String own, String named, @TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        Files.writeString(workspace.resolve(EDITOR), OWN_EDITOR_SETTINGS + own.replace('~', '\n') + "\n");
        String reason = GuardedProject.refusal(() -> GuardedProject.at(workspace).verified());
        assertTrue(reason.contains(named), reason);
    }

    /*
     * An attribute this clone alone has, or the account has, would let a lint pass here that fails
     * everywhere else. Git offers no way to leave out the first, so only the second is covered.
     */
    @Test
    @SneakyThrows
    void countsNoAttributeOfTheAccount(@TempDir Path workspace, @TempDir Path home) {
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(home.resolve("attributes"), OWN_ATTRIBUTES);
        GuardedProject.ACCOUNT.git().answer(
            workspace, List.of("config", "core.attributesFile", home.resolve("attributes").toString())
        );
        Files.writeString(workspace.resolve(ATTRIBUTES), "*.java text\n");
        assertThrows(FailedRunException.class, () -> GuardedProject.at(workspace).verified());
        assertEquals(
            Synchronization.Change.UPDATED, GuardedProject.change(
                GuardedProject.initialized(workspace), workspace.resolve(ATTRIBUTES)
            )
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {".git/info/attributes|*.adoc eol=crlf",
            ".adocent/resources/sources/.editorconfig|[*]~charset = latin1"}
    )
    @SneakyThrows
    void undoesTheRunWhenAnotherFileDecides(String other, String line, @TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Path deciding = workspace.resolve(other);
        Files.createDirectories(deciding.getParent());
        Files.writeString(deciding, line.replace('~', '\n') + "\n");
        String reason = GuardedProject.refusal(() -> GuardedProject.initialized(workspace));
        assertTrue(reason.contains("another file decides over it"), reason);
        assertFalse(Files.exists(workspace.resolve(ATTRIBUTES)));
        assertFalse(Files.exists(workspace.resolve(EDITOR)));
    }

    /*
     * The file as an editor on Windows may leave it, with a comment in an encoding of its own.
     */
    @Test
    @SneakyThrows
    void readsEditorSettingsInTheFormOfAnotherSystem(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        String written = "root = true\n# żółw\n".concat(OWN_EDITOR_SETTINGS).replace("\n", "\r\n");
        Files.write(workspace.resolve(EDITOR), HexFormat.of().parseHex("efbbbf"));
        Files.writeString(
            workspace.resolve(EDITOR), written, Charset.forName("ISO-8859-2"), StandardOpenOption.APPEND
        );
        assertEquals(
            Synchronization.Change.UNCHANGED, GuardedProject.change(
                GuardedProject.initialized(workspace), workspace.resolve(EDITOR)
            )
        );
    }
}
