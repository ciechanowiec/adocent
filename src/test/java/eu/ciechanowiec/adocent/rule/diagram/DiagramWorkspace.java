package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;

/**
 * A directory one drawing is written into and one diagram rule is run over it in.
 *
 * <p>The fixture corpus runs a rule over four documents and no more, and a drawing carries far more
 * shapes than four documents can hold. The drawings a rule has to stand down over are written from
 * here instead: a box whose borders share no corner, a line between two borders that is not a wall
 * of either, and a drawing too small for the columns of it to say what its lifelines are.
 *
 * @param root the directory the document is written into
 */
record DiagramWorkspace(Path root) {

    private static final String NAME = "drawing.adoc";

    /**
     * Checks a geometry boundary only after its source has established one actual drawing.
     *
     * @param text  the complete native drawing context
     * @param check the geometry check
     * @return the findings' messages
     */
    List<String> drawn(CharSequence text, BuiltInCheck check) {
        ParsedDocument document = this.parsed(text);
        assertEquals(1, document.facts().diagrams().size());
        return check.findings(document).stream().map(Finding::message).toList();
    }

    /**
     * Runs one diagram rule over one document and reads where it objected.
     *
     * @param text  the document to check
     * @param check the rule to run over it
     * @return the one-based columns the findings were raised at, in the order they were raised
     */
    List<Integer> columns(CharSequence text, BuiltInCheck check) {
        return check.findings(this.parsed(text)).stream()
            .map(finding -> finding.span().startColumn())
            .toList();
    }

    @SneakyThrows
    private ParsedDocument parsed(CharSequence text) {
        Path file = this.root().resolve(NAME);
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root());
        return new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed();
    }
}
