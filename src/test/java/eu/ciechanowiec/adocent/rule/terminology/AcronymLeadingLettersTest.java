package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * An expansion one of whose words supplies more than its initial, as {@code identifier} supplies
 * {@code ID} in {@code universally unique identifier (UUID)}.
 *
 * <p>The expansion introduces the acronym at its own position and for every later use, in English and
 * Polish alike. A missing expansion and wording that spells another acronym leave every use reported.
 */
class AcronymLeadingLettersTest {

    private static final Acronyms ACRONYMS = new Acronyms(new Vocabulary(Set.of()));

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Each record has a universally unique identifier (UUID).\\nStore the UUID with the record.",
            "POLISH|Każdy rekord ma uniwersalny unikalny identyfikator (UUID).\\nZapisz UUID razem z rekordem."
        }
    )
    void acceptsTheExpansionAndTheLaterUse(Language language, String prose, @TempDir Path root) {
        assertEquals(List.of(), raised(root, prose, language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|1|Each record has an identifier.\\nStore the UUID with the record.",
            "ENGLISH|2|Each record has a universally unique number (UUID).\\nStore the UUID with the record.",
            "ENGLISH|2|Each record has a unique identifier (UUID).\\nStore the UUID with the record.",
            "POLISH|1|Każdy rekord ma identyfikator.\\nZapisz UUID razem z rekordem.",
            "POLISH|2|Każdy rekord ma uniwersalny unikalny numer (UUID).\\nZapisz UUID razem z rekordem."
        }
    )
    void reportsEveryUseWhenTheExpansionIsMissingOrSpellsAnotherAcronym(
        Language language, int uses, String prose, @TempDir Path root
    ) {
        List<Finding> raised = raised(root, prose, language);
        assertEquals(uses, raised.size());
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, language, "UUID", "UUID")
            ),
            raised.stream().map(Finding::message).distinct().toList()
        );
    }

    @SneakyThrows
    private static List<Finding> raised(Path root, String prose, Language language) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + prose.replace("\\n", "\n") + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return ACRONYMS.findings(new DocumentParse(repository, repository.required(input), language).parsed());
    }
}
