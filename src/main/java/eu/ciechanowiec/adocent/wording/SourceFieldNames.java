package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.term.AccessField;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.CorrespondenceField;
import eu.ciechanowiec.adocent.facts.term.DocumentField;
import eu.ciechanowiec.adocent.facts.term.LegalField;
import eu.ciechanowiec.adocent.facts.term.PublicationField;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.facts.term.TechnicalField;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * The source-field identities the wording catalog must define.
 */
@UtilityClass
final class SourceFieldNames {

    static List<SourceFieldName> all() {
        return Stream.<SourceFieldName[]>of(
            CommonField.values(), AccessField.values(), CorrespondenceField.values(), PublicationField.values(),
            DocumentField.values(), TechnicalField.values(), LegalField.values()
        ).flatMap(Arrays::stream).toList();
    }
}
