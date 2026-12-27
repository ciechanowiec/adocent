package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Sentence items, numbered paragraphs under a heading, and opening words the document writes as names.
 *
 * <p>Items that complete the sentence of their introduction, after a subordinator, {@code to}, a modal
 * verb or a subject their verbs continue, are asked for as fragments in both languages. An
 * introduction that is complete keeps the choice of a period.
 */
class GenuineListSentenceTest {

    private static final int INTRODUCTION_LINE = 5;

    private static final int FIRST_ITEM_LINE = 7;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Some habits help:%n%n. Walk every day.%n. Sleep at a regular time.
            ENGLISH | Some habits help:%n%n. Walk every day. It lifts the mood.%n. Sleep at a regular time.
            ENGLISH | Ask the clerk:%n%n. Is the card ready?%n. Call me when it arrives!
            ENGLISH | The clerk adds:%n%n. Keep the card.%n. The law says, "`Carry it.`"
            ENGLISH | The steps include:%n%n. `kubectl` Runs the command.%n. The cluster applies it.
            ENGLISH | Some habits help:%n%n. Walk with Dr. Smith every day.%n. Sleep at a regular time, e.g. at ten.
            POLISH | Pomagają te nawyki:%n%n. Spaceruj codziennie.%n. Śpij o stałej porze.
            POLISH | Pomagają te nawyki:%n%n. Spaceruj codziennie. To poprawia nastrój.%n. Śpij o stałej porze.
            POLISH | Zapytaj urzędnika:%n%n. Czy karta jest gotowa?%n. Zadzwoń, gdy przyjdzie!
            POLISH | Urzędnik dodaje:%n%n. Zachowaj kartę.%n. Ustawa mówi: "`Noś ją przy sobie.`"
            POLISH | Kroki obejmują:%n%n. `kubectl` Uruchamia polecenie.%n. Klaster je stosuje.
            POLISH | Pomagają te nawyki:%n%n. Spaceruj z dr. Nowakiem itd. codziennie.%n. Śpij o stałej porze, np. o 22.
            """
    )
    void reportsSentenceItemsOnceAtTheirIntroduction(Language language, String body, @TempDir Path root) {
        assertEndingTheIntroduction(language, body, root);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | You may also:%n%n. Call the office.%n. Write to the clerk.
            ENGLISH | You can still:%n%n. Change the form.%n. Cancel the request.
            ENGLISH | Do not apply if:%n%n. You already applied.%n. The office closed your case.
            ENGLISH | Apply only when:%n%n. The office asks you.%n. The deadline has passed.
            ENGLISH | You need to:%n%n. Sign the form.%n. Send it back.
            ENGLISH | The service:%n%n. Does not store passwords.%n. Keeps no logs.
            POLISH | Możesz również:%n%n. Zadzwonić do urzędu.%n. Napisać do urzędnika.
            POLISH | Możesz nadal:%n%n. Zmienić formularz.%n. Anulować wniosek.
            POLISH | Nie składaj wniosku, jeśli:%n%n. Wniosek został już złożony.%n. Urząd zamknął sprawę.
            POLISH | Złóż wniosek tylko wtedy, gdy:%n%n. Urząd o to poprosi.%n. Termin minął.
            POLISH | Należy:%n%n. Podpisać formularz.%n. Odesłać go.
            POLISH | Usługa:%n%n. Nie przechowuje haseł.%n. Nie zapisuje dzienników.
            """
    )
    void asksForFragmentsWhenTheItemsCompleteTheIntroduction(Language language, String body, @TempDir Path root) {
        List<Finding> found = rule().findings(parsed(root, body.formatted(), language));
        assertEquals(List.of(INTRODUCTION_LINE), found.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(
            WordingCatalog.carried().text(StructureProseMessage.COMPLETE_INTRODUCTION, language),
            found.getFirst().message()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Steps:%n%n. Open the file.%n. Save the copy.
            ENGLISH | The clerk may help:%n%n. Call the office.%n. Write to the clerk.
            ENGLISH | The service:%n%n. Passwords are not stored.%n. No logs are kept.
            ENGLISH | Ask the clerk:%n%n. Is the card ready?%n. Does it need a stamp?
            POLISH | Kroki:%n%n. Otwórz plik.%n. Zapisz kopię.
            POLISH | Urzędnik może pomóc:%n%n. Zadzwoń do urzędu.%n. Napisz do urzędnika.
            POLISH | Usługa:%n%n. Hasła nie są przechowywane.%n. Dzienniki nie są zapisywane.
            POLISH | Zapytaj urzędnika:%n%n. Jest gotowa karta?%n. Potrzebuje pieczątki?
            """
    )
    void offersAPeriodWhenTheIntroductionIsComplete(Language language, String body, @TempDir Path root) {
        assertEndingTheIntroduction(language, body, root);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | . Other things may help:%n.. Walk every day.%n.. Sleep at a regular time.
            POLISH | . Pomóc mogą też inne rzeczy:%n.. Spaceruj codziennie.%n.. Śpij o stałej porze.
            """
    )
    void reportsANestedSentenceGroupAtItsParentItem(Language language, String body, @TempDir Path root) {
        assertEndingTheIntroduction(language, body, root);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | The rules are:%n%n. The fee includes:%n.. paper,%n.. pens.%n. Ann sends a bill.%n. Bob pays it.
            ENGLISH | The rules are:%n%n. Ann sends a bill.%n. The fee includes:%n.. paper,%n.. pens.%n. Bob pays it.
            ENGLISH | The rules are:%n%n. Ann sends a bill.%n. Bob pays it.%n. The fee includes:%n.. paper,%n.. pens.
            ENGLISH | The rules are:%n%n. Fees:%n.. paper,%n.. pens.%n. Is it paid?%n. Gifts:%n.. mugs,%n.. caps.
            POLISH | Zasady:%n%n. Opłata obejmuje:%n.. papier,%n.. pióra.%n. Anna wysyła fakturę.%n. Jan ją opłaca.
            POLISH | Zasady:%n%n. Anna wysyła fakturę.%n. Opłata obejmuje:%n.. papier,%n.. pióra.%n. Jan ją opłaca.
            POLISH | Zasady:%n%n. Anna wysyła fakturę.%n. Jan ją opłaca.%n. Opłata obejmuje:%n.. papier,%n.. pióra.
            POLISH | Zasady:%n%n. Opłaty:%n.. papier,%n.. pióra.%n. Czy opłacono?%n. Prezenty:%n.. kubki,%n.. czapki.
            """
    )
    void readsAnItemIntroducingANestedListAmongSentences(Language language, String body, @TempDir Path root) {
        assertEndingTheIntroduction(language, body, root);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | The fee includes:%n%n. Materials:%n.. paper,%n.. pens,%n. Lunch.
            ENGLISH | The fee includes:%n%n. Materials:%n.. paper,%n.. pens.
            POLISH | Opłata obejmuje:%n%n. Materiały:%n.. papier,%n.. pióra,%n. Obiad.
            POLISH | Opłata obejmuje:%n%n. Materiały:%n.. papier,%n.. pióra.
            """
    )
    void keepsAColonEndedItemAmongFragmentsWithoutEvidenceOfSentences(
        Language language, String body, @TempDir Path root
    ) {
        assertItemFindings(language, body, root);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Some habits help:%n%n. walk every day.%n. Sleep at a regular time.
            ENGLISH | Some habits help:%n%n. Walk every day,%n. Sleep at a regular time.
            ENGLISH | Some habits help:%n%n. Walk every day%n. Sleep at a regular time.
            ENGLISH | The rules are:%n%n. The fee includes:%n. Ann sends a bill.%n. Bob pays it.
            ENGLISH | The rules are:%n%n. the fee includes:%n.. paper,%n.. pens,%n. Ann sends a bill.%n. Bob pays it.
            POLISH | Pomagają te nawyki:%n%n. spaceruj codziennie.%n. Śpij o stałej porze.
            POLISH | Pomagają te nawyki:%n%n. Spaceruj codziennie,%n. Śpij o stałej porze.
            POLISH | Pomagają te nawyki:%n%n. Spaceruj codziennie%n. Śpij o stałej porze.
            POLISH | Zasady:%n%n. Opłata obejmuje:%n. Anna wysyła fakturę.%n. Jan ją opłaca.
            POLISH | Zasady:%n%n. opłata obejmuje:%n.. papier,%n.. pióra,%n. Anna wysyła fakturę.%n. Jan ją opłaca.
            """
    )
    void keepsItemFindingsWhenAnyItemIsNoSentence(Language language, String body, @TempDir Path root) {
        assertItemFindings(language, body, root);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | . The law requires a card.%n%n. It also says, "`Carry the card at all times.`"%n%n. Is it valid?
            ENGLISH | . Materials.%n. Lunch!
            ENGLISH | . Materials:%n.. paper,%n.. pens.%n. Payment.%n. Receipt.
            ENGLISH | . A card is required.%n. The rules are in the code at https://example.com/code[section 5^].
            POLISH | . Ustawa wymaga karty.%n%n. Mówi też: "`Noś kartę przy sobie.`"%n%n. Czy jest ważna?
            POLISH | . Materiały.%n. Obiad!
            POLISH | . Materiały:%n.. papier,%n.. pióra.%n. Opłata.%n. Pokwitowanie.
            POLISH | . Karta jest wymagana.%n. Zasady są w kodeksie, https://example.com/code[art. 5^].
            """
    )
    void readsSentenceParagraphsUnderAHeadingAsProse(Language language, String body, @TempDir Path root) {
        assertEquals(List.of(), rule().findings(parsed(root, body.formatted(), language)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | . you are a pensioner,%n. you are a student.
            ENGLISH | . Materials.%n. Lunch
            ENGLISH | . Materials;%n. Lunch.
            ENGLISH | . materials:%n.. paper,%n.. pens.%n. payment.%n. receipt.
            POLISH | . jesteś emerytem,%n. jesteś studentem.
            POLISH | . Materiały.%n. Obiad
            POLISH | . Materiały;%n. Obiad.
            POLISH | . materiały:%n.. papier,%n.. pióra.%n. opłata.%n. pokwitowanie.
            """
    )
    void keepsUnintroducedRunsWithListEndingsAsLists(Language language, String body, @TempDir Path root) {
        assertFalse(rule().findings(parsed(root, body.formatted(), language)).isEmpty());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Each record goes to the Registry system.%n%nThe stores include:%n%n. Registry,%n. archives.
            ENGLISH | The stores include:%n%n. Registry,%n. archives.%n%nEach record goes to the Registry, then on.
            ENGLISH | The stores include:%n%n. https://example.com/registry[Registry^],%n. archives.
            ENGLISH | The stores include:%n%n. link:https://example.com/registry[Registry^],%n. archives.
            ENGLISH | The stores include:%n%n. `Registry`,%n. archives.
            POLISH | Każdy wpis trafia do systemu Rejestr.%n%nMagazyny obejmują:%n%n. Rejestr,%n. archiwa.
            POLISH | Magazyny obejmują:%n%n. Rejestr,%n. archiwa.%n%nKażdy wpis trafia do systemu Rejestr, potem dalej.
            POLISH | Magazyny obejmują:%n%n. https://example.com/rejestr[Rejestr^],%n. archiwa.
            POLISH | Magazyny obejmują:%n%n. link:https://example.com/rejestr[Rejestr^],%n. archiwa.
            POLISH | Magazyny obejmują:%n%n. `Rejestr`,%n. archiwa.
            """
    )
    void keepsTheCapitalOfAWordTheDocumentWritesAsAName(Language language, String body, @TempDir Path root) {
        assertEquals(List.of(), rule().findings(parsed(root, body.formatted(), language)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Registry keeps each record.%n%nThe stores include:%n%n. Registry,%n. archives.
            ENGLISH | === Use the Registry%n%nThe stores include:%n%n. Registry,%n. archives.
            ENGLISH | Each record goes to the Registries.%n%nThe stores include:%n%n. Registry,%n. archives.
            POLISH | Rejestr przechowuje każdy wpis.%n%nMagazyny obejmują:%n%n. Rejestr,%n. archiwa.
            POLISH | === Korzystanie z Rejestr%n%nMagazyny obejmują:%n%n. Rejestr,%n. archiwa.
            POLISH | Każdy wpis trafia do Rejestru.%n%nMagazyny obejmują:%n%n. Rejestr,%n. archiwa.
            """
    )
    void reportsACapitalTheDocumentNeverWritesWithinASentence(
        Language language, String body, @TempDir Path root
    ) {
        List<Finding> found = rule().findings(parsed(root, body.formatted(), language));
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains(Language.ENGLISH == language ? "in lowercase" : "małą literą"));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | The stores include:%n%n. https://example.com/registry[Registry^]%n. archives.
            ENGLISH | Each record goes to the Registry system.%n%nThe stores include:%n%n. Registry%n. archives.
            POLISH | Magazyny obejmują:%n%n. https://example.com/rejestr[Rejestr^]%n. archiwa.
            POLISH | Każdy wpis trafia do systemu Rejestr.%n%nMagazyny obejmują:%n%n. Rejestr%n. archiwa.
            """
    )
    void keepsTheCommaAdviceForANamedOpening(Language language, String body, @TempDir Path root) {
        assertEquals(
            List.of(nonfinal(language)),
            rule().findings(parsed(root, body.formatted(), language)).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Registry | The stores include:%n%n. Registry,%n. archives.
            POLISH | Rejestr | Magazyny obejmują:%n%n. Rejestr,%n. archiwa.
            """
    )
    void keepsTheCapitalOfAVocabularyName(Language language, String name, String body, @TempDir Path root) {
        GenuineList named = new GenuineList(new Vocabulary(Set.of(name)));
        assertEquals(List.of(), named.findings(parsed(root, body.formatted(), language)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | The peaks include:%n%n. Fuji, 3 776 m a.s.l.%n. Etna, 3 340 m a.s.l.
            ENGLISH | The suppliers include:%n%n. Quorin Inc.%n. Velmora Inc.
            ENGLISH | The kit includes:%n%n. Paper, pens, etc.%n. Folders, clips, etc.
            ENGLISH | The suppliers include:%n%n. Quorin Inc.%n. Velmora Corporation.
            POLISH | Szczyty obejmują:%n%n. Fudżi, 3 776 m n.p.m.%n. Etna, 3 340 m n.p.m.
            POLISH | Dostawcy obejmują:%n%n. Quorin sp. z o.o.%n. Velmora sp. z o.o.
            POLISH | Zestaw obejmuje:%n%n. Papier, długopisy itd.%n. Teczki, spinacze itp.
            POLISH | Dostawcy obejmują:%n%n. Quorin sp. z o.o.%n. Velmora Korporacja.
            """
    )
    void keepsItemFindingsWhenAFinalPeriodBelongsToAnAbbreviation(
        Language language, String body, @TempDir Path root
    ) {
        List<Finding> found = rule().findings(parsed(root, body.formatted(), language));
        assertTrue(found.stream().allMatch(finding -> finding.span().startLine() > INTRODUCTION_LINE));
        assertEquals(FIRST_ITEM_LINE, found.getFirst().span().startLine());
        assertTrue(found.getFirst().message().startsWith(nonfinal(language)));
    }

    private static void assertItemFindings(Language language, String body, Path root) {
        List<Finding> found = rule().findings(parsed(root, body.formatted(), language));
        assertFalse(found.isEmpty());
        assertTrue(found.stream().allMatch(finding -> finding.span().startLine() > INTRODUCTION_LINE));
    }

    private static void assertEndingTheIntroduction(Language language, String body, Path root) {
        List<Finding> found = rule().findings(parsed(root, body.formatted(), language));
        assertEquals(List.of(INTRODUCTION_LINE), found.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(
            WordingCatalog.carried().text(StructureProseMessage.END_INTRODUCTION, language), found.getFirst().message()
        );
    }

    private static String nonfinal(Language language) {
        return WordingCatalog.carried().formatted(
            StructureProseMessage.GENUINE_LIST, language,
            WordingCatalog.carried().text(StructureProseMessage.NONFINAL_FRAGMENT, language)
        );
    }

    private static GenuineList rule() {
        return new GenuineList(new Vocabulary(Set.of()));
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n== Section\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }
}
