package eu.ciechanowiec.adocent.document.expansion;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Which lines of the expanded sources of a document its conditionals keep under a given set of
 * attributes.
 *
 * <p>The conditionals are decided by a parse of the expanded sources rather than imitated here,
 * because whether one holds depends on what the document set before it as much as on what was set
 * ahead of the document.
 *
 * <p>A line every parse leaves out, such as one inside a comment block, is left out under every set
 * of attributes alike, so comparing two readings tells exactly what the attributes changed.
 *
 * @param source the expanded sources the parse read
 * @param kept   the one-based numbers of the expanded lines the parse kept
 */
public record ConditionalReach(DocumentSource source, Set<Integer> kept) {

    /**
     * Copies the numbers so that the reading states the parse it was taken from.
     */
    public ConditionalReach {
        kept = Set.copyOf(kept);
    }

    /**
     * Parses the expanded sources of a document with attributes set ahead of them.
     *
     * @param source     the expanded sources of the document
     * @param attributes the attributes set ahead of the sources, each outranking a declaration of the
     *                   same attribute in them
     * @return the lines the parse kept
     */
    public static ConditionalReach of(DocumentSource source, Map<String, String> attributes) {
        Set<Integer> kept = new HashSet<>();
        new AsciidoctorEngine().reached(
            source.text(), attributes, number -> kept.add(Math.toIntExact(number))
        );
        return new ConditionalReach(source, kept);
    }

    /**
     * Says whether the parse kept one line of the expanded sources.
     *
     * @param position the one-based number of the line in the expanded sources
     * @return whether the line was kept
     */
    public boolean reaches(int position) {
        return this.kept().contains(position);
    }

    /**
     * Says whether the parse kept the line a span starts on, wherever the expanded sources hold it.
     *
     * <p>A file included twice is held twice, and a span names the file rather than the place it was
     * included at, so the line counts as kept when any of its occurrences was kept.
     *
     * @param span the span to look up
     * @return whether an occurrence of the line the span starts on was kept
     */
    public boolean reaches(SourceSpan span) {
        return IntStream.rangeClosed(1, this.source().count())
            .filter(this::reaches)
            .mapToObj(this.source()::at)
            .anyMatch(line -> written(line, span));
    }

    private static boolean written(SourceLine line, SourceSpan span) {
        return line.number() == span.startLine() && line.path().equals(span.path());
    }
}
