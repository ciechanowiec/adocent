package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.HeadingCase;
import eu.ciechanowiec.adocent.rule.wording.HeadingTitle;
import eu.ciechanowiec.adocent.rule.wording.WordedHeading;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Objects to a heading written outside title case.
 *
 * <p>An English heading is a title, and a title capitalizes the words it is built from. A heading
 * that capitalizes only its first word reads as a sentence that lost its ending, and a document that
 * writes some headings one way and some the other makes its table of contents look unfinished.
 *
 * <p>The twenty words carried as exceptions are names that fix their own case, and a heading may
 * write any of them however the name is written. A name the document itself declares is read from
 * the vocabulary instead, so a project documenting a product whose name is written in lower case
 * states that name once, where it already states it for the spelling of the document. A file name
 * marked with the {@code filename} role keeps its exact case, as a file name in monospace does.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
record HeadingTitleCase(Vocabulary vocabulary) implements BuiltInCheck {

    /*
     * The case of a heading is judged from the words the heading is written from: every ordinary
     * word but a minor one opens with a capital. Judging it against a title-cased form generated for
     * the heading would take an algorithm that decides the case of every word on its own, which is
     * the question being answered here rather than an answer available to it. A capitalized minor
     * word is therefore left alone, because a reading word by word has nothing to hold it against.
     */
    private static final Set<String> MINOR = Set.of(
        "a", "an", "and", "as", "at", "but", "by", "for", "from", "in", "into", "nor", "of", "on",
        "or", "per", "the", "to", "via", "with", "without"
    );

    private static final Pattern FILE_NAME = Pattern.compile("\\[\\.filename]#[^#]+#");

    private static final List<String> EXCEPTED
        = new WordingCorpus("english/title-case-exceptions").entries();

    @Override
    public RuleId id() {
        return EnglishChecks.rule("HeadingTitleCase");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Wording(parsed).headings().stream()
            .filter(heading -> !this.titled(heading))
            .map(HeadingTitleCase::at)
            .toList();
    }

    /*
     * A heading whose words say nothing about its case is left alone, which is what an empty list of
     * ordinary words yields here: the first word settles nothing and the rest match vacuously.
     */
    private boolean titled(WordedHeading heading) {
        HeadingTitle title = HeadingTitle.of(heading);
        HeadingCase casing = new HeadingCase(literal(title), EXCEPTED, this.vocabulary());
        return casing.opening(title.written()).map(HeadingCase::capitalized).orElse(true)
            && casing.ordinary().stream().filter(HeadingTitleCase::major).allMatch(HeadingCase::capitalized);
    }

    /*
     * The written title and its masked wording name the same columns, so a file name found in the
     * one is blanked out of the other at the place the author wrote it.
     */
    private static String literal(HeadingTitle title) {
        StringBuilder wording = new StringBuilder(title.wording());
        FILE_NAME.matcher(title.written()).results()
            .filter(name -> name.end() <= wording.length())
            .forEach(name -> wording.replace(name.start(), name.end(), " ".repeat(name.end() - name.start())));
        return wording.toString();
    }

    private static boolean major(String word) {
        return !MINOR.contains(word.toLowerCase(Locale.ROOT));
    }

    private static Finding at(WordedHeading heading) {
        return heading.found(
            "'%s' is outside title case, where an English heading capitalizes each major word"
                .formatted(heading.wording().strip())
        );
    }
}
