package eu.ciechanowiec.adocent.api;

import java.util.Optional;

/**
 * Assessed block ownership from a real native cursor, with native style and drawing classification.
 *
 * @param position the one-based first content line in the expanded source
 * @param diagram  whether the intact native content establishes a supported drawing
 * @param style    the native block style, absent when that fact was not retained
 * @param language optional selected-engine membership evidence for the exact native language
 */
public record BlockOrigin(
    int position, boolean diagram, Optional<String> style, Optional<LanguageSupport> language
) {

    /**
     * Preserves construction without assessed native style.
     *
     * @param position the one-based first content line in the expanded source
     * @param diagram  the established drawing classification
     */
    public BlockOrigin(int position, boolean diagram) {
        this(position, diagram, Optional.empty(), Optional.empty());
    }

    /**
     * Preserves construction with style but without selected-engine evidence.
     *
     * @param position the one-based first content line in the expanded source
     * @param diagram  the established drawing classification
     * @param style    the assessed native block style
     */
    public BlockOrigin(int position, boolean diagram, Optional<String> style) {
        this(position, diagram, style, Optional.empty());
    }
}
