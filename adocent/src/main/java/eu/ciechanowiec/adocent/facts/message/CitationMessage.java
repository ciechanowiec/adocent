package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the citation rules raise about footnotes, quotes and claims.
 */
public enum CitationMessage implements FindingWording {

    /**
     * A citation of an anchor the bibliography does not list.
     */
    UNLISTED_SOURCE("message.citation.closedSourceList.unlisted"),

    /**
     * A listed source that no claim cites.
     */
    UNCITED_SOURCE("message.citation.closedSourceList.uncited"),

    /**
     * A malformed source item in a citation footnote.
     */
    ITEM_FORM("message.citation.footnoteFormat.item"),

    /**
     * A citation footnote defined a second time.
     */
    DEFINED_TWICE("message.citation.footnoteFormat.definedTwice"),

    /**
     * A footnote reused before its definition.
     */
    REUSED_EARLY("message.citation.footnoteFormat.reusedEarly"),

    /**
     * Separate citation footnotes on one claim.
     */
    SEPARATE_FOOTNOTES("message.citation.footnoteFormat.combine"),

    /**
     * A claim that its quotes do not state, cited without the inference prefix.
     */
    INFERENCE("message.citation.inferencePrefix.inference"),

    /**
     * A claim that reaches past its quotes.
     */
    OVERREACH("message.citation.overreach.claim"),

    /**
     * A quote outside its paired delimiters.
     */
    QUOTE_DELIMITERS("message.citation.quoteDelimiters.delimiters"),

    /**
     * A language role written inside the delimiters of the quote it marks.
     */
    ENCLOSED_ROLE("message.citation.quoteDelimiters.enclosedRole"),

    /**
     * A quote whose plus signs reach the rendered page.
     */
    UNRENDERED_QUOTE("message.citation.unrenderedQuote.substituted");

    private final String id;

    CitationMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
