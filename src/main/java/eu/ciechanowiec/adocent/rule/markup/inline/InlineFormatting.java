package eu.ciechanowiec.adocent.rule.markup.inline;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
 * Rejects bold inside body text, and the underline, line-through and overline roles anywhere.
 *
 * <p>The guideline gives inline marks three roles: monospace, italics and bold. A role that draws a
 * line under, through or over its words is none of them, so a phrase written with one is written in
 * plain text, or in italics when a word carries emphasis. A role naming a language, such as
 * {@code lang-pl}, says what language its words are in rather than how they look, and is left alone.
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

    private static final Pattern IN_BODY = Pattern.compile("(?U)(?<![\\w*])\\*([^*\\s][^*]*?)\\*(?![\\w*])");

    private static final Pattern LINED = Pattern.compile(
        "\\[(?:[^]\\[\\s]*\\.)?(?<role>underline|line-through|overline)(?:\\.[^]\\[\\s]*)?]#"
    );

    private static final String ROLE = "role";

    @Override
    public RuleId id() {
        return MarkupReading.rule("InlineFormatting");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<MarkupLine> lines = new MarkupReading(parsed).lines();
        Set<Integer> excluded = new AuthorWording(parsed).excluded();
        List<ParagraphHeader> headers = new ParagraphHeaders(parsed).all();
        Set<Integer> headings = parsed.facts().headings().stream()
            .map(ParsedHeading::position).collect(Collectors.toUnmodifiableSet());
        Language language = parsed.document().language();
        String bolded = WordingCatalog.carried().text(MarkupCodeMessage.BOLD, language);
        Stream<Finding> bold = IntStream.range(0, lines.size()).filter(
            index -> !excluded.contains(index + 1) && !headings.contains(index + 1)
        ).boxed().flatMap(
            index -> on(lines.get(index), bolded)
                .filter(
                    finding -> headers.stream().filter(header -> header.position() == index + 1)
                        .noneMatch(header -> header.span().startColumn() == finding.span().startColumn())
                )
        );
        Stream<Finding> lined = IntStream.range(0, lines.size())
            .filter(index -> !excluded.contains(index + 1))
            .boxed()
            .flatMap(index -> lined(lines.get(index), language));
        return Stream.concat(bold, lined).toList();
    }

    private static Stream<Finding> lined(MarkupLine line, Language language) {
        String read = MarkupLine.blanked(line.codeMasked(), PASSTHROUGH);
        return LINED.matcher(read).results().map(
            found -> new Finding(
                line.at(found.start() + 1),
                WordingCatalog.carried().formatted(MarkupCodeMessage.FORMATTING_ROLE, language, found.group(ROLE)),
                Optional.empty()
            )
        );
    }

    private static Stream<Finding> on(MarkupLine line, String message) {
        String read = MarkupLine.blanked(MarkupLine.codeMasked(unmarked(line)), PASSTHROUGH);
        return Stream.concat(UNCONSTRAINED.matcher(read).results(), IN_BODY.matcher(read).results())
            .map(MatchResult::start)
            .distinct()
            .map(start -> new Finding(line.at(start + 1), message, Optional.empty()));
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
