package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Independent English and Polish controls for the bounded introduction policy.
 */
class NumberedProseIntroductionTest {

    private static final NumberedProseIntroduction RULE = new NumberedProseIntroduction(new Vocabulary(Set.of()));

    private static final String ENGLISH = "\n\n. The service validates requests.\n. The client encrypts responses.";

    private static final String POLISH = "\n\n. Serwer sprawdza żądania.\n. Klient zapisuje odpowiedzi.";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The following constraints apply.", "The following condition applies.",
            "The following two rules apply.", "The following 2 cases apply.",
            "The following phases govern delivery.", "The following steps govern delivery.",
            "The following example explains delivery.", "The following configurations govern delivery.",
            "The following procedure applies.", "The following requirements apply.",
            "The following paragraphs explain delivery.", "The following items require validation.",
            "The following commit hooks validate requests.", "The following commit hook validates requests.",
            "THE FOLLOWING REQUIREMENTS APPLY.", "The following\nrequirements apply.",
            "**The following requirements** apply.", "The _following_ requirements apply.",
            "The following *requirements* apply.", "The following __requirements__ apply.",
            "The office accepts the following requirements.",
            "The supplier's policy contains the following requirements.",
            "The service validates requests. The following requirements apply.",
            "The following requirements apply.footnote:[A note. Another note.]"
        }
    )
    void reportsEnglishFramesAtTheIntroduction(String introduction, @TempDir Path root) {
        List<Finding> found = RULE.findings(parsed(root, introduction + ENGLISH, Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(5, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
        assertTrue(found.getFirst().replacement().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Obowiązują następujące ograniczenia.", "Następująca zasada obowiązuje.",
            "Opis dotyczy następującego warunku.", "System podlega następującym ograniczeniom.",
            "System działa zgodnie z następującymi zasadami.", "W następujących przypadkach system odmawia dostępu.",
            "Rozważamy następujący przypadek.", "System stosuje następującą zasadę.",
            "Opis dotyczy następującej procedury.", "Przyglądamy się następującemu wymaganiu.",
            "Obowiązują następujące dwa wymagania.", "Obowiązują następujące 2 wymagania.",
            "Rozważamy następujące dwie fazy.", "Opis obejmuje następujące etapy.",
            "Opis obejmuje następujące kroki.", "Opis obejmuje następujące przykłady.",
            "Opis obejmuje następujące konfiguracje.", "Opis obejmuje następujące reguły.",
            "Opis obejmuje następujące akapity.", "Opis obejmuje następujące punkty.",
            "Opis obejmuje następujące elementy.", "NASTĘPUJĄCE WYMAGANIA OBOWIĄZUJĄ.",
            "Obowiązują następujące dodatkowe wymagania.",
            "Obowiązują następujące\nwymagania.", "Obowiązują _następujące wymagania_.",
            "Obowiązują następujące **wymagania**.",
            "Serwer sprawdza żądania. Obowiązują następujące wymagania."
        }
    )
    void reportsPolishInflectionsAndWordOrders(String introduction, @TempDir Path root) {
        List<Finding> found = RULE.findings(parsed(root, introduction + POLISH, Language.POLISH));
        assertEquals(1, found.size());
        assertEquals(5, found.getFirst().span().startLine());
        assertTrue(found.getFirst().message().contains("wspólnego tematu"));
    }

    @Test
    void reportsThePolishGuidelineExample(@TempDir Path root) {
        String body = """
            [.bad-example]
            ====
            // adocent-disable-next-line Structure.NumberedProseIntroduction
            Obowiązują następujące dwa wymagania.

            . Usługa waliduje żądania.
            . Usługa szyfruje odpowiedzi.
            ====
            """;
        List<Finding> found = RULE.findings(parsed(root, body, Language.POLISH));
        assertEquals(1, found.size());
        assertEquals(8, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
    }

    @Test
    void preservesTheDirectPolishGuidelineIntroduction(@TempDir Path root) {
        String body = """
            [.good-example]
            ====
            Usługa egzekwuje dwa wymagania.

            . Usługa waliduje żądania.
            . Usługa szyfruje odpowiedzi.
            ====
            """;
        assertEquals(List.of(), RULE.findings(parsed(root, body, Language.POLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The service enforces two requirements.", "Following her call, he woke up.",
            "He woke up the following morning.", "Following these rules prevents errors.",
            "The following day brings changes.", "The following year brings changes.",
            "During the following phase, the service validates requests.",
            "Within the following phase, the service validates requests.",
            "During the following procedure, the service validates requests.",
            "The following phase starts tomorrow.",
            "The following table compares the services.", "The following figure shows the service.",
            "The following image is decorative.", "The following rules out another approach.",
            "The following steps over the boundary.", "The following cases a warehouse.",
            "The following horses need shelter.", "The following unusual requirements apply.",
            "The two following requirements apply.", "Do the following.",
            "The requirements are described below.", "The following committee meets today.",
            "Myfollowing requirements apply.", "The following_requirements apply.",
            "The following requirements2 apply.", "The_following requirements apply.",
            "The `following` requirements apply.", "The `request` following rules apply.",
            "`The following requirements` apply.", "\"The following requirements\" is a label.",
            "'The following requirements' is a label.",
            "'The supplier's policy names the following requirements' is a quotation.",
            "\"The following\nrequirements\" is a label.",
            "The following requirements appear in the quotation. The service validates requests.",
            "The following requirements apply:",
            "The service enforces two requirements.footnote:[The following requirements apply.]"
        }
    )
    void preservesEnglishMeaningsAndUnsupportedFrames(String introduction, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, introduction + ENGLISH, Language.ENGLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Serwer spełnia dwa wymagania.", "Po rozmowie wysłała raport.",
            "Zmiany następujące po wdrożeniu wymagają kontroli.",
            "Następujące po wdrożeniu zmiany wymagają kontroli.",
            "W dniu następującym po spotkaniu wysłano raport.",
            "W tygodniu następującym po spotkaniu wysłano raport.",
            "W następującym etapie serwer sprawdza żądania.",
            "Podczas następującej procedury serwer sprawdza żądania.",
            "Następująca faza rozpoczyna się jutro.",
            "Stosowanie tych zasad zapobiega błędom.", "Następująca tabela porównuje usługi.",
            "Poniższa tabela porównuje usługi.", "Poniższe wymagania obowiązują.",
            "Zasady opisano poniżej.", "Obowiązują wymagania opisane poniżej.",
            "Rozważamy następujące konie.", "Obowiązują następujące szczególne wymagania.",
            "Wymagania są następujące.", "Zadanie wykonano jak następuje.",
            "Obowiązują następujące_wymagania.", "Obowiązują następujące wymagania2.",
            "Obowiązują `następujące` wymagania.", "Obowiązują `następujące wymagania`.",
            "\"Następujące wymagania\" to nazwa.", "'Następujące wymagania' to nazwa.",
            "Obowiązują następujące wymagania. Serwer sprawdza żądania.",
            "Obowiązują następujące wymagania:"
        }
    )
    void preservesPolishMeaningsAndUnsupportedFrames(String introduction, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, introduction + POLISH, Language.POLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The following items are included:\n\n. paper,\n. pens.",
            """
                The agreement ends when one of the following cases happens:

                . the client terminates the contract,
                . the deadline passes.""",
            "The following requirements apply.\n\n. paper,\n. pens.",
            "The following requirements apply.\n\n. paper\n. pens",
            "The following requirements apply.\n\n. The server validates requests.\n. Quorin flux",
            "The following requirements apply.\n\n. The server validates requests.",
            "The following requirements apply.\n\n* The server validates requests.\n* The client encrypts responses.",
            """
                The following requirements apply.

                == Another Section

                . The service validates requests.
                . The client encrypts responses.""",
            """
                [quote]
                ____
                The following requirements apply.

                . The service validates requests.
                . The client encrypts responses.
                ____""",
            """
                [source,asciidoc]
                ----
                The following requirements apply.

                . The service validates requests.
                . The client encrypts responses.
                ----"""
        }
    )
    void requiresPositiveOrderedProseEvidence(String body, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, body, Language.ENGLISH)));
    }

    @Test
    void leavesAmbiguousSingleClauseGroupsUnassessed(@TempDir Path root) {
        String body = """
            The following requirements apply.

            . The service validates requests.
            . The service records responses.""";
        assertEquals(List.of(), RULE.findings(parsed(root, body, Language.ENGLISH)));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "ENGLISH, 8220, 8221", "ENGLISH, 8216, 8217", "POLISH, 8220, 8221", "POLISH, 8216, 8217",
            "POLISH, 8222, 8221", "POLISH, 171, 187", "POLISH, 187, 171"
        }
    )
    void preservesTypographicQuotationBoundaries(
        Language language, int opening, int closing, @TempDir Path root
    ) {
        String phrase = language == Language.ENGLISH ? "The following requirements" : "Następujące wymagania";
        String introduction = Character.toString(opening) + phrase + Character.toString(closing) + ".";
        String body = language == Language.ENGLISH ? ENGLISH : POLISH;
        assertEquals(List.of(), RULE.findings(parsed(root, introduction + body, language)));
    }

    @Test
    void preservesPolishFragments(@TempDir Path root) {
        assertEquals(
            List.of(), RULE.findings(
                parsed(
                    root, "Przesyłka zawiera następujące elementy:\n\n. papier,\n. długopisy.", Language.POLISH
                )
            )
        );
    }

    @Test
    void preservesAnExactDeclaredName(@TempDir Path root) {
        NumberedProseIntroduction named = new NumberedProseIntroduction(
            new Vocabulary(Set.of("The Following Requirements"))
        );
        assertEquals(
            List.of(), named.findings(parsed(root, "The Following Requirements apply." + ENGLISH, Language.ENGLISH))
        );
    }

    @Test
    void recognizesMultipleSentencesWithoutGuessingTheirFirstClause(@TempDir Path root) {
        String body = """
            The following requirements apply.

            . Delivery follows the agreement. The carrier collects the parcel.
            . Insurance follows the agreement. The carrier covers the parcel.
            """;
        List<Finding> found = RULE.findings(parsed(root, body, Language.ENGLISH));
        assertEquals(1, found.size());
    }

    @Test
    void recognizesAttachedExplanationsAtTheirParentIntroduction(@TempDir Path root) {
        String body = """
            . The following requirements apply.
            .. *Validation*
            +
            During validation, the service checks the request.
            .. *Storage*
            +
            During storage, the service records the response.
            . The service reports errors.
            """;
        List<Finding> found = RULE.findings(parsed(root, body, Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(5, found.getFirst().span().startLine());
        assertEquals(3, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = ';', value = {
            "ENGLISH;A parcel passes the following checks before the xref:#depot[depot] accepts it."
                + ";The xref:#scanner[scanner] reads the label, as described in xref:#labels[]. "
                + "A failed reading returns the parcel."
                + "|The worker matches `weight` and `size` to the xref:#order[order record].",
            "ENGLISH;The following checks apply."
                + ";The xref:#hub[HUB] matches the label. A mismatch returns the parcel."
                + "|The worker records `weight` in the xref:#order[order record].",
            "POLISH;Paczka przechodzi przez następujące kontrole, zanim xref:#magazyn[magazyn] ją przyjmie."
                + ";xref:#skaner[Skaner] odczytuje etykietę, jak opisano w xref:#etykiety[]. "
                + "Nieudany odczyt zwraca paczkę."
                + "|Pilot lata nad xref:#rampa[rampą] z `waga` paczki.",
            "POLISH;Obowiązują następujące kontrole."
                + ";xref:#hub[HUB] porównuje etykietę. Niezgodność zwraca paczkę."
                + "|Pilot lata nad xref:#rampa[rampą]."
        }
    )
    void corroboratesAmbiguousPredicatesBesideAMultiSentenceExplanation(
        Language language, String introduction, String items, @TempDir Path root
    ) {
        String body = ". " + introduction + "\n.. " + items.replace("|", "\n.. ") + "\n";
        List<Finding> found = RULE.findings(parsed(root, body, language));
        assertEquals(1, found.size());
        assertEquals(5, found.getFirst().span().startLine());
        assertEquals(3, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = ';', value = {
            "ENGLISH;The following checks apply.;The service validates requests.|The worker matches parcels.",
            "ENGLISH;The following checks apply.;The worker matches labels.|The worker matches parcels.",
            "ENGLISH;The following checks apply.;The service validates requests. It logs them.|matches parcels.",
            "ENGLISH;The following checks apply.;The service validates requests. It logs them.|Parcel matches",
            "ENGLISH;The following checks the request.;The service validates requests. It logs them."
                + "|The client encrypts responses. It logs them.",
            "ENGLISH;The following checks out.;The service validates requests. It logs them."
                + "|The client encrypts responses. It logs them.",
            "POLISH;Obowiązują następujące kontrole.;Serwer sprawdza żądania.|Pilot lata nad rampą.",
            "POLISH;Obowiązują następujące kontrole.;Pilot lata nad magazynem.|Pilot lata nad rampą.",
            "POLISH;Obowiązują następujące kontrole.;Serwer sprawdza żądania. Zapisuje je.|lata nad rampą.",
            "POLISH;Obowiązują następujące kontrole.;Serwer sprawdza żądania. Zapisuje je.|Pilot lata nad rampą",
            "POLISH;Obowiązują następujące sprawdzenia.;Serwer sprawdza żądania. Zapisuje je."
                + "|Klient zapisuje odpowiedzi. Loguje je."
        }
    )
    void requiresDefiniteSiblingEvidenceAndASupportedHead(
        Language language, String introduction, String items, @TempDir Path root
    ) {
        String body = ". " + introduction + "\n.. " + items.replace("|", "\n.. ") + "\n";
        assertEquals(List.of(), RULE.findings(parsed(root, body, language)));
    }

    @Test
    void recognizesTheAdjacentContinuationIntroduction(@TempDir Path root) {
        String body = """
            . *Scope*
            +
            The following requirements apply.
            +
            .. The service validates requests.
            .. The client encrypts responses.
            . The service reports errors.
            """;
        List<Finding> found = RULE.findings(parsed(root, body, Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(7, found.getFirst().span().startLine());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[source,text]%n----%nexample%n----", "|===%n|Example%n|===", "image::picture.png[Image]"})
    void doesNotBorrowAParentIntroductionAcrossAnInterveningBlock(String block, @TempDir Path root) {
        String body = ". The following requirements apply.\n+\n" + block.formatted()
            + "\n+\n.. The service validates requests.\n.. The client encrypts responses."
            + "\n. The service reports errors.";
        assertEquals(List.of(), RULE.findings(parsed(root, body, Language.ENGLISH)));
    }

    @Test
    void keepsAdjacentCellsIndependent(@TempDir Path root) {
        String body = """
            [cols="a,a",options="header"]
            |===
            |First |Second
            a|The following requirements apply.

            . The service validates requests.
            . The client encrypts responses.
            a|The service enforces two requirements.

            . The service validates requests.
            . The client encrypts responses.
            |===
            """;
        List<Finding> found = RULE.findings(parsed(root, body, Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(8, found.getFirst().span().startLine());
    }

    @Test
    @SneakyThrows
    void retainsIncludedLocationsWithoutDuplicatingRepeatedIntroductions(@TempDir Path root) {
        Files.writeString(root.resolve("included.adoc"), "The following requirements apply." + ENGLISH + "\n");
        String body = """
            include::included.adoc[]

            == Another Section

            include::included.adoc[]
            """;
        List<Finding> found = RULE.findings(parsed(root, body, Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(Path.of("included.adoc"), found.getFirst().span().path());
        assertEquals(1, found.getFirst().span().startLine());
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n== Section\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }
}
