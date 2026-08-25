package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    private static final String PREFIX = "ghcr.io/ciechanowiec/adocent@sha256:";

    @Test
    void runsOnTheHostWhenTheJarCarriesTheCompiledReference() {
        assertEquals(ExecutionMode.HOST, new RuntimeImageReference().mode());
    }

    @Test
    void readsTheCompiledReferenceTheBuildWroteIntoTheJar() {
        Optional<RuntimeImage> compiled = new RuntimeImageReference().compiled();
        assertTrue(compiled.map(RuntimeImage::reference).orElseThrow().startsWith(PREFIX));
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
