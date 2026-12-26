package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.nio.file.Path;

/*
 * The stretch of one file that one rule is suppressed over.
 *
 * The rule is held as the text the directive named rather than as a rule ID, because a suppression
 * addresses a rule by the same name the configuration file does and the two are compared as written.
 * The stretch is stated in the file the directive was written in, which is what keeps an included
 * file out of a range opened in the file that includes it.
 */
record CoveredLines(String rule, Path path, int firstLine, int lastLine) {

    boolean covers(String raised, SourceSpan span) {
        return this.rule().equals(raised)
            && this.path().equals(span.path())
            && span.startLine() <= this.lastLine()
            && span.endLine() >= this.firstLine();
    }
}
