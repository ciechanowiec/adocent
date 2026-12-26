package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.facts.Language;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Localizes authored source-section headings and date fields in shared structural examples.
 *
 * <p>Titles, quoted evidence and archive bytes retain their original wording. Field keys keep their
 * accepted aliases so the structural tests continue to exercise their original input shapes.
 *
 * @param language the language of the test invocation
 */
public record NativeRecords(Language language) {

    private static final Pattern HEADING = Pattern.compile("(?m)^(=+) Sources$");

    private static final Pattern DATE = Pattern.compile(
        "(?m)^(?<field>(?:Date|Accessed|Request of|Held on|Sent on|Published on|Concluded on)::\\h*)"
            + "(?<value>[0-9]{1,2} [A-Z][a-z]+ [0-9]{4})"
    );

    private static final DateTimeFormatter ENGLISH = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH);

    private static final DateTimeFormatter POLISH = DateTimeFormatter.ofPattern(
        "d MMMM uuuu 'r.'", Locale.forLanguageTag("pl")
    );

    /**
     * Supplies the language-specific notation without changing the shared source structure.
     *
     * @param written the authored example
     * @return the source in the invocation's language
     */
    public String text(CharSequence written) {
        return this.language() == Language.ENGLISH ? written.toString()
            : DATE.matcher(HEADING.matcher(written).replaceAll("$1 Źródła")).replaceAll(NativeRecords::date);
    }

    private static String date(MatchResult match) {
        try {
            return match.group("field") + LocalDate.parse(match.group("value"), ENGLISH).format(POLISH);
        } catch (DateTimeParseException _) {
            // An intentionally malformed date remains malformed in a negative schema example.
            return match.group();
        }
    }
}
