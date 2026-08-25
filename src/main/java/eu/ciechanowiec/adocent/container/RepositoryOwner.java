package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The numeric identity that owns the project repository root.
 *
 * <p>A container running under this identity writes every file with the same owner as the directory
 * it was started for, which is what keeps a converted document editable by the author afterwards.
 *
 * @param userId  the numeric user identifier owning the project repository root
 * @param groupId the numeric group identifier owning the project repository root
 */
public record RepositoryOwner(int userId, int groupId) {

    private static final String USER_ATTRIBUTE = "unix:uid";

    private static final String GROUP_ATTRIBUTE = "unix:gid";

    /**
     * Reads the identity a container started for this repository has to run under.
     *
     * @param system the operating system the host run sits on
     * @param root   the project repository root, already past project path safety
     * @return the identity owning the root, or an empty result on a host system that maps ownership
     *         by itself
     * @throws FailedRunException when the identity owning the root cannot be read
     */
    public static Optional<RepositoryOwner> of(HostSystem system, SafePath root) {
        return system.mapsRepositoryOwnership()
            ? Optional.of(owning(root.value()))
            : Optional.empty();
    }

    private static RepositoryOwner owning(Path root) {
        try {
            return new RepositoryOwner(numeric(root, USER_ATTRIBUTE), numeric(root, GROUP_ATTRIBUTE));
        } catch (IOException exception) {
            throw new FailedRunException(
                "The numeric owner of the project repository root %s cannot be read".formatted(root),
                exception
            );
        }
    }

    private static int numeric(Path root, String attribute) throws IOException {
        Object read = Files.getAttribute(root, attribute);
        return ((Number) read).intValue();
    }

    /**
     * Writes the identity the way the container run option spells it.
     *
     * @return the user and group identifiers separated by a colon
     */
    public String option() {
        return "%d:%d".formatted(this.userId(), this.groupId());
    }
}
