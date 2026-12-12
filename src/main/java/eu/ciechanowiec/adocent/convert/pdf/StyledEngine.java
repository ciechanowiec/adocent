package eu.ciechanowiec.adocent.convert.pdf;

import eu.ciechanowiec.adocent.convert.rendering.StagedResources;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import lombok.experimental.UtilityClass;

/**
 * The engine the PDF styling is loaded into.
 *
 * <p>The styling is a Ruby extension that reaches into parts of the PDF converter no Java call
 * exposes, so it is carried and loaded as the Ruby it is. Loading it registers it with the whole Ruby
 * runtime rather than with one conversion, which is why it goes into a runtime of its own: were it
 * loaded into the engine documents are read with, every document read afterwards in the same process
 * would come back shaped by it, and a lint run would report on a document nobody wrote.
 *
 * <p>The runtime is started once, because the styling is loaded by the path it was written out to and
 * loading the same path twice into one runtime does nothing.
 */
@UtilityClass
public final class StyledEngine {

    private static final AsciidoctorEngine ENGINE = started();

    /**
     * Gives the one engine every PDF conversion of the run renders with.
     *
     * @return the engine
     */
    public static AsciidoctorEngine engine() {
        return ENGINE;
    }

    private static AsciidoctorEngine started() {
        AsciidoctorEngine engine = AsciidoctorEngine.isolated();
        engine.requiring(StagedResources.style().toString());
        return engine;
    }
}
