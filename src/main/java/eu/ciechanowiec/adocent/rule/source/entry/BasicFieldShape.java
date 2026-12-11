package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.rule.wording.DurationNotation;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The shape a field value is written in.
 *
 * <p>A field of a bibliography entry is an identity the reader acts on: a date that is looked up, an
 * address that is opened, a digest that pins bytes. A value outside the shape its key requires is
 * therefore not merely untidy - it is an identity nothing can be done with, so each key names the
 * shape its value takes and the value is read against it.
 */
public enum BasicFieldShape implements FieldShape {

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
    DURATION("");

    private final Pattern written;

    BasicFieldShape(String written) {
        this.written = Pattern.compile(written);
    }

    /**
     * Says whether a value is written in this shape.
     *
     * @param value    the value to read
     * @param language the document's language
     * @return whether the whole value matches the shape
     */
    @Override
    public boolean fits(CharSequence value, Language language) {
        return switch (this) {
            case DURATION -> DurationNotation.accepts(value);
            case STANDING -> Stream.of(MarkerWording.STATUS_DRAFT, MarkerWording.STATUS_FINAL)
                .anyMatch(term -> WordingCatalog.carried().prefix(term, value.toString()).isPresent());
            case PARTIAL_DATE -> DateNotation.typed(value, language);
            case MOMENT -> DateNotation.typedMoment(value, language);
            default -> this.written.matcher(value).matches();
        };
    }

    /**
     * Says what the shape asks a value to be.
     *
     * @param language the document's language
     * @return the wording a finding names the shape with
     */
    @Override
    public String expected(Language language) {
        return switch (this) {
            case PARTIAL_DATE -> this.formatted(
                language, DateNotation.fullExample(language), DateNotation.monthExample(language)
            );
            case MOMENT -> this.formatted(language, DateNotation.fullExample(language));
            case STANDING -> this.formatted(
                language, WordingCatalog.carried().text(MarkerWording.STATUS_DRAFT, language),
                WordingCatalog.carried().text(MarkerWording.STATUS_FINAL, language)
            );
            default -> FieldShape.super.expected(language);
        };
    }

    private String formatted(Language language, Object... arguments) {
        return WordingCatalog.carried().formatted(SourceRecords.expected(this.identifier()), language, arguments);
    }
}
