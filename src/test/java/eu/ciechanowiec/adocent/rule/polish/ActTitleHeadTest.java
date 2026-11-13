package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * An act title's head word decides where its letters start and whether a capitalized name is an act.
 */
class ActTitleHeadTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Ustawa z 29 sierpnia 1997 r. Ordynacja podatkowa (o.p.) określa procedurę.|Ordynacja
            Przepis wynika z ustawy z dnia 23 kwietnia 1964 r. Kodeks cywilny (k.c.).|Kodeks
            Ustawa z 29 sierpnia 1997 r. Prawo bankowe (p.b.) obowiązuje.|Prawo
            """
    )
    void asksForTheHyphenBeforeAnUndashedTitleHead(String body, String head, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(List.of("Add ' - ' before the title head '%s'".formatted(head)), messages(found));
        assertEquals(body.indexOf(head) + 1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Ustawa z 29 sierpnia 1997 r. [U+2013] Ordynacja podatkowa (o.p.) określa procedurę.",
            "Ustawa z 29 sierpnia 1997 r. [U+2014] Ordynacja podatkowa (o.p.) określa procedurę."
        }
    )
    void leavesADashInsteadOfTheHyphenToTheDashRule(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, body));
    }

    @Test
    void stillComparesTheLettersOfAnUndashedTitleHead(@TempDir Path root) {
        assertEquals(
            List.of("The letters of 'o.r.' do not match the supplied full title; correct the abbreviation or title"),
            messages(findings(root, "Ustawa z 29 sierpnia 1997 r. Ordynacja podatkowa (o.r.) określa procedurę."))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Rzecznik Praw Obywatelskich (RPO) wniósł skargę. Zgodnie z wnioskiem RPO sąd orzekł.",
            "Rzecznika Praw Dziecka (RPD) powiadomiono."
        }
    )
    void leavesTheLettersOfANameThatIsNoActToTheAcronymRule(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    private static List<String> messages(List<Finding> found) {
        return found.stream().map(Finding::message).toList();
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(false), body);
    }
}
