package eu.ciechanowiec.adocent.convert.docx.writer.look;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * An emphasis is formatted by the role it carries.
 */
class FormattingTest {

    @Test
    void setsStrongAndBoldEmphasisInBold() {
        assertEquals(Formatting.STRONG, Formatting.emphasized(Optional.of("strong")));
        assertEquals(Formatting.STRONG, Formatting.emphasized(Optional.of("bold")));
    }

    @Test
    void strikesThroughAndUnderlinesByRole() {
        assertEquals(Formatting.STRIKEOUT, Formatting.emphasized(Optional.of("strikethrough")));
        assertEquals(Formatting.UNDERLINE, Formatting.emphasized(Optional.of("underline")));
    }

    @Test
    void setsEveryOtherRoleAndNoRoleInItalics() {
        assertEquals(Formatting.EMPHASIS, Formatting.emphasized(Optional.of("marked")));
        assertEquals(Formatting.EMPHASIS, Formatting.emphasized(Optional.empty()));
    }
}
