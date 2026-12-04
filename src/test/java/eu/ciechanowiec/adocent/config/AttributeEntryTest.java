package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AttributeEntryTest {

    @Test
    void readsTheNameAndTheValueOfAnEntryThatSetsAnAttribute() {
        assertEquals(Optional.of(new AttributeEntry("toc", "left", false)), AttributeEntry.read(":toc: left  "));
    }

    @Test
    void readsAnEntryWithoutAValueAsSettingTheEmptyValue() {
        assertEquals(Optional.of(new AttributeEntry("sectnums", "", false)), AttributeEntry.read(":sectnums:"));
    }

    @ParameterizedTest
    @ValueSource(strings = {":!example-caption:", ":example-caption!:", ":!example-caption!:"})
    void readsAnExclamationMarkOnEitherSideOfTheNameAsUnsettingTheAttribute(String line) {
        assertEquals(Optional.of(new AttributeEntry("example-caption", "", true)), AttributeEntry.read(line));
    }

    @Test
    void readsTheNameInLowerCaseAndKeepsTheValueAsWritten() {
        assertEquals(
            Optional.of(new AttributeEntry("source-highlighter", "Rouge", false)),
            AttributeEntry.read(":Source-Highlighter:\tRouge")
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            " :toc: left", ":toc:left", "toc: left", ":-toc: left", ":: left", "== Alpha", "",
            "ifdef::backend-html5[:toc: left]"
        }
    )
    void readsNothingFromALineThatIsNoAttributeEntry(String line) {
        assertEquals(Optional.empty(), AttributeEntry.read(line));
    }
}
