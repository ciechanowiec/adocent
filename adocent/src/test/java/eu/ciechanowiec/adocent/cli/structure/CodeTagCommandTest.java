package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Complete normal verdicts keep code-tag mutations and ordinary verbatim output separate.
 */
class CodeTagCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String RULE = "Markup.LanguageTaggedListing";

    private static final String CODE = "\n----\nprint(1)\n----";

    @TempDir
    private Path root;

    @ParameterizedTest
    @MethodSource("missingTags")
    @SneakyThrows
    void rejectsOnlyTheMutatedTagAndRestoresTheCompleteDefaultVerdict(String language, String declaration) {
        String control = "[source,python]" + CODE;
        CommandRun run = SentenceProject.prepared(this.root, language, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        Path file = this.root.resolve(INCLUDED);
        String original = Files.readString(file);
        String mutation = declaration + CODE;
        Files.writeString(file, original.replace(control, mutation));
        SentenceProject.configured(run, language, mutation);
        NativeBlock block = this.blocks(language).getFirst();
        assertEquals(Optional.of("source"), block.origin().style());
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(List.of(RULE), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(block.block().span().startLine(), finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(
            WordingCatalog.carried().text(
                MarkupBlockMessage.UNTAGGED_LISTING, "pl".equals(language) ? Language.POLISH : Language.ENGLISH
            ),
            finding.get("message").asString()
        );
        Files.writeString(file, original);
        SentenceProject.configured(run, language, control);
        assertEquals(Optional.of("python"), this.blocks(language).getFirst().block().languageTag());
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    void preservesOrdinaryOutputUnknownMembershipAndDisplayedSourceMarkup(String language) {
        String body = "----\nready\n----\n\n....\nready\n....\n\n[source,text]\n----\nready\n----\n\n"
            + "[source,notalanguage]" + CODE + "\n\n[source,asciidoc]\n-----\n[source]" + CODE + "\n-----";
        CommandRun run = SentenceProject.prepared(this.root, language, body);
        assertEquals(5, this.blocks(language).size());
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @Test
    @SneakyThrows
    void keepsASeparateIncludedCodeOwnerThroughResolvedTagMutationAndRestoration() {
        String include = ":tag: python\n\ninclude::code.adoc[]";
        CommandRun run = SentenceProject.prepared(this.root, ENGLISH, include);
        Path code = this.root.resolve("bibliography/code.adoc");
        Files.writeString(code, "[source,{tag}]" + CODE + "\n");
        SentenceProject.configured(run, ENGLISH, ":tag: python\n\n[source,{tag}]" + CODE);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        Path entry = this.root.resolve(INCLUDED);
        String original = Files.readString(entry);
        Files.writeString(entry, original.replace(":tag: python", ":tag:"));
        SentenceProject.configured(run, ENGLISH, ":tag:\n\n[source,{tag}]" + CODE);
        List<JsonNode> findings = LintAnswer.findings(run, ENGLISH);
        assertEquals(List.of(RULE), findings.stream().map(row -> row.get("rule").asString()).toList());
        assertEquals("bibliography/code.adoc", findings.getFirst().get("path").asString());
        assertEquals(3, findings.getFirst().get("line").asInt());
        assertEquals(1, findings.getFirst().get("column").asInt());
        assertEquals(Optional.of("source"), this.blocks(ENGLISH).getFirst().origin().style());
        Files.writeString(entry, original);
        SentenceProject.configured(run, ENGLISH, ":tag: python\n\n[source,{tag}]" + CODE);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    private List<NativeBlock> blocks(String language) {
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(
            repository, repository.required(this.root.resolve(ArchivedSourceProject.document(language))),
            "pl".equals(language) ? Language.POLISH : Language.ENGLISH
        ).parsed().facts().blocks();
    }

    private static Stream<Arguments> missingTags() {
        return Stream.of("[source]", "[source,\"\"]", "[source,\" \"]", ":tag:\n\n[source,{tag}]")
            .flatMap(declaration -> Stream.of(ENGLISH, "pl").map(language -> Arguments.of(language, declaration)));
    }
}
