package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
 * <p>What a capital is allowed to be is read first from the shape of the word rather than from a
 * list of the names a document may capitalize. A list of that kind could only ever be right for the
 * documents it was written against, and would object to every proper name it had not been told
 * about. A word written in capitals, a word with a capital inside it and a qualified name are the
 * three shapes a defined term is written in, and recognizing those covers the names such a list
 * would hold without naming any of them.
 *
 * <p>A name shaped like an ordinary word is the one those shapes cannot reach, and the document
 * answers for it. A word the vocabulary fixes the case of is a term the project stated the spelling
 * of, which is not the list this rule refuses: it is written against the very document being read,
 * and it is written for the spelling of that document rather than for this rule. A word the
 * vocabulary offers in either case states nothing about the case of it and is read as before.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
record ColonCase(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern AFTER_COLON = Pattern.compile("(?<!:):\\s+(\\p{Lu}[\\p{L}\\p{N}_.]*)");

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
        return new ProseReading(parsed).lines().stream().flatMap(this::on).toList();
    }

    private Stream<Finding> on(ProseLine line) {
        return AFTER_COLON.matcher(line.wording())
            .results()
            .filter(match -> this.common(line.matched(match, WORD)))
            .map(match -> line.found(match, WORD, said(line.matched(match, WORD))));
    }

    private static String said(String word) {
        return "'%s' is a common word capitalized directly after a colon".formatted(word);
    }

    private boolean common(String word) {
        return !this.named(word);
    }

    /*
     * The four ways a word standing after a colon says that it is a name. Reading the question this
     * way round rather than as the absence of all four is what keeps one answer per way, so a fifth
     * way could be added by naming it rather than by negating it.
     */
    private boolean named(String word) {
        return SHOUTED.matcher(word).matches()
            || INTERNAL.matcher(word).find()
            || QUALIFIED.matcher(word).matches()
            || this.vocabulary().fixes(word);
    }
}
