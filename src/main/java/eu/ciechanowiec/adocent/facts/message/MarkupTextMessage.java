package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the markup rules raise about footnotes, links, figures and paragraphs.
 */
public enum MarkupTextMessage implements FindingWording {

    /**
     * A bracket left unescaped inside a footnote body.
     */
    FOOTNOTE_BRACKET("message.markup.footnoteBareBracket.bracket"),

    /**
     * An ordinary footnote whose final question ends with a period.
     */
    FOOTNOTE_QUESTION("message.markup.footnotePunctuation.question"),

    /**
     * A citation footnote without a closing period.
     */
    CITATION_FOOTNOTE_END("message.markup.footnotePunctuation.citation"),

    /**
     * An ordinary footnote without terminal punctuation.
     */
    FOOTNOTE_END("message.markup.footnotePunctuation.ordinary"),

    /**
     * A footnote macro the renderer left literal.
     */
    LITERAL_FOOTNOTE("message.markup.unrenderedFootnote.literal"),

    /**
     * Link text that names neither a concept nor a claim.
     */
    HOLLOW_LINK("message.markup.linkText.hollow"),

    /**
     * A link with empty text.
     */
    EMPTY_LINK("message.markup.linkText.empty"),

    /**
     * A bare address in prose.
     */
    BARE_ADDRESS("message.markup.linkText.bare"),

    /**
     * An outbound link without the caret that opens a separate browsing context.
     */
    SAME_TAB("message.markup.externalLinkTarget.caret"),

    /**
     * An image without alt text.
     */
    NO_ALT_TEXT("message.markup.altText.missing"),

    /**
     * A figure without a caption.
     */
    NO_CAPTION("message.markup.figureCaption.missing"),

    /**
     * A paragraph header outside sentence case.
     */
    HEADER_CASE("message.markup.paragraphHeaderCase.case"),

    /**
     * A paragraph header closed by a punctuation mark.
     */
    HEADER_PUNCTUATION("message.markup.paragraphHeaderCase.punctuation"),

    /**
     * A paragraph split by a hard line break.
     */
    HARD_BREAK("message.markup.paragraphLineBreak.hardBreak"),

    /**
     * A paragraph with one sentence on each source line.
     */
    SENTENCE_PER_LINE("message.markup.paragraphLineBreak.sentencePerLine"),

    /**
     * A paragraph spread over several source lines.
     */
    SPREAD_PARAGRAPH("message.markup.paragraphLineBreak.lines");

    private final String id;

    MarkupTextMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
