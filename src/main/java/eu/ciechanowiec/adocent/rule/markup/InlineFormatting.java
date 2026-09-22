package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.ParsedHeading;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects bold inside body text.
 *
 * <p>A native ordered item's own-line header may own attached body content. Ordinary table text
 * and unowned bold spans supply no such header. Each expanded occurrence keeps its own owner.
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
        List<MarkupLine> lines = new MarkupReading(document).lines();
        Set<Integer> excluded = new AuthorWording(document).excluded();
        List<ParagraphHeader> headers = new ParagraphHeaders(document).all();
        Set<Integer> headings = document.reading().headings().stream().flatMap(List::stream)
            .map(ParsedHeading::position).collect(Collectors.toUnmodifiableSet());
        return IntStream.range(0, lines.size()).filter(
            index -> !excluded.contains(index + 1) && !headings.contains(index + 1)
        )
            .boxed().flatMap(
                index -> on(lines.get(index))
                    .filter(
                        finding -> headers.stream().filter(header -> header.position() == index + 1)
                            .noneMatch(header -> header.span().startColumn() == finding.span().startColumn())
                    )
            )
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
                    "Bold is reserved for a numbered-item header standing alone before attached body content",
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
