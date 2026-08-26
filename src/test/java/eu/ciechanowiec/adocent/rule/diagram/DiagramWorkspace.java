package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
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
     * Runs one diagram rule over one document.
     *
     * @param text  the document to check
     * @param check the rule to run over it
     * @return the messages of the findings the rule raised, in the order it raised them
     */
    List<String> raised(CharSequence text, BuiltInCheck check) {
        return check.findings(this.parsed(text)).stream().map(Finding::message).toList();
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
    private Document parsed(CharSequence text) {
        Path file = this.root().resolve(NAME);
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root());
        return new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
    }
}
