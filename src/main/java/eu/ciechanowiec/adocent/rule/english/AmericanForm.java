package eu.ciechanowiec.adocent.rule.english;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The American spelling of a word the British spelling corpus matched.
 *
 * <p>Each pattern below answers one family of entries in the corpus, and the first pattern a word
 * matches gives its American form. The form keeps the case the word was written in: a capital opening
 * the word stays a capital, and a word written wholly in capitals stays in capitals.
 *
 * @param british the word as the document wrote it
 */
record AmericanForm(String british) {

    private static final List<Map.Entry<Pattern, String>> SPELLINGS = List.of(
        Map.entry(Pattern.compile("^(colo|labo)ur(.*)$"), "$1r$2"),
        Map.entry(Pattern.compile("^centring$"), "centering"),
        Map.entry(Pattern.compile("^centred$"), "centered"),
        Map.entry(Pattern.compile("^(.*)(cent|met|lit|fib|theat)re(s?)$"), "$1$2er$3"),
        Map.entry(Pattern.compile("^(.+)nis(e|ed|ing|er|ers|ation|ations)$"), "$1niz$2"),
        Map.entry(Pattern.compile("^(.+l)l(ed|ing|er|ers|or|ors)$"), "$1$2"),
        Map.entry(Pattern.compile("^marvellous$"), "marvelous"),
        Map.entry(Pattern.compile("^pretence(s?)$"), "pretense$1"),
        Map.entry(Pattern.compile("^smoulder(.*)$"), "smolder$1"),
        Map.entry(Pattern.compile("^storeys$"), "stories"),
        Map.entry(Pattern.compile("^storey$"), "story"),
        Map.entry(Pattern.compile("^acknowledgement(s?)$"), "acknowledgment$1"),
        Map.entry(Pattern.compile("^fulfil(s?)$"), "fulfill$1"),
        Map.entry(Pattern.compile("^(learn|dream|spoil)t$"), "$1ed"),
        Map.entry(Pattern.compile("^spelt$"), "spelled")
    );

    /**
     * Gives the word as American English spells it.
     *
     * @return the American spelling, in the case the British word was written in
     */
    String american() {
        String lower = this.british().toLowerCase(Locale.ROOT);
        return SPELLINGS.stream()
            .map(spelling -> Map.entry(spelling.getKey().matcher(lower), spelling.getValue()))
            .filter(spelling -> spelling.getKey().matches())
            .findFirst()
            .map(spelling -> spelling.getKey().replaceFirst(spelling.getValue()))
            .map(this::cased)
            .orElse(this.british());
    }

    private String cased(String spelled) {
        String written = this.british();
        if (written.length() > 1 && written.equals(written.toUpperCase(Locale.ROOT))) {
            return spelled.toUpperCase(Locale.ROOT);
        }
        return Character.isUpperCase(written.charAt(0))
            ? Character.toUpperCase(spelled.charAt(0)) + spelled.substring(1)
            : spelled;
    }
}
