package eu.ciechanowiec.adocent.document.bibliography;

import eu.ciechanowiec.adocent.document.inline.AnchorIdentifier;
import eu.ciechanowiec.adocent.document.inline.DelimitedQuote;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The original body of a citation, shared by citation checks and protected wording.
 *
 * @param body   the original footnote body
 * @param offset its expanded source offset
 */
public record CitationBody(String body, int offset) {

    private static final Pattern REFERENCE = Pattern.compile("^<<(" + AnchorIdentifier.TOKEN + ")(?:,[^>]*)?>>");
    private static final String SEPARATOR = ";";
    private static final String PERIOD = ".";
    private static final Pattern ITEMS = Pattern.compile(DelimitedQuote.EXPRESSION + "|;\\s+(?=<<)");

    /**
     * Resolves the opening reference against the document's actual source entries.
     *
     * @param sources the bibliography identifiers
     * @return whether this body starts a citation
     */
    public boolean citation(Set<String> sources) {
        return REFERENCE.matcher(payload(this.body())).results()
            .anyMatch(reference -> sources.contains(reference.group(1)));
    }

    /**
     * Retains original item text and protects separators inside citation quotations.
     *
     * @return the items in source order
     */
    public List<CitedItem> items() {
        String read = payload(this.body());
        int beginning = this.offset() + this.body().indexOf(read);
        List<CitedItem> items = new ArrayList<>();
        int previous = 0;
        for (MatchResult match : ITEMS.matcher(read).results().toList()) {
            if (match.group().startsWith(SEPARATOR)) {
                items.add(new CitedItem(read.substring(previous, match.start()), beginning + previous));
                previous = match.end();
            }
        }
        items.add(new CitedItem(read.substring(previous), beginning + previous));
        return List.copyOf(items);
    }

    private static String payload(String body) {
        String read = body.strip();
        String bare = WordingCatalog.carried().prefix(MarkerWording.INFERENCE, read)
            .map(prefix -> read.substring(prefix.length()).strip()).orElse(read);
        return bare.endsWith(PERIOD) ? bare.substring(0, bare.length() - 1).stripTrailing() : bare;
    }
}
