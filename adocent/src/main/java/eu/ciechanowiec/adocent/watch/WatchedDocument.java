package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.host.GitDirectories;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;

/**
 * The document a preview shows, together with what it is read against and how it is named.
 *
 * @param repository the project repository the document belongs to
 * @param document   the document, past project path safety
 * @param name       the document named the way the person wrote it
 * @param git        where Git keeps the data of the repository, whose commit the preview compares with
 */
public record WatchedDocument(ProjectRepository repository, SafePath document, String name, GitDirectories git) {

    /**
     * Gives the document relative to the project repository root.
     *
     * @return the path the exchange names the document by
     */
    String relative() {
        return this.repository().root().relativize(this.document().value()).toString();
    }
}
