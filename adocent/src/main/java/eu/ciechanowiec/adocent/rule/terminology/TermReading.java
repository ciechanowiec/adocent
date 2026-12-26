package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.languagetool.AnalyzedToken;

/**
 * How one written word takes part in a multi-word term.
 *
 * <p>A word belongs to a term when the dictionary of the document's language reads it as a noun or
 * an adjective and never as a function word. A word the dictionary doesn't know belongs to a term as
 * well, because that is how a name, a product or a misspelling arrives, and so does a capitalized
 * word the dictionary reads only otherwise, because a name can be spelled like a verb. A word with a
 * function reading, such as a determiner, a preposition or a modal verb, ends the term, and so does a
 * lowercase word the dictionary reads only as a verb or an adverb.
 *
 * <p>Such a word is compared by its dictionary form, so the inflected and the plural forms of one
 * word compare as that word. Where the dictionary gives a word several nominal forms, the first in
 * alphabetical order stands for it, which keeps the comparison the same from run to run.
 *
 * @param language the language whose dictionary reads the words
 */
record TermReading(Language language) {

    private static final Set<String> ENGLISH_FUNCTION = Set.of(
        "MD", "DT", "PRP", "PRP$", "IN", "CC", "TO", "WDT", "WP", "WP$", "EX", "PDT", "RP", "POS", "CD"
    );

    private static final Set<String> POLISH_FUNCTION = Set.of(
        "prep", "conj", "comp", "qub", "ppron12", "ppron3", "siebie", "pred", "interj", "num", "numcol"
    );

    private static final Set<String> POLISH_NOMINAL = Set.of("subst", "depr", "adj", "ppas", "pact", "ger");

    /*
     * Polish writes its determiners and possessive pronouns as adjectives, so the dictionary alone
     * would let "ta" and "nasza" open a term. These are the lemmas that select or point rather than
     * describe.
     */
    private static final Set<String> POLISH_POINTING = Set.of(
        "ten", "tamten", "ów", "taki", "każdy", "wszystek", "jakiś", "który", "żaden", "swój", "mój",
        "twój", "nasz", "wasz", "sam", "pewien", "niektóry", "oba", "jaki", "czyj", "inny"
    );

    private static final Set<String> POLISH_VERBAL = Set.of(
        "fin", "inf", "impt", "praet", "bedzie", "imps", "pcon", "pant", "winien"
    );

    private static final String ENGLISH_VERB = "VB";

    private static final String ENGLISH_NOUN = "NN";

    private static final String ENGLISH_ADJECTIVE = "JJ";

    /**
     * Gives the form a word is compared by inside a term.
     *
     * @param word the word as written
     * @return the dictionary form, the lowercase word for a word the dictionary doesn't know, or
     *         nothing when the word cannot be part of a term
     */
    Optional<String> lemma(String word) {
        List<AnalyzedToken> readings = new WordReadings(this.language()).of(word);
        Optional<String> written = Optional.of(word.toLowerCase(Locale.ROOT));
        return readings.isEmpty() ? written : this.nominal(readings).or(() -> this.named(word, readings));
    }

    /**
     * Tells what the dictionary of the language says about a word.
     *
     * @param word the word as written
     * @return whether the dictionary doesn't know the word, knows it otherwise or reads it as a common
     *         noun or adjective, with or without a verb reading
     */
    TermSense sense(String word) {
        List<AnalyzedToken> readings = new WordReadings(this.language()).of(word);
        boolean common = this.nominal(readings).isPresent();
        TermSense nominal = readings.stream().anyMatch(this::verbal) ? TermSense.ACTION : TermSense.COMMON;
        TermSense known = common ? nominal : TermSense.OTHER;
        return readings.isEmpty() ? TermSense.UNKNOWN : known;
    }

    /**
     * Tells whether the dictionary reads a word as a function word in none of its readings.
     *
     * @param word the word as written
     * @return whether no reading is a determiner, a preposition, a modal verb or another function
     *         word
     */
    boolean contentWord(String word) {
        return new WordReadings(this.language()).of(word).stream().noneMatch(this::functional);
    }

    private Optional<String> named(String word, List<AnalyzedToken> readings) {
        boolean capitalized = Character.isUpperCase(word.codePointAt(0));
        return Optional.of(word.toLowerCase(Locale.ROOT))
            .filter(_ -> capitalized && readings.stream().noneMatch(this::functional));
    }

    private Optional<String> nominal(List<AnalyzedToken> readings) {
        return Optional.of(readings)
            .filter(read -> read.stream().noneMatch(this::functional))
            .flatMap(this::first)
            .filter(lemma -> this.language() == Language.ENGLISH || !POLISH_POINTING.contains(lemma));
    }

    private Optional<String> first(List<AnalyzedToken> readings) {
        return readings.stream()
            .filter(this::describing)
            .map(WordReadings::lemma)
            .map(lemma -> lemma.toLowerCase(Locale.ROOT))
            .filter(lemma -> !lemma.isEmpty())
            .min(Comparator.naturalOrder());
    }

    private boolean functional(AnalyzedToken token) {
        String tag = Optional.ofNullable(token.getPOSTag()).orElse("");
        return this.language() == Language.ENGLISH ? ENGLISH_FUNCTION.contains(tag)
            : POLISH_FUNCTION.contains(head(tag));
    }

    private boolean verbal(AnalyzedToken token) {
        String tag = Optional.ofNullable(token.getPOSTag()).orElse("");
        return this.language() == Language.ENGLISH ? tag.startsWith(ENGLISH_VERB) : POLISH_VERBAL.contains(head(tag));
    }

    private boolean describing(AnalyzedToken token) {
        String tag = Optional.ofNullable(token.getPOSTag()).orElse("");
        return this.language() == Language.ENGLISH
            ? tag.startsWith(ENGLISH_NOUN) || tag.startsWith(ENGLISH_ADJECTIVE)
            : POLISH_NOMINAL.contains(head(tag));
    }

    private static String head(String tag) {
        int colon = tag.indexOf(':');
        return colon < 0 ? tag : tag.substring(0, colon);
    }
}
