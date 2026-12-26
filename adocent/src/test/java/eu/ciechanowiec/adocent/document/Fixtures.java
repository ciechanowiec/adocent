package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.expansion.SourceExpansion;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.SneakyThrows;

/**
 * The documents the tests of the model are read from.
 *
 * <p>One fixture exercises every type of the model at once, and its line numbers are what the tests
 * assert spans against, so the fixture is written here in full rather than assembled per test.
 */
record Fixtures(Path root) {

    static final String BOOK = """
        = Adocent Model Fixture
        :owner: adocent

        [[intro]]
        == Introduction

        The first sentence of {owner} lives here. A second sentence follows it.

        NOTE: An inline admonition carries wording too.

        * first item
        * second item
        +
        A continuation paragraph belongs to the second item.

        [source,java]
        ----
        int answer = 42;
        ----

        ....
        +---+
        | A |
        +---+
        ....

        |===
        |Head A |Head B

        |Body A |Body B
        |===

        // A comment line nobody reads.
        See <<intro>> and <<missing>>.

        Run `mvn clean package` at https://example.com/tool now.

        A claim needs a source.footnote:one[<<web-source>>, p. 12: "+exact wording+".]
        The same source again.footnote:one[]

        include::chapter.adoc[]

        include::absent.adoc[]

        [[sources]]
        == Sources

        . [[web-source,Example Source]]_Example Source_
        [horizontal.source-fields]
        Type:: Web page
        URL:: https://example.com/page
        Accessed:: 2026-08-25
        Status:: Live
        """;

    static final String CHAPTER = """
        == Included Chapter

        A sentence written in the included file.
        """;

    static final String BOOK_NAME = "book.adoc";

    private static final Pattern SPAN = Pattern.compile("^(\\S+) (\\d+):(\\d+)-(\\d+):(\\d+)$");

    /**
     * Reads a span written the way a finding names one.
     *
     * <p>A span is written as the file it names, then the line and column it starts at, then the line
     * and column it ends at, as in {@code book.adoc 5:4-5:15}. A test asserting a span therefore reads
     * as the finding the span would be reported in, rather than as five numbers in a row.
     *
     * @param written the span as text
     * @return the span the text names
     */
    static SourceSpan span(CharSequence written) {
        Matcher named = SPAN.matcher(written);
        if (!named.matches()) {
            throw new IllegalArgumentException("A span is written as path line:column-line:column");
        }
        return new SourceSpan(
            Path.of(named.group(1)),
            Integer.parseInt(named.group(2)),
            Integer.parseInt(named.group(3)),
            Integer.parseInt(named.group(4)),
            Integer.parseInt(named.group(5))
        );
    }

    ParsedDocument book() {
        this.written("chapter.adoc", CHAPTER);
        return this.parsed(BOOK_NAME, BOOK, Language.ENGLISH);
    }

    ParsedDocument parsed(String name, CharSequence text, Language fallback) {
        ProjectRepository repository = new ProjectRepository(this.root());
        return new DocumentParse(repository, repository.required(this.written(name, text)), fallback).parsed();
    }

    DocumentSource sources(CharSequence text) {
        ProjectRepository repository = new ProjectRepository(this.root());
        return new SourceExpansion(repository, repository.required(this.written("plain.adoc", text))).written()
            .source();
    }

    @SneakyThrows
    Path written(String name, CharSequence text) {
        Path file = this.root().resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
        return file;
    }
}
