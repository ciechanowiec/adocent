package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.FormattingMarks;
import eu.ciechanowiec.adocent.document.QuotationLines;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.facts.BodyParagraph;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import java.util.List;
import java.util.Set;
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

    LegalReferenceWording(SourceFragment source, String text, int offset) {
        this(source, text, offset, false);
    }

    /**
     * Reads body owners, remaining labels, and ordinary notes without joining their wording.
     *
     * @param parsed the document with native ownership and bibliography evidence
     * @return the independent author-written fragments
     */
    static List<LegalReferenceWording> in(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        DocumentSource original = parsed.document().source();
        List<BodyParagraph> bodies = parsed.facts().structure().references().paragraphs();
        Set<Integer> covered = bodies.stream().flatMapToInt(
            body -> IntStream.range(body.position(), body.position() + body.lineCount())
        ).boxed().collect(Collectors.toUnmodifiableSet());
        Stream<LegalReferenceWording> paragraphs = bodies.stream().map(
            body -> new LegalReferenceWording(fragment(original, body), fragment(masked, body).raw(), 0)
        );
        Stream<LegalReferenceWording> lines = IntStream.rangeClosed(1, masked.count())
            .filter(line -> !covered.contains(line)).mapToObj(
                line -> new LegalReferenceWording(
                    new SourceFragment(original, line, 1, 1, original.at(line).text().length()),
                    masked.at(line).text(), 0
                )
            );
        return Stream.concat(Stream.concat(paragraphs, lines), notes(parsed)).toList();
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

    private static Stream<LegalReferenceWording> notes(ParsedDocument parsed) {
        String authored = new AuthoredCharacters(parsed).source().text();
        Set<Integer> quoted = new QuotationLines(parsed.document().source()).lines();
        return new CitationReading(parsed).footnotes().stream().filter(note -> !note.citation() && !note.reuse())
            .filter(note -> !quoted.contains(position(note)))
            .map(
                note -> new LegalReferenceWording(
                    note.source(), authored.substring(note.bodyStart(), note.bodyStart() + note.body().length()),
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
