package eu.ciechanowiec.adocent.fixture;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.YamlText;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.output.FindingsJson;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.vocabulary.ProjectVocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.function.Predicate;
import lombok.SneakyThrows;

/**
 * One fixture document checked against the one rule the fixture is about.
 *
 * <p>Only that rule runs. A fixture is a small document written to exercise one check, so every
 * other rule would object to it for reasons the fixture is not about, and a corpus that had to
 * satisfy every rule at once could no longer isolate any of them. What does run around the rule is
 * everything that turns a finding into output: the document is parsed as a run parses it, and the
 * findings are written as the command writes them.
 *
 * <p>Which language a fixture is read in follows from which of the four fixtures it is. Three of
 * them are read in a language the rule declares, and the fourth is the one that proves the rule
 * runs only where it says it does, so a rule that declares one of the two languages has its
 * applicability fixture read in the other. A rule that declares both has no other language to be
 * read in, and its applicability fixture proves the input scope of the rule instead.
 *
 * <p>What the fixture names is staged around it before the rule runs: the archived sources it
 * cites are copied in, and the repository the two Git rules divide on is made when the fixture
 * asks for one. Staging it here is what lets a fixture about a file on disk be one document.
 *
 * <p>A companion file named after the fixture with the suffix .vocabulary.txt supplies its project
 * vocabulary. Without one, an empty project vocabulary file is staged, so the fixture rests on the
 * vocabulary the JAR carries, the way a project that has written no term of its own does.
 *
 * @param workspace the directory the fixture is copied into and read as a project repository from
 */
record FixtureRun(Path workspace) {

    private static final String EMPTY = "{}";

    private static final String VOCABULARY = ".adocent/vocabulary.txt";

    private static final String APPLICABLE = "applicable";

    private static final String DOCUMENT = ".adoc";

    /**
     * Runs one rule over one fixture document.
     *
     * @param fixture the document to check
     * @param rule    the rule to run over it
     * @return the findings that survive suppression, written as the lint command writes them
     */
    String findings(Path fixture, RuleId rule) {
        Path file = this.staged(fixture);
        ProjectRepository repository = new ProjectRepository(this.workspace());
        ParsedDocument document = new DocumentParse(
            repository, repository.required(file), spoken(fixture, rule)
        ).parsed();
        return named(raised(document, repository, rule), file);
    }

    /*
     * What the fixture names is put around it before anything is parsed: the document itself, the
     * archived sources it cites, and the repository the two Git rules divide on.
     */
    @SneakyThrows
    private Path staged(Path fixture) {
        Path file = this.workspace().resolve(fixture.getFileName().toString());
        Files.copy(fixture, file, StandardCopyOption.REPLACE_EXISTING);
        Path vocabulary = this.workspace().resolve(VOCABULARY);
        Files.createDirectories(vocabulary.getParent());
        Files.writeString(vocabulary, vocabulary(fixture));
        Files.write(
            this.workspace().resolve("README-guideline-writing.adoc"),
            new CarriedResource("/initialization/README-guideline-writing.adoc").bytes()
        );
        String written = Files.readString(file);
        new FixtureAssets(this.workspace()).staged(written);
        new FixtureGit(this.workspace()).staged(written, file);
        return file;
    }

    @SneakyThrows
    private static String vocabulary(Path fixture) {
        String name = fixture.getFileName().toString();
        Path companion = fixture.resolveSibling(
            name.substring(0, name.length() - DOCUMENT.length()) + ".vocabulary.txt"
        );
        return Files.exists(companion) ? Files.readString(companion) : "";
    }

    /*
     * The configuration is the neutral one, so that a fixture rests on the defaults the catalog
     * declares rather than on values written beside it.
     */
    private static String raised(ParsedDocument document, ProjectRepository repository, RuleId rule) {
        EffectiveConfiguration configuration = new EffectiveConfiguration(
            new YamlText(EMPTY).parsed(), new RuleCatalog(), document.document().language()
        );
        FixtureCheck check = new FixtureCheck(
            configuration,
            repository,
            rule,
            new ProjectVocabulary(repository, document.document().language()).assembled()
        );
        return new FindingsJson(check.surviving(document)).text();
    }

    /*
     * The applicability fixture of a rule that declares one language is written in the other one,
     * which is the only way a fixture can show that the rule stands down where it says it does.
     * The other three are written in a language the rule does declare, because a rule read in a
     * language it stands down against raises nothing and would prove nothing by raising it.
     */
    private static Language spoken(Path fixture, RuleId rule) {
        BuiltInRule declared = new RuleCatalog().rule(rule).orElseThrow(
            () -> new IllegalStateException("The catalog carries no %s".formatted(rule))
        );
        String name = fixture.getFileName().toString();
        return APPLICABLE.equals(name.substring(0, name.length() - DOCUMENT.length()))
            ? first(language -> !declared.appliesTo(language))
            : first(declared::appliesTo);
    }

    /*
     * English is the first language there is, so a rule that declares both is read in English
     * whichever of its fixtures is read, and so is the applicability fixture of such a rule, which
     * has no language left to stand down against and proves the input scope of the rule instead.
     */
    private static Language first(Predicate<Language> wanted) {
        return Arrays.stream(Language.values())
            .filter(wanted)
            .findFirst()
            .orElse(Language.ENGLISH);
    }

    /*
     * The workspace is a fresh directory of every run, so the absolute path a finding carries
     * cannot be written into a file that is compared against. The name of the fixture stands in
     * its place, which is the one part of the path a fixture can be sure of.
     */
    private static String named(String written, Path file) {
        return written.replace(
            file.toString().replace("\\", "\\\\"), file.getFileName().toString()
        );
    }
}
