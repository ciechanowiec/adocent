package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.NativeRecords;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;

/**
 * A directory one document is written into and one citation rule is run over it in.
 *
 * <p>An entry departs from the written form of an entry in nine separate ways, and the fixture
 * corpus of a rule holds four documents, so most of those departures cannot be shown there. They are
 * written from here instead, each in a document of its own, so that what a rule says about one
 * departure is read without the others standing beside it.
 *
 * @param root     the directory the document is written into
 * @param language the document language exercised by the scenario
 */
record CitationWorkspace(Path root, Language language) {

    private static final String NAME = "sources.adoc";

    CitationWorkspace(Path root) {
        this(root, Language.ENGLISH);
    }

    /**
     * Prepares a localized include for a citation scenario.
     *
     * @param root     the workspace directory
     * @param language the language of the document
     * @param name     the relative included filename
     * @param text     the included source records
     * @return the workspace whose include is ready to parse
     */
    @SneakyThrows
    static CitationWorkspace including(Path root, Language language, String name, String text) {
        Files.writeString(root.resolve(name), new NativeRecords(language).text(text));
        return new CitationWorkspace(root, language);
    }

    /**
     * Runs one citation rule over one document.
     *
     * @param text  the document to check
     * @param check the rule to run over it
     * @return the messages of the findings the rule raised, in the order it raised them
     */
    List<String> raised(CharSequence text, BuiltInCheck check) {
        return check.findings(this.parsed(text)).stream().map(Finding::message).toList();
    }

    /**
     * Writes one bibliography into the document a citation rule is run over.
     *
     * @param written the bibliography, from its anchor down, as the document writes it
     * @return the document carrying it, whose first bibliography line is the fifth
     */
    static String around(String written) {
        return """
            = Storage Notes

            The retention period is 90 calendar days.

            %s
            """.formatted(written);
    }

    /**
     * Parses one document the way a run parses it.
     *
     * @param text the document to parse
     * @return the parsed model of it
     */
    @SneakyThrows
    ParsedDocument parsed(CharSequence text) {
        Path file = this.root().resolve(NAME);
        Files.writeString(file, new NativeRecords(this.language()).text(text));
        ProjectRepository repository = new ProjectRepository(this.root());
        return new DocumentParse(repository, repository.required(file), this.language()).parsed();
    }

    /**
     * Builds the bibliography rule under the neutral configuration, whose section about the document
     * opens with the built-in heading.
     *
     * @param language the language of the documents the rule reads
     * @return the rule, ready to read a document
     */
    static BibliographyFormat bibliography(Language language) {
        return bibliography(language, "{}");
    }

    /**
     * Builds the bibliography rule under a configuration of its own.
     *
     * @param language the language of the documents the rule reads
     * @param yaml     the configuration file the run reads
     * @return the rule, ready to read a document
     */
    static BibliographyFormat bibliography(Language language, String yaml) {
        return new BibliographyFormat(
            new EffectiveConfiguration(new YamlText(yaml).parsed(), new RuleCatalog(), language)
        );
    }
}
