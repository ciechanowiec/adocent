package eu.ciechanowiec.adocent.languagetool;

import java.util.Set;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * A unit symbol written after the number it measures.
 *
 * <p>A symbol such as {@code nm} in {@code 254 nm} is the standard notation of a unit rather than a
 * misspelled word, and a spelling rule objects to it because no dictionary holds it as a word, or the
 * Polish rule about mixed case objects to a symbol such as {@code GPa}. The
 * objection is dropped when the symbol stands right after a digit and one space or no-break space.
 * The same letters anywhere else, as in {@code the nm value}, are read as a word and keep it. The
 * sentence is read as a reader is shown it, so a symbol written as the text of a link after its
 * number counts as standing after that number.
 */
@UtilityClass
public final class UnitSymbol {

    private static final Set<String> SPELLERS = Set.of(
        "MORFOLOGIK_RULE_EN_US", "MORFOLOGIK_RULE_PL_PL", "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER"
    );

    /*
     * The micro sign and the Greek small letter mu both stand for the prefix micro, so the
     * micrometre and the microgram are listed with each.
     */
    private static final Set<String> SYMBOLS = Set.of(
        "nm", "µm", "μm", "mm", "cm", "m", "km", "µg", "μg", "mg", "g", "kg", "ml", "l", "ns", "ms", "s", "min",
        "h", "d", "Hz", "kHz", "MHz", "GHz", "B", "kB", "MB", "GB", "TB", "kPa", "MPa", "GPa", "W/mK"
    );

    /*
     * A spelling rule may object to the last part of a compound symbol alone, as to mK in W/mK, so the
     * symbol is read back to where it starts.
     */
    private static final Pattern SYMBOL_PART = Pattern.compile("[\\p{L}/]");

    private static final Pattern MEASURED = Pattern.compile("\\p{Nd}(?: |\\x{A0}|\\{nbsp})$");

    /**
     * Keeps a match unless it is a spelling objection to a unit symbol after a number.
     *
     * @param shown the sentence as a reader is shown it
     * @param match the LanguageTool match to judge, located on that sentence
     * @return whether the match remains a finding
     */
    public static boolean keeps(String shown, RuleMatch match) {
        int to = Math.min(match.getToPos(), shown.length());
        int from = Math.min(match.getFromPos(), to);
        while (from > 0 && SYMBOL_PART.matcher(shown.substring(from - 1, from)).matches()) {
            from -= 1;
        }
        return !SPELLERS.contains(match.getRule().getId()) || !SYMBOLS.contains(shown.substring(from, to))
            || !MEASURED.matcher(shown.substring(0, from)).find();
    }
}
