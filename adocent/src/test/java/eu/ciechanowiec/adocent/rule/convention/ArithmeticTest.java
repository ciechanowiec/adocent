package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A calculation a document writes out in full holds its stated result to the places the result is
 * written to, in the number notation of the document's language, and nothing else is read as one.
 */
class ArithmeticTest {

    private static final char TIMES = 0x00D7;

    private static final char MINUS = 0x2212;

    private static final char DOT = 0x00B7;

    private static final char DIVIDED = 0x00F7;

    private static final char NO_BREAK = 0x00A0;

    private static final char APPROXIMATELY = 0x2248;

    private static final char PER_MILLE = 0x2030;

    private static final Pattern BAR = Pattern.compile("\\|");

    private static final int LINE = 5;

    private static final int FIRST_COLUMN = 9;

    private static final int LAST_COLUMN = 19;

    private static final String STATES = "'%s' states %s, but the written calculation gives %s";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The two deliveries hold 20 boxes: 12 + 8 = 20.",
            "The average rainfall is 4 mm: (3 + 4 + 5) / 3 = 4.",
            "The average of two readings is 3.5 mm: (3 + 4) / 2 = 3.5.",
            "The stock grew to 2,000 units: 1,250 + 750 = 2,000.",
            "Each share is 3.33 liters: 10 / 3 = 3.33.",
            "Two thirds round to 0.67 or 0.66: 2 / 3 = 0.67 and 2 / 3 = 0.66.",
            "Half of seven rounds to 4: 7 / 2 = 4.",
            "The unpaid share is 15%: 18 / 120 = 15%.",
            "The shelf holds 12 crates: 3 x 4 = 12.",
            "The difference is negative: 240 - 300 = -60.",
            "The average is 4: (3 + 4 + 5) / 3 = 12 / 3 = 4.",
            "The quantity 4 = 12 / 3 is stated first.",
            "The parts sum to three quarters: 1/2 + 1/4 = 3/4.",
            "The ratio reduces: 6 : 2 = 3 : 1.",
            "The rest is 85%: 100% - 15% = 85%.",
            "The overlap is 10%: 20% * 50% = 10%.",
            "A third is 33.3%: 1 / 3 = 33.3%.",
            "The sum 12 + 8 = 20 - the whole delivery - arrived.",
            "The unspaced sum 12+8=20 holds.",
            "The total x = 3 + 4 = 7 holds.",
            "*12 + 8 = 20* is bold.",
            "The cell holds 20.\n\n|===\n|12 + 8 = 20\n|===",
            "The rainfall is 4 mm: (3 + 4 + 5) / 3.",
            "The balance rose by 12 and doubled to 21.",
            "The ticket reads `12 + 8 = 21`.",
            "----\ntotal = 12 + 8 = 21\n----",
            "The formula stem:[12 + 8 = 21] is displayed.",
            "The comma form 2,5 + 1 = 4,5 is not English notation.",
            "The spaced form 1 250 + 750 = 2 100 is not English notation.",
            "The sum 50 + 10% = 60 has no single meaning.",
            "The quotient 10 / 0 = 5 has no value.",
            "The sum 12 + 8 = 21 - 5 of them broke.",
            "The sum 12 + 8 == 21 is code.",
            "The sum 12 + 8 = 21,5 is not English notation.",
            "The code 007 + 1 = 9 is an identifier.",
            "The sum 12 + 8 = 21st is a rank.",
            "The order ORD-12 + 8 = 21 is an identifier.",
            "The version v1.2 + 3 = 5 is a name.",
            "The version 1.2.3 + 1 = 3 is a name.",
            "The time 12:30 + 15 = 50 is a clock reading.",
            "The power 10^3^ + 5 = 1006 is a superscript.",
            "The lengths 3 mm + 4 mm = 8 mm carry units.",
            "The date 2026-09-25 = 12 is a date.",
            "// 12 + 8 = 21",
            "The run 5 12 + 8 = 21 continues a number.",
            "The label: 12 + 8 = 20.",
            " 12 + 8 = 21",
            "[quote]\n____\n12 + 8 = 21\n____",
            "The total is 12 +\n8 + 4 = 24 when wrapped.",
            "The total is 12 + 8 = 16\n+ 4 = 20 when wrapped.",
            "The total is 12 + 8 = 16 +\n4 = 20 when wrapped.",
            "Result : 12 + 8 = 21 is unread.",
            "The value (= 12 + 8 = 21) is unread.",
            "The size x 12 + 8 = 21 is unread.",
            "The count 12 + 8 = 20-odd holds.",
            "The sum 12 + 8 = 20 & 5 more holds.",
            "The sum 12 + 8 =",
            "The sum 12 + 8 = -",
            "The group (3 + 4",
            "The group (3 + 4)a + 1 = 8 is unread.",
            "The chain 12 / 3 = 4 = 4.0 holds.",
            "The halves 0.5 + 0.5 = 2 / 2 hold.",
            "The rate moved by 45% - 40% = 5 percentage points.",
            "The rate moved by 45% - 40% = 5 pp.",
            "The unpaid share is 18 / 120 = 15 percent.",
            "The audience is 3 x 500,000 = 1.5 million.",
            "The stock is 12 x 1,000 = 12 thousand.",
            "The sensor has 1920 x 1080 = 2.07 megapixels.",
            "The two sessions last 2 x 45 = 1.5 h.",
            "The sum 12 + 8 = 21 *boxes* holds.",
            "[bibliography]\n* [[[report]]] Survey report, 12 + 8 = 21.\n* [[[memo]]] Budget memo,\n1 + 1 = 3.",
            "The audience is 3 x 500,000 = 1.5\nmillion users in total.",
            "The rate moved by 45% - 40% = 5\npercentage points.",
            "The two sessions last 2 x 45 = 1.5\nh in total.",
            "The audience is 3 x 500,000 = 1.5\n*million* users.",
            "* The audience is 3 x 500,000 = 1.5\nmillion users in total.",
            "* The rate moved by 45% - 40% = 5\npercentage points.",
            "|===\n|The audience is 3 x 500,000 = 1.5\nmillion users in total.\n|===",
            "|===\n|The two sessions last 2 x 45 = 1.5\nh in total.\n|===",
            "The unpaid share is 18 / 120 = 15\n% of all.",
            "* The unpaid share is 18 / 120 = 15\n% of all.",
            "|===\n|The unpaid share is 18 / 120 = 15\n% of all.\n|==="
        }
    )
    void acceptsCorrectCalculationsAndReadsNothingElse(String body, @TempDir Path workspace) {
        assertEquals(List.of(), messages(workspace, Language.ENGLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The two deliveries hold 20 boxes: 12 + 8 = 21.|12 + 8 = 21|21|20",
            "The average rainfall is 4 mm: (3 + 4 + 5) / 3 = 5.|(3 + 4 + 5) / 3 = 5|5|4",
            "The stock grew to 2,100 units: 1,250 + 750 = 2,100.|1,250 + 750 = 2,100|2,100|2000",
            "Two thirds are 0.76: 2 / 3 = 0.76.|2 / 3 = 0.76|0.76|about 0.666667",
            "The quotient is 2.4: 10 / 4 = 2.4.|10 / 4 = 2.4|2.4|2.5",
            "Half of seven is 5: 7 / 2 = 5.|7 / 2 = 5|5|3.5",
            "The unpaid share is 20%: 18 / 120 = 20%.|18 / 120 = 20%|20%|0.15",
            "The shelf holds 13 crates: 3 x 4 = 13.|3 x 4 = 13|13|12",
            "The difference is 60: 240 - 300 = 60.|240 - 300 = 60|60|-60",
            "The chain 12 / 3 = 4 = 2 + 3 fails late.|12 / 3 = 4 = 2 + 3|4|5",
            "The rest is 80%: 100% - 15% = 80%.|100% - 15% = 80%|80%|0.85",
            "The total = 12 + 8 = 21.|12 + 8 = 21|21|20",
            "The product binds first: 2 + 3 * 4 = 20.|2 + 3 * 4 = 20|20|14",
            "The bold sum *12 + 8 = 21*.|12 + 8 = 21|21|20",
            "The half is wrong: 1/2 = 0.4.|1/2 = 0.4|0.4|0.5",
            "The part is wrong: 20% * 50 = 12.|20% * 50 = 12|12|10",
            "The label: 12 + 8 = 21.|12 + 8 = 21|21|20",
            "The box: 12 + 8 = 21.|12 + 8 = 21|21|20",
            "{empty}12 + 8 = 21, which is wrong.|12 + 8 = 21|21|20",
            "*12 + 8 = 21*|12 + 8 = 21|21|20",
            "* 12 + 8 = 21\n* 3 + 4 = 7|12 + 8 = 21|21|20",
            "The sum 12 + 8 = 21\n(see the table).|12 + 8 = 21|21|20",
            "The group (3 + 4 = 8, unclosed.|3 + 4 = 8|8|7",
            "The sum 12 + 8 = 21\n\nThe next paragraph follows.|12 + 8 = 21|21|20",
            "* The sum 12 + 8 = 21\n* million more items.|12 + 8 = 21|21|20"
        }
    )
    void reportsAStatedResultTheOperandsDoNotGive(String row, @TempDir Path workspace) {
        List<String> parts = BAR.splitAsStream(row).toList();
        assertEquals(stated(parts), messages(workspace, Language.ENGLISH, parts.getFirst()));
    }

    @Test
    void readsTheOtherOperatorSymbols(@TempDir Path workspace) {
        String body = "The results: (18 / 120) %c 100 = 20%%, %c5 + 3 = 2, 12 %c 4 = 4, 3 %c 4 = 11, 9 %c 4 = 6."
            .formatted(TIMES, MINUS, DIVIDED, DOT, MINUS);
        assertEquals(
            List.of(
                STATES.formatted("(18 / 120) %c 100 = 20%%".formatted(TIMES), "20%", "15"),
                STATES.formatted(MINUS + "5 + 3 = 2", "2", "-2"),
                STATES.formatted("12 %c 4 = 4".formatted(DIVIDED), "4", "3"),
                STATES.formatted("3 %c 4 = 11".formatted(DOT), "11", "12"),
                STATES.formatted("9 %c 4 = 6".formatted(MINUS), "6", "5")
            ),
            messages(workspace, Language.ENGLISH, body)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"The sum 12 + 8 = 21%c is attached.", "The sum 12 + 8 = 21 %c is a per-mille value."})
    void leavesAPerMilleResultUnread(String body, @TempDir Path workspace) {
        assertEquals(List.of(), messages(workspace, Language.ENGLISH, body.formatted(PER_MILLE)));
    }

    @Test
    void readsAResultWhoseNextTableCellOpensWithAWord(@TempDir Path workspace) {
        assertEquals(
            List.of(STATES.formatted("12 + 8 = 21", "21", "20")),
            messages(workspace, Language.ENGLISH, "|===\n|The sum 12 + 8 = 21\n|million\n|===")
        );
    }

    @Test
    void leavesAnApproximateEqualityUnread(@TempDir Path workspace) {
        assertEquals(
            List.of(), messages(
                workspace, Language.ENGLISH, "The sum 12 + 8 %c 21 is approximate.".formatted(APPROXIMATELY)
            )
        );
    }

    @Test
    void comparesTwoIntegralCalculationsExactly(@TempDir Path workspace) {
        assertEquals(
            List.of("'(3 + 4 + 5) / 3 = 13 / 3' equates calculations that give 4 and about 4.333333"),
            messages(workspace, Language.ENGLISH, "The average is 4: (3 + 4 + 5) / 3 = 13 / 3.")
        );
        assertEquals(
            List.of(), messages(workspace, Language.ENGLISH, "The rounded sum 1 / 3 + 1 / 3 = 0.33 + 0.33 holds.")
        );
    }

    @Test
    void readsNoBreakSpaceGrouping(@TempDir Path workspace) {
        String body = "The stock: 1%c250 + 750 = 2%c100.".formatted(NO_BREAK, NO_BREAK);
        assertEquals(
            List.of(
                STATES.formatted(
                    "1%c250 + 750 = 2%c100".formatted(NO_BREAK, NO_BREAK), "2%c100".formatted(NO_BREAK), "2000"
                )
            ),
            messages(workspace, Language.ENGLISH, body)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Średnia z dwóch pomiarów wynosi 3,5 mm: (3 + 4) / 2 = 3,5.",
            "Magazyn ma 2 000 sztuk: 1 250 + 750 = 2 000.",
            "Półka mieści 12 skrzynek: 12 : 4 = 3.",
            "Udział wynosi 3,33: 10 / 3 = 3,33.",
            "Zapis z kropką 3.5 + 1 = 5.5 nie jest zapisem polskim.",
            "Zapis 1.000 + 1 = 3 nie jest zapisem polskim.",
            "Kod `12 + 8 = 21` pozostaje bez zmian.",
            "Stopa wzrosła o 45% - 40% = 5 p.p.",
            "Udział wynosi 18 / 120 = 15 proc.",
            "Widownia liczy 3 x 500 000 = 1,5 mln.",
            "Matryca ma 1920 x 1080 = 2,07 Mpix.",
            "Tabela 3 150 + 50 = 200.",
            "Wynik 150 + 50 = 200 100.",
            "Widownia liczy 3 x 500 000 = 1,5\nmln osób.",
            "* Widownia liczy 3 x 500 000 = 1,5\nmln osób.",
            "|===\n|Widownia liczy 3 x 500 000 = 1,5\nmln osób.\n|===",
            "Udział wynosi 18 / 120 = 15\n% wszystkich.",
            "* Udział wynosi 18 / 120 = 15\n% wszystkich.",
            "|===\n|Udział wynosi 18 / 120 = 15\n% wszystkich.\n|==="
        }
    )
    void acceptsPolishNotation(String body, @TempDir Path workspace) {
        assertEquals(List.of(), messages(workspace, Language.POLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Średnia wynosi 4,5 mm: (3 + 4) / 2 = 4,5.|(3 + 4) / 2 = 4,5|4,5|3,5",
            "Magazyn ma 2 100 sztuk: 1 250 + 750 = 2 100.|1 250 + 750 = 2 100|2 100|2000",
            "Dwie trzecie to 0,76: 2 / 3 = 0,76.|2 / 3 = 0,76|0,76|około 0,666667",
            "Tabela 3 150 + 50 = 300.|3 150 + 50 = 300|300|3200"
        }
    )
    void reportsWrongPolishResults(String row, @TempDir Path workspace) {
        List<String> parts = BAR.splitAsStream(row).toList();
        assertEquals(
            List.of(
                "'%s' podaje %s, ale zapisane obliczenie daje %s".formatted(parts.get(1), parts.get(2), parts.get(3))
            ),
            messages(workspace, Language.POLISH, parts.getFirst())
        );
    }

    @Test
    void reportsTheWholeCalculationWhereItIsWritten(@TempDir Path workspace) {
        List<Finding> findings = findings(workspace, Language.ENGLISH, "Intro.\n\nThe sum 12 + 8 = 21, wrong.");
        assertEquals(
            List.of(new SourceSpan(Path.of("notes.adoc"), LINE, FIRST_COLUMN, LINE, LAST_COLUMN)),
            findings.stream().map(Finding::span).toList()
        );
    }

    /*
     * A row writes the document body, the calculation as written, the stated result and the value
     * the calculation gives, separated by vertical bars.
     */
    private static List<String> stated(List<String> parts) {
        return List.of(STATES.formatted(parts.get(1), parts.get(2), parts.get(3)));
    }

    private static List<String> messages(Path workspace, Language language, String body) {
        return findings(workspace, language, body).stream().map(Finding::message).toList();
    }

    @SneakyThrows
    private static List<Finding> findings(Path workspace, Language language, String body) {
        Path input = workspace.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), language).parsed();
        return new Arithmetic().findings(document);
    }
}
