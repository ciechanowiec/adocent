package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.HeadingOpening;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a heading that opens with an interrogative word.
 *
 * <p>A heading that opens with one asks its section rather than naming it, and it reads as a teaser
 * in a table of contents whether or not a question mark closes it. The corpus is matched however the
 * word is cased, because the word stands at the front of a heading and is capitalized there as often
 * as not.
 */
record InterrogativeHeadings() implements BuiltInCheck {

    private static final String MESSAGE
        = "'%s' opens the heading with an interrogative or conditional word, where a heading names its topic "
            + "with a noun phrase";

    private static final HeadingOpening SWEEP = HeadingOpening.of(
        "english/interrogative-openers",
        WordingCase.ANY
    );

    @Override
    public RuleId id() {
        return EnglishChecks.rule("InterrogativeHeadings");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed, MESSAGE);
    }
}
