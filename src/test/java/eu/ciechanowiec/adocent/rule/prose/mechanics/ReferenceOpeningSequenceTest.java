package eu.ciechanowiec.adocent.rule.prose.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the reference opening check reads a word standing in for an earlier event or place.
 *
 * <p>Each language carries the same scenarios. Such a word is
 * reported on its own and before a comma, after a lead-in, at the start of the document, directly
 * under a heading, in a paragraph ending with a colon, as an admonition, inside an example block, opening
 * a numbered step, an unordered list item and a paragraph attached by a list continuation.
 * Later and później are reported before a word pointing back at a day. Such a word is accepted inside
 * the paragraph, in lowercase as a genuine-list item, followed by what it is compared with, before a
 * period of time that is the present one, as a correlative or contrastive phrase, as the start of a
 * longer word or an adjective, and as the adversative meanwhile or tymczasem and the deictic now or
 * teraz. The shorthands the foregoing, the above-named, ww., w/w and rzeczony are reported. The
 * existential there, also before a negative contraction, and the variant afterward are the native cases of English, and
 * wówczas, stamtąd,
 * a relative clause after wtedy and the correlatives wtedy, gdy, wówczas, gdy and tam, gdzie are the
 * native cases of Polish.
 */
class ReferenceOpeningSequenceTest {

    private static final String THEN = "Then";

    private static final String LATER = "Later";

    private static final String POTEM = "Potem";

    private static final String POZNIEJ = "Później";

    private static final int RIGHT_SINGLE_QUOTATION_MARK = 0x2019;

    @TempDir
    private Path root;

    @ParameterizedTest
    @MethodSource("englishSequences")
    void reportsTheEnglishWord(String body, int line, int column, String words) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body);
        assertEquals(1, found.size(), body);
        assertPlace(found.getFirst(), line, column, words);
    }

    @ParameterizedTest
    @MethodSource("polishSequences")
    void reportsThePolishWord(String body, int line, int column, String words) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(new ReferenceOpening(), body);
        assertEquals(1, found.size(), body);
        assertPlace(found.getFirst(), line, column, words);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The landlord inspects the flat. Then the tenant returns the keys.",
            "The fee covers:\n\n. the hall,\n. then the kitchen.",
            "The landlord inspects the flat.\n\nWhen the inspection ends, the tenant returns the keys.",
            "The landlord inspects the flat.\n\nThere is a fee for cleaning.",
            "The landlord inspects the flat.\n\nThere are two keys to return.",
            "The landlord inspects the flat.\n\nThere's a fee for cleaning.",
            "The landlord inspects the flat.\n\nIf there is damage, the tenant pays for the repair.",
            "The landlord inspects the flat.\n\nThere hasn't been a fee for cleaning.",
            "The landlord inspects the flat.\n\nThere couldn't be a fee for cleaning.",
            "The landlord inspects the flat.\n\nThere cannot be a fee for cleaning.",
            "The app shows the rent.\n\nLater versions add a calendar.",
            "The fee is EUR 10.\n\nLater this year, the fee rises to EUR 12.",
            "The fee is EUR 10.\n\nLater than May, the fee doubles.",
            "The tenant may stay until May.\n\nThen again, the tenant may leave early.",
            "The tenant pays a deposit.\n\nMeanwhile the hall stands empty.\n\nNow the tenant pays the rent.",
            "The fee rises.\n\nTherefore the tenant moves.\n\nTherapy costs extra.\n\nLateral walls are thin."
        }
    )
    void leavesEnglishSequenceParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body), body
        );
    }

    /*
     * A typographic apostrophe, written by its code point because the sources carry no escaped or
     * typographic characters.
     */
    @Test
    void leavesTheExistentialThereBeforeATypographicApostropheAlone() {
        String body = "The landlord inspects the flat.\n\nThere isn" + Character.toString(RIGHT_SINGLE_QUOTATION_MARK)
            + "t a fee for cleaning.";
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body), body
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wynajmujący ogląda mieszkanie. Potem najemca zwraca klucze.",
            "Opłata obejmuje:\n\n. salę,\n. potem kuchnię.",
            "Wynajmujący ogląda mieszkanie.\n\nPo oględzinach najemca zwraca klucze.",
            "Wynajmujący ogląda mieszkanie.\n\nWtedy, gdy najemca wyjeżdża, wynajmujący zabiera klucze.",
            "Wynajmujący ogląda mieszkanie.\n\nWówczas, gdy brakuje kluczy, najemca płaci karę.",
            "Wynajmujący ogląda mieszkanie.\n\nTam, gdzie stoi szafa, jest gniazdko.",
            "Wynajmujący ogląda mieszkanie.\n\nGdy brakuje kluczy, najemca płaci karę.",
            "Aplikacja pokazuje czynsz.\n\nPóźniejsze wersje dodają kalendarz.",
            "Opłata wynosi 10 zł.\n\nPóźniej w tym roku opłata wzrośnie do 12 zł.",
            "Opłata wynosi 10 zł.\n\nPóźniej niż w maju opłata się podwaja.",
            "Najemca może zostać do maja.\n\nZ drugiej strony najemca może wyjechać wcześniej.",
            "Najemca wpłaca kaucję.\n\nTymczasem sala stoi pusta.\n\nTeraz najemca płaci czynsz.",
            "Opłata rośnie.\n\nNastępny najemca płaci więcej.\n\nTamburyn gra.\n\nPotemkinowska fasada kryje ruinę."
        }
    )
    void leavesPolishSequenceParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new ReferenceOpening(), body), body
        );
    }

    private static Stream<Arguments> englishSequences() {
        String before = "The landlord inspects the flat.\n\n";
        return Stream.of(
            Arguments.of(before + "Then the tenant returns the keys.", 5, 1, THEN),
            Arguments.of(before + "Afterwards, the tenant returns the keys.", 5, 1, "Afterwards"),
            Arguments.of(before + "Afterward the tenant returns the keys.", 5, 1, "Afterward"),
            Arguments.of(before + "Subsequently, the tenant returns the keys.", 5, 1, "Subsequently"),
            Arguments.of(before + "Thereafter, the tenant returns the keys.", 5, 1, "Thereafter"),
            Arguments.of(before + "Later, the tenant returns the keys.", 5, 1, LATER),
            Arguments.of(before + "Later the tenant returns the keys.", 5, 1, LATER),
            Arguments.of(before + "Later that day, the tenant returns the keys.", 5, 1, LATER),
            Arguments.of("The tenant parks in the courtyard.\n\nThere the tenant also keeps a bike.", 5, 1, "There"),
            Arguments.of("The tenant parks in the courtyard.\n\nThere, the tenant also keeps a bike.", 5, 1, "There"),
            Arguments.of("The tenant parks in the courtyard.\n\nThere bikes stand in a rack.", 5, 1, "There"),
            Arguments.of(
                "To renew the lease, complete two steps.\n\n. Sign the form.\n. Then send the form to the landlord.",
                6, 3, THEN
            ),
            Arguments.of("* The landlord inspects the flat.\n* Then the tenant returns the keys.", 4, 3, THEN),
            Arguments.of(
                ". The landlord inspects the flat.\n+\nThen the tenant returns the keys.\n. The landlord signs.", 5, 1,
                THEN
            ),
            Arguments.of(before + "Until then, the tenant keeps the keys.", 5, 1, "Until then"),
            Arguments.of(before + "Since then, the rent has stayed the same.", 5, 1, "Since then"),
            Arguments.of("The tenant drives to the office.\n\nFrom there, the tenant walks home.", 5, 1, "From there"),
            Arguments.of("Then the tenant returns the keys.", 3, 1, THEN),
            Arguments.of(before + "== Keys\n\nThen the tenant returns the keys.", 7, 1, THEN),
            Arguments.of(before + "Then the tenant signs the following:\n\n* the receipt", 5, 1, THEN),
            Arguments.of(before + "NOTE: Then the tenant returns the keys.", 5, 7, THEN),
            Arguments.of(before + "====\nThen the tenant returns the keys.\n====", 6, 1, THEN),
            Arguments.of("The lease names a penalty.\n\nThe foregoing applies to every tenant.", 5, 1, "The foregoing"),
            Arguments.of(
                "The lease names a landlord.\n\nThe above-named landlord signs the receipt.", 5, 1, "The above-named"
            )
        );
    }

    private static Stream<Arguments> polishSequences() {
        String before = "Wynajmujący ogląda mieszkanie.\n\n";
        return Stream.of(
            Arguments.of(before + "Potem najemca zwraca klucze.", 5, 1, POTEM),
            Arguments.of(before + "Następnie najemca zwraca klucze.", 5, 1, "Następnie"),
            Arguments.of(before + "Wtedy najemca zwraca klucze.", 5, 1, "Wtedy"),
            Arguments.of(before + "Wówczas najemca zwraca klucze.", 5, 1, "Wówczas"),
            Arguments.of(before + "Wtedy najemca, który wyjeżdża, zwraca klucze.", 5, 1, "Wtedy"),
            Arguments.of(before + "Później najemca zwraca klucze.", 5, 1, POZNIEJ),
            Arguments.of(before + "Później, po południu, najemca zwraca klucze.", 5, 1, POZNIEJ),
            Arguments.of(before + "Później tego dnia najemca zwraca klucze.", 5, 1, POZNIEJ),
            Arguments.of("Najemca parkuje na podwórzu.\n\nTam najemca trzyma też rower.", 5, 1, "Tam"),
            Arguments.of("Najemca parkuje na podwórzu.\n\nStamtąd najemca idzie do biura.", 5, 1, "Stamtąd"),
            Arguments.of("Najemca parkuje na podwórzu.\n\nTam rowery stoją w stojaku.", 5, 1, "Tam"),
            Arguments.of(
                "Aby przedłużyć umowę, wykonaj dwa kroki.\n\n. Podpisz formularz.\n. Następnie wyślij formularz.",
                6, 3, "Następnie"
            ),
            Arguments.of("* Wynajmujący ogląda mieszkanie.\n* Potem najemca zwraca klucze.", 4, 3, POTEM),
            Arguments.of(
                ". Wynajmujący ogląda mieszkanie.\n+\nPotem najemca zwraca klucze.\n. Wynajmujący podpisuje.", 5, 1,
                POTEM
            ),
            Arguments.of(before + "Jeśli potem brakuje kluczy, najemca płaci karę.", 5, 1, "Jeśli potem"),
            Arguments.of(before + "Gdy wtedy brakuje kluczy, najemca płaci karę.", 5, 1, "Gdy wtedy"),
            Arguments.of("Najemca jedzie do biura.\n\nGdy tam dotrze, najemca dzwoni do domu.", 5, 1, "Gdy tam"),
            Arguments.of("Potem najemca zwraca klucze.", 3, 1, POTEM),
            Arguments.of(before + "== Klucze\n\nPotem najemca zwraca klucze.", 7, 1, POTEM),
            Arguments.of(before + "Potem najemca podpisuje następujące dokumenty:\n\n* pokwitowanie", 5, 1, POTEM),
            Arguments.of(before + "NOTE: Potem najemca zwraca klucze.", 5, 7, POTEM),
            Arguments.of(before + "====\nPotem najemca zwraca klucze.\n====", 6, 1, POTEM),
            Arguments.of("Umowa przewiduje karę.\n\nWw. kara dotyczy każdego najemcy.", 5, 1, "Ww."),
            Arguments.of("Umowa przewiduje karę.\n\nW/w kara dotyczy każdego najemcy.", 5, 1, "W/w"),
            Arguments.of("Umowa przewiduje karę.\n\nRzeczona kara dotyczy każdego najemcy.", 5, 1, "Rzeczona")
        );
    }

    private static void assertPlace(Finding finding, int line, int column, String words) {
        assertEquals(line, finding.span().startLine(), words);
        assertEquals(column, finding.span().startColumn(), words);
        assertEquals(column + words.length() - 1, finding.span().endColumn(), words);
    }
}
