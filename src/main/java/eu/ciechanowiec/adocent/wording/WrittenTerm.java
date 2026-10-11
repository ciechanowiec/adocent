package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.DocumentTerm;
import eu.ciechanowiec.adocent.facts.Language;
import java.util.Optional;

/**
 * Recognized wording whose meaning is known independently of its accepted language.
 *
 * @param term    the semantic identity
 * @param written the actual wording
 */
public record WrittenTerm(DocumentTerm term, String written) {

    /**
     * Describes a wrong-language spelling without changing the original text.
     *
     * @param language the document language
     * @return the repair, absent for the canonical spelling
     */
    public Optional<String> problem(Language language) {
        String expected = WordingCatalog.carried().text(this.term(), language);
        String article = language == Language.ENGLISH ? "an English" : "a Polish";
        return expected.equals(this.written()) ? Optional.empty() : Optional.of(
            "Use \"%s\" instead of \"%s\" in %s document".formatted(
                expected, this.written(), article
            )
        );
    }
}
