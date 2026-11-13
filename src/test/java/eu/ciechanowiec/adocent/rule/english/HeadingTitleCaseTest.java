package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * An English heading capitalizes each major word, whatever the prose writes and however many
 * questions the heading asks.
 *
 * <p>These scenarios match the Polish heading case ones: a name the prose capitalizes, a name the
 * vocabulary declares, a heading of several questions or exclamations, a typed number before the title
 * and a quoted name.
 */
class HeadingTitleCaseTest {

    private static final String BODY = "\n\nThe server writes a file.";

    private static final char LEFT_QUOTE = 0x201C;

    private static final char RIGHT_QUOTE = 0x201D;

    private static final HeadingTitleCase CASING = new HeadingTitleCase(new Vocabulary(Set.of()));

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Volcanoes Beyond Earth|The probe circles Earth every day.|0",
            "Volcanoes Beyond Earth|The client pays the invoice.|0",
            "Volcanoes Beyond Earth and the Moon|The probe circles Earth every day.|0",
            "Volcanoes beyond Earth|The probe circles Earth every day.|1",
            "Volcanoes beyond Earth|The client pays the invoice.|1",
            "Volcanoes Beyond earth|The probe circles Earth every day.|1",
            "volcanoes Beyond Earth|The probe circles Earth every day.|1"
        }
    )
    void capitalizesEveryMajorWordWhateverTheProseWrites(
        String heading, String prose, int expected, @TempDir Path root
    ) {
        assertEquals(
            expected, raised(CASING, root, prose + "\n\n== " + heading + BODY).size()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Measuring Rainfall With raintrack|raintrack|0",
            "Measuring Rainfall With Raintrack|Raintrack|0",
            "Measuring Rainfall With raintrack|Raintrack|1",
            "Measuring Rainfall With raintrack|rain|1",
            "Measuring Rainfall With raintrack|raintrack gauge|1",
            "Measuring rainfall With raintrack|raintrack|1"
        }
    )
    void keepsTheCaseOfANameTheVocabularyDeclares(String heading, String declared, int expected, @TempDir Path root) {
        HeadingTitleCase casing = new HeadingTitleCase(new Vocabulary(Set.of(declared)));
        assertEquals(expected, raised(casing, root, "== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "How Many Doses Are Needed? Who Pays for the Vaccine|0",
            "The Deadline Is Friday! Who Pays for the Vaccine|0",
            "Does It Hurt? How Many Doses Are Needed? Who Pays|0",
            "How Many Doses Are Needed? \"Who Pays\" for the Vaccine|0",
            "How Many Doses Are Needed? A Short Answer|0",
            "How Many Doses Are Needed? Who pays for the Vaccine|1",
            "How Many Doses Are Needed? who Pays for the Vaccine|1",
            "How Many Doses Are Needed. Who pays for the Vaccine|1",
            "How many Doses Are Needed? Who Pays for the Vaccine|1"
        }
    )
    void capitalizesEachQuestionOrExclamationLikeTheRest(String heading, int expected, @TempDir Path root) {
        assertEquals(expected, raised(CASING, root, "== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "1. Obtaining the Access Token|0",
            "2.1. Authenticating With a Token|0",
            "2.1 Authenticating With a Token|0",
            "Who Can Join the \"Family Home\" Program|0",
            "1. Obtaining the access token|1",
            "2.1. Authenticating with a token|1",
            "Who can Join the \"Family Home\" Program|1",
            "§ 1. General Provisions|0",
            "§ 2 Handling Confidential Information|0",
            "§ 1. general provisions|1"
        }
    )
    void judgesTitleCaseAfterATypedNumberAndAroundAQuotedName(String heading, int expected, @TempDir Path root) {
        assertEquals(expected, raised(CASING, root, "== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The [.filename]#audit_control# File|0",
            "[.filename]#audit_user# and Its Settings|0",
            "The `audit_user` File|0",
            "The [.filename]#audit_control# file|1",
            "The audit_control File|1",
            "The audit control file|1",
            "The [.term]#audit# File|1"
        }
    )
    void keepsTheExactCaseOfAFileName(String heading, int expected, @TempDir Path root) {
        assertEquals(expected, raised(CASING, root, "== " + heading + BODY).size());
    }

    @Test
    void keepsTheCapitalOpeningANameInTypographicQuotes(@TempDir Path root) {
        String heading = "Who Can Join the %sFamily Home%s Program".formatted(LEFT_QUOTE, RIGHT_QUOTE);
        assertEquals(0, raised(CASING, root, "== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Volcanoes beyond Earth|0|1", "Volcanoes beyond Earth|-1|1", "Volcanoes beyond Earth|1|1",
            "Volcanoes Beyond Earth|0|0", "Volcanoes beyond Earth|2|0", "Volcanoes beyond Earth|-2|0"
        }
    )
    void readsATitleWrittenOverAnUnderlineAsAHeading(String heading, int longer, int expected, @TempDir Path root) {
        String underline = "-".repeat(heading.length() + longer);
        assertEquals(expected, raised(CASING, root, heading + "\n" + underline + BODY).size(), heading + " " + longer);
    }

    @SneakyThrows
    private static List<Finding> raised(HeadingTitleCase casing, Path root, String body) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Document Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return casing.findings(new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed());
    }
}
