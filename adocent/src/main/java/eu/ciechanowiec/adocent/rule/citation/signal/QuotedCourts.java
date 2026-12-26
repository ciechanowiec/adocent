package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.notation.CourtAbbreviation;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Quoted evidence read with every court abbreviation it writes standing also for the court's name.
 *
 * <p>A source names a court by its abbreviation as often as by its name, and the two name the same
 * court. A claim that writes the name therefore rests on a quote that writes the abbreviation, so a
 * word of the name, such as the {@code Najwyższy} of {@code Sąd Najwyższy}, is supported wherever the
 * quote writes {@code SN}. The abbreviations and names are those of the legal source catalog.
 *
 * @param text the verbatim quotation
 */
record QuotedCourts(CharSequence text) {

    private static final List<Abbreviated> COURTS = LegalSourceCatalog.courtAbbreviations().stream()
        .map(Abbreviated::of).toList();

    /**
     * Gives the quotation followed by the full name of each court it writes by an abbreviation.
     *
     * @return the quotation, then one line for each such name
     */
    String named() {
        return COURTS.stream().filter(court -> court.written().matcher(this.text()).find())
            .map(court -> "\n" + court.name()).collect(Collectors.joining("", this.text().toString(), ""));
    }

    private record Abbreviated(Pattern written, String name) {

        private static Abbreviated of(CourtAbbreviation court) {
            return new Abbreviated(
                Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(court.abbreviation()) + "(?![\\p{L}\\p{N}_])"),
                court.name()
            );
        }
    }
}
