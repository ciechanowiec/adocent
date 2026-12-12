package eu.ciechanowiec.adocent.convert.rendering;

import java.nio.file.Path;

/**
 * The production of the content of one output file at a path chosen for it.
 *
 * <p>A conversion is handed the path it writes to rather than choosing it, which is what lets the
 * same conversion write to a scratch file one moment and be replaced into place the next. A
 * conversion that cannot finish throws instead of leaving a partial file behind.
 */
@FunctionalInterface
public interface Rendering {

    /**
     * Writes the complete content of one output file.
     *
     * @param target the path to write the content to, which no other conversion writes to
     */
    void into(Path target);
}
