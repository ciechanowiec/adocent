package eu.ciechanowiec.adocent.rule.source.act;

import eu.ciechanowiec.adocent.notation.LegalOrdinal;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.source.search.SuperscriptText;

/**
 * One statutory heading's unit kind and designation, preserving inserted-number identity.
 *
 * @param unit        the catalog unit
 * @param designation the source designation in caret notation
 */
record ActLabel(LegalUnit unit, String designation) {

    static ActLabel of(String keyword, String designation) {
        return new ActLabel(
            PolishLegalNotation.units().stream().filter(unit -> unit.keyword().equals(keyword)).findFirst()
                .orElseThrow(),
            SuperscriptText.marked(designation)
        );
    }

    String described() {
        return this.unit().keyword() + " " + this.designation();
    }

    boolean names(String designation) {
        return identity(this.designation()).equals(identity(designation));
    }

    private static String identity(String designation) {
        return LegalOrdinal.number(designation).map(String::valueOf).orElse(designation);
    }
}
