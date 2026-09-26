package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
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
 * ellipsis alone. Exact declared names retain their identity punctuation. The finding is reported at the
 * period itself and carries the empty replacement that removing the period amounts to.
 *
 * @param vocabulary the exact names whose terminal punctuation belongs to their identity
 */
record HeadingPunctuation(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern TERMINAL = Pattern.compile("[\\p{L}\\p{N}](\\.)\\s*$");

    @Override
    public RuleId id() {
        return StructureReading.rule("HeadingPunctuation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new StructureReading(parsed).actualHeadings().stream()
            .map(this::finding)
            .flatMap(Optional::stream)
            .toList();
    }

    private Optional<Finding> finding(Heading heading) {
        Matcher ended = TERMINAL.matcher(heading.wording());
        return Stream.of(ended)
            .filter(Matcher::find)
            .filter(found -> this.vocabulary().outsideName(heading.wording(), found.start(1), found.end(1)))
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
