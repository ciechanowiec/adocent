package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.PolishText;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How a corpus rule reads wording written in italics.
 *
 * <p>Italics give a phrase no exemption, so a corpus entry written between valid single or double
 * italic delimiters is reported at the columns of its words. Both kinds of corpus, plain and with a
 * replacement, read the delimiters this way. An escaped or inner underscore opens no italics and
 * still joins the word it stands in.
 */
class ItalicWordingTest {

    @TempDir
    private Path root;

    static Stream<Arguments> italic() {
        return Stream.of(
            Arguments.of(new TooWordy(), "_w dniu dzisiejszym_ system działa szybciej.", 2),
            Arguments.of(new TooWordy(), "__w dniu dzisiejszym__ system działa szybciej.", 3),
            Arguments.of(new Formal(), "_Niniejsza_ umowa obowiązuje od podpisania.", 2)
        );
    }

    @ParameterizedTest
    @MethodSource("italic")
    void reportsACorpusEntryWrittenInItalicsAtItsWords(BuiltInCheck check, String text, int column) {
        List<Finding> found = new PolishText(this.root).checked(check, text);
        assertEquals(1, found.size(), text);
        assertEquals(column, found.getFirst().span().startColumn(), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\_w dniu dzisiejszym_ system działa.", "plik_w dniu dzisiejszym_ system działa."})
    void readsAnUnderscoreThatOpensNoItalicsAsPartOfTheWord(String text) {
        assertEquals(List.of(), new PolishText(this.root).checked(new TooWordy(), text), text);
    }
}
