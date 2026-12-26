package eu.ciechanowiec.adocent.watch;

import java.nio.file.Path;
import java.util.Set;

/**
 * The rendering the preview server answers for, with the local files it hands out beside it and the
 * images it shows as the last commit holds them.
 *
 * @param html      the rendering
 * @param files     every local file the rendering refers to or shows, absolute and normalized
 * @param committed the images the rendering shows as the last commit holds them
 */
record ServedPage(String html, Set<Path> files, CommittedImages committed) {

    /**
     * Copies the files so that the page states what it was given.
     */
    ServedPage {
        files = Set.copyOf(files);
    }

    @Override
    public Set<Path> files() {
        return Set.copyOf(this.files);
    }
}
