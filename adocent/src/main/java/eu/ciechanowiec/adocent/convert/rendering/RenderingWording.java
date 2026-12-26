package eu.ciechanowiec.adocent.convert.rendering;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.FixedWording;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.facts.term.RenderLabel;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Map;
import java.util.stream.Stream;
import org.asciidoctor.Attributes;
import org.asciidoctor.AttributesBuilder;

/**
 * Localized automatic labels passed to every rendering route as overridable defaults.
 *
 * <p>The attributes of a conversion profile follow the labels and are handed over without a trailing
 * at sign, so each of them outranks both the label of the same name and a declaration of the same
 * attribute in the document. A profile changing the revision date of a document that declares one is
 * therefore read as the profile says.
 *
 * @param language the resolved document language
 * @param profile  the attributes of the conversion profile, none without a profile
 */
public record RenderingWording(Language language, Map<String, String> profile) {

    private static final Map<String, FixedWording> LABELS = Map.ofEntries(
        Map.entry("appendix-caption", RenderLabel.RENDER_APPENDIX_CAPTION),
        Map.entry("caution-caption", RenderLabel.RENDER_CAUTION_CAPTION),
        Map.entry("chapter-signifier", RenderLabel.RENDER_CHAPTER_SIGNIFIER),
        Map.entry("example-caption", RenderLabel.RENDER_EXAMPLE_CAPTION),
        Map.entry("figure-caption", RenderLabel.RENDER_FIGURE_CAPTION),
        Map.entry("important-caption", RenderLabel.RENDER_IMPORTANT_CAPTION),
        Map.entry("last-update-label", RenderLabel.RENDER_LAST_UPDATE_LABEL),
        Map.entry("manname-title", RenderLabel.RENDER_MANNAME_TITLE),
        Map.entry("note-caption", RenderLabel.RENDER_NOTE_CAPTION),
        Map.entry("part-signifier", RenderLabel.RENDER_PART_SIGNIFIER),
        Map.entry("section-refsig", RenderLabel.RENDER_SECTION_REFSIG),
        Map.entry("table-caption", RenderLabel.RENDER_TABLE_CAPTION),
        Map.entry("tip-caption", RenderLabel.RENDER_TIP_CAPTION),
        Map.entry("toc-title", RenderLabel.RENDER_TOC_TITLE),
        Map.entry("untitled-label", RenderLabel.RENDER_UNTITLED_LABEL),
        Map.entry("version-label", RenderLabel.RENDER_VERSION_LABEL),
        Map.entry("warning-caption", RenderLabel.RENDER_WARNING_CAPTION)
    );

    /**
     * Keeps an unchangeable copy of the profile attributes.
     */
    public RenderingWording {
        profile = Map.copyOf(profile);
    }

    RenderingWording(Language language) {
        this(language, Map.of());
    }

    /**
     * Builds the attributes every rendering route starts from: the localized labels as defaults
     * a document may override, then the attributes of the conversion profile.
     *
     * @return the attributes
     */
    public AttributesBuilder builder() {
        Stream<Map.Entry<String, Object>> labels = LABELS.entrySet().stream().map(
            entry -> Map.entry(entry.getKey(), WordingCatalog.carried().text(entry.getValue(), this.language()) + "@")
        );
        Stream<Map.Entry<String, Object>> structural = Stream.of(
            Map.entry("lang", this.language().label()),
            Map.entry("appendix-refsig", "{appendix-caption}@"),
            Map.entry("chapter-refsig", "{chapter-signifier}@"),
            Map.entry("part-refsig", "{part-signifier}@"),
            Map.entry(
                "adocent-footnote-continuation", WordingCatalog.carried().text(
                    MarkerWording.CONTINUATION, this.language()
                )
            )
        );
        AttributesBuilder builder = Attributes.builder();
        Stream.concat(labels, structural).forEach(entry -> builder.attribute(entry.getKey(), entry.getValue()));
        this.profile().forEach(builder::attribute);
        return builder;
    }
}
