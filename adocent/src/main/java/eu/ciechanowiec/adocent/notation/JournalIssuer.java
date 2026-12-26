package eu.ciechanowiec.adocent.notation;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * One issuer of a journal family that has a closed list of issuers, with its single accepted abbreviation.
 *
 * <p>A written issuer names this one when each of its words, and each hyphenated part of a word, keeps the
 * initial letter of the matching part of the full name and the rest of its letters in order, as
 * {@code Pomorskiego} or {@code Pomor.} do for {@code Pomorskiego}, and {@code Wlkp.} does for
 * {@code Wielkopolskiego}. Letter case, periods and diacritics don't decide the match.
 *
 * @param form the abbreviation the catalog accepts, as in {@code Woj. Pom.}
 * @param name the issuer's full name, as in {@code Województwa Pomorskiego}
 */
record JournalIssuer(String form, String name) {

    private static final Pattern WORDS = Pattern.compile("(?U)\\s+");

    private static final Pattern PARTS = Pattern.compile("\\s*-\\s*");

    private static final Pattern MARKS = Pattern.compile("\\p{M}");

    /**
     * Says whether the written issuer is a spelling of this issuer.
     *
     * @param written the issuer as the author wrote it
     * @return whether every written part abbreviates the matching part of the full name
     */
    boolean named(String written) {
        String spaced = written.strip().replaceAll("(?U)\\s*-\\s*", "-").replaceAll("(?U)(?<=\\.)(?=\\p{L})", " ");
        List<String> words = List.of(WORDS.split(spaced));
        List<String> names = List.of(WORDS.split(this.name()));
        return words.size() == names.size()
            && IntStream.range(0, words.size()).allMatch(at -> abbreviates(words.get(at), names.get(at)));
    }

    private static boolean abbreviates(String written, String name) {
        List<String> parts = List.of(PARTS.split(written));
        List<String> named = List.of(PARTS.split(name));
        return parts.size() == named.size()
            && IntStream.range(0, parts.size()).allMatch(at -> letters(parts.get(at), named.get(at)));
    }

    private static boolean letters(String written, String name) {
        String abbreviation = folded(written.replace(".", ""));
        String ordered = abbreviation.codePoints().mapToObj(Character::toString).map(Pattern::quote)
            .collect(Collectors.joining(".*"));
        return !abbreviation.isEmpty() && Pattern.compile(ordered).matcher(folded(name)).lookingAt();
    }

    private static String folded(String text) {
        String lower = text.toLowerCase(Locale.ROOT).replace('ł', 'l');
        return MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
    }
}
