package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.wording.DurationNotation;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TemporalNotationTest {

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "at 17:00.|1", "at 17:00:25.|1", "at 5 p.m. today.|1", "o 17:00.|1", "godz. 17:00.|1",
            "time: 17:00.|1", "at 17:00 UTC.|0", "at 17:00 (UTC).|0", "o 17:00 (Europe/Warsaw).|0",
            "at 17:00 ( +02:00 ).|0", "at 17:00 (local).|1", "at 17:00 UTC+02:00.|0", "at 17:00 GMT-0500.|0",
            "o 17:00 +02:00.|0",
            "at 17:00 -0500.|0",
            "at 17:00 Europe/Warsaw.|0", "at 17:00 America/Argentina/Buenos_Aires.|0", "at 17:00 CET.|0",
            "at 17:00:25Z.|0", "at 17:00<nl>UTC.|0", "The score was 17:00.|0", "The score stood at 10:20.|0",
            "The ratio is fixed at 10:20.|0",
            "The duration stands at 10:20.|0", "The score was announced at 17:00.|1",
            "The score was 10:20, and the meeting starts at 17:00.|1", "The meeting starts at 10:20.|1",
            "The ratio is 17:00.|0",
            "The duration is 17:00.|0", "Read part_17:00.|0", "Read `at 17:00`.|0",
            "[quote]<nl>____<nl>at 17:00.<nl>____|0", "----<nl>at 17:00.<nl>----|0"
        }
    )
    void distinguishesClockExpressionsFromOtherColonValues(String text, int expected, @TempDir Path root) {
        Document document = document(root, text.replace("<nl>", "\n"), Language.ENGLISH);
        assertEquals(expected, new TimeZone(NOTHING).findings(document).size(), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "lasted 30.|1", "duration: 01:30.|1", "czas trwania: 30.|1", "trwało 30.|1",
            "duration: P30.|1", "Duration: pending.|0", "Duration: perhaps two hours.|0",
            "Duration: postponed.|0", "Duration: PTpending.|0", "Duration: time pending.|0",
            "Duration: P.|1", "Duration: PT.|1", "Duration: PT30.|1", "Duration: 30-day period.|0",
            "Duration: PT1.5H30M.|1", "duration: P30D.|0",
            "duration: PT1H30M.|0", "duration: 30 days.|0", "duration: 30min.|0",
            "lasted 30 calendar days.|0", "trwało 30 dni.|0", "lasted 30 seconds.|0",
            "[quote]<nl>____<nl>lasted 30.<nl>____|0", "Read `duration: 30`.|0", "The score was 30.|0"
        }
    )
    void checksExplicitDurationsWithoutTreatingEveryNumberAsElapsedTime(String text, int expected, @TempDir Path root) {
        assertEquals(
            expected, new Duration(NOTHING).findings(document(root, text.replace("<nl>", "\n"), Language.POLISH))
                .size(), text
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "P30D|true", "PT1H30M|true", "P1Y2M3DT4H5M6.5S|true", "P2W|true", "PT0S|true",
            "30 calendar days|true", "30 dni kalendarzowych|true", "1 hour 30 minutes|true", "30 min|true",
            "30min|true", "1h 30min|true",
            "1,5 godziny|true", "30|false", "01:30|false", "P|false", "PT|false", "P30|false", "P1DT|false"
        }
    )
    void validatesWholeTypedDurationValues(String value, boolean expected) {
        assertEquals(expected, DurationNotation.accepts(value), value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"23rd August 828", "003 August 2028", "31 August 828", "31 sierpnia 828"})
    void rejectsDefiniteMalformedDayAndYearCandidates(String text, @TempDir Path root) {
        List<Finding> found = new DateFormat().findings(document(root, text, Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "w sierpniu 2028|0", "w sierpień 2028|0", "w sierpnia 2028|1", "we wrześniu 2028|0", "we wrzesień 2028|0",
            "we września 2028|1",
            "od sierpnia 2028|0", "od sierpniu 2028|1", "do lutego 2028|0", "do lutym 2028|1",
            "przed lutym 2028|0", "przed sierpniem 2028|0", "przed sierpnia 2028|1",
            "na sierpień 2028|0", "na sierpniu 2028|0", "na sierpnia 2028|1", "Skupmy się na sierpniu 2028|0",
            "Celujemy w sierpień 2028|0", "Sierpień 2028|0", "od 31 sierpnia 2028|0"
        }
    )
    void checksTheExplicitPolishGovernorWithoutGuessingMissingContext(String text, int expected, @TempDir Path root) {
        assertEquals(
            expected, new DateFormat().findings(document(root, text.replace("<nl>", "\n"), Language.POLISH)).size(),
            text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Status:: final\n2028-08-31", "ifdef::backend-html5[]\nStatus:: final 2028-08-31\nendif::[]"}
    )
    void checksKnownRawDateFieldsWithoutInventingCoordinates(String field, @TempDir Path root) {
        Document document = document(root, sources(field), Language.ENGLISH);
        List<Finding> found = new DateFormat().findings(document);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("Field 'Status'"));
        assertEquals("notes.adoc", found.getFirst().span().path().getFileName().toString());
        assertEquals(
            List.of(), new DateFormat().findings(
                document(
                    root,
                    sources(field.replace("2028-08-31", "31 August 2028")), Language.ENGLISH
                )
            )
        );
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"at 17:00|TimeZone", "duration: 30|Duration", "2028-08-31|DateFormat"})
    @SneakyThrows
    void preservesIncludedLocationsAndExactNamesForEachTemporalRule(String value, String rule, @TempDir Path root) {
        Path included = root.resolve("details.adoc");
        Files.writeString(included, "Read `" + value + "`.\n\nText " + value + ".\n");
        Document document = document(root, "include::details.adoc[]", Language.ENGLISH);
        List<Finding> found = new DateChecks(NOTHING).all().stream()
            .filter(check -> check.id().name().equals(rule)).flatMap(check -> check.findings(document).stream())
            .toList();
        assertEquals(1, found.size());
        assertEquals("details.adoc", found.getFirst().span().path().getFileName().toString());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(6, found.getFirst().span().startColumn());
        Vocabulary names = new Vocabulary(Set.of("Text " + value));
        assertEquals(
            List.of(), new DateChecks(names).all().stream()
                .filter(check -> check.id().name().equals(rule)).flatMap(check -> check.findings(document).stream())
                .toList()
        );
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"at 17:00|TimeZone", "duration: 30|Duration", "2028-08-31|DateFormat"})
    void preservesEvidencedOriginalsAndExactTitles(String value, String rule, @TempDir Path root) {
        String body = "Read Original " + value + ".\n\nThe notice says \"" + value
            + "\".\n\n[quote]\n____\n" + value + "\n____\n\n"
            + sources("Status:: final").replace("Title:: Record", "Title:: Original " + value);
        Document document = document(root, body, Language.ENGLISH);
        assertEquals(
            List.of(), new DateChecks(NOTHING).all().stream()
                .filter(check -> check.id().name().equals(rule)).flatMap(check -> check.findings(document).stream())
                .toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"final Read ", "final\nRead "})
    void keepsDeclaredLabelsProtectedInLocatedAndUnlocatedDescriptions(String beginning, @TempDir Path root) {
        String label = "2028-08-31 Notice";
        String text = sources("Status:: " + beginning + label).replace("record,Record", "record," + label);
        assertEquals(List.of(), new DateFormat().findings(document(root, text, Language.ENGLISH)));
        String mutation = text.replace("Read " + label, "Read " + label + ", issued 2028-08-31");
        List<Finding> found = new DateFormat().findings(document(root, mutation, Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals("notes.adoc", found.getFirst().span().path().getFileName().toString());
        assertEquals(10, found.getFirst().span().startLine());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Duration:: duration: 30", "Duration:: duration:\n30",
            "ifdef::backend-html5[]\nDuration:: duration: 30\nendif::[]"}
    )
    void leavesLocatedAndUnlocatedTypedDurationsToTheirSchema(String field, @TempDir Path root) {
        String text = sources(field).replace("Type:: Report", "Type:: Recording\nMedium:: audio");
        Document document = document(root, text, Language.ENGLISH);
        assertEquals(List.of(), new Duration(NOTHING).findings(document));
        assertEquals(List.of(), new DateFormat().findings(document));
    }

    private static String sources(String field) {
        return "[[sources]]\n== Sources\n\n. [[record,Record]]_Record_\n[horizontal.source-fields]\n"
            + "Title:: Record\nType:: Report\n" + field + "\nNot archived:: paper copy\n";
    }

    @SneakyThrows
    private static Document document(Path root, String body, Language language) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), language).model();
    }
}
