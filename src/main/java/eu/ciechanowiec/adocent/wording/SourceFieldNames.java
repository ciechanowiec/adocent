package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.AccessField;
import eu.ciechanowiec.adocent.facts.CommonField;
import eu.ciechanowiec.adocent.facts.CorrespondenceField;
import eu.ciechanowiec.adocent.facts.DocumentField;
import eu.ciechanowiec.adocent.facts.LegalField;
import eu.ciechanowiec.adocent.facts.PublicationField;
import eu.ciechanowiec.adocent.facts.SourceFieldName;
import eu.ciechanowiec.adocent.facts.TechnicalField;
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
