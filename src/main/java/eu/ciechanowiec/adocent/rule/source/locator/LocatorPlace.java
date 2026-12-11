package eu.ciechanowiec.adocent.rule.source.locator;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Optional;

/**
 * A place in a source, named the way a locator of the checked text writes it.
 *
 * <p>Two places are the same place when they name the same unit at the same position, so a list of
 * places can leave out the ones it already names before any language is known.
 *
 * @param sheet the worksheet the place lies on, for a place in a workbook
 * @param unit  the word of the unit the place is counted in
 * @param at    the number, range, cell or quoted name of the place
 */
public record LocatorPlace(Optional<String> sheet, LocatorWord unit, String at) implements Worded {

    /**
     * Names a place of a source that has no worksheets.
     *
     * @param unit the word of the unit the place is counted in
     * @param at   the number, range or quoted name of the place
     * @return the place
     */
    public static LocatorPlace of(LocatorWord unit, String at) {
        return new LocatorPlace(Optional.empty(), unit, at);
    }

    @Override
    public String in(Language language) {
        WordingCatalog wording = WordingCatalog.carried();
        String within = this.sheet()
            .map(name -> "%s %s, ".formatted(wording.text(LocatorWord.SHEET, language), name))
            .orElse("");
        return "%s%s %s".formatted(within, wording.text(this.unit(), language), this.at());
    }
}
