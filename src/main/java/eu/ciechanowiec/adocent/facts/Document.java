package eu.ciechanowiec.adocent.facts;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * One AsciiDoc document, parsed once and read from thereafter.
 *
 * <p>The document is parsed a single time and every part of adocent reads this model afterwards, so
 * a rule, a conversion and a diagnostic all describe the same document rather than three readings of
 * it. Each part of the model carries the place in the sources it was written at, and the sources
 * themselves are retained beside the model, so a rule that has to read exact text at an exact column
 * reads what was written rather than what the parser made of it.
 *
 * <p>What the document holds is grouped by where it came from. The body is what the parsed tree
 * yielded, the markup is what a sweep of the sources yielded, and the reading is what neither of them
 * says about the document itself but both of them learned while reading it.
 *
 * <p>Every collection is in the order the document writes it. Where a document includes another
 * file, the included file is expanded before the parse and every line of it keeps the path it was
 * written in, so a finding in an included file names that file rather than the file including it.
 *
 * @param language the language the document is read and checked in
 * @param input    the input file, relative to the root of the project repository
 * @param reading  what expanding and parsing the document produced besides the document
 * @param body     everything the parsed tree yielded
 * @param markup   every anchor, cross reference, footnote and bibliography entry
 * @param source   the expanded sources, line for line as they were written
 * @param span     the place in the sources the whole document covers
 */
public record Document(
    Language language,
    Path input,
    DocumentReading reading,
    DocumentBody body,
    MarkupIndex markup,
    DocumentSource source,
    SourceSpan span
) implements DocumentElement {

    /**
     * Gives every sentence of body prose the document writes.
     *
     * <p>The sentences are read out of the paragraphs, in the order the document writes them, so a
     * rule about wording reads all of the wording without walking the model itself. A sentence
     * written in a table cell, in a list item or in a bibliography entry is one of these as much as a
     * sentence standing in a paragraph of its own, and its placement tells them apart. A heading is
     * not one of these, and neither is the body of a footnote: their sentences are
     * {@link Section#title()} and {@link Footnote#sentences()}.
     *
     * @return the sentences of the document, in the order they are written
     */
    public List<Sentence> sentences() {
        return this.body().paragraphs().stream().flatMap(paragraph -> paragraph.sentences().stream()).toList();
    }

    /**
     * Gives every section the document writes, the nested ones among them.
     *
     * <p>The body carries only the sections written at the top of the document, each holding the ones
     * written inside it, because that is the shape the document has. A rule that reads headings reads
     * all of them and cares nothing for how deeply one is nested, so the nesting is walked here rather
     * than in each such rule. The document title opens no section and is therefore not one of these.
     *
     * @return the sections, each one written after the section it is nested in
     */
    public List<Section> sections() {
        return nested(this.body().sections());
    }

    private static List<Section> nested(List<Section> sections) {
        return sections.stream()
            .flatMap(section -> Stream.concat(Stream.of(section), nested(section.subsections()).stream()))
            .toList();
    }
}
