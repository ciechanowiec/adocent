package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * No production expression reads a word in ASCII alone.
 *
 * <p>Since Java 19 a word boundary, a non-boundary, a word character and a non-word character
 * recognize an ASCII word only unless the expression reads Unicode character classes, so a Polish
 * letter falls between two words. Every pattern the production classes hold is read with the flags
 * it was compiled with. An expression written elsewhere, compiled inside a method or read from a
 * catalog, is reached through its text instead: every string literal of the production sources and
 * every string of the carried catalogs that reads a word in ASCII alone must be part of a held
 * pattern that reads it in Unicode, and a Java literal must be held by a class of its own source
 * file. A literal that is a format leaves its specifiers to whatever fills them.
 */
class UnicodeWordPatternsTest {

    private static final Path SOURCES = Path.of("src", "main", "java");

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    private static final String JAVA = ".java";

    private static final String JSON = ".json";

    private static final String SPECIFIER = "%s";

    private static final int EVERY_PIECE = -1;

    private static final Map<Pattern, Set<String>> HELD = HeldPatterns.all();

    @Test
    void holdsNoPatternReadingAWordInAsciiAlone() {
        List<String> ascii = HELD.entrySet().stream()
            .filter(held -> !AsciiWordReads.of(held.getKey()).offsets().isEmpty())
            .map(held -> held.getValue() + ": " + held.getKey().pattern()).toList();
        assertEquals(List.of(), ascii);
    }

    @Test
    @SneakyThrows
    void writesEveryJavaLiteralReadingAWordIntoAUnicodePatternOfItsFile() {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            List<String> unheld = files.filter(file -> file.toString().endsWith(JAVA))
                .flatMap(UnicodeWordPatternsTest::unheldLiterals).toList();
            assertEquals(List.of(), unheld);
        }
    }

    @Test
    @SneakyThrows
    void writesEveryCatalogExpressionReadingAWordIntoAUnicodePattern() {
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            List<String> unheld = files.filter(file -> file.toString().endsWith(JSON))
                .flatMap(UnicodeWordPatternsTest::unheldStrings).toList();
            assertEquals(List.of(), unheld);
        }
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "\\bwas\\b|false|0,5", "(?i)\\w+|false|4", "[\\w.-]+|false|1", "\\Bx\\W|false|0,3",
            "(?U)\\bwas\\b|false|''", "(?iuU)\\w+|false|''", "\\bwas\\b|true|''", "(?U:\\b)was\\b|false|10",
            "(?U)(?-U:\\b)was\\b|true|9", "(?U)(\\b)\\b|false|''", "(?:(?U)\\b)\\b|false|10",
            "\\\\b\\\\w|false|''", "\\Q\\b\\w\\E|false|''", "\\Q\\b|false|''", "[]\\w]|false|2",
            "[^]\\b]|false|3", "[(]\\b|false|3", "''|false|''", "\\|false|''", "\\p{L}\\s\\d\\h|false|''",
            "x)\\b|true|''", "(?<name>\\b)|false|8", "(?<!\\w)x|false|4"
        }
    )
    void findsEveryWordConstructReadInAsciiAlone(String expression, boolean unicode, String offsets) {
        String found = new AsciiWordReads(expression, unicode).offsets().stream().map(String::valueOf)
            .collect(Collectors.joining(","));
        assertEquals(offsets, found, expression);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "\\b|false|1", "\\b|true|0", "(?U)\\b|false|0", "(?i)\\b|true|0", "\\b(?-U)|true|1",
            "\\b(?U)|false|1", "(?U:\\w)\\w|false|1"
        }
    )
    void readsACompiledPatternFromTheFlagsItWasCompiledWith(String expression, boolean unicode, int count) {
        Pattern compiled = unicode ? Pattern.compile(expression, Pattern.UNICODE_CHARACTER_CLASS)
            : Pattern.compile(expression);
        assertEquals(count, AsciiWordReads.of(compiled).offsets().size(), expression);
    }

    @SneakyThrows
    private static Stream<String> unheldLiterals(Path file) {
        String owner = SOURCES.relativize(file).toString().replace(file.getFileSystem().getSeparator(), ".");
        String type = owner.substring(0, owner.length() - JAVA.length());
        return new JavaStringLiterals(Files.readString(file)).values().stream()
            .filter(literal -> unheld(literal, type))
            .map(literal -> file + ": " + literal);
    }

    @SneakyThrows
    private static Stream<String> unheldStrings(Path file) {
        return strings(JsonMapper.shared().readTree(file.toFile()))
            .filter(text -> unheld(text, ""))
            .map(text -> file + ": " + text);
    }

    private static Stream<String> strings(JsonNode node) {
        Stream<String> own = Stream.of(node).filter(JsonNode::isString).map(JsonNode::asString);
        Stream<JsonNode> children = StreamSupport.stream(node.spliterator(), false);
        return Stream.concat(own, children.flatMap(UnicodeWordPatternsTest::strings));
    }

    /*
     * Tells whether a text reads a word in ASCII alone without being part of a held Unicode pattern.
     * A text reading no word in ASCII alone needs no pattern. An empty owner accepts a pattern held
     * by any class, which is how a catalog is read, since its strings are compiled wherever they are
     * consumed.
     */
    private static boolean unheld(String text, String owner) {
        boolean ascii = !new AsciiWordReads(text, false).offsets().isEmpty();
        Pattern written = Pattern.compile(
            Arrays.stream(text.split(SPECIFIER, EVERY_PIECE)).map(Pattern::quote).collect(Collectors.joining(".*?")),
            Pattern.DOTALL
        );
        return ascii && HELD.entrySet().stream()
            .filter(entry -> owner.isEmpty() || entry.getValue().contains(owner))
            .noneMatch(entry -> written.matcher(entry.getKey().pattern()).find());
    }
}
