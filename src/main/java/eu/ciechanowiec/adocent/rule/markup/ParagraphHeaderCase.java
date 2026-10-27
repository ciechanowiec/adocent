package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.polish.DefinedTerms;
import eu.ciechanowiec.adocent.rule.wording.HeadingCase;
import eu.ciechanowiec.adocent.rule.wording.SentenceCase;
import eu.ciechanowiec.adocent.rule.wording.TerminalMark;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Sentence case and terminal punctuation for structurally established paragraph headers.
 *
 * <p>A header ending in a period, colon, semicolon, comma, question mark, or ellipsis is reported. An
 * exclamation mark is left to the exclamation rule, which already reports it, and a mark that belongs
 * to an exact project name stays part of that name.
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
        SentenceCase sentence = SentenceCase.of(parsed, this.vocabulary());
        DefinedTerms defined = DefinedTerms.of(parsed);
        return new ParagraphHeaders(parsed).all().stream().flatMap(header -> this.on(header, sentence, defined))
            .toList();
    }

    private Stream<Finding> on(ParagraphHeader header, SentenceCase sentence, DefinedTerms defined) {
        HeadingCase casing = new HeadingCase(
            defined.masked(MarkupLine.codeMasked(header.text())), List.of(), this.vocabulary()
        );
        boolean initial = casing.opening(header.text()).map(HeadingCase::capitalized).orElse(true);
        boolean later = sentence.lowered(casing, header.text());
        Optional<Finding> caseFinding = initial && later ? Optional.empty()
            : Optional.of(
                new Finding(
                    at(header, header.textColumn()),
                    "Paragraph header uses sentence case: capitalize its first word and preserve only "
                        + "established names or identifiers",
                    Optional.empty()
                )
            );
        Optional<Finding> punctuation = TerminalMark.of(header.text())
            .filter(mark -> mark.kind() != TerminalMark.Kind.EXCLAMATION)
            .filter(mark -> this.vocabulary().outsideSpelling(header.text(), mark.offset(), mark.end()))
            .map(
                mark -> new Finding(
                    at(header, header.textColumn() + mark.offset()),
                    ("Paragraph header must not end with %s; if the bold line introduces what follows, "
                        + "write it as plain text").formatted(mark.name()),
                    Optional.empty()
                )
            );
        return Stream.concat(caseFinding.stream(), punctuation.stream());
    }

    private static SourceSpan at(ParagraphHeader header, int column) {
        SourceSpan span = header.span();
        return new SourceSpan(span.path(), span.startLine(), column, span.startLine(), column);
    }
}
