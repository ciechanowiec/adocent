package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A company form after an anonymized company name names the company form, not a cited act.
 */
class AnonymizedCompanyTest {

    @ParameterizedTest
    @ValueSource(strings = {"spółki O. Sp. z o.o.", "spółki J.K. Sp. z o.o.", "pracownika U. (...) Sp. z o.o."})
    void readsACompanyFormAfterAnAnonymizedNameAsTheCompanyForm(String company, @TempDir Path root) {
        assertEquals(List.of(), findings(root, "Dane pochodzą od " + company + " i od urzędu."));
    }

    @Test
    void stillReadsTheLettersAfterAnOrdinaryLowercaseWord(@TempDir Path root) {
        List<Finding> found = findings(root, "Umowę zawarto ze Sp. z o.o. na rok.");
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().startsWith("Przed użyciem wprowadź 'o.o.'"), found.toString());
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(false), body);
    }
}
