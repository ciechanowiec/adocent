package eu.ciechanowiec.adocent.container;

/**
 * The Docker executable adocent calls.
 *
 * <p>adocent calls it directly, never through a command shell, so no argument it passes is ever
 * subject to shell word splitting, globbing, or substitution. The executable is a value rather than a
 * literal so that a test can point a run at an executable of its own and read back what adocent
 * asked for.
 *
 * @param executable the name of the Docker executable, or the path of one
 */
public record DockerCommand(String executable) {

    private static final String DOCKER = "docker";

    /**
     * Names the Docker executable the host is expected to carry on its search path.
     */
    public DockerCommand() {
        this(DOCKER);
    }
}
