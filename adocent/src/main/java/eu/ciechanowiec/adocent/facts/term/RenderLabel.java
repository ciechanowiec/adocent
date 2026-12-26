package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the render label group.
 */
public enum RenderLabel implements FixedWording {

    /**
     * {@code Appendix}.
     */
    RENDER_APPENDIX_CAPTION("rendering.appendixCaption"),

    /**
     * {@code Caution}.
     */
    RENDER_CAUTION_CAPTION("rendering.cautionCaption"),

    /**
     * {@code Chapter}.
     */
    RENDER_CHAPTER_SIGNIFIER("rendering.chapterSignifier"),

    /**
     * {@code Example}.
     */
    RENDER_EXAMPLE_CAPTION("rendering.exampleCaption"),

    /**
     * {@code Figure}.
     */
    RENDER_FIGURE_CAPTION("rendering.figureCaption"),

    /**
     * {@code Important}.
     */
    RENDER_IMPORTANT_CAPTION("rendering.importantCaption"),

    /**
     * {@code Last updated}.
     */
    RENDER_LAST_UPDATE_LABEL("rendering.lastUpdateLabel"),

    /**
     * {@code Name}.
     */
    RENDER_MANNAME_TITLE("rendering.mannameTitle"),

    /**
     * {@code Note}.
     */
    RENDER_NOTE_CAPTION("rendering.noteCaption"),

    /**
     * {@code Part}.
     */
    RENDER_PART_SIGNIFIER("rendering.partSignifier"),

    /**
     * The section-reference label.
     */
    RENDER_SECTION_REFSIG("rendering.sectionRefsig"),

    /**
     * {@code Table}.
     */
    RENDER_TABLE_CAPTION("rendering.tableCaption"),

    /**
     * {@code Tip}.
     */
    RENDER_TIP_CAPTION("rendering.tipCaption"),

    /**
     * {@code Table of Contents}.
     */
    RENDER_TOC_TITLE("rendering.tocTitle"),

    /**
     * {@code Untitled}.
     */
    RENDER_UNTITLED_LABEL("rendering.untitledLabel"),

    /**
     * {@code Version}.
     */
    RENDER_VERSION_LABEL("rendering.versionLabel"),

    /**
     * {@code Warning}.
     */
    RENDER_WARNING_CAPTION("rendering.warningCaption");

    private final String id;

    RenderLabel(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
