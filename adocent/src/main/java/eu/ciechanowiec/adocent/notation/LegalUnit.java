package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One statutory unit and its catalog-owned position and designation grammar.
 *
 * @param keyword     the canonical label
 * @param order       the position in a reference, from the broadest unit to the narrowest
 * @param designation the named designation grammar
 * @param rejected    the label spellings replaced in author prose
 * @param forms       the other grammatical forms of a label written as a full word, which a reference
 *                    keeps in the case of its sentence, as {@code motywów} in {@code motywów 75 i 76}
 */
public record LegalUnit(
    String keyword, int order, String designation, List<RejectedUnitForm> rejected, List<String> forms
) {

    /**
     * Keeps the catalog value immutable.
     */
    public LegalUnit {
        rejected = List.copyOf(rejected);
        forms = List.copyOf(forms);
    }

    /**
     * Describes an abbreviated unit, whose label has one written form.
     *
     * @param keyword     the canonical label
     * @param order       the position in a reference, from the broadest unit to the narrowest
     * @param designation the named designation grammar
     * @param rejected    the label spellings replaced in author prose
     */
    public LegalUnit(String keyword, int order, String designation, List<RejectedUnitForm> rejected) {
        this(keyword, order, designation, rejected, List.of());
    }

    /**
     * Says whether the label is a full word that a reference writes in the case of its sentence.
     *
     * @return whether the catalog gives the label other grammatical forms
     */
    public boolean inflected() {
        return !this.forms().isEmpty();
    }

    /**
     * Includes rejected labels so a malformed reference remains recognizable.
     *
     * @return the pattern of the canonical label and its known alternatives
     */
    public String labelPattern() {
        if (this.inflected()) {
            return Stream.concat(Stream.of(this.keyword()), this.forms().stream()).map(
                form -> new RejectedUnitForm(form, this.keyword(), "full-word").labelPattern()
            ).collect(Collectors.joining("|", "(?:", ")"));
        }
        return Stream.concat(
            Stream.of(Pattern.quote(this.keyword())), this.rejected().stream().map(RejectedUnitForm::labelPattern)
        ).collect(Collectors.joining("|", "(?:", ")"));
    }

    /**
     * Checks one designation independently of its unit label.
     *
     * @param text the designation without a list separator
     * @return whether it follows this unit's grammar
     */
    public boolean accepts(String text) {
        return Pattern.compile(
            PolishLegalNotation.designationPattern(this.designation()), Pattern.UNICODE_CHARACTER_CLASS
        ).matcher(text).matches();
    }
}
