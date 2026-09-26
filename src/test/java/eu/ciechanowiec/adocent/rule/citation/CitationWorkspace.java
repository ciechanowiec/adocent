package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;

/**
 * A directory one document is written into and one citation rule is run over it in.
 *
 * <p>An entry departs from the written form of an entry in nine separate ways, and the fixture
 * corpus of a rule holds four documents, so most of those departures cannot be shown there. They are
 * written from here instead, each in a document of its own, so that what a rule says about one
 * departure is read without the others standing beside it.
 *
 * @param root the directory the document is written into
 */
record CitationWorkspace(Path root) {

    private static final String NAME = "sources.adoc";

    /**
     * Runs one citation rule over one document.
     *
     * @param text  the document to check
     * @param check the rule to run over it
     * @return the messages of the findings the rule raised, in the order it raised them
     */
    List<String> raised(CharSequence text, BuiltInCheck check) {
        return check.findings(this.parsed(text)).stream().map(Finding::message).toList();
    }

    /**
     * Writes one bibliography into the document a citation rule is run over.
     *
     * @param written the bibliography, from its anchor down, as the document writes it
     * @return the document carrying it, whose first bibliography line is the fifth
     */
    static String around(String written) {
        return """
            = Storage Notes

            The retention period is 90 calendar days.

            %s
            """.formatted(written);
    }

    /**
     * Parses one document the way a run parses it.
     *
     * @param text the document to parse
     * @return the parsed model of it
     */
    @SneakyThrows
    ParsedDocument parsed(CharSequence text) {
        Path file = this.root().resolve(NAME);
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root());
        return new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed();
    }
}
