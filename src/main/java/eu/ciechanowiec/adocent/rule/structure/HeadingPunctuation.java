package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.TerminalMark;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a heading ending in a punctuation mark.
 *
 * <p>A heading names a topic rather than stating a sentence, so it takes no terminal period, colon,
 * semicolon, comma, exclamation mark, or ellipsis. A question mark is left to the declarative heading
 * rule, which reports every heading asking a question. The mark is read in the heading as written, so a
 * heading closed by a quotation mark, a code span, or a menu label is not closed by a mark, and it
 * must be author wording rather than markup. Exact declared names retain their identity punctuation.
 * The finding is reported at the mark itself and carries the empty replacement that removing the mark
 * amounts to.
 *
 * @param vocabulary the exact names whose terminal punctuation belongs to their identity
 */
record HeadingPunctuation(Vocabulary vocabulary) implements BuiltInCheck {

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
        String wording = heading.wording();
        return TerminalMark.of(heading.written())
            .filter(mark -> mark.kind() != TerminalMark.Kind.QUESTION)
            .filter(mark -> authored(wording, mark))
            .filter(mark -> this.vocabulary().outsideSpelling(wording, mark.offset(), mark.end()))
            .map(mark -> at(heading, mark));
    }

    /*
     * The wording blanks markup, so a mark that markup wrote, such as the semicolon closing an
     * entity reference, stands blank there. A wording too short to hold the mark holds none of it.
     */
    private static boolean authored(String wording, TerminalMark mark) {
        int length = wording.length();
        return !wording.substring(Math.min(mark.end() - 1, length), Math.min(mark.end(), length)).isBlank();
    }

    private static Finding at(Heading heading, TerminalMark mark) {
        int column = heading.column() + mark.offset();
        return new Finding(
            heading.line().span(column, column + mark.length() - 1),
            "Heading ends in %s, where a heading names a topic instead of stating a sentence"
                .formatted(mark.name(Language.ENGLISH)),
            Optional.of("")
        );
    }
}
