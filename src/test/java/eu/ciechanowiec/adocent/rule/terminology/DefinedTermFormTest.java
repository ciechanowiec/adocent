package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DefinedTermFormTest {

    private static final TermForm RULE = new TermForm(new Vocabulary(Set.of()));

    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void separatesCapitalizedNamesFromMoreOrLessFrequentCommonWords(int repetitions, @TempDir Path root) {
        String introduction = "ABC sp. z o.o. (Spółka).\n\n";
        String defined = "Dokument opisuje umowy Spółki. Klient wręcza umowy Spółce.\n\n";
        String ordinary = "Dokument opisuje umowy spółki. Klient wręcza umowy spółce.\n\n";
        assertEquals(
            List.of(), new LanguageText(root, Language.POLISH).checked(
                RULE, introduction + defined.repeat(repetitions) + ordinary
            )
        );
        assertEquals(
            List.of(), new LanguageText(root, Language.POLISH).checked(
                RULE, introduction + defined + ordinary.repeat(repetitions)
            )
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void ordinaryTermCaseDefectsRemainVisibleInBothLanguages(boolean polish, @TempDir Path root) {
        String body = polish ? "ABC (Spółka). Dokument opisuje Umowy Klienta. Dokument opisuje umowy klienta."
            : "ABC (Company). The Customer Contracts remain. The customer contracts remain.";
        List<Finding> found = new LanguageText(root, polish ? Language.POLISH : Language.ENGLISH).checked(RULE, body);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains(polish ? "Umowy Klienta" : "Customer Contracts"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void quotedFakeDefinitionsCannotExemptOrdinaryTermCase(boolean polish, @TempDir Path root) {
        String body = polish
            ? "\"ABC (Umowy Klienta)\". Dokument opisuje Umowy Klienta. Dokument opisuje umowy klienta."
            : "\"ABC (Customer Contracts)\". The Customer Contracts remain. The customer contracts remain.";
        List<Finding> found = new LanguageText(root, polish ? Language.POLISH : Language.ENGLISH).checked(RULE, body);
        assertEquals(1, found.size(), found.toString());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void canonicalOrdinaryTermsStillPassInBothLanguages(boolean polish, @TempDir Path root) {
        String body = polish ? "ABC (Spółka). Dokument opisuje umowy klienta. Klient opisuje umowy klienta."
            : "ABC (Company). The customer contracts remain. The customer contracts expire.";
        List<Finding> found = new LanguageText(root, polish ? Language.POLISH : Language.ENGLISH).checked(RULE, body);
        assertEquals(List.of(), found);
    }

    @Test
    void protectsMultiwordNamesOnlyInTheirDeclaredCase(@TempDir Path root) {
        String introduction = "ABC (Rada nadzorcza).\n\n";
        String body = "Dokument opisuje Radę nadzorczą. Dokument opisuje radę nadzorczą.";
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(RULE, introduction + body));
        assertEquals(1, new LanguageText(root, Language.POLISH).checked(RULE, body).size());
    }
}
