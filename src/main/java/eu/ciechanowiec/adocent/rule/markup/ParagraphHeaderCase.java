package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.polish.DefinedTerms;
import eu.ciechanowiec.adocent.rule.wording.HeadingCase;
import eu.ciechanowiec.adocent.rule.wording.SentenceCase;
import eu.ciechanowiec.adocent.rule.wording.TerminalMark;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
        Language language = parsed.document().language();
        return new ParagraphHeaders(parsed).all().stream()
            .flatMap(header -> this.on(header, new HeaderReading(sentence, defined, language)))
            .toList();
    }

    private Stream<Finding> on(ParagraphHeader header, HeaderReading reading) {
        SentenceCase sentence = reading.sentence();
        DefinedTerms defined = reading.defined();
        WordingCatalog catalog = WordingCatalog.carried();
        HeadingCase casing = new HeadingCase(
            defined.masked(MarkupLine.codeMasked(header.text())), List.of(), this.vocabulary()
        );
        boolean initial = casing.opening(header.text()).map(HeadingCase::capitalized).orElse(true);
        boolean later = sentence.lowered(casing, header.text());
        Optional<Finding> caseFinding = initial && later ? Optional.empty()
            : Optional.of(
                new Finding(
                    at(header, header.textColumn()),
                    catalog.text(MarkupTextMessage.HEADER_CASE, reading.language()),
                    Optional.empty()
                )
            );
        Optional<Finding> punctuation = TerminalMark.of(header.text())
            .filter(mark -> mark.kind() != TerminalMark.Kind.EXCLAMATION)
            .filter(mark -> this.vocabulary().outsideSpelling(header.text(), mark.offset(), mark.end()))
            .map(
                mark -> new Finding(
                    at(header, header.textColumn() + mark.offset()),
                    catalog.formatted(
                        MarkupTextMessage.HEADER_PUNCTUATION, reading.language(), mark.name(reading.language())
                    ),
                    Optional.empty()
                )
            );
        return Stream.concat(caseFinding.stream(), punctuation.stream());
    }

    private static SourceSpan at(ParagraphHeader header, int column) {
        SourceSpan span = header.span();
        return new SourceSpan(span.path(), span.startLine(), column, span.startLine(), column);
    }

    /**
     * What a paragraph header is read with: the sentence case and defined terms of the document,
     * and the language its findings are worded in.
     *
     * @param sentence the sentence case of the document
     * @param defined  the defined terms of the document
     * @param language the language of the checked text
     */
    private record HeaderReading(SentenceCase sentence, DefinedTerms defined, Language language) {
    }
}
