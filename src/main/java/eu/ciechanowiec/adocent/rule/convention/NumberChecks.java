package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * The convention rules that read how a quantity is notated.
 *
 * <p>They are assembled apart from the rules about dates and about sentences so that no one type
 * has to name all the convention rules. What holds them together is that each of them reads the
 * notation a document writes a quantity in rather than the quantity itself: a unit, an amount of
 * money, the grouping and decimal separator of a number, a number repeated in words, a decimal, and
 * a calculation written out with its result.
 */
@UtilityClass
final class NumberChecks {

    /**
     * Gives the rules of this batch.
     *
     * @param vocabulary the project's declared spellings
     * @return the rules, each ready to read a document
     */
    static List<BuiltInCheck> all(Vocabulary vocabulary) {
        return List.of(
            new Units(),
            new Currency(),
            new NumberFormat(vocabulary),
            new AmountInWords(),
            new DecimalPlaces(),
            new Arithmetic()
        );
    }
}
