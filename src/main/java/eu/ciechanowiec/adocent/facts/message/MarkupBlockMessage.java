package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the markup rules raise about blocks.
 */
public enum MarkupBlockMessage implements FindingWording {

    /**
     * A source block whose content breaks the syntax of its declared language.
     */
    SYNTAX_FAULT("message.markup.sourceSyntax.fault"),

    /**
     * A source block in which the selected highlighter lexes text as an error.
     */
    HIGHLIGHT_ERROR("message.markup.sourceHighlighting.error"),

    /**
     * A source block without a language tag.
     */
    UNTAGGED_LISTING("message.markup.languageTaggedListing.untagged"),

    /**
     * A source language the selected highlighter does not support.
     */
    UNSUPPORTED_LANGUAGE("message.markup.languageTaggedListing.unsupported"),

    /**
     * Verbatim block content sharing leading whitespace.
     */
    INDENTED_VERBATIM("message.markup.verbatimFlushLeft.indented"),

    /**
     * A complaint the renderer raised while reading the document.
     */
    RENDERER_DIAGNOSTIC("message.markup.renderDiagnostics.complaint");

    private final String id;

    MarkupBlockMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
