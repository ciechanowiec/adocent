package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.JournalReferences;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Journal spans stay within their native paragraph, item or cell even when the address wraps.
 *
 * @param parsed the native ownership and original source coordinates
 */
record JournalSentenceWording(ParsedDocument parsed) {

    List<SourceLine> lines() {
        DocumentSource source = this.parsed().document().source();
        List<StringBuilder> lines = new AuthorWording(this.parsed()).masked().lines().stream()
            .map(line -> new StringBuilder(line.text())).toList();
        this.parsed().facts().structure().references().paragraphs().forEach(body -> mask(source, lines, body));
        return IntStream.range(0, lines.size()).mapToObj(
            index -> new SourceLine(
                source.at(index + 1).path(), source.at(index + 1).number(), lines.get(index).toString()
            )
        ).toList();
    }

    private static void mask(DocumentSource source, List<StringBuilder> lines, BodyParagraph body) {
        SourceFragment fragment = new SourceFragment(
            source, body.position(), body.paragraph().span().startColumn(), body.lineCount(), body.lastColumn()
        );
        String raw = fragment.raw();
        StringBuilder masked = new StringBuilder(raw);
        new JournalReferences(raw).matches().forEach(
            match -> IntStream.range(match.start(), match.end()).filter(at -> raw.charAt(at) != '\n')
                .forEach(at -> masked.setCharAt(at, '\0'))
        );
        List<String> projected = masked.toString().lines().toList();
        IntStream.range(0, projected.size()).forEach(
            index -> project(
                lines.get(body.position() + index - 1), projected.get(index),
                index == 0 ? fragment.firstColumn() - 1 : 0
            )
        );
    }

    private static void project(StringBuilder line, String masked, int offset) {
        IntStream.range(0, masked.length()).filter(index -> masked.charAt(index) == '\0')
            .forEach(index -> line.setCharAt(index + offset, ' '));
    }
}
