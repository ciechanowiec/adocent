package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SpellingPair;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Objects to mixing accepted Polish spelling variants in the author's prose.
 *
 * <p>The first unprotected occurrence chooses a spelling family. Grammatical inflections within
 * that family remain consistent, and quotes and exact declared names do not choose the family.
 *
 * @param vocabulary the exact names that cannot choose ordinary prose spelling
 */
record ConsistentSpelling(Vocabulary vocabulary) implements BuiltInCheck {

    private static final String CORPUS = "polish/consistent-spelling";

    private static final List<SpellingPair> PAIRS = SpellingPair.all(CORPUS);

    @Override
    public RuleId id() {
        return PolishChecks.rule("ConsistentSpelling");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<WordedLine> lines = new Wording(parsed).lines();
        String message = WordingCatalog.carried().text(PolishMessage.SPELLING_VARIANT, parsed.document().language());
        return PAIRS.stream().map(pair -> pair.inconsistent(lines, message, this.vocabulary())).flatMap(List::stream)
            .toList();
    }
}
