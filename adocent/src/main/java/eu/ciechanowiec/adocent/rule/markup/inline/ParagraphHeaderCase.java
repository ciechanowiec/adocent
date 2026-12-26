package eu.ciechanowiec.adocent.rule.markup.inline;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.rule.polish.DefinedTerms;
import eu.ciechanowiec.adocent.rule.wording.HeadingCase;
import eu.ciechanowiec.adocent.rule.wording.SentenceCase;
import eu.ciechanowiec.adocent.rule.wording.TerminalMark;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Sentence case and terminal punctuation for structurally established paragraph headers.
 *
 * <p>A header ending in a period, colon, semicolon, comma, question mark, or ellipsis is reported. An
 * exclamation mark is left to the exclamation rule, which already reports it, and a mark that belongs
 * to an exact project name stays part of that name.
 *
 * <p>The case is read from the words a reader is shown. A cross-reference or a link is read by the
 * label it shows rather than by its address, so the label of a link that opens the header opens it.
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
        DocumentSource wording = new AuthorWording(parsed).masked();
        return new ParagraphHeaders(parsed).all().stream()
            .flatMap(header -> this.on(header, new HeaderReading(sentence, defined, language, wording)))
            .toList();
    }

    private Stream<Finding> on(ParagraphHeader header, HeaderReading reading) {
        SentenceCase sentence = reading.sentence();
        DefinedTerms defined = reading.defined();
        WordingCatalog catalog = WordingCatalog.carried();
        HeadingCase casing = new HeadingCase(
            defined.masked(shown(header, reading.wording())), List.of(), this.vocabulary()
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

    /*
     * The author wording names the same columns as the source, so the header's own columns of it hold
     * the header as a reader is shown it: a link label stays and its address is blanked. A column
     * stays visible only where the code-masked header shows it too, so a literal inside AsciiDoc
     * quotation marks, which the author wording reads as a quotation, stays outside the reading.
     */
    private static String shown(ParagraphHeader header, DocumentSource wording) {
        String line = wording.at(header.position()).text();
        int start = Math.min(header.textColumn() - 1, line.length());
        String reader = line.substring(start, Math.min(start + header.text().length(), line.length()));
        StringBuilder shown = new StringBuilder(MarkupLine.codeMasked(header.text()));
        IntStream.range(0, Math.min(shown.length(), reader.length()))
            .filter(index -> Character.isWhitespace(reader.charAt(index)))
            .forEach(index -> shown.setCharAt(index, ' '));
        return shown.toString();
    }

    private static SourceSpan at(ParagraphHeader header, int column) {
        SourceSpan span = header.span();
        return new SourceSpan(span.path(), span.startLine(), column, span.startLine(), column);
    }

    /**
     * What a paragraph header is read with: the sentence case and defined terms of the document,
     * the language its findings are worded in, and the wording a reader is shown.
     *
     * @param sentence the sentence case of the document
     * @param defined  the defined terms of the document
     * @param language the language of the checked text
     * @param wording  the document's author wording, column for column the source
     */
    private record HeaderReading(
        SentenceCase sentence, DefinedTerms defined, Language language, DocumentSource wording
    ) {
    }
}
