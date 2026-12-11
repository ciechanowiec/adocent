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
 * An ordinary word written in capitals is not an acronym when it is long, stands beside another such
 * word, or alone fills a bold label at the start of its line.
 *
 * <p>A shorter dictionary word elsewhere, a word beside an acronym rather than a word, and a capital
 * token the dictionary doesn't know stay acronyms the document must expand, in English and Polish.
 */
class CapitalWordAcronymTest {

    private static final Acronyms RULE = new Acronyms(new Vocabulary(Set.of()));

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Read the GUIDE before you sign.",
            "ENGLISH|The sign says KEEP OUT OF THE ROOM.",
            "ENGLISH|The box holds FOOD FOR 3 DAYS.",
            "ENGLISH|. *NOTE*\\n. Save the file.",
            "ENGLISH|*TIP:* Save the file.",
            "ENGLISH|* **STOP** Close the valve.",
            "POLISH|Przeczytaj UWAGI przed podpisaniem.",
            "POLISH|Napis brzmi NIE WCHODŹ DO POKOJU.",
            "POLISH|Pudło mieści ZAPAS NA 3 DNI.",
            "POLISH|. *UWAGA*\\n. Zapisz plik.",
            "POLISH|*RADA:* Zapisz plik.",
            "POLISH|* **STOP** Zamknij zawór."
        }
    )
    void skipsOrdinaryWordsWrittenInCapitals(Language language, String prose) {
        assertEquals(List.of(), this.raised(language, prose));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|CARE|Follow the CARE steps.",
            "ENGLISH|CARE|Follow the *CARE* steps.",
            "ENGLISH|CARE|*CARE steps* help.",
            "ENGLISH|PIN|Enter the XQ PIN.",
            "ENGLISH|HIPAA|The HIPAA rule applies.",
            "ENGLISH|QZX|. *QZX*",
            "POLISH|KROK|Wykonaj KROK drugi.",
            "POLISH|KROK|Wykonaj *KROK* drugi.",
            "POLISH|KROK|*KROK drugi* pomaga.",
            "POLISH|PIT|Złóż XQ PIT.",
            "POLISH|CEIDG|Wpis do CEIDG trwa.",
            "POLISH|QZX|. *QZX*"
        }
    )
    void keepsShortWordsAcronymNeighboursAndUnknownTokens(Language language, String acronym, String prose) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, language, acronym, acronym)
            ),
            this.raised(language, prose).stream().map(Finding::message).toList()
        );
    }

    @SneakyThrows
    private List<Finding> raised(Language language, String prose) {
        Path input = this.root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + prose.replace("\\n", "\n") + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed());
    }
}
