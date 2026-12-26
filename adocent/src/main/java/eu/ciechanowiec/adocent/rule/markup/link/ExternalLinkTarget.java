package eu.ciechanowiec.adocent.rule.markup.link;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a link leading away from the document whose text does not end with a caret.
 *
 * <p>A reader following such a link is leaving the document, whether its target is an address or a
 * relative path to another document, and a document that replaces itself with somewhere else costs
 * the reader their place in it. The caret closing the link text is what asks the renderer for a
 * separate browsing context. In HTML the browser decides whether that is a tab or a window. A
 * fragment of the document itself stays inside it and needs no caret.
 */
record ExternalLinkTarget() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("ExternalLinkTarget");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(MarkupTextMessage.SAME_TAB, parsed.document().language());
        return ProseRun.in(new MarkupReading(parsed))
            .stream()
            .map(LinkMacro::in)
            .flatMap(List::stream)
            .filter(LinkMacro::outbound)
            .filter(link -> !link.newTab())
            .map(link -> new Finding(link.start(), message, Optional.empty()))
            .toList();
    }
}
