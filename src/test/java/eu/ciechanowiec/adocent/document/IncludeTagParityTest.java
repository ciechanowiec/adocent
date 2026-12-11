package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.log.LogRecord;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The expansion of adocent read beside the include processor of the packaged Asciidoctor.
 *
 * <p>adocent expands include directives itself, so the lines it checks and the complaints it
 * raises about the tags a directive names are only right while they are the lines Asciidoctor
 * renders and the warnings Asciidoctor writes for the same file. Both readers here are the real
 * ones: the same file and directive are expanded by adocent and loaded by the engine the JAR
 * carries, and the two answers are compared rather than either being compared with a hand-written
 * expectation.
 */
class IncludeTagParityTest {

    private static final String TAG_A = "tag=a";

    private static final String FILE = "sample.py";

    private static final Pattern QUOTED = Pattern.compile("'([^']*)'");

    private static final Map<String, String> NATIVE_KINDS = Map.of(
        "not found", "missing", "detected unclosed", "unclosed",
        "unexpected end", "unexpected", "mismatched end", "mismatched"
    );

    private static final Map<String, String> ADOCENT_KINDS = Map.of(
        "declares no", "missing", "unclosed", "unclosed", "which no open tag", "unexpected",
        "is open inside it", "mismatched"
    );

    private static final String REGIONS = """
        # tag::a[]
        one
        # end::a[]
        # tag::b[]
        two
        # end::b[]
        """;

    private static final String ABSENT = "include::sample.py[tag=absent]";

    private static final String JOINED = """
        # tag::a;b[]
        joined
        # end::a;b[]
        # tag::a,b[]
        comma
        # end::a,b[]
        """;

    private static final String NESTED = """
        # tag::a[]
        one
        # tag::b[]
        two
        # end::a[]
        three
        # end::b[]
        """;

    @ParameterizedTest
    @MethodSource("selections")
    void takesTheLinesAndRaisesTheComplaintsTheNativeIncludeDoes(
        String attributes, String file, @TempDir Path workspace
    ) {
        assertParity(attributes, file, workspace);
    }

    private static void assertParity(String attributes, String file, Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(FILE, file);
        String book = "= Title%n%n[source,python]%n----%ninclude::%s[%s]%n----%n".formatted(FILE, attributes);
        ParsedDocument document = fixtures.parsed(Fixtures.BOOK_NAME, book, Language.ENGLISH);
        Collection<LogRecord> raised = new ArrayList<>();
        StructuralNode root = new AsciidoctorEngine().loaded(
            book, Options.builder().safe(SafeMode.SAFE).baseDir(workspace.toFile()).build(), raised
        );
        assertEquals(nativeLines(root), expandedLines(document), attributes);
        assertEquals(
            raised.stream().map(LogRecord::getMessage).map(message -> kind(message, NATIVE_KINDS)).toList(),
            document.document().reading().diagnostics().stream().map(RenderDiagnostic::message)
                .map(message -> kind(message, ADOCENT_KINDS)).toList(),
            attributes
        );
    }

    private static List<String> expandedLines(ParsedDocument document) {
        Path named = Path.of(FILE);
        return document.document().source().lines().stream()
            .filter(line -> line.path().equals(named))
            .map(SourceLine::text)
            .toList();
    }

    private static List<String> nativeLines(StructuralNode root) {
        Block listing = (Block) root.findBy(Map.of("context", ":listing")).getFirst();
        String source = listing.getSource();
        return source.isEmpty() ? List.of() : source.lines().toList();
    }

    /*
     * A complaint is compared by its kind and by the names it quotes, in their natural order, which
     * is what the two readers agree on. Their wording differs, since adocent names the included file
     * the way the directive wrote it and phrases every complaint the way its other findings are
     * phrased, and the two name the tags of a mismatched end in opposite order.
     */
    private static String kind(String message, Map<String, String> kinds) {
        String found = kinds.entrySet().stream()
            .filter(entry -> message.contains(entry.getKey()))
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse(message);
        return Stream.concat(
            Stream.of(found), QUOTED.matcher(message).results().map(quoted -> quoted.group(1)).sorted()
        ).toList()
            .toString();
    }

    private static Stream<Arguments> selections() {
        return Stream.of(
            Arguments.of(TAG_A, REGIONS),
            Arguments.of("tag=A", REGIONS),
            Arguments.of("tags=a;absent", REGIONS),
            Arguments.of("tags=x;a;y", REGIONS),
            Arguments.of("tags=\"a, b\"", REGIONS),
            Arguments.of("tags=\"a;b,b\"", REGIONS),
            Arguments.of(TAG_A, "import json\n# tag::a[]\ndef a():\n    pass\n"),
            Arguments.of(TAG_A, "# tag::a[]\ndef a():\n    pass\n# end::b[]\n"),
            Arguments.of(TAG_A, "def a():\n    pass\n# end::a[]\n"),
            Arguments.of("tags=a;b", NESTED),
            Arguments.of(TAG_A, NESTED),
            Arguments.of("tag=b", NESTED),
            Arguments.of(TAG_A, "# tag::a[]\n# end::a[]\ndef b():\n    pass\n"),
            Arguments.of(TAG_A, "# mytag::a[]\none\n# end::a[]\n"),
            Arguments.of(TAG_A, "# étag::a[]\none\n# end::a[]\n"),
            Arguments.of(TAG_A, "#tag::a[]x\none\n# end::a[]\n"),
            Arguments.of(TAG_A, "# tag::a[]\t\none\n# end::a[]\n"),
            Arguments.of(TAG_A, "#tag::a[] opens\none\n# end::a[]\n"),
            Arguments.of("tag=a:b", "# tag::a:b[]\none\n# end::a:b[]\n"),
            Arguments.of(TAG_A, "# tag::a[]\none\n# end::a[]\n# tag::a[]\ntwo\n# end::a[]\n"),
            Arguments.of(TAG_A, "# tag::a[]\none\n# tag::a[]\ntwo\n# end::a[]\n"),
            Arguments.of("tag=", REGIONS),
            Arguments.of("lines=2..3", REGIONS),
            Arguments.of("lines=50..60", REGIONS),
            Arguments.of("tag=a;b", REGIONS),
            Arguments.of("tag=a;b", JOINED),
            Arguments.of("tag=\"a,b\"", REGIONS),
            Arguments.of("tag=\"a,b\"", JOINED),
            Arguments.of("tag=a;!b", REGIONS),
            Arguments.of("tag=\" a\"", REGIONS),
            Arguments.of("tags=\" a;b\"", REGIONS),
            Arguments.of("tags=\"a;b \"", REGIONS),
            Arguments.of("tags=", REGIONS)
        );
    }

    /*
     * A character before the keyword decides whether the line is a marker, by the word characters of
     * the engine rather than by any list written here, and so does a character after the brackets.
     */
    @ParameterizedTest
    @MethodSource("surroundings")
    void recognizesAMarkerExactlyWhereTheNativeIncludeDoes(String before, String after, @TempDir Path workspace) {
        assertParity(
            TAG_A, "#" + before + "tag::a[]" + after + "\none\n# end::a[]\n", workspace
        );
    }

    /*
     * The characters are named by their Unicode names: letter numbers, a superscript digit, a vulgar
     * fraction, a circled letter, the zero-width joiners and a no-break space before the keyword, and
     * the line, paragraph and next-line separators, a no-break space and a tab after the brackets.
     */
    private static Stream<Arguments> surroundings() {
        return Stream.concat(
            Stream.of(
                "ROMAN NUMERAL ONE", "IDEOGRAPHIC NUMBER ZERO", "SUPERSCRIPT TWO", "VULGAR FRACTION ONE HALF",
                "CIRCLED LATIN CAPITAL LETTER A", "ZERO WIDTH JOINER", "ZERO WIDTH NON-JOINER", "NO-BREAK SPACE",
                "LATIN SMALL LETTER A", "LOW LINE", "DIGIT ONE", "SPACE"
            ).map(before -> Arguments.of(Character.toString(Character.codePointOf(before)), "")),
            Stream.of(
                "LINE SEPARATOR", "PARAGRAPH SEPARATOR", "NEXT LINE (NEL)", "NO-BREAK SPACE", "SPACE",
                "CHARACTER TABULATION"
            ).map(after -> Arguments.of("", Character.toString(Character.codePointOf(after))))
        );
    }

    /*
     * Asciidoctor passes over a directive in a comment block, in a conditional that does not hold and
     * in a file that is not AsciiDoc, and warns about nothing there. It warns about a directive in a
     * conditional that holds and in an included AsciiDoc file.
     */
    @ParameterizedTest
    @MethodSource("contexts")
    void complainsOnlyAboutTheDirectivesTheNativeParseReaches(String book, @TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(FILE, REGIONS);
        fixtures.written("nested.adoc", ABSENT + "\n");
        fixtures.written("nested.py", ABSENT + "\n");
        ParsedDocument document = fixtures.parsed(Fixtures.BOOK_NAME, book, Language.ENGLISH);
        Collection<LogRecord> raised = new ArrayList<>();
        new AsciidoctorEngine().loaded(
            book, Options.builder().safe(SafeMode.SAFE).baseDir(workspace.toFile()).build(), raised
        );
        assertEquals(
            raised.stream().map(LogRecord::getMessage).map(message -> kind(message, NATIVE_KINDS)).toList(),
            document.document().reading().diagnostics().stream().map(RenderDiagnostic::message)
                .map(message -> kind(message, ADOCENT_KINDS)).toList(),
            book
        );
    }

    private static Stream<String> contexts() {
        return Stream.of(
            "= Title\n\n////\n" + ABSENT + "\n////\n",
            "= Title\n\nifdef::nothing[]\n" + ABSENT + "\nendif::[]\n",
            "= Title\n\nifndef::doctype[]\n" + ABSENT + "\nendif::[]\n",
            "= Title\n\nifeval::[1 == 2]\n" + ABSENT + "\nendif::[]\n",
            "= Title\n\nifdef::nothing[" + ABSENT + "]\n",
            "= Title\n\nifdef::doctype[]\n" + ABSENT + "\nendif::[]\n",
            "= Title\n:set:\n\nifdef::set[]\n" + ABSENT + "\nendif::[]\n",
            "= Title\n\n----\n" + ABSENT + "\n----\n",
            "= Title\n\n////\ninclude::nested.adoc[]\n////\n\ninclude::nested.adoc[]\n",
            "= Title\n\n[source,python]\n----\ninclude::nested.py[]\n----\n",
            "= Title\n\n" + ABSENT + "\n\n" + ABSENT + "\n"
        );
    }
}
