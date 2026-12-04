package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/*
 * The side of the boundary is read from the carried reference alone, so every reading here is a
 * reading of a classpath resource. No Docker daemon takes part in it.
 */
class ContainerBoundaryTest {

    private static final String HOST_REFERENCE = "/container/host-reference.txt";

    private static final String NO_REFERENCE = "/container/no-such-reference.txt";

    private static final String UNPUBLISHED = "/container/unpublished-reference.txt";

    private static final HostSystem MAC_OS = new HostSystem("Mac OS X");

    private static final DockerCommand DOCKER = new DockerCommand("/usr/local/bin/docker");

    @Test
    void crossesIntoTheImageTheCarriedReferenceNames() {
        Optional<DockerInvocation> crossing = boundary(HOST_REFERENCE).crossing();
        assertEquals(
            Optional.of(new DockerInvocation(DOCKER, new RuntimeImage(carried()), MAC_OS)),
            crossing
        );
    }

    @Test
    void crossesNowhereWhenTheRunCarriesNoReference() {
        assertTrue(boundary(NO_REFERENCE).crossing().isEmpty());
    }

    /*
     * One need the host does not supply is enough to cross, whichever need it is.
     */
    @ParameterizedTest
    @EnumSource(RuntimeSupply.class)
    void crossesFromTheHostForAnyOneNeedItDoesNotSupply(RuntimeSupply need) {
        assertEquals(boundary(HOST_REFERENCE).crossing(), boundary(HOST_REFERENCE).crossingFor(Set.of(need)));
    }

    @Test
    void performsInsideTheImageWhateverACommandNeeds() {
        assertTrue(boundary(NO_REFERENCE).crossingFor(EnumSet.allOf(RuntimeSupply.class)).isEmpty());
    }

    /*
     * A command needing nothing is performed where it is, and the reference is never asked for the
     * image it names. A copy built outside a release carries a reference naming none, and a command
     * that does need the image is the only one that learns so.
     */
    @Test
    void neverAsksAReferenceNamingNoImageForACommandThatNeedsNothing() {
        ContainerBoundary unpublished = boundary(UNPUBLISHED);
        assertTrue(unpublished.crossingFor(Set.of()).isEmpty());
        Set<RuntimeSupply> needs = Set.of(RuntimeSupply.DOCUMENT_LIBRARIES);
        assertThrows(FailedRunException.class, () -> unpublished.crossingFor(needs));
    }

    @Test
    void readsTheReferenceTheBuildWritesWhenNoOtherIsNamed() {
        assertEquals(new RuntimeImageReference(), new ContainerBoundary().reference());
    }

    private static ContainerBoundary boundary(String resource) {
        return new ContainerBoundary(new RuntimeImageReference(resource), DOCKER, MAC_OS);
    }

    /*
     * The reference the test resource carries, read the way the boundary reads it, so that the image
     * the crossing names is compared against the file rather than against a copy of its text.
     */
    private static String carried() {
        return new RuntimeImageReference(HOST_REFERENCE).compiled().orElseThrow().reference();
    }
}
