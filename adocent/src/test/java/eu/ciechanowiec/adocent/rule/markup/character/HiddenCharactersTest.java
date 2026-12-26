package eu.ciechanowiec.adocent.rule.markup.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * How characters the source doesn't show, and dashes that pass for a hyphen, are reported.
 *
 * <p>A space other than the ordinary one is replaced by an ordinary space, and a character with no
 * width is deleted. A line is reported once, at its first such character. The figure dash and the
 * minus sign are replaced by the hyphen. The characters are written by code point, because the
 * sources carry none of them.
 */
class HiddenCharactersTest {

    private static final int ENGLISH_COLUMN = 20;

    private static final int POLISH_COLUMN = 21;

    private static final Vocabulary EMPTY = new Vocabulary(Set.of());

    private static final String MARK = Character.toString(0xFEFF);

    private static final String CHAPTER = "chapter.adoc";

    /*
     * The line of the included file whose text opens with a byte order mark of its own.
     */
    private static final int MARKED_LINE = 3;

    @ParameterizedTest
    @CsvSource(
        {
            "0x00A0, no-break space, ' '", "0x202F, narrow no-break space, ' '", "0x2009, thin space, ' '",
            "0x2007, figure space, ' '", "0x200B, zero-width space, ''", "0x200C, zero-width non-joiner, ''",
            "0x200D, zero-width joiner, ''", "0x2060, word joiner, ''", "0xFEFF, byte order mark, ''",
            "0x00AD, soft hyphen, ''"
        }
    )
    void reportsEachHiddenCharacterOnceALineWithItsRepair(
        String code, String name, String repair, @TempDir Path root
    ) {
        String hidden = Character.toString(Integer.decode(code));
        List<Finding> english = new LanguageText(in(root, "en"), Language.ENGLISH).checked(
            new NoBreakSpace(), "The pool is closed.%s The handler waits%s for the next lease.".formatted(
                hidden, hidden
            )
        );
        List<Finding> polish = new LanguageText(in(root, "pl"), Language.POLISH).checked(
            new NoBreakSpace(), "Pula jest zamknięta.%s Procedura czeka%s na kolejne połączenie.".formatted(
                hidden, hidden
            )
        );
        assertEquals(1, english.size(), name);
        assertEquals(1, polish.size(), name);
        assertEquals(ENGLISH_COLUMN, english.getFirst().span().startColumn(), name);
        assertEquals(POLISH_COLUMN, polish.getFirst().span().startColumn(), name);
        assertEquals(Optional.of(repair), english.getFirst().replacement(), name);
        assertTrue(polish.getFirst().message().startsWith("Niewidoczny w źródle znak: "), name);
        assertEquals(repair.isEmpty(), polish.getFirst().message().endsWith("; usuń go"), name);
        assertTrue(english.getFirst().message().startsWith("Raw " + name + ","), name);
    }

    @ParameterizedTest
    @CsvSource(
        {
            "'The pool is closed. The handler waits for the next lease.'",
            "'Pula jest zamknięta. Procedura czeka na kolejne połączenie.'", "'The cable is 200{nbsp}nm thick.'",
            "'Kabel ma grubość 200{nbsp}nm.'", "'Write &#173; for a soft hyphen.'", "'Wpisz &#8203; w kodzie.'"
        }
    )
    void leavesOrdinarySpacesAndAttributeReferences(String body, @TempDir Path root) {
        assertEquals(
            List.of(), new LanguageText(in(root, "en"), Language.ENGLISH).checked(new NoBreakSpace(), body), body
        );
        assertEquals(
            List.of(), new LanguageText(in(root, "pl"), Language.POLISH).checked(new NoBreakSpace(), body), body
        );
    }

    @ParameterizedTest
    @CsvSource({"0x2012, -15", "0x2212, 4-8"})
    void reportsAFigureDashAndAMinusSignAsDashes(String code, String repaired, @TempDir Path root) {
        String dash = Character.toString(Integer.decode(code));
        String written = repaired.replace("-", dash);
        assertDash(
            new LanguageText(in(root, "en"), Language.ENGLISH).checked(dashes(), "Expect " + written + " here."), dash,
            Language.ENGLISH
        );
        assertDash(
            new LanguageText(in(root, "pl"), Language.POLISH).checked(dashes(), "Oczekuj " + written + " tutaj."), dash,
            Language.POLISH
        );
        assertEquals(
            List.of(), new LanguageText(in(root, "hyphen"), Language.ENGLISH).checked(
                dashes(), "Expect " + repaired + " here."
            )
        );
    }

    private static void assertDash(List<Finding> found, String dash, Language language) {
        assertEquals(1, found.size(), dash);
        assertEquals(Optional.of("-"), found.getFirst().replacement());
        assertEquals(
            WordingCatalog.carried().formatted(MarkupCharacterMessage.DASH, language, dash),
            found.getFirst().message()
        );
    }

    /*
     * A byte order mark opening a file marks its encoding rather than writing text, so neither the
     * mark opening the document nor the one opening a file it includes is reported, while the same
     * mark standing inside the text of the included file is.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | = Document | The pool is closed.
            POLISH | = Dokument | Pula jest zamknięta.
            """
    )
    @SneakyThrows
    void leavesTheByteOrderMarkOpeningAFile(Language language, String title, String text, @TempDir Path root) {
        Files.writeString(root.resolve(CHAPTER), "%s%s%n%n%s%s%n".formatted(MARK, text, MARK, text));
        Path file = Files.writeString(
            root.resolve("document.adoc"), "%s%s%n%ninclude::chapter.adoc[]%n".formatted(MARK, title)
        );
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), language).parsed();
        List<Finding> found = new NoBreakSpace().findings(parsed);
        assertEquals(1, found.size(), found.toString());
        assertEquals(Path.of(CHAPTER), found.getFirst().span().path());
        assertEquals(MARKED_LINE, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
    }

    @SneakyThrows
    private static Path in(Path root, String name) {
        return Files.createDirectories(root.resolve(name));
    }

    private static BuiltInCheck dashes() {
        return new NoDashes(EMPTY);
    }
}
