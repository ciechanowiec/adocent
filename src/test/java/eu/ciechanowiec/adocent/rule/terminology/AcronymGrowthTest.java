package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.WorkGrowth;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

@ParameterizedClass
@EnumSource(Language.class)
class AcronymGrowthTest {

    private static final int FEW_LINES = 300;

    private static final int MANY_LINES = 1200;

    private static final int PARAGRAPH = 10;

    /*
     * Four times the lines take about four times as long when each use is read on its own, and about
     * sixteen times as long when each use reads the whole document again.
     */
    private static final double LINEAR_GROWTH = 9;

    private static final Vocabulary NAMED = new Vocabulary(Set.of("Gross Domestic Ledger"));

    private final Language language;

    AcronymGrowthTest(Language language) {
        this.language = language;
    }

    @Test
    void readsTheUsesOfALongDocumentInTimeGrowingWithItsLength(@TempDir Path root) {
        double growth = WorkGrowth.ratio(lines -> this.reading(root, lines), FEW_LINES, MANY_LINES);
        assertTrue(
            growth < LINEAR_GROWTH,
            "Reading %d lines took %.1f times as long as %d".formatted(MANY_LINES, growth, FEW_LINES)
        );
    }

    @Test
    void acceptsEveryUseAfterTheExpansionOfALongDocument(@TempDir Path root) {
        assertEquals(List.of(), new Acronyms(NAMED).findings(this.parsed(root, MANY_LINES)));
    }

    private Runnable reading(Path root, int lines) {
        ParsedDocument parsed = this.parsed(root, lines);
        Acronyms acronyms = new Acronyms(NAMED);
        return () -> acronyms.findings(parsed);
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, int lines) {
        String uses = IntStream.range(0, lines)
            .mapToObj(line -> this.use(line) + (line % PARAGRAPH == PARAGRAPH - 1 ? "\n\n" : "\n"))
            .collect(Collectors.joining());
        Path input = root.resolve("notes-%d.adoc".formatted(lines));
        Files.writeString(input, "= Notes\n\n" + this.expansion() + "\n\n" + uses);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }

    private String expansion() {
        return this.language == Language.ENGLISH
            ? "The gross national income (GNI) rose." : "Dochód narodowy brutto (DNB) wzrósł.";
    }

    private String use(int line) {
        return (this.language == Language.ENGLISH ? "The GNI rose in year %d." : "DNB wzrósł w roku %d.")
            .formatted(line);
    }
}
