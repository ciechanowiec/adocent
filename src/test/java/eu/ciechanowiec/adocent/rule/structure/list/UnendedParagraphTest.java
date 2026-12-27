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
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Numbered paragraphs whose last sentence lacks its final punctuation, and link-only reading lists.
 */
class UnendedParagraphTest {

    private static final Set<String> MESSAGE = Stream.of(Language.values())
        .map(language -> WordingCatalog.carried().text(StructureProseMessage.NUMBERED_PROSE, language))
        .collect(Collectors.toUnmodifiableSet());

    private static final int TARGET_LINE = 6;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Read about https://example.com/a[the backup limits^]
            ENGLISH | Keep each copy. Watch the copies until the restore ends
            ENGLISH | You should carefully https://example.com/b[read the notes^], free of charge
            ENGLISH | Find the copies on the website: https://example.com/d[copies^]
            ENGLISH | Ask the team whether "`the copy is ready`" today
            ENGLISH | Read about https://example.com/a[the backup limits of version 1.2^]
            ENGLISH | Read about the backup limits at https://example.com/limits.html
            POLISH | Przeczytaj o https://example.com/a[limitach kopii^]
            POLISH | Zachowaj każdą kopię. Obserwuj kopie aż do końca przywracania
            POLISH | Przeczytaj uważnie https://example.com/b[uwagi^], bez żadnych opłat
            POLISH | Wszystkie kopie znajdziesz na naszej stronie: https://example.com/d[kopie^]
            POLISH | Zapytaj zespół, czy "`kopia jest gotowa`" dzisiaj
            POLISH | Przeczytaj o https://example.com/a[limitach kopii w wersji 1.2^]
            POLISH | Przeczytaj o limitach kopii na https://example.com/limity.html
            """
    )
    void reportsAParagraphWhoseLastSentenceLacksItsPeriod(Language language, String target, @TempDir Path root) {
        assertEquals(List.of(TARGET_LINE), lines(numbered(parsed(root, around(language, target), language))));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | 7 | . Back up the files.%n. Restore one file.%n. Check the result with the team
            ENGLISH | 6 | . Ask the team: "`Is it ready?`"%n. Copy each file to the spare disk
            ENGLISH | 7 | . *If the disk fails*%n.. Keep a copy.%n.. Copy each file to the spare disk
            POLISH | 7 | . Zrób kopię plików.%n. Przywróć jeden plik.%n. Sprawdź wynik razem z zespołem
            POLISH | 6 | . Zapytaj zespół: "`Czy jest gotowe?`"%n. Skopiuj każdy plik na zapasowy dysk
            POLISH | 7 | . *Jeśli dysk zawiedzie*%n.. Zachowaj kopię.%n.. Skopiuj każdy plik na zapasowy dysk
            """
    )
    void reportsTheParagraphAtAnyPlaceAndLevel(Language language, int line, String body, @TempDir Path root) {
        assertEquals(List.of(line), lines(numbered(parsed(root, body.formatted(), language))));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Is the copy ready?
            ENGLISH | Ask the team, "`Is the copy ready?`"
            ENGLISH | Keep the copies of the backup,
            ENGLISH | Keep the copies of the backup;
            ENGLISH | Keep the copies of the backup and
            ENGLISH | Keep the copies of the backup or
            ENGLISH | https://example.com/a[The backup limits of the tool^]
            ENGLISH | Backup guide: https://example.com/a[the backup limits^]
            ENGLISH | *Keep the copies of the backup*
            ENGLISH | _Keep the copies of the backup_
            ENGLISH | Keep the copies of the backup:
            ENGLISH | Read more in https://example.com/a[Composting at Home: A Guide to the Backup.^]
            ENGLISH | Have you read https://example.com/a[the backup guide of the tool?^]
            ENGLISH | Read more in link:guide.html[the backup guide of the tool!^]
            ENGLISH | Read more in https://example.com/a[_The Backup Guide of the Tool._^]
            POLISH | Czy kopia jest gotowa?
            POLISH | Zapytaj zespół: "`Czy kopia jest gotowa?`"
            POLISH | Zachowaj kopie z tej kopii zapasowej,
            POLISH | Zachowaj kopie z tej kopii zapasowej;
            POLISH | Zachowaj kopie z tej kopii zapasowej lub
            POLISH | Zachowaj kopie z tej kopii zapasowej oraz
            POLISH | Zachowaj kopie z tej kopii zapasowej albo
            POLISH | Zachowaj kopie z tej kopii zapasowej i
            POLISH | https://example.com/a[Limity kopii zapasowej w narzędziu^]
            POLISH | Poradnik kopii: https://example.com/a[limity kopii^]
            POLISH | *Zachowaj kopie z tej kopii zapasowej*
            POLISH | _Zachowaj kopie z tej kopii zapasowej_
            POLISH | Zachowaj kopie z tej kopii zapasowej:
            POLISH | Więcej w https://example.com/a[Kompostowanie w domu: przewodnik po kopii zapasowej.^]
            POLISH | Czy znasz https://example.com/a[przewodnik po kopii zapasowej narzędzia?^]
            POLISH | Więcej w link:przewodnik.html[przewodniku po kopii zapasowej narzędzia!^]
            POLISH | Więcej w https://example.com/a[_Przewodnik po kopii zapasowej narzędzia._^]
            """
    )
    void acceptsEndedParagraphsLabelsAndListFragments(Language language, String target, @TempDir Path root) {
        assertEquals(List.of(), lines(numbered(parsed(root, around(language, target), language))));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            ENGLISH | . Back up the files. +%nhttps://example.com/a[Read about the backup limits^]%n. Restore one file.
            ENGLISH | . Back up these files:%n. Keep the copies of the backup%n. Restore one file.
            ENGLISH | . Keep the copies of the backup%n+%n----%ncp -r files backup%n----%n. Restore one file.
            ENGLISH | . Copy the files to the disk%n. Keep the copies of the backup%n. Restore it in time%n. Check it.
            ENGLISH | . The kit holds pens, etc.%n. Keep the copies of the backup%n. The kit holds clips, etc.
            ENGLISH | . Keep the copies of the backup
            POLISH | . Zrób kopię plików. +%nhttps://example.com/a[Przeczytaj o limitach kopii^]%n. Przywróć plik.
            POLISH | . Zrób kopię tych plików:%n. Zachowaj kopie z tej kopii zapasowej%n. Przywróć jeden plik.
            POLISH | . Zachowaj kopie z tej kopii zapasowej%n+%n----%ncp -r pliki kopia%n----%n. Przywróć plik.
            POLISH | . Skopiuj pliki na ten dysk%n. Zachowaj kopie z tej kopii%n. Przywróć je na czas%n. Sprawdź.
            POLISH | . Zestaw ma długopisy itd.%n. Zachowaj kopie z tej kopii%n. Zestaw ma teczki itd.
            POLISH | . Zachowaj kopie z tej kopii zapasowej
            """
    )
    void leavesParagraphsOutsideNumberedProse(Language language, String body, @TempDir Path root) {
        assertEquals(List.of(), lines(numbered(parsed(root, body.formatted(), language))));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | 0 | Keep the copies
            ENGLISH | 1 | Keep the copies safe
            POLISH | 0 | Zachowaj te kopie
            POLISH | 1 | Zachowaj te kopie zapasowe
            """
    )
    void readsAParagraphOfFourWordsAsProse(Language language, int expected, String target, @TempDir Path root) {
        assertEquals(expected, numbered(parsed(root, around(language, target), language)).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | . Copy the files%n. Keep the copies of the backup%n. Restore one file.
            ENGLISH | . Copy the files.%n. Keep the copies of the backup%n. Restore one file
            POLISH | . Skopiuj pliki%n. Zachowaj kopie z tej kopii zapasowej%n. Przywróć jeden plik.
            POLISH | . Skopiuj pliki.%n. Zachowaj kopie z tej kopii zapasowej%n. Przywróć jeden plik
            ENGLISH | . See https://e.org/a[Copy.^]%n. Keep the copies of the backup%n. Restore one file
            POLISH | . Zobacz https://e.org/a[Kopia.^]%n. Zachowaj kopie z tej kopii zapasowej%n. Przywróć plik
            """
    )
    void reportsWhenHalfOfTheSiblingsEndAsSentences(Language language, String body, @TempDir Path root) {
        assertEquals(List.of(TARGET_LINE), lines(numbered(parsed(root, body.formatted(), language))));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | . *Read these guides:*%n.. https://example.com/a[Limits^]%n.. https://example.com/b[Steps^]
            ENGLISH | . _Read these guides:_%n.. https://example.com/a[Limits^]%n.. <<steps,Restore steps>>
            POLISH | . *Przeczytaj poradniki:*%n.. https://example.com/a[Limity^]%n.. https://example.com/b[Kroki^]
            POLISH | . _Przeczytaj poradniki:_%n.. https://example.com/a[Limity^]%n.. <<steps,Kroki przywracania>>
            """
    )
    void readsLinkOnlySubParagraphsAfterAColonAsFragments(Language language, String body, @TempDir Path root) {
        ParsedDocument parsed = parsed(
            root, body.formatted() + "%n%n[[steps]]%n=== Steps%n%nRestore it.".formatted(), language
        );
        assertEquals(
            Stream.of(StructureProseMessage.NONFINAL_FRAGMENT, StructureProseMessage.FINAL_FRAGMENT).map(
                ending -> WordingCatalog.carried().formatted(
                    StructureProseMessage.GENUINE_LIST, language, WordingCatalog.carried().text(ending, language)
                )
            ).toList(),
            new GenuineList(new Vocabulary(Set.of())).findings(parsed).stream().map(Finding::message).toList()
        );
        assertEquals(List.of(), lines(numbered(parsed)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            ENGLISH | . *Read these guides:*%n.. The https://e.org/a[guide^] covers each disk.%n.. The tool restores it.
            ENGLISH | . *Read these guides:*%n.. https://e.org/a[Limits^]%n.. The https://e.org/b[guide^] covers it.
            POLISH | . *Czytaj:*%n.. Ten https://e.org/a[poradnik^] opisuje dysk.%n.. Narzędzie go przywraca.
            POLISH | . *Czytaj:*%n.. https://e.org/a[Limity^]%n.. Ten https://e.org/b[poradnik^] opisuje dysk.
            """
    )
    void readsOnlyLinkOnlySubParagraphsUnderAColonAsAReadingList(
        Language language, String body, @TempDir Path root
    ) {
        String comma = WordingCatalog.carried().text(StructureProseMessage.NONFINAL_FRAGMENT, language);
        assertEquals(
            List.of(), new GenuineList(new Vocabulary(Set.of())).findings(parsed(root, body.formatted(), language))
                .stream().map(Finding::message).filter(message -> message.contains(comma)).toList()
        );
    }

    private static String around(Language language, String target) {
        return language == Language.POLISH ? ". Zrób kopię plików.\n. " + target + "\n. Przywróć jeden plik."
            : ". Back up the files.\n. " + target + "\n. Restore one file.";
    }

    private static List<Finding> numbered(ParsedDocument parsed) {
        return new NumberedParagraphs().findings(parsed).stream()
            .filter(finding -> MESSAGE.contains(finding.message())).toList();
    }

    private static List<Integer> lines(List<Finding> findings) {
        return findings.stream().map(finding -> finding.span().startLine()).toList();
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n== Section\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }
}
