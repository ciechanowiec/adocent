package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.document.drawing.DrawingTitle;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.NativeContent;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Requires an explicit diagram-title prefix in the document language without hiding the drawing.
 */
record TitleLanguage() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return DiagramChecks.rule("TitleLanguage");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return parsed.facts().blocks().stream().filter(block -> block.origin().diagram()).flatMap(
            block -> block.origin().content().flatMap(NativeContent::title)
                .flatMap(title -> new DrawingTitle(title).prefix())
                .flatMap(prefix -> prefix.problem(parsed.document().language()))
                .map(message -> Finding.at(block.block(), message)).stream()
        ).toList();
    }
}
