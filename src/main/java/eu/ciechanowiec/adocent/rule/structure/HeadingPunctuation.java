package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a heading ending in a period.
 *
 * <p>A heading names a topic rather than stating a sentence, so it takes no terminal period. The
 * period is only read as terminal when a letter or a digit stands before it, which leaves an
 * ellipsis and an abbreviation written with its own periods alone. The finding is reported at the
 * period itself and carries the empty replacement that removing the period amounts to.
 */
record HeadingPunctuation() implements BuiltInCheck {

    private static final Pattern TERMINAL = Pattern.compile("[\\p{L}\\p{N}](\\.)\\s*$");

    @Override
    public RuleId id() {
        return StructureReading.rule("HeadingPunctuation");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new StructureReading(document).headings().stream()
            .map(HeadingPunctuation::finding)
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(Heading heading) {
        Matcher ended = TERMINAL.matcher(heading.wording());
        return Stream.of(ended)
            .filter(Matcher::find)
            .map(found -> at(heading, found.start(1)))
            .findFirst();
    }

    private static Finding at(Heading heading, int offset) {
        int column = heading.column() + offset;
        return new Finding(
            heading.line().span(column, column),
            "Heading ends in a period, where a heading names a topic instead of stating a sentence",
            Optional.of("")
        );
    }
}
