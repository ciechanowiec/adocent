package eu.ciechanowiec.adocent.api;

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

    /**
     * Preserves construction without native paragraph-to-list occurrence assessment.
     *
     * @param paragraphs native paragraphs
     * @param documents  supplied target facts
     */
    public ReferenceContext(List<BodyParagraph> paragraphs, List<ReferenceDocument> documents) {
        this(paragraphs, documents, List.of());
    }

    /**
     * Preserves construction without native visual assessment.
     *
     * @param paragraphs native prose occurrences
     * @param documents  supplied target facts
     * @param scopes     native paragraph-to-list ownership
     */
    public ReferenceContext(
        List<BodyParagraph> paragraphs, List<ReferenceDocument> documents, List<ReferenceScope> scopes
    ) {
        this(paragraphs, documents, scopes, List.of());
    }

    /**
     * Preserves construction without native marked-abstract assessment.
     *
     * @param paragraphs native prose occurrences
     * @param documents  supplied target facts
     * @param scopes     native paragraph-to-list ownership
     * @param visuals    native visual occurrences
     */
    public ReferenceContext(
        List<BodyParagraph> paragraphs, List<ReferenceDocument> documents, List<ReferenceScope> scopes,
        List<NativeVisual> visuals
    ) {
        this(paragraphs, documents, scopes, visuals, List.of());
    }
}
