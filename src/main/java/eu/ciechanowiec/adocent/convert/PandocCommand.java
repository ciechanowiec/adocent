package eu.ciechanowiec.adocent.convert;

/**
 * The Pandoc executable a DOCX conversion calls.
 *
 * <p>adocent calls it directly, never through a command shell, so no argument it passes is ever
 * subject to shell word splitting, globbing, or substitution. The executable is a value rather than a
 * literal so that a test can point a conversion at an executable of its own and read back what adocent
 * asked for.
 *
 * @param executable the name of the Pandoc executable, or the path of one
 */
record PandocCommand(String executable) {

    private static final String PANDOC = "pandoc";

    /**
     * Names the Pandoc executable the runtime image carries on its search path.
     */
    PandocCommand() {
        this(PANDOC);
    }
}
