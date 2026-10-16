package eu.ciechanowiec.adocent.rule.citation;

import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One language-specific scope word outside the shared count, universal and superlative recognition.
 *
 * <p>A trailing asterisk declares an inflected stem. Every matched form retains the stem's identity
 * and its own source coordinates. These terms keep their existing language-specific comparison.
 *
 * @param name    the identity under which every inflection is compared
 * @param written the bounded expression matching the word or stem
 */
record ClaimSignal(String name, Pattern written) {

    private static final String STEM = "*";

    static ClaimSignal of(String entry) {
        boolean stem = entry.endsWith(STEM);
        String bare = stem ? entry.substring(0, entry.length() - STEM.length()) : entry;
        return new ClaimSignal(
            bare,
            Pattern.compile(
                "\\b" + Pattern.quote(bare) + (stem ? "\\p{L}*" : "") + "(?![\\p{L}\\p{N}_])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS
            )
        );
    }

    Stream<SignalMatch> in(CharSequence text) {
        return this.written().matcher(text).results()
            .map(match -> new SignalMatch(this.name(), match.start(), match.end() - match.start()));
    }
}
