package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;

/**
 * A titled document holding one body of source, written into a test repository and parsed in one
 * language, beside the HTML the renderer makes of a source fragment.
 *
 * @param root     the repository the document is written into
 * @param language the language the document is parsed in
 */
record NotesDocument(Path root, Language language) {

    /**
     * Writes the body under a document title and parses it.
     *
     * @param body the source written below the title
     * @return the parsed document
     */
    @SneakyThrows
    ParsedDocument parsed(String body) {
        Path input = this.root().resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root());
        return new DocumentParse(repository, repository.required(input), this.language()).parsed();
    }

    /**
     * Renders a source fragment the way the default HTML conversion does.
     *
     * @param source the fragment to render
     * @return the rendered HTML, without a document frame
     */
    static String rendered(String source) {
        return new AsciidoctorEngine().converted(
            source, Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
    }
}
