package eu.ciechanowiec.adocent.notation;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Catalog-backed statutory references, also readable without a trailing act abbreviation.
 *
 * <p>The reading retains malformed notation so the author-facing rule can explain its repair.
 * A source locator can use the same typed spans and demand complete coverage of its input.
 *
 * @param text the original source wording
 */
public record LegalReferenceGrammar(String text) {

    /**
     * Reads each statutory label and the designations it governs.
     *
     * @return the unit spans in source order
     */
    public List<LegalUnitSpan> units() {
        return PolishLegalNotation.units().stream().flatMap(
            unit -> pattern(unit).matcher(this.text()).results().map(match -> new LegalUnitSpan(unit, match))
        ).sorted(Comparator.comparingInt(span -> span.match().start())).toList();
    }

    private static Pattern pattern(LegalUnit unit) {
        return Pattern.compile(
            "(?U)(?<![\\p{L}\\p{N}_])(?<label>" + unit.labelPattern() + ")"
                + (Character.isLetter(unit.keyword().charAt(unit.keyword().length() - 1)) ? "(?!\\p{L})" : "")
                + "\\s*(?<designation>" + LegalDesignation.ATOM
                + "(?:" + LegalDesignation.CONTINUATION + LegalDesignation.ATOM + ")*)"
        );
    }
}
