package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A European Union case number in English text is written as plain text, never as code.
 */
class CaseNumberTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            The Court of Justice answered the question in `C-106/16`.|C-106/16|47
            The General Court ruled on the appeal in `+T-646/16 P-RENV-RX+`.|T-646/16 P-RENV-RX|42
            The referring court cites ``C-311/18`` throughout.|C-311/18|27
            The Court ruled so.footnote:[See `C-106/16`.]|C-106/16|34
            == Ruling in `C-106/16`|C-106/16|14
            """
    )
    void reportsAMonospacedCaseNumberWithItsPlainForm(
        String body, String plain, int column, @TempDir Path root
    ) {
        List<Finding> found = new LanguageText(root, Language.ENGLISH).checked(new CaseNumber(), body);
        assertEquals(1, found.size(), found.toString());
        assertEquals(
            "Write the case number '%s' as plain text, without monospace".formatted(plain), found.getFirst().message()
        );
        assertEquals(Optional.of(plain), found.getFirst().replacement());
        assertEquals(column, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The Court of Justice answered the question in C-106/16.",
            "The manual shows the notation `judgment of 25 October 2017 in C-106/16` as an example.",
            "The Polish court decided the case `III CZP 74/18` under national law.",
            "The field `C-106` names no case.",
            "The token `C-106/16x` is a build label.",
            "The vendor calls it a \"`C-106/16`\" release.",
            "[source,text]\n----\nThe Court decided `C-106/16`.\n----",
            "[quote]\n____\nThe Court decided `C-106/16`.\n____",
            "// The Court decided `C-106/16`."
        }
    )
    void leavesPlainNumbersExamplesAndOtherCodeAlone(String body, @TempDir Path root) {
        assertEquals(List.of(), new LanguageText(root, Language.ENGLISH).checked(new CaseNumber(), body), body);
    }
}
