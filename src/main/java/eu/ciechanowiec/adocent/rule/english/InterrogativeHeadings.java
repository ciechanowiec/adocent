package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.HeadingOpening;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a heading that opens with an interrogative word.
 *
 * <p>A heading that opens with one asks its section rather than naming it, and it reads as a teaser
 * in a table of contents whether or not a question mark closes it. The corpus is the one the previous
 * documentation project linted with, matched however the word is cased, because the word stands at
 * the front of a heading and is capitalized there as often as not.
 */
record InterrogativeHeadings() implements BuiltInCheck {

    private static final HeadingOpening SWEEP = HeadingOpening.of(
        "english/interrogative-openers",
        WordingCase.ANY,
        "'%s' opens a question-style heading, where a heading names its topic with a noun phrase "
            + "or a statement"
    );

    @Override
    public RuleId id() {
        return EnglishChecks.rule("InterrogativeHeadings");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
