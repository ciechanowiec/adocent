package eu.ciechanowiec.adocent.rule.markup.code;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Every markup rule about a mark inside or around a monospaced span.
 *
 * <p>The batch exists so that no one type has to name every markup rule.
 */
@UtilityClass
public final class CodeMarkChecks {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public static List<BuiltInCheck> all() {
        return List.of(
            new CodedComma(), new CodeInItalics(), new AsteriskInCode(), new HashInCode(), new UnderscoreInCode(),
            new PlusDelimiterInCode()
        );
    }
}
