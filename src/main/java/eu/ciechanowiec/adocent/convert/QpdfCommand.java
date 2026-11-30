package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.ExternalCall;
import java.time.Duration;

/**
 * The qpdf executable that recompresses a PDF once it is rendered.
 *
 * <p>adocent calls it directly, never through a command shell, so no argument it passes is ever
 * subject to shell word splitting, globbing, or substitution. The executable is a value rather than a
 * literal so that a test can point a conversion at an executable of its own and read back what adocent
 * asked for, and the wait is one so that a test can see a call that never finishes run out of it.
 *
 * @param executable the name of the qpdf executable, or the path of one
 * @param patience   how long a call is waited for before it is ended as one that did not finish
 */
record QpdfCommand(String executable, Duration patience) {

    private static final String QPDF = "qpdf";

    /**
     * Names the qpdf executable the runtime image carries on its search path.
     */
    QpdfCommand() {
        this(QPDF, ExternalCall.PATIENCE);
    }
}
