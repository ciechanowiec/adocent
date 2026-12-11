package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.LanguageToolMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Native identifiers retain spelling and case, without accepting unrelated tokens.
 */
class CaseSignatureLanguageTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void preservesNativeSignaturesAndRetainsSpellingBesideThem(Language language, @TempDir Path root) {
        for (
            String signature : List.of(
                "III CZP 74/18", "IV CSKP 45/21", "I NSNc 12/21", "II FSK 789/19", "I ACa 456/20",
                "III SA/Wa 1234/21", "WA.XIII NS-REJ.KRS/061137/25/001", "BI.XII Ns-Rej. KRS 777/03/108",
                "KIO 123/25", "C-106/16", "T-12/25 RENV", "T-646/16 P-RENV-RX", "T-646/16 P RENV-RX"
            )
        ) {
            assertSignatureSpelling(root, language, signature);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void retainsUnknownRepertoriesAndTechnicalLiterals(Language language, @TempDir Path root) {
        String text = language == Language.POLISH ? "Sąd przywołał XQZ 74/18 i aplikację irc.server_default.nicks."
            : "The court cited XQZ 74/18 and irc.server_default.nicks.";
        List<LanguageToolFinding> found = findings(root, language, text);
        assertTrue(found.stream().anyMatch(CaseSignatureLanguageTest::spelling), found.toString());
        assertTrue(
            found.stream().anyMatch(
                finding -> finding.finding().message().equals(
                    WordingCatalog.carried().formatted(
                        LanguageToolMessage.TECHNICAL_LITERAL, language, "irc.server_default.nicks"
                    )
                )
            ), found.toString()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void recognizesOnlyExactItalicizedEuCaseNamesFromRecords(Language language, @TempDir Path root) {
        String text = namedCase(language);
        assertFalse(findings(root, language, text).stream().anyMatch(CaseSignatureLanguageTest::spelling));
        assertTrue(
            findings(root, language, text.replace("_Polbudd_", "Polbudd")).stream()
                .anyMatch(CaseSignatureLanguageTest::spelling)
        );
        assertTrue(
            findings(root, language, text.replace("_Polbudd_", "_Polbudds_")).stream()
                .anyMatch(CaseSignatureLanguageTest::spelling)
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsOrdinarySpellingChecksForMalformedRomanRegisterSignatures(Language language, @TempDir Path root) {
        String text = language == Language.POLISH ? "Sąd rozpoznał sprawę (BI.IIII Ns-Rej. KRS 777/03/108)."
            : "The court decided the case (BI.IIII Ns-Rej. KRS 777/03/108).";
        assertTrue(findings(root, language, text).stream().anyMatch(CaseSignatureLanguageTest::spelling));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void omitsEveryObjectionThatBeginsInsideATribunalSignature(Language language, @TempDir Path root) {
        String text = language == Language.POLISH
            ? "Trybunał orzekł w wyroku z 12 lipca 2011 r. (P 14/10). Uchwała z 7 marca 1994 r. (W 10/93), "
                + "OTK 1994, ustaliła wykładnię."
            : "The Tribunal ruled on 12 July 2011 (P 14/10). The resolution of 7 March 1994 (W 10/93), "
                + "OTK 1994, set the reading.";
        List<LanguageToolFinding> found = findings(root, language, text);
        for (String signature : List.of("P 14/10", "W 10/93")) {
            int first = text.indexOf(signature) + 1;
            assertTrue(
                found.stream().map(finding -> finding.finding().span())
                    .noneMatch(
                        span -> span.startLine() == 3 && first <= span.startColumn()
                            && span.startColumn() < first + signature.length()
                    ), signature + found
            );
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsAnObjectionThatBeginsBesideATribunalSignature(Language language, @TempDir Path root) {
        String text = language == Language.POLISH ? "Trybunał orzekł w wyroku z 12 lipca 2011 r. (P 14/10) o towarrah."
            : "The Tribunal ruled on 12 July 2011 (P 14/10) on godds.";
        assertTrue(findings(root, language, text).stream().anyMatch(CaseSignatureLanguageTest::spelling));
    }

    private static String namedCase(Language language) {
        String sentence = language == Language.POLISH ? "Sprawa _Polbudd_ dotyczy umowy."
            : "The case _Polbudd_ concerns a contract.";
        String sourceRecord = language == Language.POLISH
            ? """
                Tytuł:: Orzeczenie
                Typ:: Orzeczenie sądu Unii Europejskiej
                Nazwa sprawy:: Polbudd
                Nie zarchiwizowano:: papier\
                """
            : "Title:: Judgment\nType:: European Union court ruling\nCase name:: Polbudd\nNot archived:: paper";
        return sentence + "\n\n[bibliography]\n== " + (language == Language.POLISH ? "Źródła" : "Sources")
            + "\n\n. [[record,Record]]_Record_\n[horizontal.source-fields]\n" + sourceRecord;
    }

    private static boolean spelling(LanguageToolFinding finding) {
        return finding.rule().name().startsWith("MORFOLOGIK")
            || "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER".equals(finding.rule().name());
    }

    @SneakyThrows
    private static List<LanguageToolFinding> findings(Path root, Language language, String text) {
        Path file = root.resolve("README.adoc");
        Files.writeString(file, "= Document\n\n" + text + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), language).parsed();
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised();
    }

    private static void assertSignatureSpelling(Path root, Language language, String signature) {
        String line = language == Language.POLISH ? "Sąd rozpoznał sprawę (%s)."
            : "The court decided the case (%s).";
        List<LanguageToolFinding> found = findings(root, language, line.formatted(signature));
        assertFalse(found.stream().anyMatch(CaseSignatureLanguageTest::spelling), signature + found);
        String typo = language == Language.POLISH ? " To towarry." : " These are godds.";
        List<LanguageToolFinding> neighboring = findings(root, language, line.formatted(signature) + typo);
        assertTrue(neighboring.stream().anyMatch(CaseSignatureLanguageTest::spelling), signature + neighboring);
    }
}
