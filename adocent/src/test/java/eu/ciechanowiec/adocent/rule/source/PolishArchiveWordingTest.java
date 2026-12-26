package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PolishArchiveWordingTest {

    private static final String ARCHIVE = ".adocent/resources/sources/message.eml";

    private static final String MESSAGE = """
        From: anna@example.com
        Date: Tue, 22 Sep 2026 14:05:00 +0200
        Subject: Delivery
        Content-Type: text/plain; charset=UTF-8

        Evidence.
        """.replace("\n", "\r\n");

    @Test
    void checksPolishMetadataAgainstTheActualArchivedMessage(@TempDir Path root) {
        ParsedDocument parsed = read(root, fields(root));
        ProjectRepository repository = new ProjectRepository(root);
        assertEquals(List.of(), new SourceWording().findings(parsed));
        assertEquals(List.of(), new FileExists(repository).findings(parsed));
        assertEquals(List.of(), new DigestMatches(new ProjectEvidence(repository)).findings(parsed));
        assertEquals(List.of(), new EmailFields(repository).findings(parsed));
    }

    @Test
    void keepsEmailComparisonActiveBesideAWrongLanguageLabel(@TempDir Path root) {
        String fields = fields(root).replace("Nadawca:: anna@example.com", "Sender:: other@example.com");
        ParsedDocument parsed = read(root, fields);
        assertEquals(1, new SourceWording().findings(parsed).size());
        assertEquals(1, new EmailFields(new ProjectRepository(root)).findings(parsed).size());
    }

    @Test
    @SneakyThrows
    void detectsChangedArchiveBytesBehindPolishLabels(@TempDir Path root) {
        ParsedDocument parsed = read(root, fields(root));
        Files.writeString(root.resolve(ARCHIVE), MESSAGE.replace("Evidence.", "Changed evidence."));
        assertEquals(1, new DigestMatches(new ProjectEvidence(new ProjectRepository(root))).findings(parsed).size());
        assertTrue(
            new SourceReading(parsed, new ProjectRepository(root)).file(
                parsed.document().markup().bibliography().getFirst()
            ).isPresent()
        );
    }

    @SneakyThrows
    private static String fields(Path root) {
        Path file = root.resolve(ARCHIVE);
        Files.createDirectories(file.getParent());
        byte[] bytes = MESSAGE.getBytes(StandardCharsets.UTF_8);
        Files.write(file, bytes);
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        return "Tytuł:: Dostawa\nTyp:: Wiadomość e-mail\nNadawca:: anna@example.com\n"
            + "Wysłano:: 22 września 2026 r. 14:05 +02:00\nZarchiwizowano jako:: `" + ARCHIVE + "`\n"
            + "SHA-256:: `+" + digest + "+`\n";
    }

    @SneakyThrows
    private static ParsedDocument read(Path root, String fields) {
        Path file = root.resolve("record.pl.adoc");
        Files.writeString(
            file, "= Dostawa\n\n[[sources]]\n== Źródła\n\n"
                + ". [[record,Potwierdzenie dostawy]]_Potwierdzenie dostawy_\n[horizontal.source-fields]\n" + fields
        );
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), Language.POLISH).parsed();
    }
}
