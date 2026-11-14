package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.FindingWording;
import eu.ciechanowiec.adocent.facts.FixedWording;
import eu.ciechanowiec.adocent.facts.LegalProseWording;
import eu.ciechanowiec.adocent.facts.LocatorWord;
import eu.ciechanowiec.adocent.facts.MarkerWording;
import eu.ciechanowiec.adocent.facts.RenderLabel;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * The fixed labels, markers and keywords the wording catalog must define.
 */
@UtilityClass
final class FixedTerms {

    static List<FixedWording> all() {
        return Stream.concat(
            Stream.<FixedWording[]>of(
                MarkerWording.values(), LocatorWord.values(), RenderLabel.values(), LegalProseWording.values()
            ).flatMap(Arrays::stream),
            FindingWording.all().stream()
        ).toList();
    }
}
