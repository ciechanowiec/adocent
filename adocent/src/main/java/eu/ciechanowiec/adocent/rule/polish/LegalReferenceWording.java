package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.document.wording.AuthoredSourceFields;
import eu.ciechanowiec.adocent.document.wording.FormattingMarks;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * One independent prose owner, including an ordinary note, with protected passages kept as boundaries.
 *
 * @param source the original source coordinates
 * @param text   the authored wording at those coordinates
 * @param offset the wording's offset within the source fragment
 * @param note   whether the wording belongs to a footnote body or locator
 */
record LegalReferenceWording(SourceFragment source, String text, int offset, boolean note) {

    /**
     * Preserves hidden material as a boundary while allowing visible emphasis around a reference.
     */
    LegalReferenceWording {
        String original = source.raw().substring(offset, offset + text.length());
        text = separated(FormattingMarks.unemphasized(original), FormattingMarks.unemphasized(text));
    }

    LegalReferenceWording(SourceFragment source, String text) {
        this(source, text, 0, false);
    }

    /**
     * Reads body owners, remaining labels, and ordinary notes without joining their wording.
     *
     * @param parsed the document with native ownership and bibliography evidence
     * @return the independent author-written fragments
     */
    static List<LegalReferenceWording> in(ParsedDocument parsed) {
        String authored = new AuthoredCharacters(parsed).source().text();
        return Stream.concat(
            owners(parsed, new AuthorWording(parsed).masked()), notes(
                parsed, note -> authored.substring(note.bodyStart(), note.bodyStart() + note.body().length())
            )
        ).toList();
    }

    /**
     * Reads authored citation locators while leaving their exact quotations protected.
     *
     * @param parsed the document with parsed citation items
     * @return independent locator wording and original coordinates
     */
    static Stream<LegalReferenceWording> locators(ParsedDocument parsed) {
        return locators(parsed, new AuthorWording(parsed)::inline);
    }

    private static Stream<LegalReferenceWording> locators(
        ParsedDocument parsed, Function<String, String> inline
    ) {
        return new CitationReading(parsed).citations().stream().flatMap(
            note -> note.items().stream().filter(item -> item.locator().isPresent()).map(
                item -> new LegalReferenceWording(
                    note.source(), inline.apply(item.locator().orElseThrow()), item.locatorOffset().orElseThrow(), true
                )
            )
        );
    }

    /**
     * Opens exact names and inline language marks for an explicitly inclusive citation check.
     *
     * @param parsed the document whose citation locators remain independent owners
     * @return authored locator wording with technical syntax and quotations protected
     */
    static Stream<LegalReferenceWording> authoredLocators(ParsedDocument parsed) {
        return locators(parsed, new AuthoredSourceFields(parsed).author()::inlineAcrossLanguages);
    }

    /**
     * Opens language marks only for the closed Polish legal expression check.
     *
     * @param parsed the written language projection with native ownership
     * @return independent owners with code, quotes, source titles and metadata protected
     */
    static List<LegalReferenceWording> acrossLanguages(ParsedDocument parsed) {
        ParsedDocument written = new ParsedDocument(
            parsed.document(), parsed.facts(), Optional.empty(), parsed.sourceLanguage()
        );
        AuthorWording author = new AuthorWording(written);
        AuthoredCharacters characters = new AuthoredCharacters(written);
        return Stream.concat(
            owners(written, author.maskedAcrossLanguages()),
            notes(written, note -> characters.note(note.body(), author.inlineAcrossLanguages(note.body())))
        ).toList();
    }

    private static Stream<LegalReferenceWording> owners(ParsedDocument parsed, DocumentSource masked) {
        return owners(parsed, masked, List.of());
    }

    private static Stream<LegalReferenceWording> owners(
        ParsedDocument parsed, DocumentSource masked, List<SourceFragment> fields
    ) {
        DocumentSource original = parsed.document().source();
        List<BodyParagraph> bodies = parsed.facts().structure().references().paragraphs();
        Set<Integer> metadata = fields.stream()
            .flatMapToInt(field -> IntStream.range(field.firstLine(), field.firstLine() + field.lineCount()))
            .boxed().collect(Collectors.toUnmodifiableSet());
        Set<Integer> covered = Stream.concat(
            bodies.stream().flatMapToInt(
                body -> IntStream.range(body.position(), body.position() + body.lineCount())
            ).boxed(), metadata.stream()
        ).collect(Collectors.toUnmodifiableSet());
        Stream<LegalReferenceWording> paragraphs = bodies.stream().filter(body -> !metadata.contains(body.position()))
            .map(
                body -> new LegalReferenceWording(fragment(original, body), fragment(masked, body).raw())
            );
        Stream<LegalReferenceWording> lines = IntStream.rangeClosed(1, masked.count())
            .filter(line -> !covered.contains(line)).mapToObj(
                line -> new LegalReferenceWording(
                    new SourceFragment(original, line, 1, 1, original.at(line).text().length()),
                    masked.at(line).text()
                )
            );
        return Stream.concat(paragraphs, lines);
    }

    /**
     * Reads rules that explicitly include source fields and titles, keeping all other syntax protected.
     *
     * @param parsed the language reading with its original metadata language retained
     * @return authored prose, ordinary notes and independent source-field values
     */
    static List<LegalReferenceWording> includingSourceFields(ParsedDocument parsed) {
        AuthoredSourceFields metadata = new AuthoredSourceFields(parsed);
        AuthorWording author = metadata.author();
        List<SourceFragment> fields = metadata.located();
        return Stream.of(
            owners(parsed, author.maskedAcrossInlineLanguages(parsed.document().language()), fields),
            fields.stream().map(
                field -> new LegalReferenceWording(field, author.inlineAcrossLanguages(field.raw()))
            ),
            notes(parsed, note -> author.inlineAcrossLanguages(note.body()))
        ).flatMap(Function.identity()).toList();
    }

    /**
     * Carries one match back onto its actual file, including a wrapped note body.
     *
     * @param start the match's opening position
     * @param end   the match's exclusive closing position
     * @return the physical diagnostic span
     */
    SourceSpan span(int start, int end) {
        return this.source().spanOf(this.offset() + start, this.offset() + end);
    }

    private static SourceFragment fragment(DocumentSource source, BodyParagraph body) {
        return new SourceFragment(
            source, body.position(), body.paragraph().span().startColumn(), body.lineCount(), body.lastColumn()
        );
    }

    private static Stream<LegalReferenceWording> notes(
        ParsedDocument parsed, Function<CitedFootnote, String> wording
    ) {
        Set<Integer> quoted = new QuotationLines(parsed.document().source()).lines();
        return new CitationReading(parsed).footnotes().stream().filter(note -> !note.citation() && !note.reuse())
            .filter(note -> !quoted.contains(position(note)))
            .map(
                note -> new LegalReferenceWording(
                    note.source(), wording.apply(note),
                    note.bodyStart(), true
                )
            );
    }

    private static int position(CitedFootnote note) {
        return Math.toIntExact(
            note.source().raw().substring(0, note.start()).chars()
                .filter(character -> character == '\n').count()
        ) + 1;
    }

    private static String separated(String original, String masked) {
        StringBuilder text = new StringBuilder(masked);
        IntStream.range(0, masked.length())
            .filter(at -> Character.isWhitespace(masked.charAt(at)) && !space(original.charAt(at)))
            .forEach(at -> text.setCharAt(at, '\0'));
        return text.toString();
    }

    private static boolean space(char character) {
        return Character.isWhitespace(character) || Character.isSpaceChar(character);
    }
}
