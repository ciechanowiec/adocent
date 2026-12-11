package eu.ciechanowiec.adocent.facts.parse;

import java.util.Optional;

/**
 * Assessed block ownership from a real native cursor, with native style and drawing classification.
 *
 * @param position     the one-based first content line in the expanded source
 * @param diagram      whether the intact native content establishes a supported drawing
 * @param style        the native block style, absent when that fact was not retained
 * @param language     optional selected-engine membership evidence for the exact native language
 * @param content      the native block content and substitutions, absent when that fact was not retained
 * @param highlighting the first text the selected Rouge highlighter lexes as an error, absent when none
 */
public record BlockOrigin(
    int position, boolean diagram, Optional<String> style, Optional<LanguageSupport> language,
    Optional<NativeContent> content, Optional<HighlightError> highlighting
) {
}
