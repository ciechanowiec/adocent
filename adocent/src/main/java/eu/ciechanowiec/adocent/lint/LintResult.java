package eu.ciechanowiec.adocent.lint;

import java.util.List;

/**
 * The outcome of one lint run: what it found and what it read and ran to find it.
 *
 * @param findings the findings that survive suppression, in the order the output states them
 * @param context  what the run read and ran
 */
public record LintResult(List<RaisedFinding> findings, LintContext context) {

    /**
     * Copies the findings so that the result states the findings it was given.
     */
    public LintResult {
        findings = List.copyOf(findings);
    }

    @Override
    public List<RaisedFinding> findings() {
        return List.copyOf(this.findings);
    }
}
