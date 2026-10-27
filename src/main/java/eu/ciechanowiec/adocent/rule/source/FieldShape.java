package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.MarkerWording;
import eu.ciechanowiec.adocent.host.CarriedJson;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.rule.wording.DurationNotation;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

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
     * Nonblank wording, which is the shape of a field the reader only reads.
     */
    TEXT("(?sU).*\\S.*"),

    /**
     * A date whose precision follows what the source itself states.
     */
    PARTIAL_DATE(""),

    /**
     * A year on its own.
     */
    YEAR("\\d{4}"),

    /**
     * The monospaced path of an archived source.
     */
    PATH("`[^`]+`"),

    /**
     * The monospaced literal of a digest.
     */
    DIGEST("`\\+[0-9a-fA-F]{64}\\+`"),

    /**
     * A web address.
     */
    ADDRESS("https?://\\S+"),

    /**
     * The standing of an artifact, with room for an elaboration after it.
     */
    STANDING(""),

    /**
     * An electronic mail address, optionally introduced by the name behind it.
     */
    MAILBOX(
        "(?:[^<>]+<[^\\s<>@]+@[^\\s<>@]+\\.[^\\s<>@]+>|[^\\s<>@]+@[^\\s<>@]+\\.[^\\s<>@]+)"
    ),

    /**
     * A date and the time of day on it.
     */
    MOMENT(""),

    /**
     * An elapsed amount of time with explicit units.
     */
    DURATION(""),

    /**
     * A legal form scoped to the declared source type.
     */
    LEGAL_FORM(""),

    /**
     * The legal force status of an act, independent of draft standing.
     */
    ACT_STANDING(""),

    /**
     * The legal character of an act.
     */
    ACT_CHARACTER(""),

    /**
     * Judicial or administrative finality.
     */
    FINALITY(""),

    /**
     * One official journal address.
     */
    PROMULGATION(""),

    /**
     * Official journal addresses separated by semicolons.
     */
    PROMULGATION_LIST(""),

    /**
     * A Polish European Legislation Identifier.
     */
    ELI(""),

    /**
     * A CELEX identifier.
     */
    CELEX(""),

    /**
     * A European Case Law Identifier.
     */
    ECLI(""),

    /**
     * A court signature in its instrument-defined grammar.
     */
    CASE_SIGNATURE("");

    private static final JsonNode SHAPES = new CarriedJson("source-records").parsed().get("shapes");

    private final Pattern written;

    FieldShape(String written) {
        this.written = Pattern.compile(written);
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
            case DURATION -> DurationNotation.accepts(value);
            case STANDING -> Stream.of(MarkerWording.STATUS_DRAFT, MarkerWording.STATUS_FINAL)
                .anyMatch(term -> WordingCatalog.carried().prefix(term, value.toString()).isPresent());
            case PARTIAL_DATE -> DateNotation.partial(value, language);
            case MOMENT -> DateNotation.moment(value, language);
            case LEGAL_FORM, ACT_STANDING, ACT_CHARACTER, FINALITY, PROMULGATION, PROMULGATION_LIST,
                ELI, CELEX, ECLI, CASE_SIGNATURE -> new LegalFieldShape(this).fits(value, language);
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
            case PARTIAL_DATE -> "a date written as %s, %s or a four-digit year"
                .formatted(DateNotation.fullExample(language), DateNotation.monthExample(language));
            case MOMENT -> "a named-month date and time, such as %s 17:00 UTC, with an explicit time zone"
                .formatted(DateNotation.fullExample(language));
            case STANDING -> "%s or %s, with an elaboration allowed after it".formatted(
                WordingCatalog.carried().text(MarkerWording.STATUS_DRAFT, language),
                WordingCatalog.carried().text(MarkerWording.STATUS_FINAL, language)
            );
            default -> SHAPES.get(this.identifier()).get("expected").asString();
        };
    }

    String identifier() {
        return this.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
