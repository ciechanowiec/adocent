package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * A sweep of the expanded sources for every place one pattern is written at.
 *
 * <p>Inline markup is not a node of the parsed tree, so an anchor, a cross reference and a footnote
 * are found in the retained sources instead. Sweeping the sources rather than the converted output is
 * what lets each of them be reported at the exact column it was written at, and skipping the verbatim
 * lines is what keeps markup shown as an example from being read as markup of the document.
 *
 * @param source  the expanded sources to sweep
 * @param skipped the lines to leave out of the sweep
 */
record SourceScan(DocumentSource source, Set<Integer> skipped) {

    /**
     * Copies the skipped lines so that the sweep covers what it was asked to cover.
     */
    SourceScan {
        skipped = Set.copyOf(skipped);
    }

    @Override
    public Set<Integer> skipped() {
        return Set.copyOf(this.skipped);
    }

    /**
     * Sweeps the sources and builds one result per place the pattern is written at.
     *
     * @param <T>     what the sweep yields
     * @param pattern the pattern to look for
     * @param built   what to build out of a match and the span it was written at
     * @return what was built, in the order the matches are written
     */
    <T> List<T> found(Pattern pattern, BiFunction<MatchResult, SourceSpan, T> built) {
        Collection<T> collected = new ArrayList<>();
        for (int number = 1; number <= this.source().count(); number += 1) {
            collected.addAll(this.inLine(number, pattern, built));
        }
        return List.copyOf(collected);
    }

    private <T> List<T> inLine(int number, Pattern pattern, BiFunction<MatchResult, SourceSpan, T> built) {
        if (this.skipped.contains(number)) {
            return List.of();
        }
        return pattern.matcher(this.source().at(number).text())
            .results()
            .map(match -> built.apply(match, this.source().spanIn(number, match.start() + 1, match.end())))
            .toList();
    }
}
