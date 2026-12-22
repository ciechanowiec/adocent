package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The answer about every position of a text is the one a reading of the text cut off there gives.
 */
class ParagraphBoundariesTest {

    private static final Pattern BOUNDARY = Pattern.compile(
        "\\n\\h*\\n|(?m)^(?:[.*]+ |={1,6} )|(?m)^(?:\\+|\\|===)\\h*$"
    );

    @ParameterizedTest
    @ValueSource(
        strings = {
            "",
            "One paragraph without a boundary.",
            "First.\n\nSecond.\n \t\nThird.",
            "First.\n\n\nSecond.\n\n\n\nThird.",
            ". One\n.. Two\n* Three\n= Title\n======= Seven",
            "|===\n| One\n| Two\n| Three\n|===\nAfter.",
            "|===  \n| One\n+\nAttached.\n+ added\n|===x",
            "Item.\n+\nAttached.\n+",
            "First.\r\n\r\nSecond.\r\n+\r\nThird.",
            "\n\nOpening.\n+  \n\n. Closing"
        }
    )
    void answersAsTheTextCutOffAtThePositionDoes(String text) {
        ParagraphBoundaries boundaries = ParagraphBoundaries.of(text);
        List<Integer> cutOff = IntStream.rangeClosed(0, text.length()).map(position -> last(text, position)).boxed()
            .toList();
        List<Integer> read = IntStream.rangeClosed(0, text.length()).map(boundaries::before).boxed().toList();
        assertEquals(cutOff, read);
    }

    private static int last(String text, int position) {
        return BOUNDARY.matcher(text.substring(0, position)).results().mapToInt(MatchResult::end).max().orElse(0);
    }
}
