package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.SneakyThrows;

/**
 * The LanguageTool findings of a set of rules per language, raised against a one-paragraph document.
 *
 * @param root    the repository the document is written into
 * @param title   the title of the document, which also names its file
 * @param polish  the rules whose findings are read from a Polish document
 * @param english the rules whose findings are read from an English document
 */
record RuleSetCheck(Path root, String title, Set<String> polish, Set<String> english) {

    /**
     * Copies the rule names so that the check reads the rules the caller named.
     */
    RuleSetCheck {
        polish = Set.copyOf(polish);
        english = Set.copyOf(english);
    }

    /**
     * Writes the paragraph into a document of the language and reads the findings of its rules.
     *
     * @param language the language of the document
     * @param body     the paragraph
     * @return the findings of the rules of the language
     */
    @SneakyThrows
    List<LanguageToolFinding> findings(Language language, String body) {
        Path input = this.root().resolve(
            "%s.%s.adoc".formatted(this.title().toLowerCase(Locale.ROOT), language.label())
        );
        Files.writeString(input, "= %s%n%n%s%n".formatted(this.title(), body));
        ProjectRepository repository = new ProjectRepository(this.root());
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        Set<String> rules = language == Language.POLISH ? this.polish() : this.english();
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rules.contains(finding.rule().name()))
            .toList();
    }

    @Override
    public Set<String> polish() {
        return Set.copyOf(this.polish);
    }

    @Override
    public Set<String> english() {
        return Set.copyOf(this.english);
    }
}
