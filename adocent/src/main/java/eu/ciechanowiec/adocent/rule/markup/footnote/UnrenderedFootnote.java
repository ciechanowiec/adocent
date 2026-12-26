package eu.ciechanowiec.adocent.rule.markup.footnote;

import eu.ciechanowiec.adocent.document.engine.RenderedDocument;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.rule.DocumentCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Rejects a footnote macro that reaches the page as the characters it is written with.
 *
 * <p>A footnote left literal in the rendered prose is the visible end of an invisible defect: an
 * inline delimiter opened earlier in the paragraph and never closed swallows the substitution pass,
 * and the macro after it is never expanded. Asciidoctor reports nothing, because nothing failed. The
 * defect is only visible in what the renderer produced, so this is the one markup rule that reads the
 * rendered page rather than the source, and it reports at the source line the macro was written on.
 */
record UnrenderedFootnote() implements DocumentCheck {

    private static final Pattern LITERAL = Pattern.compile("(?U)footnote:([\\w-]*)\\[");

    private static final int FIRST = 1;

    @Override
    public RuleId id() {
        return MarkupReading.rule("UnrenderedFootnote");
    }

    @Override
    public List<Finding> findings(Document document) {
        String shown = new RenderedDocument(document.source()).visible();
        return LITERAL.matcher(shown)
            .results()
            .map(literal -> literal.group(1))
            .distinct()
            .map(identifier -> finding(document, identifier))
            .toList();
    }

    private static Finding finding(Document document, String identifier) {
        String written = "footnote:%s[".formatted(identifier);
        SourceLine literal = document.source()
            .lines()
            .stream()
            .filter(line -> line.text().contains(written))
            .findFirst()
            .orElseGet(() -> document.source().at(FIRST));
        return new Finding(
            new SourceSpan(literal.path(), literal.number(), FIRST, literal.number(), FIRST),
            WordingCatalog.carried().text(MarkupTextMessage.LITERAL_FOOTNOTE, document.language()),
            Optional.empty()
        );
    }
}
