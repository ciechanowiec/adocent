package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ServedReferencesTest {

    @Test
    void resolvesEveryLocalReferenceAgainstTheDirectoryOfTheDocument(@TempDir Path root) {
        Path directory = root.resolve("docs");
        String html = """
            <link rel="stylesheet" href="styles/house.css?v=2">
            <img src='images/a%20b.png'>
            <a href="../shared/notes.html#part">notes</a>
            <img src="/top.png">
            """;
        assertEquals(
            Set.of(
                directory.resolve("styles/house.css"), directory.resolve("images/a b.png"),
                root.resolve("shared/notes.html"), root.resolve("top.png")
            ),
            new ServedReferences(root, directory).of(html)
        );
    }

    @Test
    void leavesOutEveryReferenceThatNamesNoLocalFile(@TempDir Path root) {
        String html = """
            <a href="#section">here</a>
            <script src="https://cdnjs.example/tocbot.js"></script>
            <img src="//cdn.example/a.png">
            <a href="mailto:author@example.com">mail</a>
            <img src="data:image/png;base64,AAAA">
            <a href="">nothing</a>
            <a href="?query">query</a>
            <img src="../../outside.png">
            """;
        assertEquals(Set.of(), new ServedReferences(root, root.resolve("docs")).of(html));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "picture.png, image/png",
            "photo.JPG, image/jpeg",
            "house.css, text/css; charset=utf-8",
            "main.js, text/javascript; charset=utf-8",
            "guide.html, text/html; charset=utf-8",
            "data.bin, application/octet-stream",
            "README, application/octet-stream"
        }
    )
    void servesAFileAsTheTypeItsSuffixNames(String name, String type) {
        assertEquals(type, new ContentType(Path.of("docs", name)).value());
    }
}
