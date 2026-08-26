package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to two sentences separated by no space at all or by more than one.
 *
 * <p>The letters are matched as lowercase and uppercase letters of any alphabet, while the tokens
 * of the ported {@code English.Spacing} matched the twenty-six of the English one. The rule applies
 * to a document in either language, so it has to recognise the end of a sentence written in either
 * alphabet.
 */
record SentenceSpacing() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("\\p{Ll}[.?!] {2,}\\p{Lu}|\\p{Ll}[.?!]\\p{Lu}"),
        "'%s' separates two sentences by something other than one space"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("SentenceSpacing");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
