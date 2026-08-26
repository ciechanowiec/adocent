package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a capitalized common word directly after a colon.
 *
 * <p>A capital after a colon reads as a proper name, so a reader stops to work out which defined
 * term was meant and finds none. Lower case keeps the clause reading as the continuation it is.
 *
 * <p>What a capital is allowed to be is read from the shape of the word rather than from a list.
 * The ported linter carried a {@code COLON_PROPER_WORDS} list of two dozen names it knew, which
 * could only ever be right for the documents it was written against and objected to every proper
 * name it had not been told about. A word written in capitals, a word with a capital inside it and a
 * qualified name are the three shapes a defined term is written in, and recognising those covers
 * the names the list was standing in for without naming any of them.
 */
record ColonCase() implements BuiltInCheck {

    private static final Pattern AFTER_COLON = Pattern.compile("(?<!:):\\s+([A-Z][\\w.]*)");

    private static final Pattern SHOUTED = Pattern.compile("[A-Z][A-Z0-9_.]+");

    private static final Pattern INTERNAL = Pattern.compile("[a-z][A-Z]");

    private static final Pattern QUALIFIED = Pattern.compile("[A-Z][a-z]+\\.[a-z]+");

    /*
     * The group the word after the colon is matched in, which is the part the finding is placed at.
     */
    private static final int WORD = 1;

    @Override
    public RuleId id() {
        return ProseReading.rule("ColonCase");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new ProseReading(document).lines().stream().flatMap(ColonCase::on).toList();
    }

    private static Stream<Finding> on(ProseLine line) {
        return AFTER_COLON.matcher(line.wording())
            .results()
            .filter(match -> common(line.matched(match, WORD)))
            .map(match -> line.found(match, WORD, said(line.matched(match, WORD))));
    }

    private static String said(String word) {
        return "'%s' is a common word capitalized directly after a colon".formatted(word);
    }

    private static boolean common(CharSequence word) {
        return !SHOUTED.matcher(word).matches()
            && !INTERNAL.matcher(word).find()
            && !QUALIFIED.matcher(word).matches();
    }
}
