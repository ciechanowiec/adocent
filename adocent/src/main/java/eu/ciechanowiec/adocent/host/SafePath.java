package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;

/**
 * An absolute, normalized path that passed project path safety.
 *
 * <p>A value of this type exists only where {@link ProjectRepository#verified(Path)} produced it, so
 * a component that accepts a {@link SafePath} rather than a {@link Path} states in its signature
 * that the verification already happened.
 *
 * @param value the verified path, absolute and normalized
 */
public record SafePath(Path value) {
}
