package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SpellingPair;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Objects to a document spelling one word two accepted ways.
 *
 * <p>Both spellings of every pair the corpus holds are correct English, so neither of them is a
 * defect on its own and the rule reads the document as a whole rather than a line at a time. The
 * first spelling chooses between accepted American variants. Where the pair instead crosses dialects,
 * the American form takes precedence whenever both forms occur, regardless of their order.
 *
 * @param vocabulary the exact names that cannot choose ordinary prose spelling
 */
record ConsistentSpelling(Vocabulary vocabulary) implements BuiltInCheck {

    private static final String CORPUS = "english/consistent-spelling";

    private static final String MESSAGE
        = "'%s' conflicts with the document's spelling '%s'";

    private static final List<SpellingPair> PAIRS = SpellingPair.all(CORPUS);

    @Override
    public RuleId id() {
        return EnglishChecks.rule("ConsistentSpelling");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<WordedLine> lines = new Wording(parsed).lines();
        return PAIRS.stream().map(pair -> pair.inconsistent(lines, MESSAGE, this.vocabulary())).flatMap(List::stream)
            .toList();
    }
}
