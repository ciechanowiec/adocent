package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.notation.LegalForm;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import java.util.List;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * Legal wording identities declared by the packaged source-record contract.
 */
@UtilityClass
final class LegalTerms {

    static List<LegalValue> all() {
        return Stream.concat(
            LegalSourceCatalog.forms().stream().map(LegalForm::value), LegalSourceCatalog.values().stream()
        ).toList();
    }
}
