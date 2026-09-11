package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import java.util.regex.Pattern;

/**
 * The shape a field value is written in.
 *
 * <p>A field of a bibliography entry is an identity the reader acts on: a date that is looked up, an
 * address that is opened, a digest that pins bytes. A value outside the shape its key requires is
 * therefore not merely untidy - it is an identity nothing can be done with, so each key names the
 * shape its value takes and the value is read against it.
 */
enum FieldShape {

    /**
     * Any wording at all, which is the shape of a field the reader only reads.
     */
    TEXT("(?s).*", "text"),

    /**
     * A full date.
     */
    DATE("", "a named-month date"),

    /**
     * A date whose precision follows what the source itself states.
     */
    PARTIAL_DATE("", "a named-month date, month and year, or year"),

    /**
     * A year on its own.
     */
    YEAR("\\d{4}", "a year written YYYY"),

    /**
     * The monospaced path of an archived source.
     */
    PATH(
        "`(?:[^`\\s]*/)?\\.adocent/resources/sources/[^`]+`",
        "a monospaced path under .adocent/resources/sources/"
    ),

    /**
     * The monospaced literal of a digest.
     */
    DIGEST("`\\+[0-9a-fA-F]{64}\\+`", "a monospaced literal of 64 hexadecimal digits"),

    /**
     * A web address.
     */
    ADDRESS("https?://\\S+", "an http or https address"),

    /**
     * The standing of an artifact, with room for an elaboration after it.
     */
    STANDING("(?s)(?:draft|final)\\b.*", "draft or final, with an elaboration allowed after it"),

    /**
     * An electronic mail address, optionally introduced by the name behind it.
     */
    MAILBOX(
        "(?:[^<>]+<[^\\s<>@]+@[^\\s<>@]+\\.[^\\s<>@]+>|[^\\s<>@]+@[^\\s<>@]+\\.[^\\s<>@]+)",
        "an email address, optionally written as Name <address>"
    ),

    /**
     * A date and the time of day on it.
     */
    MOMENT("", "a named-month date and time");

    private final Pattern written;

    private final String expected;

    FieldShape(String written, String expected) {
        this.written = Pattern.compile(written);
        this.expected = expected;
    }

    /**
     * Says whether a value is written in this shape.
     *
     * @param value    the value to read
     * @param language the document's language
     * @return whether the whole value matches the shape
     */
    boolean fits(CharSequence value, Language language) {
        return switch (this) {
            case DATE -> DateNotation.full(value, language);
            case PARTIAL_DATE -> DateNotation.partial(value, language);
            case MOMENT -> DateNotation.moment(value, language);
            default -> this.written.matcher(value).matches();
        };
    }

    /**
     * Says what the shape asks a value to be.
     *
     * @param language the document's language
     * @return the wording a finding names the shape with
     */
    String expected(Language language) {
        return switch (this) {
            case DATE -> "a date written as day, full month name and four-digit year, such as "
                + DateNotation.fullExample(language);
            case PARTIAL_DATE -> "a date written as %s, %s or a four-digit year"
                .formatted(DateNotation.fullExample(language), DateNotation.monthExample(language));
            case MOMENT -> "a named-month date and time, such as %s 17:00, with the time zone optional"
                .formatted(DateNotation.fullExample(language));
            default -> this.expected;
        };
    }
}
