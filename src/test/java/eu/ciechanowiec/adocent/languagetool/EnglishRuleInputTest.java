package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.inline.AnchorText;
import eu.ciechanowiec.adocent.document.wording.SpanText;
import eu.ciechanowiec.adocent.document.wording.WordedSpan;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.languagetool.rules.RuleMatch;

/**
 * Synthetic reproductions pin the engine input and upstream spans before finding admission.
 */
class EnglishRuleInputTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Decide what should happen to forms already filed.|TO_NON_BASE[2]|forms",
            "The librarian must decide what happens to books already borrowed.|TO_NON_BASE[2]|books",
            "Save a required output with the sample files.|NEEDS_FIXED[1]|output",
            "Save required output with the sample files.|NEEDS_FIXED[1]|output",
            "The clerk stored required output with the sample files.|NEEDS_FIXED[1]|output",
            "The hall seats 120-160 people.|HYPHEN_TO_EN[1]|120-160",
            "The shipment arrives within 3-5 days.|HYPHEN_TO_EN[1]|3-5"
        }
    )
    @SneakyThrows
    void upstreamMatchesTheUnchangedReaderText(String prose, String pattern, String marked, @TempDir Path root) {
        ParsedDocument parsed = parsed(root, prose);
        Sentence sentence = parsed.document().body().paragraphs().getFirst().sentences().getFirst();
        WordedSpan wording = WordedSpan.of(parsed);
        SentenceReadings readings = new SentenceReadings(
            new SpanText(parsed.document().source()), wording, wording, AnchorText.of(parsed.document())
        );
        String shown = readings.naming(sentence).shown();
        assertEquals(prose, shown);
        List<RuleMatch> matches = LanguageToolEngine.startedFor(Language.ENGLISH).check(shown).stream()
            .filter(match -> pattern.equals(match.getRule().getFullId())).toList();
        assertEquals(1, matches.size());
        RuleMatch match = matches.getFirst();
        assertEquals(prose.indexOf(marked), match.getFromPos());
        assertEquals(prose.indexOf(marked) + marked.length(), match.getToPos());
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String prose) {
        Path input = root.resolve("sample.adoc");
        Files.writeString(input, "= Synthetic Sample\n\n" + prose);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
