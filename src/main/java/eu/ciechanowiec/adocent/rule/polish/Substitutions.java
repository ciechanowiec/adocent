package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Objects to a fixed Polish phrase written in a spelling the language does not have.
 *
 * <p>Every entry of the corpus is a phrase whose parts are written together where they stand apart,
 * or apart where they stand together, or with a letter the phrase does not carry. Each of them is a
 * misspelling with one repair rather than a rewrite, which is why the message names the repair.
 */
record Substitutions() implements BuiltInCheck {

    private static final SwappedWording SWEEP = SwappedWording.of(
        "polish/substitutions",
        WordingCase.ANY_SCRIPT
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("Substitutions");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(
            parsed, WordingCatalog.carried().text(PolishMessage.FIXED_PHRASE, parsed.document().language())
        );
    }
}
