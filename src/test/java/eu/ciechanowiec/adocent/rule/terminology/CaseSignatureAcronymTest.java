package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.EnglishText;
import eu.ciechanowiec.adocent.rule.PolishText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Court numbers do not introduce or use ordinary acronyms.
 */
class CaseSignatureAcronymTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void protectsOnlyCompleteSignaturesAndKeepsUnrelatedCapitals(Language language, @TempDir Path root) {
        String text = "III CZP 74/18; IV CSKP 45/21; II FSK 789/19; I ACa 456/20; "
            + "WA.XIII NS-REJ.KRS/061137/25/001; C-12/25 PPU; T-646/16 P-RENV-RX; T-646/16 P RENV-RX; XQZ.";
        Acronyms check = new Acronyms(new Vocabulary(Set.of()));
        List<Finding> found = language == Language.POLISH ? new PolishText(root).checked(check, text)
            : new EnglishText(root).checked(check, text);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("XQZ"));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void grantsNoSignatureExemptionToMalformedRomanDivisions(Language language, @TempDir Path root) {
        Acronyms check = new Acronyms(new Vocabulary(Set.of()));
        String text = "IIII CZP 74/18.";
        List<Finding> found = language == Language.POLISH ? new PolishText(root).checked(check, text)
            : new EnglishText(root).checked(check, text);
        assertTrue(found.stream().anyMatch(finding -> finding.message().contains("'IIII'")), found.toString());
        assertTrue(found.stream().anyMatch(finding -> finding.message().contains("'CZP'")), found.toString());
    }
}
