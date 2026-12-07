package eu.ciechanowiec.adocent.watch;

import java.nio.file.Path;
import java.util.Optional;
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

    /**
     * Gives the committed images of the page served, if one is.
     *
     * @param served the page served, which is none before the first rendering
     * @return the committed images of the page, or none before the first rendering
     */
    static CommittedImages committedOf(Optional<ServedPage> served) {
        return served.map(ServedPage::committed).orElse(CommittedImages.NONE);
    }
}
