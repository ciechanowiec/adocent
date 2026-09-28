package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;

/**
 * How a path is written for a person to read.
 *
 * <p>A path inside the directory the run was started in is written relative to that directory, which
 * is how the author wrote it and how the shell beside them names it. Any other path is written in
 * full, because a relative path climbing out of the directory reads worse than the path itself.
 *
 * <p>Inside the runtime image the directory the run was started in is the project repository root,
 * so a path the container writes reads relative to the repository, the way findings already name
 * their files.
 *
 * @param directory the directory paths are written relative to, absolute and normalized
 */
public record ShownPath(Path directory) {

    /**
     * Writes paths relative to the directory the current process was started in.
     *
     * @return the writer of paths for the current process
     */
    public static ShownPath here() {
        return new ShownPath(Path.of("").toAbsolutePath().normalize());
    }

    /**
     * Writes one path.
     *
     * @param path the path to write, relative to the directory when not absolute
     * @return the path relative to the directory when it lies inside it, the full path otherwise
     */
    public String of(Path path) {
        Path absolute = this.directory().resolve(path).normalize();
        return (absolute.startsWith(this.directory()) && !absolute.equals(this.directory())
            ? this.directory().relativize(absolute)
            : absolute).toString();
    }
}
