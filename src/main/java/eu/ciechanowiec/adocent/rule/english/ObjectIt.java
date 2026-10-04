package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * An object pronoun ending a supported singular subject rather than beginning its predicate.
 *
 * <p>In {@code the file under it is ready}, the subject ends with {@code it} and the predicate
 * starts with {@code is}. A determined noun phrase and its preposition or participle establish
 * that reading without choosing a referent for the pronoun.
 *
 * <p>Both texts are read with their valid italic delimiters blanked, so a subject written in italics
 * is read as its words while masked content still differs from the source and supplies none. The
 * first word inside an italic span may also open a subject, because an example such as {@code as in
 * _Every file under it is ready._} quotes a sentence whose subject starts there.
 *
 * @param written  the expanded original source, with valid italic delimiters blanked
 * @param wording  the same-position author wording, with protected content masked and valid italic
 *                 delimiters blanked
 * @param openings the offsets of the first word inside each valid italic span
 */
record ObjectIt(String written, String wording, Set<Integer> openings) {

    private static final WordReadings READINGS = new WordReadings(Language.ENGLISH);

    private static final Pattern BREAK = Pattern.compile("[,.;:!?|]|\\n\\h*\\n");

    private static final Pattern CLAUSE = Pattern.compile(
        "(?iuU)\\b(?:and|or|but|so|while|when|if|because|although|though|unless|whether|that)\\b\\s+"
    );

    private static final Pattern PLAIN = Pattern.compile(
        "(?U)\\s*\\p{L}[\\p{L}\\p{M}]*(?:\\s+\\p{L}[\\p{L}\\p{M}]*)*\\s*"
    );

    private static final Set<String> PREPOSITIONS = Set.of(
        "about", "above", "across", "after", "against", "along", "alongside", "among", "around",
        "at", "before", "behind", "below", "beneath", "beside", "between", "beyond", "by",
        "despite", "during", "for", "from", "in", "inside", "into", "near", "of", "off",
        "on", "onto", "outside", "over", "past", "since", "through", "throughout", "till",
        "to", "toward", "towards", "under", "underneath", "until", "upon", "via", "with",
        "within", "without"
    );

    private static final int DETERMINER_AND_NOUN = 2;

    /**
     * Copies the openings so that the reading stays the reading it was made as.
     */
    ObjectIt {
        openings = Set.copyOf(openings);
    }

    /**
     * Reads the source and its author wording with their italic delimiters blanked.
     *
     * @param written the expanded original source
     * @param wording the same-position author wording, with protected content masked
     * @return the reading of object pronouns in that text
     */
    static ObjectIt of(String written, String wording) {
        String unmarked = new TermText(wording).unmarked();
        Set<Integer> openings = IntStream.range(1, wording.length())
            .filter(at -> wording.charAt(at - 1) == '_' && unmarked.charAt(at - 1) == ' ')
            .filter(at -> unmarked.charAt(at) != ' ')
            .boxed()
            .collect(Collectors.toUnmodifiableSet());
        return new ObjectIt(new TermText(written).unmarked(), unmarked, openings);
    }

    /**
     * Finds a supported subject whose final word is the pronoun at the given offset.
     *
     * <p>A possible noun-phrase reading prevents a mandatory contraction. It does not establish
     * the intended reading of ambiguous wording or validate the rest of the sentence.
     *
     * @param position the zero-based offset of the pronoun in the expanded text
     * @return whether the preceding phrase can govern the pronoun as its object
     */
    boolean at(int position) {
        int beginning = BREAK.matcher(this.wording()).region(0, position).results()
            .mapToInt(MatchResult::end).max().orElse(0);
        return Stream.of(
            Stream.of(beginning),
            CLAUSE.matcher(this.wording()).region(beginning, position).results().map(MatchResult::end),
            this.openings().stream().filter(start -> start > beginning && start < position)
        ).flatMap(starts -> starts).anyMatch(start -> this.subject(start, position));
    }

    private boolean subject(int start, int end) {
        String prefix = this.wording().substring(start, end);
        if (!PLAIN.matcher(prefix).matches() || !prefix.equals(this.written().substring(start, end))) {
            return false;
        }
        List<String> words = Arrays.stream(prefix.strip().split("(?U)\\s+"))
            .dropWhile(word -> tagged(word, "RB") && !tagged(word, "IN"))
            .toList();
        return governed(words);
    }

    private static boolean governed(List<String> words) {
        if (words.isEmpty()) {
            return false;
        }
        String governor = words.getLast();
        List<String> subject = words.subList(0, words.size() - 1);
        return participial(governor, subject) || prepositional(governor, subject);
    }

    private static boolean participial(String governor, List<String> subject) {
        return tagged(governor, "VBG") && nominal(subject);
    }

    private static boolean prepositional(String governor, List<String> subject) {
        return PREPOSITIONS.contains(governor.toLowerCase(Locale.ROOT)) && phrasal(subject);
    }

    private static boolean phrasal(List<String> subject) {
        return nominal(subject) || passive(subject);
    }

    private static boolean passive(List<String> subject) {
        return !subject.isEmpty() && tagged(subject.getLast(), "VBN")
            && nominal(subject.subList(0, subject.size() - 1));
    }

    private static boolean nominal(List<String> words) {
        if (words.size() < DETERMINER_AND_NOUN || !determiner(words.getFirst()) || !singular(words.getLast())) {
            return false;
        }
        List<String> modifiers = words.subList(1, words.size() - 1);
        return IntStream.rangeClosed(0, modifiers.size()).anyMatch(
            split -> modifiers.subList(0, split).stream().allMatch(ObjectIt::adjective)
                && modifiers.subList(split, modifiers.size()).stream().allMatch(ObjectIt::nounModifier)
        );
    }

    private static boolean determiner(String word) {
        return tagged(word, "DT") || tagged(word, "PRP$");
    }

    private static boolean singular(String word) {
        return READINGS.of(word).stream().anyMatch(
            reading -> WordReadings.tagged(reading, "NN")
                && !WordReadings.tagged(reading, "NNS") && !WordReadings.tagged(reading, "NNP")
        );
    }

    private static boolean adjective(String word) {
        return tagged(word, "JJ") || tagged(word, "VBN") || tagged(word, "RB");
    }

    private static boolean nounModifier(String word) {
        boolean finite = Stream.of("MD", "VBD", "VBP", "VBZ").anyMatch(tag -> tagged(word, tag));
        return singular(word) && !finite;
    }

    private static boolean tagged(String word, String prefix) {
        return READINGS.of(word).stream().anyMatch(reading -> WordReadings.tagged(reading, prefix));
    }
}
