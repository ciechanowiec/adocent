package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.HeadingCase;
import eu.ciechanowiec.adocent.rule.wording.WordedHeading;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Objects to a heading written outside title case.
 *
 * <p>An English heading is a title, and a title capitalizes the words it is built from. A heading
 * that capitalizes only its first word reads as a sentence that lost its ending, and a document that
 * writes some headings one way and some the other makes its table of contents look unfinished.
 *
 * <p>The twenty words the style this rule was ported from named as exceptions are carried as they
 * were written, and a heading may write any of them however that word is written.
 */
record HeadingTitleCase() implements BuiltInCheck {

    /*
     * The style this rule was ported from wrote the check as the Vale capitalization extension with
     * a match of $title, which compared a heading against the title-cased form that Vale's own
     * algorithm produced for it. That algorithm is internal to Vale and cannot be depended on from
     * here, so the case of a heading is judged from the words the heading is written from instead:
     * every ordinary word but a minor one opens with a capital. The one behaviour that differs is
     * that a capitalized minor word is left alone, where the comparison against a generated title
     * would have objected to it.
     */
    private static final Set<String> MINOR = Set.of(
        "a", "an", "and", "as", "at", "but", "by", "for", "from", "in", "into", "nor", "of", "on",
        "or", "per", "the", "to", "via", "with", "without"
    );

    private static final List<String> EXCEPTED
        = new WordingCorpus("english/title-case-exceptions").entries();

    @Override
    public RuleId id() {
        return EnglishChecks.rule("HeadingTitleCase");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new Wording(document).headings().stream()
            .filter(heading -> !titled(heading))
            .map(HeadingTitleCase::at)
            .toList();
    }

    /*
     * A heading whose words say nothing about its case is left alone, which is what an empty list of
     * ordinary words yields here: the first word settles nothing and the rest match vacuously.
     */
    private static boolean titled(WordedHeading heading) {
        List<String> ordinary = new HeadingCase(heading.wording(), EXCEPTED).ordinary();
        return ordinary.stream().findFirst().map(HeadingCase::capitalized).orElse(true)
            && ordinary.stream().skip(1).filter(HeadingTitleCase::major).allMatch(HeadingCase::capitalized);
    }

    private static boolean major(String word) {
        return !MINOR.contains(word.toLowerCase(Locale.ROOT));
    }

    private static Finding at(WordedHeading heading) {
        return heading.found(
            "'%s' is outside title case, where an English heading capitalizes every word of a title"
                .formatted(heading.wording().strip())
        );
    }
}
