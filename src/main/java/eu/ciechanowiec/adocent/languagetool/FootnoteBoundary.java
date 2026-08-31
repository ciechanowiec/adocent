package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Whether a LanguageTool finding objects to punctuation that attaches a footnote.
 *
 * <p>AsciiDoc attaches a footnote directly to the punctuation before its macro. LanguageTool reads
 * the macro name as though it were the next word and asks for a space after a comma, even where the
 * source already writes that space after the complete footnote. Only that one rule at that one
 * boundary is omitted here. A comma whose footnote is followed immediately by another word remains
 * a defect, because removing the rendered footnote marker leaves the comma and word touching.
 *
 * @param source the complete source lines of the document
 */
record FootnoteBoundary(DocumentSource source) {

    private static final String COMMA_SPACING = "COMMA_PARENTHESIS_WHITESPACE";

    private static final Pattern ATTACHED = Pattern.compile(
        ",(?:footnote:[\\p{Alnum}_.-]*\\[(?:\\\\.|[^]\\\\])*])+(?=\\s)"
    );

    /**
     * Says whether one LanguageTool finding remains meaningful after footnote rendering.
     *
     * @param found the finding LanguageTool raised and located in the source
     * @return whether the finding survives the footnote-boundary reading
     */
    boolean keeps(LanguageToolFinding found) {
        SourceSpan span = found.finding().span();
        return !COMMA_SPACING.equals(found.rule().name())
            || this.source().lines().stream()
                .filter(line -> line.path().equals(span.path()))
                .filter(line -> line.number() >= span.startLine() && line.number() <= span.endLine())
                .flatMap(line -> ATTACHED.matcher(line.text()).results().map(boundary -> at(line, boundary)))
                .noneMatch(point -> covered(span, point));
    }

    private static SourcePoint at(SourceLine line, MatchResult boundary) {
        return new SourcePoint(line.number(), boundary.start() + 1);
    }

    private static boolean covered(SourceSpan span, SourcePoint point) {
        boolean afterStart = point.line() > span.startLine() || point.column() >= span.startColumn();
        boolean beforeEnd = point.line() < span.endLine() || point.column() <= span.endColumn();
        return afterStart && beforeEnd;
    }

    private record SourcePoint(int line, int column) {
    }
}
