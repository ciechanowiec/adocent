package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.CapitalizedWord;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a capitalized common word directly after a colon.
 *
 * <p>A capital after a colon reads as a proper name, so a reader stops to work out which defined
 * term was meant and finds none. Lower case keeps the clause reading as the continuation it is.
 *
 * <p>A word written in capitals, a word with a capital inside it and a qualified name retain their
 * case. A word the project vocabulary fixes the case of does too.
 *
 * <p>The shared dictionary reader recognizes names whose shape alone cannot establish them.
 * Any proper-name reading in the document language preserves the capital, even when a lowercase
 * homograph also has an ordinary reading.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
record ColonCase(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern AFTER_COLON = Pattern.compile("(?<!:):\\s+(\\p{Lu}[\\p{L}\\p{N}_.]*)");

    private static final Pattern TRAILING_PERIODS = Pattern.compile("\\.+$");

    private static final Pattern SHOUTED = Pattern.compile("\\p{Lu}[\\p{Lu}\\p{N}_.]+");

    private static final Pattern INTERNAL = Pattern.compile("\\p{Ll}\\p{Lu}");

    private static final Pattern QUALIFIED = Pattern.compile("\\p{Lu}\\p{Ll}+\\.\\p{Ll}+");

    /*
     * The group the word after the colon is matched in, which is the part the finding is placed at.
     */
    private static final int WORD = 1;

    @Override
    public RuleId id() {
        return ProseReading.rule("ColonCase");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        CapitalizedWord capital = new CapitalizedWord(parsed.document().language(), this.vocabulary());
        return new ProseReading(parsed).lines().stream().flatMap(line -> this.on(line, capital)).toList();
    }

    private Stream<Finding> on(ProseLine line, CapitalizedWord capital) {
        return AFTER_COLON.matcher(line.wording())
            .results()
            .filter(match -> this.common(line.matched(match, WORD), capital))
            .map(match -> line.found(match, WORD, said(line.matched(match, WORD))));
    }

    private static String said(String word) {
        return "'%s' is a common word capitalized directly after a colon".formatted(word);
    }

    private boolean common(String word, CapitalizedWord capital) {
        String spelling = TRAILING_PERIODS.matcher(word).replaceFirst("");
        return !this.named(word, spelling) && !capital.properName(spelling);
    }

    private boolean named(String word, String spelling) {
        return SHOUTED.matcher(word).matches()
            || INTERNAL.matcher(word).find()
            || QUALIFIED.matcher(spelling).matches()
            || this.vocabulary().fixes(word);
    }
}
