package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.HeadingOpening;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Objects to a Polish heading that opens with an interrogative word.
 *
 * <p>A heading that opens with one asks its section rather than naming it, and it reads as a teaser
 * in a table of contents whether or not a question mark closes it. The corpus is matched however the
 * word is cased, because the word stands at the front of a heading and is capitalized there as often
 * as not.
 */
record InterrogativeHeadings() implements BuiltInCheck {

    private static final HeadingOpening SWEEP = HeadingOpening.of(
        "polish/interrogative-openers",
        WordingCase.ANY_SCRIPT
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("InterrogativeHeadings");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(
            parsed, WordingCatalog.carried().text(PolishMessage.QUESTION_HEADING, parsed.document().language())
        );
    }
}
