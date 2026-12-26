package eu.ciechanowiec.adocent.rule.markup.block;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.rule.DocumentCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Reports what the renderer complained about while reading the document.
 *
 * <p>Asciidoctor writes its complaints to the error stream and converts the document anyway, so a
 * missing include, an unclosed block or an unresolved attribute reference reaches the page as a line
 * of noise that nobody reads the build log to find. The parse already collected the complaints. This
 * rule is what puts them in the report beside every other finding, at the line they were raised on.
 */
record RenderDiagnostics() implements DocumentCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("RenderDiagnostics");
    }

    @Override
    public List<Finding> findings(Document document) {
        return document.reading()
            .diagnostics()
            .stream()
            .map(raised -> finding(raised, document.language()))
            .toList();
    }

    private static Finding finding(RenderDiagnostic raised, Language language) {
        return new Finding(
            raised.where(),
            WordingCatalog.carried().formatted(MarkupBlockMessage.RENDERER_DIAGNOSTIC, language, raised.message()),
            Optional.empty()
        );
    }
}
