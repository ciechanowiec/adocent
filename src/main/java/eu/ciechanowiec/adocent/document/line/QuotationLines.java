package eu.ciechanowiec.adocent.document.line;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Source lines presented as quotations, without changing the shared author-wording view.
 *
 * @param source the expanded sources whose quotation blocks are located
 */
public record QuotationLines(DocumentSource source) {

    private static final Pattern DIRECTIVE = Pattern.compile("\\[quote(?:,.*)?]");

    /**
     * Finds underscore-fenced, open-block, and paragraph quotations.
     *
     * @return their one-based positions in the expanded source
     */
    public Set<Integer> lines() {
        Set<Integer> quoted = new HashSet<>(new VerbatimRegions(this.source(), Set.of('_')).lines());
        Set<Integer> literals = new VerbatimRegions(this.source()).lines();
        for (int index = 1; index < this.source().count(); index += 1) {
            if (!literals.contains(index) && DIRECTIVE.matcher(this.source().at(index).text().strip()).matches()) {
                this.after(index, quoted);
            }
        }
        return Set.copyOf(quoted);
    }

    private void after(int index, Set<Integer> quoted) {
        int first = index + 1;
        String delimiter = this.source().at(first).text().strip();
        boolean fenced = "--".equals(delimiter) || delimiter.matches("_{4,}");
        int start = fenced ? first + 1 : first;
        IntStream.rangeClosed(start, this.source().count())
            .takeWhile(line -> !ended(this.source().at(line).text().strip(), fenced, delimiter))
            .forEach(quoted::add);
    }

    private static boolean ended(String text, boolean fenced, String delimiter) {
        return fenced ? text.equals(delimiter) : text.isEmpty();
    }
}
