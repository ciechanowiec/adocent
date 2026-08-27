package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The lines of the expanded sources that carry no author-written wording of their own.
 *
 * <p>A listing, a literal, a passthrough and a comment block are all delimited, and everything
 * between the delimiters is either code, output or a note to the writer rather than wording a reader
 * ever sees. Finding the regions from the delimiters rather than from the parsed tree is what lets
 * the scanners of the sources run before anything has been parsed, and it keeps a comment block in,
 * which the parser drops before it builds a tree at all.
 *
 * @param source the expanded sources to look through
 */
public record VerbatimRegions(DocumentSource source) {

    private static final List<String> DELIMITERS = List.of("----", "....", "////", "++++");

    /**
     * Gives the one-based numbers of the lines that carry no author-written wording.
     *
     * @return the numbers of the verbatim lines, the delimiters included
     */
    public Set<Integer> lines() {
        Collection<Integer> found = new LinkedHashSet<>();
        String open = "";
        for (int number = 1; number <= this.source().count(); number += 1) {
            String next = following(open, this.source().at(number).text().strip());
            if (!open.isEmpty() || !next.isEmpty()) {
                found.add(number);
            }
            open = next;
        }
        return Set.copyOf(found);
    }

    private static String following(String open, String text) {
        if (open.isEmpty()) {
            return DELIMITERS.contains(text) ? text : "";
        }
        return open.equals(text) ? "" : open;
    }
}
