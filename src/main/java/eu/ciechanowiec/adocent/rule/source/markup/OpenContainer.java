package eu.ciechanowiec.adocent.rule.source.markup;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * An archived container open for one reading, whose parts share one budget of inflated bytes.
 *
 * <p>Every part is counted against the same budget, so a container of many parts, each one small
 * enough on its own, is refused once all it inflates to together runs past the most one container
 * is read to.
 */
public final class OpenContainer {

    private final ZipFile archive;

    private final AtomicLong inflated;

    /**
     * Starts a reading of an open container with nothing read yet.
     *
     * @param archive the container, open for as long as the reading lasts
     */
    public OpenContainer(ZipFile archive) {
        this.archive = archive;
        this.inflated = new AtomicLong();
    }

    /**
     * Finds a part by the name it is stored under.
     *
     * @param name the name of the part
     * @return the part, or nothing when the container does not carry it
     */
    public Optional<ZipEntry> entry(String name) {
        return Optional.ofNullable(this.archive.getEntry(name));
    }

    /**
     * Lists the names of the parts the container carries.
     *
     * @return the names, in the order the container lists them
     */
    public Stream<String> names() {
        return this.archive.stream().map(ZipEntry::getName);
    }

    /**
     * Opens a part for reading, counted against the budget the whole container shares.
     *
     * @param entry the part
     * @return the inflated bytes of the part
     * @throws IOException when the part cannot be opened
     */
    public InputStream part(ZipEntry entry) throws IOException {
        return new BoundedInput(this.archive.getInputStream(entry), entry.getName(), this.inflated);
    }
}
