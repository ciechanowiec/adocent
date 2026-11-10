package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

class DefinedHeaderCaseTest {

    private static final ParagraphHeaderCase RULE = new ParagraphHeaderCase(new Vocabulary(Set.of()));

    @Test
    void paragraphHeadersPreserveInflectedDefinedNames(@TempDir Path root) {
        String body = "ABC sp. z o.o. (Spółka).\n\n. *Umowy Spółki*\n+\nDokument opisuje warunki.";
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(RULE, body));
        assertEquals(
            1, new LanguageText(root, Language.POLISH).checked(RULE, body.replace("Umowy Spółki", "Nowe Umowy Spółki"))
                .size()
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void ordinaryHeadersKeepTheirCaseContractInBothLanguages(boolean polish, @TempDir Path root) {
        String body = polish ? "ABC (Spółka).\n\n. *Umowy klienta*\n+\nDokument opisuje warunki."
            : "ABC (Company).\n\n. *Customer contracts*\n+\nThe document explains the terms.";
        List<Finding> found = new LanguageText(root, polish ? Language.POLISH : Language.ENGLISH).checked(RULE, body);
        assertEquals(List.of(), found);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void fakeQuotedDefinitionsDoNotLicenseHeaderCapitals(boolean polish, @TempDir Path root) {
        String body = polish ? "\"ABC (Spółka)\".\n\n. *Umowy Spółki*\n+\nDokument opisuje warunki."
            : "\"ABC (Company)\".\n\n. *Customer Company*\n+\nThe document explains the terms.";
        List<Finding> found = new LanguageText(root, polish ? Language.POLISH : Language.ENGLISH).checked(RULE, body);
        assertEquals(1, found.size(), found.toString());
    }
}
