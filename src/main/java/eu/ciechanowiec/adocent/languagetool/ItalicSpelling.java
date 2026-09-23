package eu.ciechanowiec.adocent.languagetool;

import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.languagetool.rules.RuleMatch;

/**
 * Complete constrained italic spans whose source delimiters reached a spelling token.
 *
 * @param written the original sentence or heading
 */
record ItalicSpelling(String written) {

    private static final Pattern ITALIC = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_;:}\\\\])_([^_\\s](?:[^_\\r\\n]*[^_\\s])?)_(?![\\p{L}\\p{M}\\p{N}_])"
    );

    boolean touches(RuleMatch spelling) {
        return ITALIC.matcher(this.written()).results().anyMatch(italic -> touches(italic, spelling));
    }

    private static boolean touches(MatchResult italic, RuleMatch spelling) {
        boolean contained = italic.start() <= spelling.getFromPos() && spelling.getToPos() <= italic.end();
        boolean delimiter = spelling.getFromPos() < italic.start(1) || spelling.getToPos() > italic.end(1);
        return contained && delimiter;
    }
}
