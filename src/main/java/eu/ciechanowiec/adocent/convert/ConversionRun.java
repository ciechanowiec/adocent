package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.config.ConfiguredLanguage;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.util.Collection;
import java.util.List;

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
 * @param rules  the rules and configuration of the project repository
 * @param input  the document to convert
 * @param pandoc the Pandoc executable a DOCX conversion calls
 */
public record ConversionRun(ProjectRuleSet rules, SafePath input, PandocCommand pandoc) {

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
     * Produces every requested format.
     *
     * @param formats the formats to produce
     * @throws FailedRunException when the document pulls in something outside the project repository,
     *                            when a configured resource cannot be used, or when a converter
     *                            cannot finish
     */
    public void produced(Collection<OutputFormat> formats) {
        ParsedDocument parsed = this.parsed();
        new LocalReferences(this.rules().repository(), this.input(), parsed.document()).verified();
        Renderings renderings = this.renderings(parsed);
        ordered(formats).forEach(
            format -> new OutputFile(this.rules().repository(), this.input(), format)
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
     * @return the page, the marks its blocks carry, and the files the document pulls in
     * @throws FailedRunException when the document pulls in something outside the project repository,
     *                            when a configured resource cannot be used, or when the converter
     *                            cannot finish
     */
    public PreviewRendering previewed() {
        ParsedDocument parsed = this.parsed();
        return new PreviewConversion(this.rules().repository(), this.input(), parsed, this.renderings(parsed))
            .rendered();
    }

    private Renderings renderings(ParsedDocument parsed) {
        ConversionResources resources = new ConversionResources(
            this.rules().repository(),
            new ConfiguredConversion(this.rules().configuration()),
            new StagedResources()
        );
        return new Renderings(
            new SourceDocument(this.input(), parsed.document().language()), parsed, this.pandoc(), resources
        );
    }

    private ParsedDocument parsed() {
        return new DocumentParse(
            this.rules().repository(),
            this.input(),
            new ConfiguredLanguage(this.rules().configuration()).fallback()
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
