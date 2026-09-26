package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.CapitalizedWord;
import eu.ciechanowiec.adocent.rule.wording.HeadingCase;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Sentence case and terminal punctuation for structurally established paragraph headers.
 *
 * @param vocabulary exact project names and identifiers
 */
record ParagraphHeaderCase(Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("ParagraphHeaderCase");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        CapitalizedWord capital = new CapitalizedWord(document.language(), this.vocabulary());
        return new ParagraphHeaders(parsed).all().stream().flatMap(header -> this.on(header, capital)).toList();
    }

    private Stream<Finding> on(ParagraphHeader header, CapitalizedWord capital) {
        HeadingCase casing = new HeadingCase(MarkupLine.codeMasked(header.text()), List.of(), this.vocabulary());
        boolean initial = casing.opening(header.text()).map(HeadingCase::capitalized).orElse(true);
        boolean later = casing.later(header.text()).stream().noneMatch(word -> capital.ordinary(word).isPresent());
        Optional<Finding> caseFinding = initial && later ? Optional.empty()
            : Optional.of(
                new Finding(
                    at(header, header.textColumn()),
                    "Paragraph header uses sentence case: capitalize its first word and preserve only "
                        + "established names or identifiers",
                    Optional.empty()
                )
            );
        Optional<Finding> period = header.text().endsWith(".")
            ? Optional.of(
                new Finding(
                    at(header, header.textColumn() + header.text().length() - 1),
                    "Paragraph header must not end with a period", Optional.empty()
                )
            ) : Optional.empty();
        return Stream.concat(caseFinding.stream(), period.stream());
    }

    private static SourceSpan at(ParagraphHeader header, int column) {
        SourceSpan span = header.span();
        return new SourceSpan(span.path(), span.startLine(), column, span.startLine(), column);
    }
}
