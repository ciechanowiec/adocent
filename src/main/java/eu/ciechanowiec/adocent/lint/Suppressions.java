package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.RuleNames;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedCollection;
import java.util.stream.Collectors;

/**
 * The directives of one document read, checked and applied to what the rules raised.
 *
 * <p>A suppression records a decision an author made, so a directive that decides nothing is a
 * mistake rather than a harmless extra: it either names something that is not a rule, or silences a
 * finding nobody raised. Every such directive stops the run, which is what keeps the suppressions of
 * a repository a truthful record of what its documents actually do.
 *
 * @param source the expanded sources the directives were written in
 * @param known  which written names name a rule of this run
 */
public record Suppressions(DocumentSource source, RuleNames known) {

    /**
     * Applies the directives to the findings the rules raised.
     *
     * @param raised every finding the rules raised, in the order they raised them
     * @return the findings no directive silences
     * @throws FailedRunException when a directive is not a decision the document needs
     */
    public List<RaisedFinding> surviving(Collection<RaisedFinding> raised) {
        List<CoveredLines> covered = this.covered();
        covered.stream()
            .filter(range -> idle(range, raised))
            .findFirst()
            .ifPresent(Suppressions::refuseIdle);
        return raised.stream().filter(finding -> silent(covered, finding)).toList();
    }

    private List<CoveredLines> covered() {
        List<SuppressionDirective> written = new SuppressionScan(this.source()).directives();
        written.forEach(this::validated);
        return written.stream()
            .collect(
                Collectors.groupingBy(
                    SuppressionDirective::path, LinkedHashMap::new, Collectors.toList()
                )
            )
            .values()
            .stream()
            .flatMap(perFile -> ranges(perFile).stream())
            .toList();
    }

    /*
     * A range belongs to the file its directives were written in, so each file is walked on its own
     * and a range one file leaves open is never closed by a directive of another.
     */
    private static List<CoveredLines> ranges(SequencedCollection<SuppressionDirective> written) {
        SuppressionRanges walked = new SuppressionRanges(written.getFirst().path());
        written.forEach(walked::read);
        return walked.ranges();
    }

    private void validated(SuppressionDirective directive) {
        if (directive.rules().isEmpty()) {
            throw new FailedRunException(
                "The %s directive at %s:%d names no rule"
                    .formatted(directive.kind().label(), directive.path(), directive.line())
            );
        }
        directive.rules().stream()
            .filter(rule -> !this.known().knows(rule))
            .findFirst()
            .ifPresent(rule -> refuseUnknown(directive, rule));
    }

    private static boolean idle(CoveredLines range, Collection<RaisedFinding> raised) {
        return raised.stream().noneMatch(
            finding -> range.covers(finding.rule().toString(), finding.span())
        );
    }

    private static boolean silent(Collection<CoveredLines> covered, RaisedFinding finding) {
        return covered.stream().noneMatch(
            range -> range.covers(finding.rule().toString(), finding.span())
        );
    }

    private static void refuseIdle(CoveredLines range) {
        throw new FailedRunException(
            "The suppression of %s over %s:%d-%d silences no finding"
                .formatted(range.rule(), range.path(), range.firstLine(), range.lastLine())
        );
    }

    private static void refuseUnknown(SuppressionDirective directive, String rule) {
        throw new FailedRunException(
            "The %s directive at %s:%d names %s, which is no rule of this run"
                .formatted(directive.kind().label(), directive.path(), directive.line(), rule)
        );
    }
}
