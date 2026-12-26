package eu.ciechanowiec.adocent.rule.source.quote;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Year equivalence in claims does not relax the archived quotation's exact wording.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteYearNotationTest {

    private static final String ARCHIVED = "Remont biblioteki zaplanowano na 2031r.";

    private final Language language;

    QuoteYearNotationTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @CsvSource({"2031r.,VERIFIED", "2031 r.,MISSING", "2031 rok.,MISSING", "2032r.,MISSING"})
    @SneakyThrows
    void comparesTheOriginalQuotationWithTheUnchangedArchive(String year, QuoteOutcome expected, @TempDir Path root) {
        Path archive = root.resolve(".adocent/resources/sources/library-plan.txt");
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, ARCHIVED);
        String source = """
            = Notes

            Remont biblioteki zaplanowano na 2031 rok.footnote:plan[<<library>>, line 1: "+%s+".]

            [[sources]]
            == Sources

            . [[library,Library plan]]_Library plan_
            [horizontal.source-fields]
            Type:: Report
            Archived as:: `.adocent/resources/sources/library-plan.txt`
            """.formatted("Remont biblioteki zaplanowano na " + year);
        List<QuoteOutcome> outcomes = new QuoteEvidence(new SourceWorkspace(root, this.language).reading(source))
            .checks()
            .stream().map(QuoteCheck::outcome).toList();
        assertEquals(List.of(expected), outcomes);
        assertEquals(ARCHIVED, Files.readString(archive));
    }
}
