package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseLine;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.CapitalizedWord;
import eu.ciechanowiec.adocent.rule.wording.ChosenCapitals;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a capitalized common word directly after a colon.
 *
 * <p>A capital after a colon reads as a proper name, so a reader stops to work out which defined
 * term was meant and finds none. Lower case keeps the clause reading as the continuation it is.
 *
 * <p>A word written in capitals, a word with a capital inside it and a qualified name retain their
 * case. A word the project vocabulary fixes the case of does too, and so does a word the document's
 * prose writes with a capital no position dictated, because the document names something with it.
 *
 * <p>The text of a macro, such as link text or the alternative text of an image, is not checked.
 * Link text is the title of its target, which keeps the capitals that title has, both at its start
 * after a colon introducing the link and after a colon inside the title. The colon of the macro name
 * is markup rather than punctuation.
 *
 * <p>The shared dictionary reader recognizes names whose shape alone cannot establish them.
 * Any proper-name reading in the document language preserves the capital, even when a lowercase
 * homograph also has an ordinary reading.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
public record ColonCase(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern AFTER_COLON = Pattern.compile("(?<!:):\\s+(\\p{Lu}[\\p{L}\\p{N}_.]*)");

    private static final Pattern TRAILING_PERIODS = Pattern.compile("\\.+$");

    private static final Pattern SHOUTED = Pattern.compile("\\p{Lu}[\\p{Lu}\\p{N}_.]+");

    private static final Pattern INTERNAL = Pattern.compile("\\p{Ll}\\p{Lu}");

    private static final Pattern QUALIFIED = Pattern.compile("\\p{Lu}\\p{Ll}+\\.\\p{Ll}+");

    /*
     * The bracketed text of an inline macro or a cross-reference, in its first group. A footnote is
     * a macro as well, but its text is body prose and stays checked.
     */
    private static final Pattern MACRO_TEXT = Pattern.compile(
        "(?U)\\b(?!footnote(?:ref)?:)\\p{L}[\\p{L}\\p{N}+.-]*:{1,2}[^\\s\\[\\]]*\\[([^\\[\\]]*)]|<<[^,>]+,([^>]*)>>"
    );

    private static final String SPACE = " ";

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
        ChosenCapitals chosen = ChosenCapitals.of(parsed);
        String message = WordingCatalog.carried().text(
            ProseSentenceMessage.COLON_CAPITAL, parsed.document().language()
        );
        return new ProseReading(parsed).lines().stream()
            .flatMap(line -> this.on(line, capital, chosen, message))
            .toList();
    }

    private Stream<Finding> on(ProseLine line, CapitalizedWord capital, ChosenCapitals chosen, String message) {
        List<MatchResult> macros = MACRO_TEXT.matcher(line.written().text()).results().toList();
        return AFTER_COLON.matcher(line.wording())
            .results()
            .filter(match -> outside(match.start(WORD), macros))
            .filter(match -> this.common(line.matched(match, WORD), capital))
            .filter(match -> !established(line.matched(match, WORD), chosen))
            .map(match -> line.found(match, WORD, message.formatted(line.matched(match, WORD))));
    }

    private static boolean outside(int offset, List<MatchResult> macros) {
        return macros.stream().noneMatch(macro -> within(offset, macro, 1) || within(offset, macro, 2));
    }

    private static boolean within(int offset, MatchResult macro, int group) {
        return macro.start(group) >= 0 && macro.start(group) <= offset && offset < macro.end(group);
    }

    /*
     * A name the prose establishes is either the word alone or a name of several words opening with it.
     * A single capital letter the prose writes mid-sentence labels something, as in "form W03", and
     * names nothing.
     */
    private static boolean established(String word, ChosenCapitals chosen) {
        String spelling = TRAILING_PERIODS.matcher(word).replaceFirst("");
        return spelling.length() > 1 && chosen.words().stream()
            .anyMatch(name -> name.equals(spelling) || name.startsWith(spelling + SPACE));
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
