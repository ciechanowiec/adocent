package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.MonospacedSignatures;
import java.util.List;

/**
 * Rejects a European Union case number written in monospace.
 *
 * <p>A case number such as {@code C-106/16} names a ruling of a European Union court, which English
 * text cites as plain text, so a monospaced span that holds the number and nothing else marks it as
 * code it is not. The recognized numbers are those of the catalog's European Union repertories.
 */
record CaseNumber() implements BuiltInCheck {

    private static final String EUROPEAN = "eu";

    @Override
    public RuleId id() {
        return EnglishChecks.rule("CaseNumber");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new MonospacedSignatures(parsed).findings(
            signature -> EUROPEAN.equals(signature.repertory().legalOrder()),
            "Write the case number '%s' as plain text, without monospace"
        );
    }
}
