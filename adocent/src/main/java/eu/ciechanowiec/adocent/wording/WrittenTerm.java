package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.facts.term.DocumentTerm;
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
        WordingCatalog catalog = WordingCatalog.carried();
        String expected = catalog.text(this.term(), language);
        return expected.equals(this.written()) ? Optional.empty()
            : Optional.of(catalog.formatted(CommonMessage.DOCUMENT_WORDING, language, expected, this.written()));
    }
}
