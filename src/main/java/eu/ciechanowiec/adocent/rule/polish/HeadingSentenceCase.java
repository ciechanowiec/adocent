package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.HeadingCase;
import eu.ciechanowiec.adocent.rule.wording.WordedHeading;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Objects to a Polish heading written outside sentence case.
 *
 * <p>Polish capitalizes a title the way it capitalizes a sentence: the first word and the proper
 * names, and nothing else. A heading carried over from English title case capitalizes every word of
 * itself, which reads to a Polish reader as a string of names rather than as a phrase.
 *
 * <p>A capital cannot be told from a proper name by looking at it, so one capitalized word after the
 * first is left alone and two of them are read as title case. A heading whose own first word is
 * lowercase is outside sentence case whatever follows it, unless the vocabulary of the document
 * fixes that word in lower case, which is the project stating that the word is a name written the
 * one way rather than a sentence opening without its capital.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
record HeadingSentenceCase(Vocabulary vocabulary) implements BuiltInCheck {

    /*
     * How many capitalized words after the first a heading may carry before it is read as a title
     * rather than as a sentence carrying a proper name.
     */
    private static final int NAMES = 2;

    @Override
    public RuleId id() {
        return PolishChecks.rule("HeadingSentenceCase");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new Wording(document).headings().stream()
            .filter(heading -> !this.sentenced(heading))
            .map(HeadingSentenceCase::at)
            .toList();
    }

    /*
     * A heading whose words say nothing about its case is left alone, which is what an empty list of
     * ordinary words yields here: the first word settles nothing and nothing follows it to count.
     */
    private boolean sentenced(WordedHeading heading) {
        List<String> ordinary
            = new HeadingCase(heading.wording(), List.of(), this.vocabulary()).ordinary();
        return ordinary.stream().findFirst().map(HeadingCase::capitalized).orElse(true)
            && ordinary.stream().skip(1).filter(HeadingCase::capitalized).count() < NAMES;
    }

    private static Finding at(WordedHeading heading) {
        return heading.found(
            ("'%s' is outside sentence case, where a Polish heading capitalizes its first word and "
                + "its proper names alone").formatted(heading.wording().strip())
        );
    }
}
