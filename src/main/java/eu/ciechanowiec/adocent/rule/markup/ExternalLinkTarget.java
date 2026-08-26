package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Rejects an outbound link that does not open in a new tab.
 *
 * <p>A reader following an outbound link is leaving the document, and a document that replaces itself
 * with somewhere else costs the reader their place in it. The caret closing the link text is what
 * asks the renderer for a new tab, so the reader keeps the document they were reading. Empty brackets
 * carry no caret either, and additionally render the address itself where the claim should stand.
 */
record ExternalLinkTarget() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("ExternalLinkTarget");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new MarkupReading(document).prose()
            .stream()
            .map(LinkMacro::in)
            .flatMap(List::stream)
            .filter(LinkMacro::outbound)
            .filter(link -> !link.newTab())
            .map(ExternalLinkTarget::finding)
            .toList();
    }

    private static Finding finding(LinkMacro link) {
        return new Finding(
            link.line().at(link.column()),
            "Outbound link text ends without the caret that opens the target in a new tab, so "
                + "following it costs the reader their place in the document",
            Optional.empty()
        );
    }
}
