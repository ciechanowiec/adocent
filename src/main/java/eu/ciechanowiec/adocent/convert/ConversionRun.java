package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.config.ConfiguredLanguage;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One conversion run over one document.
 *
 * <p>The order the steps take is the whole of what this type is. Everything the document pulls in is
 * checked against the project repository before any converter opens any of it, the resources the run
 * is styled by are chosen once for every format rather than per format, and the formats are then
 * produced one after another. No rule of the effective registry is applied to the document: the
 * registry is established because the configuration file is read against it, not because a conversion
 * has anything to check.
 *
 * <p>The formats are produced in the order they are declared rather than the order they were written,
 * so a run naming the same formats always writes them in the same order. A format that fails stops the
 * run there, which leaves the output file of that format as it was and leaves the formats already
 * produced standing.
 *
 * <p>The document is converted first without any conversion profile and then once under each profile
 * the configuration file declares, in the order it declares them. Each profile reads the document
 * afresh with its attributes set, because the conditionals those attributes decide shape the model
 * the export is prepared from as much as the page it is rendered to.
 *
 * @param rules  the rules and configuration of the project repository
 * @param input  the document to convert
 * @param pandoc the Pandoc executable a DOCX conversion calls
 */
public record ConversionRun(ProjectRuleSet rules, SafePath input, PandocCommand pandoc) {

    private static final String REPOSITORY = "adocent-repository";

    private static final String READABLE = "adocent-readable";

    /*
     * A preview page is written to a scratch file outside the repository and served from the
     * repository, so a style sheet copied beside the scratch file is never read. The copy is turned
     * off for the preview in a way the document cannot turn on again, rather than written outside the
     * repository, where the path check would refuse it.
     */
    private static final String UNCOPIED = "copycss!";

    /**
     * Establishes the run over a repository whose rule set is already known.
     *
     * @param rules the rules and configuration of the project repository
     * @param input the document to convert
     */
    public ConversionRun(ProjectRuleSet rules, SafePath input) {
        this(rules, input, new PandocCommand());
    }

    /**
     * Produces every requested format without a conversion profile and under each declared profile.
     *
     * @param formats the formats to produce, each of them once for every profile as well
     * @throws FailedRunException when the document pulls in something outside the project repository,
     *                            when a configured resource cannot be used, or when a converter
     *                            cannot finish
     */
    public void produced(Collection<OutputFormat> formats) {
        this.produced(formats, Map.of(), "");
        new ConfiguredConversion(this.rules().configuration()).profiles().forEach(
            profile -> this.produced(formats, profile.attributes(), profile.suffix())
        );
    }

    private void produced(Collection<OutputFormat> formats, Map<String, String> attributes, String suffix) {
        ParsedDocument parsed = this.parsed(attributes);
        new LocalReferences(this.rules().repository(), this.input(), parsed.document()).verified();
        Renderings renderings = this.renderings(parsed, attributes);
        ordered(formats).forEach(
            format -> new OutputFile(this.rules().repository(), this.input(), format, suffix)
                .replacedBy(renderings.of(format))
        );
    }

    /**
     * Renders the document as the HTML a preview shows, writing nothing into the project repository.
     *
     * <p>The page is the one an HTML export writes, made through the same preparation, so a preview
     * shows what the export would. It is written to a scratch file outside the repository and read
     * back, because the converter writes a page where it is told to and the repository is the one
     * place a preview may not write.
     *
     * @return the page, the marks its blocks carry, the files the document pulls in, and the parsed
     *         document the page was rendered from
     * @throws FailedRunException when the document pulls in something outside the project repository,
     *                            when a configured resource cannot be used, or when the converter
     *                            cannot finish
     */
    public PreviewRendering previewed() {
        ParsedDocument parsed = this.parsed(Map.of());
        return new PreviewConversion(
            this.rules().repository(), this.input(), parsed, this.renderings(parsed, Map.of(UNCOPIED, ""))
        ).rendered();
    }

    private Renderings renderings(ParsedDocument parsed, Map<String, String> attributes) {
        ConversionResources resources = new ConversionResources(
            this.rules().repository(),
            new ConfiguredConversion(this.rules().configuration())
        );
        return new Renderings(
            new SourceDocument(this.input(), parsed.document().language(), this.guarded(attributes)),
            parsed,
            this.pandoc(),
            resources
        );
    }

    /*
     * The attributes of the conversion profile, with the two that confine what a converter reads and
     * writes to the project repository and to the directory the carried resources are written to.
     * They are handed over as every profile attribute is, so the document can neither set nor change
     * them, and the carried Ruby check reads them each time a converter resolves a path.
     */
    private Map<String, String> guarded(Map<String, String> attributes) {
        Map<String, String> guarded = new HashMap<>(attributes);
        guarded.put(REPOSITORY, this.rules().repository().root().toAbsolutePath().toString());
        guarded.put(READABLE, StagedResources.fonts().toAbsolutePath().toString());
        return guarded;
    }

    private ParsedDocument parsed(Map<String, String> attributes) {
        return new DocumentParse(
            this.rules().repository(),
            this.input(),
            new ConfiguredLanguage(this.rules().configuration()).fallback(),
            attributes
        ).parsed();
    }

    /*
     * The requested formats in the order the formats are declared, which a set of them does not
     * itself keep.
     */
    private static List<OutputFormat> ordered(Collection<OutputFormat> formats) {
        return formats.stream().sorted().toList();
    }
}
