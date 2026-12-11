package eu.ciechanowiec.adocent.rule.markup.block;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.parse.BlockOrigin;
import eu.ciechanowiec.adocent.facts.parse.HighlightError;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a source block in which the selected Rouge highlighter lexes text as an error.
 *
 * <p>The evidence comes from the Rouge adapter the document selects, lexing the text that rendering
 * hands it: the native content without its callout marks, read with the lexer that rendering picks
 * for the declared language. A block whose substitutions change the text before highlighting is not
 * assessed. A finding is placed as {@link ContentPlacement} places it.
 */
record SourceHighlighting() implements BuiltInCheck {

    private static final int FIRST = 1;

    @Override
    public RuleId id() {
        return MarkupReading.rule("SourceHighlighting");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource source = parsed.document().source();
        Language language = parsed.document().language();
        return parsed.facts().blocks().stream().flatMap(read -> finding(source, read, language).stream()).toList();
    }

    private static Optional<Finding> finding(DocumentSource source, NativeBlock read, Language language) {
        BlockOrigin origin = read.origin();
        return origin.highlighting().map(
            error -> new Finding(
                new ContentPlacement(source, read.block(), origin).at(error.line()),
                message(read, error, language), Optional.empty()
            )
        );
    }

    private static String message(NativeBlock read, HighlightError error, Language language) {
        return WordingCatalog.carried().formatted(
            MarkupBlockMessage.HIGHLIGHT_ERROR, language, read.block().languageTag().orElse(""),
            error.line() + FIRST, error.column() + FIRST
        );
    }
}
