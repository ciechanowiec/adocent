package eu.ciechanowiec.adocent.rule.prose.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the semicolon check reads a semicolon that ends a list item.
 *
 * <p>Each language carries the same scenarios. A list after a heading, which the fragment-list rule
 * does not read as a fragment list, gets the list-item repair for a nonfinal item, for an item that
 * ends with the joining word of the language and for the second line of a two-line item, and the
 * period repair for the final item. The last item of a nested list gets the comma repair while a
 * fragment list around it continues, and the period repair otherwise. A list after
 * a colon, which the fragment-list rule reports, gets no semicolon finding. A semicolon between two
 * statements in an item, a semicolon followed by other words, a semicolon ending the first line of a
 * two-line item and a semicolon ending a paragraph line keep the sentence repair. The joining word of
 * the other language does not end an item.
 */
class SemicolonsTest {

    private static final String SENTENCE = "Semicolon in authored prose; use separate sentences or a joining word";

    private static final String ITEM = "Semicolon at the end of a list item; end the list item with a comma";

    private static final String LAST = "Semicolon at the end of a list item; end the final list item with a period";

    private static final String POLISH_SENTENCE = "Średnik w tekście autora; napisz osobne zdania albo użyj spójnika";

    private static final String POLISH_ITEM = "Średnik na końcu pozycji listy; zakończ pozycję listy przecinkiem";

    private static final String POLISH_LAST = "Średnik na końcu pozycji listy; zakończ ostatnią pozycję listy kropką";

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "== Booking\\n\\n* call the office on weekdays;\\n* write to the clinic.|3|" + ITEM,
            "== Booking\\n\\n* call the office on weekdays; or\\n* write to the clinic.|3|" + ITEM,
            "== Booking\\n\\n* call the office on weekdays; and\\n* write to the clinic.|3|" + ITEM,
            "== Booking\\n\\n. call the office on weekdays\\n. write to the clinic;|4|" + LAST,
            "== Booking\\n\\n* call the office\\non weekdays;\\n* write to the clinic.|4|" + ITEM,
            "== Booking\\n\\n* call the office\\n* the office answers; the clinic waits.|4|" + SENTENCE,
            "== Booking\\n\\n* call the office; or write\\n* to the clinic.|3|" + SENTENCE,
            "== Booking\\n\\n* call the office;\\nthen write to the clinic.\\n* visit the desk.|3|" + SENTENCE,
            "The office answers;\\nthe clinic waits.|1|" + SENTENCE,
            "== Booking\\n\\n* call the office on weekdays; lub\\n* write to the clinic.|3|" + SENTENCE,
            "Fees cover:\\n\\n. materials such as\\n.. paper\\n.. pens that we lend;\\n. lunch.|5|" + ITEM,
            "Fees cover:\\n\\n. lunch,\\n. materials such as\\n.. paper\\n.. pens that we lend;|6|" + LAST,
            "== Booking\\n\\n. We answer.\\n.. call the office\\n.. write to the clinic;\\n. We wait.|5|" + LAST
        }
    )
    void readsTheEnglishSemicolon(String body, int line, String message) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(semicolons(), unescaped(body));
        assertEquals(1, found.size(), body);
        assertEquals(line + 2, found.getFirst().span().startLine(), body);
        assertEquals(message, found.getFirst().message(), body);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "== Zapisy\\n\\n* zadzwoń do biura w dni robocze;\\n* napisz do poradni.|3|" + POLISH_ITEM,
            "== Zapisy\\n\\n* zadzwoń do biura w dni robocze; lub\\n* napisz do poradni.|3|" + POLISH_ITEM,
            "== Zapisy\\n\\n* zadzwoń do biura w dni robocze; oraz\\n* napisz do poradni.|3|" + POLISH_ITEM,
            "== Zapisy\\n\\n. zadzwoń do biura w dni robocze\\n. napisz do poradni;|4|" + POLISH_LAST,
            "== Zapisy\\n\\n* zadzwoń do biura\\nw dni robocze;\\n* napisz do poradni.|4|" + POLISH_ITEM,
            "== Zapisy\\n\\n* zadzwoń do biura\\n* biuro odbiera; poradnia czeka.|4|" + POLISH_SENTENCE,
            "== Zapisy\\n\\n* zadzwoń do biura; lub napisz\\n* do poradni.|3|" + POLISH_SENTENCE,
            "== Zapisy\\n\\n* zadzwoń do biura;\\npotem napisz do poradni.\\n* odwiedź recepcję.|3|" + POLISH_SENTENCE,
            "Biuro odbiera;\\nporadnia czeka.|1|" + POLISH_SENTENCE,
            "== Zapisy\\n\\n* zadzwoń do biura w dni robocze; or\\n* napisz do poradni.|3|" + POLISH_SENTENCE,
            "Cena obejmuje:\\n\\n. rzeczy takie jak\\n.. papier\\n.. pióra, które dajemy;\\n. obiad.|5|" + POLISH_ITEM,
            "Cena obejmuje:\\n\\n. obiad,\\n. rzeczy takie jak\\n.. papier\\n.. pióra, które dajemy;|6|" + POLISH_LAST,
            "== Zapisy\\n\\n. Czekamy.\\n.. zadzwoń do biura\\n.. napisz do poradni;\\n. Dziękujemy.|5|" + POLISH_LAST
        }
    )
    void readsThePolishSemicolon(String body, int line, String message) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(semicolons(), unescaped(body));
        assertEquals(1, found.size(), body);
        assertEquals(line + 2, found.getFirst().span().startLine(), body);
        assertEquals(message, found.getFirst().message(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "You must replace the card if:\\n\\n* the card is expired;\\n* the card was lost.",
            "You must replace the card if:\\n\\n* the card is expired; or\\n* the card was lost.",
            "The kit holds:\\n\\n. Seeds;\\n. tools; and\\n. irrigation equipment."
        }
    )
    void leavesAReportedEnglishItemToTheListRule(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(semicolons(), unescaped(body)), body
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kartę trzeba wymienić, gdy:\\n\\n* karta straciła ważność;\\n* karta zaginęła.",
            "Kartę trzeba wymienić, gdy:\\n\\n* karta straciła ważność; lub\\n* karta zaginęła.",
            "Zestaw zawiera:\\n\\n. Nasiona;\\n. narzędzia; oraz\\n. sprzęt do nawadniania."
        }
    )
    void leavesAReportedPolishItemToTheListRule(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(semicolons(), unescaped(body)), body
        );
    }

    private static Semicolons semicolons() {
        return new Semicolons(new Vocabulary(Set.of()));
    }

    private static String unescaped(String body) {
        return body.replace("\\n", "\n");
    }
}
