package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.document.prose.ClauseShape;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Two bounded affirmative constructions with anyone or anybody as the person who can act.
 *
 * <p>The active form starts with the person expression and can. The passive form requires a simple
 * nominal subject, can be, a dictionary-established past participle, and by the person expression.
 * Questions, negation, conditions, exceptions and uncertainty leave the expression unmapped.
 * These checks establish a scope expression, not whether a quotation supports the whole claim.
 *
 * @param text one complete sentence or quotation fragment, with its original whitespace
 */
record AnyoneSentence(String text) {

    private static final String WORD = "\\p{L}[\\p{L}\\p{M}-]*";

    private static final String PERSON = "(?<person>anyone|anybody)(?![\\p{L}\\p{M}\\p{N}_])";

    private static final String END = "(?:\\s+.*|[.!]?)\\s*\\z";

    private static final Pattern ACTIVE = Pattern.compile(
        "(?iuUs)\\A\\s*" + PERSON + "\\s+can\\s+(?<verb>" + WORD + ")(?![\\p{L}\\p{M}\\p{N}_])" + END
    );

    private static final Pattern PASSIVE = Pattern.compile(
        "(?iuUs)\\A\\s*(?<subject>.+?)\\s+can\\s+be\\s+(?<verb>" + WORD + ")\\s+by\\s+" + PERSON + END
    );

    private static final Pattern QUALIFIED = WordingCorpus.anyOf(
        new WordingCorpus("citation/ability-qualifiers-en").entries(), WordingCase.ANY_SCRIPT
    );

    private static final Pattern NONASSERTION = Pattern.compile("(?iuU)[?;]|\\p{L}+n['\\x{2019}]t\\b");

    Optional<SignalMatch> signal() {
        return QUALIFIED.matcher(this.text()).find() || NONASSERTION.matcher(this.text()).find()
            ? Optional.empty() : this.active().or(this::passive);
    }

    private Optional<SignalMatch> active() {
        Matcher match = ACTIVE.matcher(this.text());
        return match.matches() && verb(match.group("verb"), "VB") ? Optional.of(found(match)) : Optional.empty();
    }

    private Optional<SignalMatch> passive() {
        Matcher match = PASSIVE.matcher(this.text());
        boolean recognized = match.matches() && verb(match.group("verb"), "VBN")
            && new ClauseShape(Language.ENGLISH).nominal(match.group("subject"));
        return recognized ? Optional.of(found(match)) : Optional.empty();
    }

    private static boolean verb(String word, String tag) {
        return new WordReadings(Language.ENGLISH).of(word).stream()
            .anyMatch(reading -> tag.equals(reading.getPOSTag()));
    }

    private static SignalMatch found(Matcher match) {
        return new SignalMatch("scope:each", match.start("person"), match.group("person").length());
    }
}
