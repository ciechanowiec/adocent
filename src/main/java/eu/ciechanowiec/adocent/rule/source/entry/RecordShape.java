package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import eu.ciechanowiec.adocent.wording.WrittenTerm;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A field shape interpreted in the legal form and issuing body of its record.
 *
 * @param shape        the declared field shape
 * @param sourceRecord the enclosing source
 */
public record RecordShape(FieldShape shape, LegalRecord sourceRecord) {

    /**
     * Tells whether a value fits: one of the values the record controls, when it controls any, and
     * otherwise the shape.
     *
     * @param value    the written value
     * @param language the language of the document
     * @return whether the value fits
     */
    public boolean fits(CharSequence value, Language language) {
        return this.sourceRecord().fits(this.shape(), value, language);
    }

    /**
     * Words what the shape expects, naming the controlled values when the record declares any.
     *
     * @param language the language of the document
     * @return the expected value as a finding words it
     */
    public String expected(Language language) {
        List<LegalValue> values = this.sourceRecord().values(this.shape());
        return values.isEmpty() ? this.shape().expected(language) : values.stream()
            .map(value -> WordingCatalog.carried().text(value, language)).collect(Collectors.joining(", "));
    }

    /**
     * Words the repair of a controlled value written in the spelling of another language.
     *
     * @param value    the written value
     * @param language the language of the document
     * @return the repair, none when the value is spelled canonically or names no controlled value
     */
    public Optional<String> wording(String value, Language language) {
        return WordingCatalog.carried().find(this.sourceRecord().values(this.shape()), value)
            .flatMap(term -> new WrittenTerm(term, value).problem(language));
    }
}
