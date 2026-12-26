package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How a label written inline at the start of a list item is recognized in English and Polish.
 *
 * <p>Each rejected item opens with a label ahead of its text: an italic or bold phrase ended by a
 * colon or a period, or capitalized words ended by one. Each accepted item opens with a paragraph
 * header alone on its line, an answer word, an abbreviation, a sentence, or a label without text
 * after it on the same line.
 */
class InlineLabelTest {

    private static final InlineLabel RULE = new InlineLabel();

    private static final int OVERLONG = 61;

    private static final String NOTE = "write the note as an AsciiDoc NOTE: block instead";

    private static final String HEADER = "write it as a bold paragraph header";

    private static final String POLISH_NOTE = "zapisz uwagę jako blok AsciiDoc NOTE:";

    private static final String POLISH_HEADER = "jako pogrubiony nagłówek akapitu";

    @TempDir
    private Path root;

    static Stream<Arguments> english() {
        return Stream.of(
            Arguments.of(". Dividend Payments. A fund pays out its income.", "Dividend Payments.", HEADER),
            Arguments.of(". Liquidity. Investors sell their shares on any business day.", "Liquidity.", HEADER),
            Arguments.of(". Resize Status: The status of the operation.", "Resize Status:", HEADER),
            Arguments.of(
                ". Increased Net Asset Value (NAV). The value of each share rises.", "Increased Net Asset Value (NAV).",
                HEADER
            ),
            Arguments.of(". _Data Sharing:_ The act of making data available.", "_Data Sharing:_", HEADER),
            Arguments.of(
                ". _Data Repository Selection_: Use an established repository.", "_Data Repository Selection_:", HEADER
            ),
            Arguments.of(". *Plan Elements:* The plan names six elements.", "*Plan Elements:*", HEADER),
            Arguments.of(
                ".. Allocated Resources: The resources given to the container.", "Allocated Resources:", HEADER
            ),
            Arguments.of("* Tracking: Recording what a visitor does.", "Tracking:", HEADER),
            Arguments.of(". Note: The fee applies to every transfer.", "Note:", NOTE),
            Arguments.of(". _Note:_ The fee applies to every transfer.", "_Note:_", NOTE),
            Arguments.of(
                ". One Two Three Four Five Six: The label has six words.", "One Two Three Four Five Six:", HEADER
            )
        );
    }

    static Stream<String> englishAccepted() {
        return Stream.of(
            ". *Dividend payments*\n+\nA fund pays out its income.",
            ". *Work toward a degree with these benefits:*",
            ". Yes. The fund pays out its income.",
            ". No. The fund keeps its income.",
            ". Dr. Smith reviews the fund every year.",
            ". Fig. 2 shows the yearly income.",
            ". The fund pays out its income. Investors receive it yearly.",
            ". Install the tool and run it.",
            ". One Two Three Four Five Six Seven: The label has seven words.",
            ". Liquidity:",
            ". _containers_ and _pods_ share the network.",
            "Dividend Payments. A fund pays out its income.",
            "----\n. Dividend Payments. A fund pays out its income.\n----",
            ". _" + "a".repeat(OVERLONG) + ":_ The phrase is longer than sixty characters."
        );
    }

    static Stream<Arguments> polish() {
        return Stream.of(
            Arguments.of(". Wypłata Dywidendy. Fundusz wypłaca dochód.", "Wypłata Dywidendy.", POLISH_HEADER),
            Arguments.of(". Płynność. Inwestor sprzedaje udziały w każdy dzień roboczy.", "Płynność.", POLISH_HEADER),
            Arguments.of(". Apteczka: leki przyjmowane na stałe.", "Apteczka:", POLISH_HEADER),
            Arguments.of(
                ". Wartość Aktywów Netto (WAN). Wartość każdego udziału rośnie.", "Wartość Aktywów Netto (WAN).",
                POLISH_HEADER
            ),
            Arguments.of(
                ". _Zmiana rozmiaru:_ Podzasób zmienia limity kontenera.", "_Zmiana rozmiaru:_", POLISH_HEADER
            ),
            Arguments.of(
                ".. _Stanu kontenera_: Stan odzwierciedla poprzednie żądanie.", "_Stanu kontenera_:", POLISH_HEADER
            ),
            Arguments.of(". *Elementy planu:* Plan wymienia sześć elementów.", "*Elementy planu:*", POLISH_HEADER),
            Arguments.of(".. Przydzielone Zasoby: Zasoby nadane kontenerowi.", "Przydzielone Zasoby:", POLISH_HEADER),
            Arguments.of("* Śledzenie: Zapis tego, co robi użytkownik.", "Śledzenie:", POLISH_HEADER),
            Arguments.of(". Uwaga: Opłata dotyczy każdego przelewu.", "Uwaga:", POLISH_NOTE),
            Arguments.of(". _Uwaga:_ Opłata dotyczy każdego przelewu.", "_Uwaga:_", POLISH_NOTE),
            Arguments.of(
                ". Jeden Dwa Trzy Cztery Pięć Sześć: Etykieta ma sześć słów.", "Jeden Dwa Trzy Cztery Pięć Sześć:",
                POLISH_HEADER
            )
        );
    }

    static Stream<String> polishAccepted() {
        return Stream.of(
            ". *Wypłata dywidendy*\n+\nFundusz wypłaca dochód.",
            ". *Zdobądź dyplom dzięki tym świadczeniom:*",
            ". Tak. Fundusz wypłaca dochód.",
            ". Nie. Fundusz zatrzymuje dochód.",
            ". Ust. 1 nie ma zastosowania do funduszu.",
            ". Fundusz wypłaca dochód. Inwestor otrzymuje go co roku.",
            ". Zainstaluj narzędzie i uruchom je.",
            ". Jeden Dwa Trzy Cztery Pięć Sześć Siedem: Etykieta ma siedem słów.",
            ". Płynność:",
            ". _kontenery_ i _pody_ dzielą sieć.",
            "Wypłata Dywidendy. Fundusz wypłaca dochód.",
            "----\n. Wypłata Dywidendy. Fundusz wypłaca dochód.\n----",
            ". _" + "ą".repeat(OVERLONG) + ":_ Fraza jest dłuższa niż sześćdziesiąt znaków."
        );
    }

    @ParameterizedTest
    @MethodSource("english")
    void reportsAnEnglishInlineLabel(String body, String label, String repair) {
        assertReported(RULE.findings(this.parsed(body)), label, repair, body);
    }

    @ParameterizedTest
    @MethodSource("englishAccepted")
    void acceptsWhatAnEnglishItemMayOpenWith(String body) {
        assertEquals(List.of(), RULE.findings(this.parsed(body)), body);
    }

    @ParameterizedTest
    @MethodSource("polish")
    void reportsAPolishInlineLabel(String body, String label, String repair) {
        assertReported(new LanguageText(this.root, Language.POLISH).checked(RULE, body), label, repair, body);
    }

    @ParameterizedTest
    @MethodSource("polishAccepted")
    void acceptsWhatAPolishItemMayOpenWith(String body) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(RULE, body), body);
    }

    private static void assertReported(List<Finding> findings, String label, String repair, String body) {
        assertEquals(1, findings.size(), body);
        Finding finding = findings.getFirst();
        assertEquals(
            List.of(true, true, label.length()),
            List.of(
                finding.message().contains("'" + label + "'"), finding.message().contains(repair),
                finding.span().endColumn() - finding.span().startColumn() + 1
            ),
            body
        );
    }

    @SneakyThrows
    private ParsedDocument parsed(String body) {
        Path input = this.root.resolve("document.adoc");
        Files.writeString(input, "= Labels\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
