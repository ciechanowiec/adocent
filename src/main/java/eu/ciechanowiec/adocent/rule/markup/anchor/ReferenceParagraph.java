package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.List;
import java.util.stream.IntStream;

/**
 * One full native paragraph source context and its live references.
 *
 * @param fragment   the exact native source extent
 * @param references the live reference occurrences
 */
record ReferenceParagraph(SourceFragment fragment, List<CrossReference> references) {

    ReferenceParagraph {
        references = List.copyOf(references);
    }

    /**
     * Gives the original opening column of a reference.
     *
     * @param reference the occurrence in this paragraph
     * @return its diagnostic span
     */
    SourceSpan span(CrossReference reference) {
        return this.fragment().spanOf(reference.start(), reference.start() + 1);
    }

    /**
     * Tests actual source ownership without extending a clipped diagnostic span.
     *
     * @param span the anchor or item location
     * @return whether the opening lies in this native paragraph
     */
    boolean contains(SourceSpan span) {
        return IntStream.range(0, this.fragment().lineCount()).anyMatch(index -> this.contains(span, index));
    }

    private boolean contains(SourceSpan span, int index) {
        SourceLine line = this.fragment().source().at(this.fragment().firstLine() + index);
        boolean sameLine = line.path().equals(span.path()) && line.number() == span.startLine();
        return sameLine && this.within(span.startColumn(), index, line.text().length());
    }

    private boolean within(int column, int index, int lineLength) {
        int first = index == 0 ? this.fragment().firstColumn() : 1;
        int last = index + 1 == this.fragment().lineCount() ? this.fragment().lastColumn() : lineLength;
        return first <= column && column <= last;
    }
}
