package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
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
        assertEquals(english.getFirst().message(), polish.getFirst().message(), name);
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
            new LanguageText(in(root, "en"), Language.ENGLISH).checked(dashes(), "Expect " + written + " here."), dash
        );
        assertDash(
            new LanguageText(in(root, "pl"), Language.POLISH).checked(dashes(), "Oczekuj " + written + " tutaj."), dash
        );
        assertEquals(
            List.of(), new LanguageText(in(root, "hyphen"), Language.ENGLISH).checked(
                dashes(), "Expect " + repaired + " here."
            )
        );
    }

    private static void assertDash(List<Finding> found, String dash) {
        assertEquals(1, found.size(), dash);
        assertEquals(Optional.of("-"), found.getFirst().replacement());
        assertEquals(
            "Dash '" + dash + "' where the hyphen this document writes every dash with is due",
            found.getFirst().message()
        );
    }

    @SneakyThrows
    private static Path in(Path root, String name) {
        return Files.createDirectories(root.resolve(name));
    }

    private static BuiltInCheck dashes() {
        return new NoDashes(EMPTY);
    }
}
