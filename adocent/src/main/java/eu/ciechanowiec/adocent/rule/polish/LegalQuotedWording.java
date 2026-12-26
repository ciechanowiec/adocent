package eu.ciechanowiec.adocent.rule.polish;

import java.util.regex.Pattern;

/**
 * Explicit quotations remain protected for legal checks that preserve all quoted wording.
 *
 * @param text the authored view with code, titles and language regions already protected
 */
record LegalQuotedWording(String text) {

    private static final Pattern QUOTED = Pattern.compile(
        "\"[^\"]*\"|\\u201e[^\\u201d\\u201c]*[\\u201d\\u201c]|\\u201c[^\\u201d]*\\u201d"
            + "|(?<![\\p{L}\\p{M}\\p{N}_])'[^']*'(?![\\p{L}\\p{M}\\p{N}_])"
            + "|[\\u2018\\u201a][^\\u2019]*\\u2019"
    );

    String masked() {
        return QUOTED.matcher(this.text()).replaceAll(match -> "\0".repeat(match.group().length()));
    }
}
