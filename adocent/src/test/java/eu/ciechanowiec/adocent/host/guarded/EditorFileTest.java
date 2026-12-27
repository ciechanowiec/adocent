package eu.ciechanowiec.adocent.host.guarded;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EditorFileTest {

    private static final String DOCUMENT = "README.adoc";

    @ParameterizedTest
    @CsvSource(
        {
            "root = true, [*], true",
            "ROOT=True, [*], true",
            "root = false, [*], false",
            "# root = true, [*], false",
            "[*], root = true, false"
        }
    )
    void isTopmostOnlyWhenItSaysSoBeforeItsFirstSection(String first, String second, boolean topmost) {
        assertEquals(topmost, new EditorFile(List.of(first, second)).topmost());
    }

    @Test
    void letsALaterSectionDecide() {
        EditorFile file = new EditorFile(
            List.of(
                "[*]", "indent_size = 2", "charset = UTF-8", "[*.adoc]", "Indent_Size = 4", "[*.md]", "indent_size = 8"
            )
        );
        assertEquals(Map.of("indent_size", "4", "charset", "utf-8"), file.settings(DOCUMENT));
    }

    @Test
    void passesOverLinesThatSayNothing() {
        EditorFile file = new EditorFile(
            List.of("indent_size = 8", "", "  [*]  ", "# indent_size = 2", "; indent_size = 2", "indent_size", "= 2")
        );
        assertEquals(Map.of(), file.settings(DOCUMENT));
    }
}
