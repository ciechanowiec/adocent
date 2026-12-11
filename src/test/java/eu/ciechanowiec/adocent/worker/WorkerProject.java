package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.initialization.Initialization;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;

/*
 * A project repository set up the way an author sets one up, holding one document.
 *
 * The repository is initialized the way init initializes one, so the controlled files and the ignore
 * guarantee a lint verifies are the ones initialization writes rather than copies a test keeps of them.
 */
public record WorkerProject(Path root) {

    /**
     * The name of the document the project holds.
     */
    public static final String DOCUMENT = "README.adoc";

    /**
     * Initializes a project holding one document.
     *
     * @param workspace the directory to initialize
     * @param text      the document
     * @return the project
     */
    @SneakyThrows
    public static WorkerProject initialized(Path workspace, String text) {
        IsolatedAccount.repositoryAt(workspace);
        new Initialization(workspace, IsolatedAccount.configured()).performed();
        Files.writeString(workspace.resolve(DOCUMENT), text);
        return new WorkerProject(workspace);
    }

    /**
     * Gives the document, past project path safety.
     *
     * @return the document
     */
    public SafePath document() {
        return new ProjectRepository(this.root()).required(this.root().resolve(DOCUMENT));
    }

    /**
     * Puts a state of the files up for linting the way its rendering does, with a parse of the document.
     *
     * @param request the request naming the state
     * @return the state, with the document parsed as the files stand now
     */
    RenderedState rendered(UpdateRequest request) {
        ProjectRepository repository = new ProjectRepository(this.root());
        return new RenderedState(request, new DocumentParse(repository, this.document(), Language.ENGLISH).parsed());
    }

    /**
     * Writes one file of the project.
     *
     * @param name the path of the file, relative to the root
     * @param text the content
     */
    @SneakyThrows
    public void written(String name, String text) {
        Path file = this.root().resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
}
