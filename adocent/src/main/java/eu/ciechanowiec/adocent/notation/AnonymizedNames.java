package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Anonymized names shared by the checks that would otherwise read them as words or sentence ends.
 *
 * <p>A published ruling or decision replaces a person, a company or a place with initials, as in
 * {@code W. A.}, {@code J.K.}, {@code Jan K.} or {@code Gmina Ł.}, and an address or a name with the
 * marker {@code (...)}. An initial is one capital letter and a period standing as a word of its own.
 * Initials written together, with or without a space, form one run, as in {@code W. A.} or {@code J.K.}.
 * A digit or a letter after the period makes no initial, so {@code V.565.75.2017.GH} stays one
 * identifier. A run followed by a lowercase word continues its sentence, because a sentence never
 * opens lowercase.
 *
 * @param text the original wording
 */
public record AnonymizedNames(CharSequence text) {

    private static final String INITIALS = "(?<![\\p{L}\\p{N}_.])\\p{Lu}\\.(?:\\s?\\p{Lu}\\.)*+(?![\\p{L}\\p{N}_])";

    private static final String MARKER = "\\((?:\\.\\.\\.|\\x{2026})\\)";

    private static final Pattern RUN = Pattern.compile("(?U)" + INITIALS);

    private static final Pattern CONTINUED = Pattern.compile("(?U)" + INITIALS + "\\s+\\p{Ll}");

    private static final Pattern MARKED = Pattern.compile(MARKER);

    private static final Pattern NAMING = Pattern.compile("(?U)(?:" + INITIALS + "|" + MARKER + ")\\s+$");

    /**
     * Reads every run of initials.
     *
     * @return the runs at their original offsets
     */
    public List<MatchResult> initials() {
        return RUN.matcher(this.text()).results().toList();
    }

    /**
     * Reads every run of initials followed by a lowercase word, together with the first letter of
     * that word.
     *
     * @return the continued runs at their original offsets, each ending after the lowercase letter
     */
    public List<MatchResult> continuations() {
        return CONTINUED.matcher(this.text()).results().toList();
    }

    /**
     * Says whether an anonymization marker holds the whole range.
     *
     * @param start the opening offset
     * @param end   the exclusive closing offset
     * @return whether a marker contains the range
     */
    public boolean marks(int start, int end) {
        return MARKED.matcher(this.text()).results().anyMatch(match -> match.start() <= start && end <= match.end());
    }

    /**
     * Says whether the wording ends in an initial or a marker and the whitespace after it, so that the
     * word that follows completes an anonymized name, as {@code Sp. z o.o.} does in {@code O. Sp. z o.o.}.
     *
     * @param before the wording up to the candidate
     * @return whether an anonymized name stands directly before the candidate
     */
    public static boolean endsIn(CharSequence before) {
        return NAMING.matcher(before).find();
    }
}
