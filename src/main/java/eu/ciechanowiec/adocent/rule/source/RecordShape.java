package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.LegalValue;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import eu.ciechanowiec.adocent.wording.WrittenTerm;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A field shape interpreted in the legal form and issuing body of its record.
 *
 * @param shape  the declared field shape
 * @param record the enclosing source
 */
record RecordShape(FieldShape shape, LegalRecord record) {

    boolean fits(CharSequence value, Language language) {
        return this.record().fits(this.shape(), value, language);
    }

    String expected(Language language) {
        List<LegalValue> values = this.record().values(this.shape());
        return values.isEmpty() ? this.shape().expected(language) : values.stream()
            .map(value -> WordingCatalog.carried().text(value, language)).collect(Collectors.joining(", "));
    }

    Optional<String> wording(String value, Language language) {
        return WordingCatalog.carried().find(this.record().values(this.shape()), value)
            .flatMap(term -> new WrittenTerm(term, value).problem(language));
    }
}
