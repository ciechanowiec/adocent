package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.api.Block;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.List;

/**
 * Every drawing of one document.
 *
 * <p>The drawings are the literal blocks of the document and nothing else, which is what leaves a
 * listing block of code alone. Each of them is read back out of the retained sources rather than out
 * of the text the parser hands over, because the parser fills in a tab and drops the whitespace at
 * the end of a line, and those are the two defects a reader of a drawing is least able to see and
 * two of the rules of this group exist to report.
 *
 * @param document the document to read the drawings of
 */
record Diagrams(Document document) {

    /**
     * Gives every drawing of the document.
     *
     * @return the drawings, in the order they are written
     */
    List<DiagramBlock> all() {
        return this.document().body().diagrams().stream().map(this::drawn).toList();
    }

    private DiagramBlock drawn(Block block) {
        SourceSpan span = block.span();
        return new DiagramBlock(
            this.document().source().lines().stream()
                .filter(line -> line.path().equals(span.path()))
                .filter(line -> within(line, span))
                .map(DiagramLine::of)
                .toList()
        );
    }

    private static boolean within(SourceLine line, SourceSpan span) {
        return line.number() >= span.startLine() && line.number() <= span.endLine();
    }
}
