package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Act numbers, file marks and anonymized names keep their notation from the grammar check in both
 * languages, while a fault beside them stays reported.
 */
class RecognizedNotationTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            POLISH|Rozporządzenie uchyla dyrektywę 95/46/WE (ogólne rozporządzenie).|95/46/WE
            POLISH|Dyrektywa 2006/112/WE to akt Rady.|2006/112/WE
            POLISH|Rozporządzenie Rady (WE) nr 1/2003 dotyczy konkurencji.|(WE) nr 1/2003
            POLISH|Decyzja DKN.5131.17.2024 nakłada karę.|DKN.5131.17.2024
            POLISH|Interpretacja 0113-KDIPT2-1.4011.833.2020.2.AP dotyczy podatku.|0113-KDIPT2-1.4011.833.2020.2.AP
            POLISH|Kancelaria (...) w S. przetwarza dane.|(...)
            ENGLISH|The regulation repealed Directive 95/46/EC (the old directive).|95/46/EC
            ENGLISH|Council Regulation (EC) No 1/2003 covers competition.|(EC) No 1/2003
            ENGLISH|The decision DKN.5131.17.2024 imposed a fine.|DKN.5131.17.2024
            ENGLISH|The ruling 0113-KDIPT2-1.4011.833.2020.2.AP concerns tax.|0113-KDIPT2-1.4011.833.2020.2.AP
            ENGLISH|The office (...) in S. stores the data.|(...)
            """
    )
    void omitsObjectionsThatBeginInsideTheNotation(
        Language language, String text, String notation, @TempDir Path root
    ) {
        int first = text.indexOf(notation) + 1;
        List<LanguageToolFinding> inside = findings(root, language, text).stream().filter(
            finding -> first <= finding.finding().span().startColumn()
                && finding.finding().span().startColumn() < first + notation.length()
        ).toList();
        assertEquals(List.of(), inside);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            POLISH|Prezydent Miasta Ł. z 18 listopada 2020 r. wydał decyzję.
            POLISH|Dyrektor izby w W. wydał decyzję.
            POLISH|Gmina Ł. pozwała W. A. o zapłatę.
            ENGLISH|The mayor of Town W. signed the order.
            ENGLISH|The court heard J.K. and A. B. in person.
            """
    )
    void readsAnInitialBeforeALowercaseWordAsPartOfTheSentence(Language language, String text, @TempDir Path root) {
        List<String> rules = findings(root, language, text).stream().map(finding -> finding.rule().name()).toList();
        assertTrue(
            rules.stream().noneMatch(
                rule -> "UPPERCASE_SENTENCE_START".equals(rule) || "WORD_REPEAT_RULE".equals(rule)
            ),
            rules.toString()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            POLISH|Dyrektywa 95/46/WE dotyczy towarrów.
            POLISH|Decyzja DKN.5131.17.2024 dotyczy towarrów.
            POLISH|Kancelaria (...) w S. przetwarza towarry.
            ENGLISH|Directive 95/46/EC concerns godds.
            ENGLISH|The decision DKN.5131.17.2024 concerns godds.
            ENGLISH|The office (...) in S. stores godds.
            """
    )
    void keepsAMisspellingBesideTheNotation(Language language, String text, @TempDir Path root) {
        assertTrue(
            findings(root, language, text).stream().anyMatch(finding -> finding.rule().name().startsWith("MORFOLOGIK"))
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            POLISH|Budynek stoi przy rzece. on jest stary.|UPPERCASE_SENTENCE_START
            POLISH|Urząd mieści się w w Gdańsku.|WORD_REPEAT_RULE
            ENGLISH|The house stands by the river. it is old.|UPPERCASE_SENTENCE_START
            """
    )
    void keepsTheObjectionAwayFromAnInitial(Language language, String text, String rule, @TempDir Path root) {
        assertTrue(findings(root, language, text).stream().anyMatch(finding -> rule.equals(finding.rule().name())));
    }

    @SneakyThrows
    private static List<LanguageToolFinding> findings(Path root, Language language, String text) {
        Path file = root.resolve("README.adoc");
        Files.writeString(file, "= Document\n\n" + text + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), language).parsed();
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised();
    }
}
