package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.FixedWording;
import eu.ciechanowiec.adocent.facts.LocatorWord;
import eu.ciechanowiec.adocent.facts.MarkerWording;
import eu.ciechanowiec.adocent.facts.RenderLabel;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * The fixed labels, markers and keywords the wording catalog must define.
 */
record FixedTerms() {

    List<FixedWording> all() {
        return Stream.<FixedWording[]>of(
            MarkerWording.values(), LocatorWord.values(), RenderLabel.values()
        ).flatMap(Arrays::stream).toList();
    }
}
