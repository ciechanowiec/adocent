package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects bold inside body text.
 *
 * <p>Bold in the middle of a sentence is the author telling the reader which part of their own
 * sentence matters, and a sentence that needs that is a sentence to rewrite. The guideline leaves
 * bold two homes: the paragraph header, which is a bold phrase standing as a whole item, and the
 * table cell, where bold is structure rather than emphasis. Everywhere else the bold is the defect.
 */
record InlineFormatting() implements BuiltInCheck {

    /*
     * A list marker is written with the same character bold is written with, and it opens the line
     * rather than emphasizing anything, so it is blanked before the line is read for bold.
     */
    private static final Pattern MARKER = Pattern.compile("^(\\*+)\\s+\\S");

    private static final Pattern PASSTHROUGH = Pattern.compile("\\+\\+.*?\\+\\+");

    private static final Pattern UNCONSTRAINED = Pattern.compile("\\*\\*(?=\\S).+?\\*\\*");

    private static final Pattern IN_BODY = Pattern.compile("(?<![\\w*])\\*([^*\\s][^*]*?)\\*(?![\\w*])");

    @Override
    public RuleId id() {
        return MarkupReading.rule("InlineFormatting");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new MarkupReading(document).prose()
            .stream()
            .filter(line -> !line.inTable())
            .filter(line -> new ParagraphHeader(line).text().isEmpty())
            .flatMap(InlineFormatting::on)
            .toList();
    }

    private static Stream<Finding> on(MarkupLine line) {
        String read = MarkupLine.blanked(MarkupLine.codeMasked(unmarked(line)), PASSTHROUGH);
        return Stream.concat(UNCONSTRAINED.matcher(read).results(), IN_BODY.matcher(read).results())
            .map(MatchResult::start)
            .distinct()
            .map(
                start -> new Finding(
                    line.at(start + 1),
                    "Bold inside body text, where a sentence that needs bold to be understood is a "
                        + "sentence to rewrite",
                    Optional.empty()
                )
            );
    }

    private static String unmarked(MarkupLine line) {
        String text = line.text();
        Matcher marker = MARKER.matcher(text);
        return marker.find()
            ? text.substring(0, marker.start(1)) + " ".repeat(marker.end(1) - marker.start(1))
                + text.substring(marker.end(1))
            : text;
    }
}
