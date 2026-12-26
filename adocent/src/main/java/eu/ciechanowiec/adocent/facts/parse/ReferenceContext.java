package eu.ciechanowiec.adocent.facts.parse;

import java.util.List;

/**
 * Full native paragraph extents and locally supplied target documents for reference checks, together with
 * the other native occurrence facts the structural checks read.
 *
 * @param paragraphs all native prose occurrences, including independent cells and attached paragraphs
 * @param documents  independently assessed local target documents
 * @param scopes     exact paragraph-to-sibling-list occurrence ownership
 * @param visuals    assessed native visual occurrences and their local figure context
 * @param abstracts  assessed natively marked abstracts in native document order
 */
public record ReferenceContext(
    List<BodyParagraph> paragraphs, List<ReferenceDocument> documents, List<ReferenceScope> scopes,
    List<NativeVisual> visuals, List<MarkedAbstract> abstracts
) {

    /**
     * Retains immutable facts from the existing parse and the supplied target documents.
     */
    public ReferenceContext {
        paragraphs = List.copyOf(paragraphs);
        documents = List.copyOf(documents);
        scopes = List.copyOf(scopes);
        visuals = List.copyOf(visuals);
        abstracts = List.copyOf(abstracts);
    }
}
