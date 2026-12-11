package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import java.util.Optional;

/**
 * One parsed document together with the native facts only the built-in rules read.
 *
 * <p>The document is the model every rule reads, and the facts are what the same parse learned
 * about the native tree besides it. Both come out of one parse, so a built-in rule that reads them
 * together reads one reading of the document rather than two.
 *
 * @param document       the document model
 * @param facts          the native facts of the same parse
 * @param wording        a same-position wording projection for a language-specific reading, when present
 * @param sourceLanguage the original document language that owns source-record fields
 */
public record ParsedDocument(
    Document document, NativeFacts facts, Optional<DocumentSource> wording, Language sourceLanguage
) {

    /**
     * Retains the ordinary reading of the original parse.
     *
     * @param document the document model
     * @param facts    the native facts of the same parse
     */
    public ParsedDocument(Document document, NativeFacts facts) {
        this(document, facts, Optional.empty(), document.language());
    }
}
