package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/*
 * The host mode is read from the resource the build really writes into the JAR, so what these tests
 * prove about mode selection is what a run gets rather than what a copy made for the occasion would
 * give. The two other resources stand for the copy of the JAR the runtime image carries, which the
 * build leaves without a reference.
 */
class RuntimeImageReferenceTest {

    private static final String ABSENT = "/container/no-such-reference.txt";

    private static final String BLANK = "/container/blank-reference.txt";

    private static final String HOST = "/container/host-reference.txt";

    private static final String UNPUBLISHED = "/container/unpublished-reference.txt";

    private static final String LOCAL = "/container/local-reference.txt";

    private static final String PREFIX = "ghcr.io/ciechanowiec/adocent@sha256:";

    @Test
    void runsOnTheHostWhenTheJarCarriesTheCompiledReference() {
        assertEquals(ExecutionMode.HOST, new RuntimeImageReference().mode());
    }

    @Test
    void readsTheCompiledReferenceTheJarCarries() {
        Optional<RuntimeImage> compiled = new RuntimeImageReference(HOST).compiled();
        assertTrue(compiled.map(RuntimeImage::reference).orElseThrow().startsWith(PREFIX));
    }

    /*
     * A build outside a release writes the placeholder the pom carries, so this is what every copy of
     * adocent that was not published looks like. It still runs on the host, because the resource is
     * there, and it still names nothing to a reader, because the resource names nothing.
     */
    @Test
    void refusesToStartTheImageAPlaceholderNamesWhileStillRunningOnTheHost() {
        RuntimeImageReference reference = new RuntimeImageReference(UNPUBLISHED);
        assertEquals(ExecutionMode.HOST, reference.mode());
        assertEquals(Optional.empty(), reference.startable());
        assertThrows(FailedRunException.class, reference::compiled);
    }

    /*
     * The installer run from a source repository writes the image ID of the image it built, which the
     * JAR both names to a reader and starts. A copy installed that way is on the host side of the
     * boundary exactly as a released copy is, and differs from one only in what resolves its
     * reference.
     */
    @Test
    void startsTheImageAnInstallerBuiltOnTheHostThatCarriesIt() {
        RuntimeImageReference reference = new RuntimeImageReference(LOCAL);
        assertEquals(ExecutionMode.HOST, reference.mode());
        assertTrue(reference.compiled().map(RuntimeImage::reference).orElseThrow().startsWith("sha256:"));
        assertEquals(reference.compiled(), reference.startable());
    }

    @Test
    void runsInsideTheContainerWhenTheJarCarriesNoReference() {
        assertEquals(ExecutionMode.IN_CONTAINER, new RuntimeImageReference(ABSENT).mode());
    }

    @Test
    void carriesNoRuntimeImageWhenTheJarCarriesNoReference() {
        assertEquals(Optional.empty(), new RuntimeImageReference(ABSENT).compiled());
    }

    @Test
    void treatsAReferenceOfWhitespaceAloneAsNoReferenceAtAll() {
        assertEquals(ExecutionMode.IN_CONTAINER, new RuntimeImageReference(BLANK).mode());
    }

    @Test
    void readsTheReferenceFromThePathTheBuildWritesItTo() {
        assertEquals("/container/runtime-image.txt", new RuntimeImageReference().resource());
    }
}
