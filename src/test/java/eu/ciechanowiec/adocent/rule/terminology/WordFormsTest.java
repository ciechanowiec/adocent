package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How one word written in two forms is recognized in English and Polish.
 *
 * <p>Each rejected document writes a single word or a two-word spelling closed, hyphenated and open,
 * or with and without a foreign accent, and the test names every occurrence the rule reports against
 * the form the document writes more often. Each accepted document writes similar letters in forms
 * that grammar or markup explains: a hyphenated English modifier, an English verb followed by an
 * adverb, a different case, a function word,
 * a letter of the Polish alphabet, digits, a heading, a code span, an italic mention, a domain name,
 * an anchor or a longer name.
 */
class WordFormsTest {

    private static final TermForm RULE = new TermForm(new Vocabulary(Set.of()));

    @TempDir
    private Path root;

    static Stream<Arguments> english() {
        return Stream.of(
            Arguments.of(
                "The filesystem holds data. The file system is mounted. Operators back up the filesystem.",
                List.of("file system")
            ),
            Arguments.of(
                "The file-system is mounted. The filesystem holds data. The filesystem is copied.",
                List.of("file-system")
            ),
            Arguments.of(
                "Some tightly-coupled services fail. Containers that are tightly coupled share storage."
                    + " Tightly coupled pods restart together.",
                List.of("tightly-coupled")
            ),
            Arguments.of(
                "Prefixes apply in supporting user-agents. User agents do not strip them.", List.of("User agents")
            ),
            Arguments.of(
                "Visitors met at the café on Monday. The cafe opens at noon. The cafe closes late.", List.of("café")
            ),
            Arguments.of(
                "The Paricutín volcano formed in 1943. Paricutin stopped erupting in 1952. Paricutin is in Mexico.",
                List.of("Paricutín")
            ),
            Arguments.of("Customers pay with Cash App. Many shops accept CashApp.", List.of("CashApp")),
            Arguments.of(
                "The e-mail arrives. Staff read the email. Staff forward the email. Staff answer the e-mail.",
                List.of("email", "email")
            ),
            Arguments.of(
                "Read https://example.invalid/fs[the file system^]. The filesystem is mounted."
                    + " The filesystem holds data.",
                List.of("file system")
            ),
            Arguments.of(
                "The filesystem is mounted.\n\n|===\n|Name |Use\n\n|Disk |the file system\n|===",
                List.of("file system")
            ),
            Arguments.of("The plan is long-term. Staffing grows in the long term.", List.of("long term")),
            Arguments.of(
                "The root file system is read-only. The volume is read only. The cache is read-only.",
                List.of("read only")
            ),
            Arguments.of(
                "The cache is read-only. The volume stays read only, the disk too. The token is read-only.",
                List.of("read only")
            )
        );
    }

    static Stream<String> englishAccepted() {
        return Stream.of(
            "Short-term loans cost more. In the short term, rates rise.",
            "Each well-known port is fixed. That port is well known.",
            "[[items]]\n== Items\n\nEach deeper-level xref:#items[item] is indented. Each deeper level adds a marker.",
            "The Bank publishes fees. The bank lists them.",
            "Staff may be asked twice. Maybe the form is lost.",
            "Staff are not able to sign. The notable change is small.",
            "Read the setup guide. Set up the server first.",
            "Every day the job runs. The everyday job is small.",
            "The state-of-the-art tool runs. The art tool is old.",
            "== File System\n\nThe filesystem is mounted.",
            "Run the `file-system` check. The filesystem is mounted.",
            "The term _file system_ is avoided. The filesystem is mounted.",
            "See https://file-system.example[file-system.example^]. The filesystem is mounted.",
            "[[file-system]]\n== Mounts\n\nSee xref:file-system[Mounts]. The filesystem is mounted.",
            "The filesystem is mounted. The filesystem holds data.",
            ". The E-mail Club met.\n. The email address is current.",
            "The root file system is read-only. Agents read only the relevant sections.",
            "The volume is read-only. Operators read only its first line.",
            "The token is read-only. Scripts read only 3 files.",
            "The token is read-only. Scripts read only this file."
        );
    }

    static Stream<Arguments> polish() {
        return Stream.of(
            Arguments.of(
                "Wulkan Paricutin powstał w 1943 roku. Erupcja wulkanu Paricutín trwała dziewięć lat."
                    + " Paricutin leży w Meksyku.",
                List.of("Paricutín")
            ),
            Arguments.of("Sieć Wi-Fi działa w biurze. Router WiFi stoi w holu.", List.of("WiFi")),
            Arguments.of(
                "Klient płaci przez Cash App. Sklep przyjmuje CashApp. Bank obsługuje CashApp.", List.of("Cash App")
            ),
            Arguments.of(
                "Zespół testuje mikro-serwis. Kolejny mikroserwis działa. Każdy mikro-serwis ma bazę."
                    + " Stary mikroserwis stoi.",
                List.of("mikroserwis", "mikroserwis")
            ),
            Arguments.of(
                "Otwórz https://example.invalid/wifi[sieć WiFi^]. Sieć Wi-Fi działa. Router Wi-Fi stoi w holu.",
                List.of("WiFi")
            ),
            Arguments.of(
                "Zespół testuje mikroserwis.\n\n|===\n|Nazwa |Opis\n\n|Usługa |każdy mikro-serwis\n|===",
                List.of("mikro-serwis")
            ),
            Arguments.of(
                "Aplikacja open-source działa szybko. Kod jest dostępny jako open source.", List.of("open source")
            ),
            Arguments.of(
                "Aplikacja open-source działa szybko. Firma wydała jako open source swoje biblioteki.",
                List.of("open source")
            )
        );
    }

    static Stream<String> polishAccepted() {
        return Stream.of(
            "Zespół wie, że plik jest gotowy. Klient pracuje ze zespołem.",
            "Bank Polski wydał raport. Każdy bank publikuje dane.",
            "W badaniu wzięli udział 15-latkowie. Piętnastolatkowie czytali teksty.",
            "Zespół wysłał raport na to konto. Sojusz NATO wydał raport.",
            "Zobacz https://mikro-serwis.pl[mikro-serwis.pl^]. Zespół testuje mikroserwis.",
            "== Mikro-serwis\n\nZespół testuje mikroserwis.",
            "Zespół używa `mikro-serwis` w kodzie. Kolejny mikroserwis działa.",
            "Słowo _mikro-serwis_ jest błędne. Kolejny mikroserwis działa.",
            "[[mikro-serwis]]\n== Usługi\n\nZobacz xref:mikro-serwis[Usługi]. Zespół testuje mikroserwis.",
            "Zespół testuje mikroserwis. Kolejny mikroserwis działa.",
            ". Spółka Mikro-Serwis Polska działa.\n. Zespół testuje mikroserwis.",
            "System plików jest tylko do odczytu. Agenci czytają tylko odpowiednie sekcje."
        );
    }

    @ParameterizedTest
    @MethodSource("english")
    void reportsEveryOtherFormOfAnEnglishWord(String body, List<String> reported) {
        assertEquals(reported, reported(new LanguageText(this.root, Language.ENGLISH).checked(RULE, body)), body);
    }

    @ParameterizedTest
    @MethodSource("englishAccepted")
    void acceptsEnglishFormsThatGrammarAndMarkupExplain(String body) {
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(RULE, body), body);
    }

    @ParameterizedTest
    @MethodSource("polish")
    void reportsEveryOtherFormOfAPolishWord(String body, List<String> reported) {
        assertEquals(reported, reported(new LanguageText(this.root, Language.POLISH).checked(RULE, body)), body);
    }

    @ParameterizedTest
    @MethodSource("polishAccepted")
    void acceptsPolishFormsThatGrammarAndMarkupExplain(String body) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(RULE, body), body);
    }

    private static List<String> reported(List<Finding> findings) {
        return ReportedForms.of(findings);
    }
}
