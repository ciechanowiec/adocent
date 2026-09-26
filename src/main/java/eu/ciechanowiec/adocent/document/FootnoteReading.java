package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Footnote;
import eu.ciechanowiec.adocent.facts.Placement;
import eu.ciechanowiec.adocent.facts.Sentence;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The footnotes of a document as the model holds them.
 *
 * <p>The footnotes are the complete footnote macros the citation rules read, found by
 * {@link FootnoteMarkup} outside the lines the author-wording view leaves out, so an unnamed footnote
 * is one of them and a body keeps every bracket nested inside it. The citations of a body are read by
 * {@link CrossReferences}, the reader every reference rule uses, so a citation written as an
 * {@code xref} macro is read as one as much as a citation written in angle brackets.
 *
 * @param context what every piece of prose is built with, the author wording among it
 */
record FootnoteReading(ProseContext context) {

    /**
     * Reads every footnote the document writes.
     *
     * @return the footnotes, in the order they are written
     */
    List<Footnote> all() {
        DocumentSource source = this.context().spans().source();
        List<Integer> starts = starts(source);
        String written = source.text();
        return FootnoteMarkup.in(source, this.context().wording().author().excluded()).stream()
            .map(occurrence -> this.footnote(source, starts, written, occurrence))
            .toList();
    }

    private Footnote footnote(
        DocumentSource source, List<Integer> starts, String written, FootnoteOccurrence occurrence
    ) {
        String body = written.substring(occurrence.bodyStart(), occurrence.end() - 1);
        List<String> citations = new CrossReferences(body).all().stream()
            .filter(CrossReference::local)
            .map(CrossReference::identifier)
            .toList();
        List<Sentence> sentences = body.isBlank() ? List.of() : new Sentences(
            fragment(source, starts, occurrence.bodyStart(), occurrence.end() - 1), Placement.FOOTNOTE, this.context()
        ).all();
        return new Footnote(
            Optional.of(occurrence.identifier()).filter(identifier -> !identifier.isEmpty()),
            Optional.of(body.strip()).filter(text -> !text.isEmpty()),
            body.isEmpty(),
            citations,
            sentences,
            fragment(source, starts, occurrence.start(), occurrence.end()).span()
        );
    }

    /*
     * The offsets the expanded lines start at in the text they form, which is what turns an offset of
     * a footnote into the line and the column it was written at without walking the whole text again.
     */
    private static List<Integer> starts(DocumentSource source) {
        Collection<Integer> starts = new ArrayList<>();
        int running = 0;
        for (int number = 1; number <= source.count(); number += 1) {
            starts.add(running);
            running += source.at(number).text().length() + 1;
        }
        return List.copyOf(starts);
    }

    /*
     * The stretch of the expanded sources from one offset up to, and not including, another. The
     * stretch is never empty, because a footnote macro is never empty and a blank body is not read.
     */
    private static SourceFragment fragment(DocumentSource source, List<Integer> starts, int from, int upTo) {
        int first = line(starts, from);
        int last = line(starts, upTo - 1);
        return new SourceFragment(
            source, first + 1, from - starts.get(first) + 1, last - first + 1, upTo - starts.get(last)
        );
    }

    private static int line(List<Integer> starts, int offset) {
        int low = 0;
        int high = starts.size() - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (starts.get(middle) <= offset) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }
}
