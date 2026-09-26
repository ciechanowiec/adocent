package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.CapitalizedWord;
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
 * <p>Only dictionary-established common capitals are rejected after the actual initial word.
 * Proper-name readings, unknown names and exact declared names keep their own case.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
record HeadingSentenceCase(Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return PolishChecks.rule("HeadingSentenceCase");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Wording(parsed).headings().stream()
            .filter(heading -> !this.sentenced(heading))
            .map(HeadingSentenceCase::at)
            .toList();
    }

    /*
     * A heading whose words say nothing about its case is left alone, which is what an empty list of
     * ordinary words yields here: the first word settles nothing and nothing follows it to count.
     */
    private boolean sentenced(WordedHeading heading) {
        HeadingCase casing = new HeadingCase(heading.wording(), List.of(), this.vocabulary());
        String written = heading.written().text().substring(heading.column() - 1);
        CapitalizedWord capital = new CapitalizedWord(Language.POLISH, this.vocabulary());
        return casing.opening(written).map(HeadingCase::capitalized).orElse(true)
            && casing.later(written).stream().noneMatch(word -> capital.ordinary(word).isPresent());
    }

    private static Finding at(WordedHeading heading) {
        return heading.found(
            ("'%s' is outside sentence case, where a Polish heading capitalizes its first word and "
                + "its proper names alone").formatted(heading.wording().strip())
        );
    }
}
