package eu.ciechanowiec.adocent.rule.source;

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
record RecordShape(FieldShape shape, LegalRecord sourceRecord) {

    boolean fits(CharSequence value, Language language) {
        return this.sourceRecord().fits(this.shape(), value, language);
    }

    String expected(Language language) {
        List<LegalValue> values = this.sourceRecord().values(this.shape());
        return values.isEmpty() ? this.shape().expected(language) : values.stream()
            .map(value -> WordingCatalog.carried().text(value, language)).collect(Collectors.joining(", "));
    }

    Optional<String> wording(String value, Language language) {
        return WordingCatalog.carried().find(this.sourceRecord().values(this.shape()), value)
            .flatMap(term -> new WrittenTerm(term, value).problem(language));
    }
}
