package eu.ciechanowiec.adocent.rule.structure.reading;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import lombok.SneakyThrows;

/**
 * A directory one document is written into and one structure rule is run over it in.
 *
 * <p>The fixture corpus runs a rule over four documents and no more, so the defects a rule can only
 * meet in a fifth are exercised from here instead: a fragment the configuration blanks out, a
 * fragment a document writes twice or in the wrong place, and a document too short to write one at
 * all. Everything else about the run is what the corpus does, so a finding raised here is the
 * finding the command would print.
 *
 * @param root     the directory the document is written into
 * @param language the document language exercised by the scenario
 */
public record StructureWorkspace(Path root, Language language) {

    private static final String EMPTY = "{}";

    private static final String NAME = "document.adoc";

    /**
     * Runs one structure rule over one document.
     *
     * @param text  the document to check
     * @param check the rule to build against the effective configuration of the run
     * @return the messages of the findings the rule raised, in the order it raised them
     */
    public List<String> messages(
        CharSequence text, Function<EffectiveConfiguration, BuiltInCheck> check
    ) {
        return this.messages(EMPTY, text, check);
    }

    /**
     * Runs one structure rule over one document, under a configuration of its own.
     *
     * @param yaml  the configuration file the run reads
     * @param text  the document to check
     * @param check the rule to build against the effective configuration of the run
     * @return the messages of the findings the rule raised, in the order it raised them
     */
    public List<String> messages(
        String yaml, CharSequence text, Function<EffectiveConfiguration, BuiltInCheck> check
    ) {
        return this.findings(yaml, text, check).stream()
            .map(Finding::message)
            .toList();
    }

    /**
     * Runs one structure rule over one document and keeps the whole of each finding.
     *
     * @param text  the document to check
     * @param check the rule to build against the effective configuration of the run
     * @return the findings the rule raised, in the order it raised them
     */
    public List<Finding> findings(CharSequence text, Function<EffectiveConfiguration, BuiltInCheck> check) {
        return this.findings(EMPTY, text, check);
    }

    private List<Finding> findings(
        String yaml, CharSequence text, Function<EffectiveConfiguration, BuiltInCheck> check
    ) {
        ParsedDocument document = this.parsed(text);
        EffectiveConfiguration configuration = new EffectiveConfiguration(
            new YamlText(yaml).parsed(), new RuleCatalog(), document.document().language()
        );
        return check.apply(configuration).findings(document);
    }

    /**
     * Runs one structure rule that reads no configuration over one document.
     *
     * @param text  the document to check
     * @param check the rule to run over it
     * @return the messages of the findings the rule raised, in the order it raised them
     */
    public List<String> raised(CharSequence text, BuiltInCheck check) {
        return check.findings(this.parsed(text)).stream().map(Finding::message).toList();
    }

    /**
     * Parses one document written in this directory.
     *
     * @param text the document to parse
     * @return the model of it
     */
    @SneakyThrows
    public ParsedDocument parsed(CharSequence text) {
        Path file = this.root().resolve(NAME);
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root());
        return new DocumentParse(repository, repository.required(file), this.language()).parsed();
    }
}
