package eu.ciechanowiec.adocent.convert.pdf;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.ObjectMapper;

/**
 * Fresh native document conversions sharing only measured page reservations.
 */
@UtilityClass
public final class PdfPasses {

    private static final int LIMIT = 32;

    private static final String STABLE = "stable";

    /**
     * Repeats layout until the Ruby renderer confirms that its complete plan is stable.
     *
     * @param conversion one pass, given its private reservation manifest
     * @throws FailedRunException when the plan does not stabilize or its measurements cannot be read
     */
    public static void rendered(Consumer<Path> conversion) {
        Path manifest = temporary();
        ObjectMapper mapper = new ObjectMapper();
        try {
            for (int pass = 0; pass < LIMIT; pass++) {
                conversion.accept(manifest);
                if (mapper.readTree(Files.readString(manifest)).path(STABLE).asBoolean()) {
                    return;
                }
            }
            throw new FailedRunException("PDF footnote placement did not stabilize within " + LIMIT + " passes");
        } catch (IOException exception) {
            throw new FailedRunException("The PDF footnote layout measurements could not be read", exception);
        } finally {
            discarded(manifest);
        }
    }

    private static void discarded(Path manifest) {
        try {
            Files.deleteIfExists(manifest);
        } catch (IOException _) {
            // The registered exit cleanup retries without hiding a conversion failure.
        }
    }

    private static Path temporary() {
        try {
            Path manifest = Files.createTempFile("adocent-footnotes", ".json");
            Files.writeString(manifest, "{}");
            manifest.toFile().deleteOnExit();
            return manifest;
        } catch (IOException exception) {
            throw new FailedRunException("The PDF footnote layout cannot create its measurements", exception);
        }
    }
}
