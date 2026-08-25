package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.nio.file.Path;
import java.util.Comparator;
import org.jspecify.annotations.NonNull;

/**
 * One finding of one lint run, with the rule that raised it named.
 *
 * <p>A rule states what is wrong and where, and adocent states which rule said so and how serious it
 * is. Joining the two here is what lets the findings of every rule be sorted, suppressed and written
 * as one list, and the order they sort into is the order the output states them in.
 *
 * @param rule     the rule that raised the finding
 * @param finding  what the rule raised
 * @param severity how serious the finding is
 */
public record RaisedFinding(RuleId rule, Finding finding, Severity severity)
                           implements Comparable<RaisedFinding> {

    private static final Comparator<RaisedFinding> ORDER = Comparator
        .comparing(RaisedFinding::path)
        .thenComparingInt(raised -> raised.span().startLine())
        .thenComparingInt(raised -> raised.span().startColumn())
        .thenComparing(RaisedFinding::rule);

    /**
     * Says whether the finding is one that fails a run rather than only reporting on it.
     *
     * @return whether the finding is of error severity
     */
    public boolean weighs() {
        return this.severity() == Severity.ERROR;
    }

    /**
     * Gives the place in the sources the finding is about.
     *
     * @return the span of the finding
     */
    public SourceSpan span() {
        return this.finding().span();
    }

    /**
     * Gives the file the finding was raised in.
     *
     * @return the path of the file, relative to the project repository root
     */
    public Path path() {
        return this.span().path();
    }

    /**
     * Gives what the finding says.
     *
     * @return the message of the finding
     */
    public String message() {
        return this.finding().message();
    }

    @Override
    public int compareTo(@NonNull RaisedFinding other) {
        return ORDER.compare(this, other);
    }
}
