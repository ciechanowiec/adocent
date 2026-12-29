package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * A fragment ending with a colon introduces the block attached to it first, and no other content.
 */
class GenuineListAttachmentTest {

    private static final int INTRODUCTION_LINE = 5;

    private static final String COLON = ":";

    private static final String LISTING = "\n+\n[source,text]\n----\nmode=fast\n----";

    private static final List<String> BLOCKS = List.of(
        LISTING, "\n+\n|===\n|mode |fast\n|===", "\n+\nimage::map.svg[Map]", "\n+\n....\nmode=fast\n....",
        "\n+\n____\nmode=fast\n____"
    );

    private static final List<String> OTHERS = List.of(
        "", "\n+\n====\nmode=fast\n====", "\n+\n.Layout\n====\nmode=fast\n====", "\n+\n[verse]\n____\nmode=fast\n____"
    );

    @ParameterizedTest
    @MethodSource("blocks")
    void acceptsAColonBeforeAnAttachedBlock(Language language, String block, @TempDir Path root) {
        Sample sample = Sample.of(language);
        assertEquals(List.of(), findings(root, sample.first(COLON + block), language));
        assertEquals(List.of(), findings(root, sample.last(COLON + block), language));
    }

    private static Stream<Arguments> blocks() {
        return inBothLanguages(BLOCKS.stream().flatMap(block -> Stream.of(block, titled(block))).toList());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsTheCommaAndThePeriodBeforeAnAttachedBlock(Language language, @TempDir Path root) {
        Sample sample = Sample.of(language);
        Stream.of(LISTING, titled(LISTING)).forEach(
            block -> {
                assertEquals(List.of(), findings(root, sample.first("," + block), language));
                assertEquals(List.of(), findings(root, sample.last("." + block), language));
            }
        );
    }

    @ParameterizedTest
    @MethodSource("others")
    void reportsAColonThatIntroducesNoSuchBlock(Language language, String attached, @TempDir Path root) {
        Sample sample = Sample.of(language);
        assertEquals(
            List.of(issue(StructureProseMessage.NONFINAL_FRAGMENT, language)),
            messages(root, sample.first(COLON + attached), language)
        );
        assertEquals(
            List.of(issue(StructureProseMessage.FINAL_FRAGMENT, language)),
            messages(root, sample.last(COLON + attached), language)
        );
    }

    private static Stream<Arguments> others() {
        return inBothLanguages(OTHERS);
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsAnAttachedParagraphBesideTheBlock(Language language, @TempDir Path root) {
        Sample sample = Sample.of(language);
        String paragraph = "\n+\n" + sample.sentence();
        List<String> explanation = List.of(issue(StructureProseMessage.EXPLANATION, language));
        Stream.of(
            paragraph + LISTING, LISTING + paragraph, titled(LISTING) + paragraph, titled(paragraph)
        ).forEach(
            attached -> assertEquals(explanation, messages(root, sample.first(COLON + attached), language))
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsSeveralSentencesBeforeTheBlock(Language language, @TempDir Path root) {
        Sample sample = Sample.of(language);
        String sentences = ". " + sample.sentence() + " " + sample.sentence().replace(".", COLON) + LISTING;
        assertEquals(
            List.of(issue(StructureProseMessage.EXPLANATION, language)),
            messages(root, sample.first(sentences), language)
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsAColonBeforeTheFirstOfSeveralBlocks(Language language, @TempDir Path root) {
        assertEquals(List.of(), findings(root, Sample.of(language).first(COLON + LISTING + LISTING), language));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsAColonOfANestedItemBeforeABlock(Language language, @TempDir Path root) {
        Sample sample = Sample.of(language);
        String nested = ":\n.. " + sample.other() + ",\n.. " + sample.item() + COLON + LISTING;
        assertEquals(List.of(), findings(root, sample.first(nested), language));
        assertEquals(List.of(), findings(root, sample.last(nested), language));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsAnItemWithoutPunctuationBeforeTheBlock(Language language, @TempDir Path root) {
        assertEquals(
            List.of(issue(StructureProseMessage.NONFINAL_FRAGMENT, language)),
            messages(root, Sample.of(language).first(LISTING), language)
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void readsAnItemIntroducingABlockAmongSentences(Language language, @TempDir Path root) {
        Sample sample = Sample.of(language);
        String items = "\n\n. " + sample.sentence().replace(".", COLON) + LISTING
            + "\n. " + sample.sentence() + "\n. " + sample.sentence();
        List<Finding> found = findings(root, sample.introduction() + items, language);
        assertEquals(List.of(INTRODUCTION_LINE), found.stream().map(finding -> finding.span().startLine()).toList());
    }

    private static String titled(String attached) {
        return attached.replaceFirst("\\+", "+\n.Layout");
    }

    private static Stream<Arguments> inBothLanguages(List<String> attachments) {
        return attachments.stream().flatMap(
            attached -> Stream.of(Language.values()).map(language -> Arguments.of(language, attached))
        );
    }

    private static String issue(StructureProseMessage issue, Language language) {
        return WordingCatalog.carried().formatted(
            StructureProseMessage.GENUINE_LIST, language, WordingCatalog.carried().text(issue, language)
        );
    }

    private static List<String> messages(Path root, String body, Language language) {
        return findings(root, body, language).stream().map(Finding::message).toList();
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, String body, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n== Section\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), language).parsed();
        return new GenuineList(new Vocabulary(Set.of())).findings(parsed);
    }

    /**
     * One list in one language, whose item under test takes the ending and the attached content.
     *
     * @param introduction the paragraph introducing the list
     * @param item         the item under test, without its ending
     * @param other        the other item, without its ending
     * @param sentence     a complete sentence
     */
    private record Sample(String introduction, String item, String other, String sentence) {

        private static Sample of(Language language) {
            return language == Language.POLISH
                ? new Sample("Archiwum zawiera:", "plik ustawień", "licencję", "Serwer czyta plik.")
                : new Sample("The archive contains:", "a settings file", "a license", "The server reads the file.");
        }

        private String first(String ending) {
            return "%s%n%n. %s%s%n. %s.".formatted(this.introduction(), this.item(), ending, this.other());
        }

        private String last(String ending) {
            return "%s%n%n. %s,%n. %s%s".formatted(this.introduction(), this.other(), this.item(), ending);
        }
    }
}
