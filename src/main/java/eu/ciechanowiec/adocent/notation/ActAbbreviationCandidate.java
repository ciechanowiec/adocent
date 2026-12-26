package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A syntactically recognizable act abbreviation, without a decision about its title or introduction.
 *
 * <p>Dotted initials and uppercase initialisms identify candidates. Case and a missing final period
 * remain visible to the separate abbreviation rule. An ordinary lowercase word supplies no such evidence.
 *
 * @param text the source wording being inspected
 */
public record ActAbbreviationCandidate(String text) {

    private static final String SHAPE = "\\p{L}(?:\\.\\p{L})+\\.?|\\p{Lu}{2,}";

    private static final Pattern FOLLOWING = Pattern.compile(
        "(?U)\\G\\s+(?<abbreviation>" + SHAPE
            + ")(?![\\p{L}\\p{M}\\p{N}_]|\\.[\\p{L}\\p{M}\\p{N}_])"
    );

    private static final Pattern ENDING = Pattern.compile("(?U)(?<![\\p{L}\\p{M}\\p{N}_])(?:" + SHAPE + ")\\s*$");

    private static final Pattern DOTTED = Pattern.compile(
        "(?U)(?<![\\p{L}\\p{M}\\p{N}_.])\\p{L}(?:\\.\\p{L})+\\.?"
            + "(?![\\p{L}\\p{M}\\p{N}_]|\\.[\\p{L}\\p{M}\\p{N}_])"
    );

    /**
     * Reads dotted initials wherever they occur, retaining their original spelling.
     *
     * @return dotted abbreviation candidates at their original offsets
     */
    public List<MatchResult> dotted() {
        return DOTTED.matcher(this.text()).results().filter(
            match -> new LegalNotationSpans(this.text())
                .outside(match.start(), match.end())
        ).toList();
    }

    /**
     * Writes the supplied abbreviation letters in the required dotted lowercase form. The letters of an
     * established act name that is introduced after its title, such as {@code r.o.d.o.}, keep the
     * catalog's name instead.
     *
     * @param written the author's abbreviation
     * @return the same letters in canonical notation
     */
    public static String canonical(String written) {
        return EstablishedAct.spelling(written).filter(EstablishedAct::introduced)
            .map(EstablishedAct::name).orElseGet(() -> lowercaseDotted(written));
    }

    private static String lowercaseDotted(String written) {
        return written.toLowerCase(Locale.ROOT).codePoints().filter(Character::isLetter)
            .mapToObj(letter -> Character.toString(letter) + ".").collect(Collectors.joining());
    }

    /**
     * Reads only a candidate immediately following the specified reference end.
     *
     * @param end the exclusive end of the unit reference
     * @return the candidate with its original offsets, if directly adjacent through whitespace
     */
    public Optional<MatchResult> after(int end) {
        return FOLLOWING.matcher(this.text()).region(end, this.text().length()).results().findFirst();
    }

    /**
     * Distinguishes an abbreviation's final period from independent sentence punctuation.
     *
     * @return whether the text ends in a recognizable abbreviation
     */
    public boolean endsHere() {
        return ENDING.matcher(this.text()).find();
    }
}
