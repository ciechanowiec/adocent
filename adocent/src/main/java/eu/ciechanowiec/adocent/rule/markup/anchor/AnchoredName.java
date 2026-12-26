package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * A name a document defines at an inline anchor, for checks that read the uses of the name.
 *
 * <p>The definitions are the ones {@link DefinitionUse} reads: an anchor written directly
 * before the name in italics, followed by a clause that says what kind of thing the name is, as in
 * {@code [[catalog]]_Catalog_ is the search service}.
 *
 * @param name            the name as its definition writes it
 * @param sentenceInitial whether the capital of the name may be the capital of its definition's sentence
 */
public record AnchoredName(String name, boolean sentenceInitial) {

    /**
     * Reads the names a document defines at an anchor.
     *
     * @param parsed     the document to read
     * @param vocabulary the effective document vocabulary
     * @return the defined names, each once, in the order the document defines them
     */
    public static List<AnchoredName> of(ParsedDocument parsed, Vocabulary vocabulary) {
        return new DefinitionInventory(parsed, vocabulary).terms().stream()
            .map(term -> new AnchoredName(term.name(), term.sentenceInitial()))
            .distinct()
            .toList();
    }
}
