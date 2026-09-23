package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.BodyParagraph;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.ParsedHeading;
import eu.ciechanowiec.adocent.api.ReferenceDocument;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class EditingCommentaryCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String GUIDE = "README-guideline-writing.adoc";

    private static final String RULE = "Prose.EditingCommentary";

    private static final String ADVICE
        = "Remove the commentary about editing this section to apply the writing guideline";

    private static final String SECTION = "xref:notes.en.adoc#sources[Sources]";

    private static final String GUIDELINE = "xref:../README-guideline-writing.adoc#direct-verbs[the writing guideline]";

    private static final String OPENING = "I'll edit the ";

    private static final String FOLLOWING = " section to follow ";

    private static final String DECLARATION = OPENING + SECTION + FOLLOWING + GUIDELINE + ".";

    private static final String APPLICATION = "include::editing.adoc[]";

    private static final int ABOUT_HEADING = 40;

    private static final int SOURCE_ANCHOR = 44;

    private static final int COLLIDING_ANCHOR = 46;

    private static final int EXTRA_TEXT = 47;

    private static final int DUPLICATE_HEADING = 50;

    private static final int MISPLACED_RECORD = 52;

    private static final String BIBLIOGRAPHY = "Citation.BibliographyFormat";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            DECLARATION,
            "I will edit the " + SECTION + FOLLOWING + GUIDELINE + ".",
            "I'll edit the xref:../documents/notes.en.adoc#sources[Sources] section to follow " + GUIDELINE + ".",
            OPENING + SECTION
                + " section to follow xref:../README-guideline-writing.adoc#direct-verbs[the guideline].",
            OPENING + SECTION
                + " section to follow xref:../README-guideline-writing.adoc#direct-verbs[the writing\nguideline]."
        }
    )
    void rejectsOnlyTheExplicitCurrentWritingDeclaration(String wording) {
        List<JsonNode> findings = findings(prepared(wording));
        assertEquals(List.of(RULE), rules(findings));
        assertFinding(findings.getFirst(), wording, "edit", ADVICE);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "I'll edit the xref:other.adoc#sources[Sources] section to follow " + GUIDELINE + ".",
            OPENING + SECTION
                + " section to follow xref:other-guide.adoc#direct-verbs[the writing guideline].",
            "I'll edit the xref:notes.en.adoc#absent[Sources] section to follow " + GUIDELINE + ".",
            OPENING + SECTION
                + " section to follow xref:../README-guideline-writing.adoc#absent[the writing guideline].",
            "I'll edit this document to follow the writing guideline.",
            "I won't edit the " + SECTION + FOLLOWING + GUIDELINE + ".",
            "If the editor agrees, " + DECLARATION,
            "The editor said " + DECLARATION,
            "The rule in " + GUIDELINE + " requires direct verbs.",
            OPENING + SECTION + FOLLOWING + GUIDELINE + ", and the library closes on Fridays.",
            "[quote]\n____\n" + DECLARATION + "\n____",
            "[quote]\n____\n" + OPENING + SECTION
                + " section to follow xref:../README-guideline-writing.adoc#direct-verbs"
                + "[the writing\nguideline].\n____",
            "`" + DECLARATION + "`",
            "I'll edit `a separate report before` the " + SECTION + FOLLOWING + GUIDELINE + ".",
            OPENING + SECTION + FOLLOWING
                + "xref:../README-guideline-writing.adoc#direct-verbs[the writing guideline if the editor agrees].",
            OPENING + SECTION + FOLLOWING
                + "xref:../README-guideline-writing.adoc#direct-verbs[no writing guideline]."
        }
    )
    void leavesOtherIdentitiesSyntaxAndProtectedContextsUnclassified(String wording) {
        assertEquals(List.of(), findings(prepared(wording)));
    }

    @Test
    void retainsTheIndependentSectionQualifierError() {
        String wording = DECLARATION.replace("[the writing guideline]", "[Direct Verbs Instead of Wordy Noun Phrases]");
        List<JsonNode> findings = findings(prepared(wording));
        assertEquals(List.of("Markup.SectionReferenceQualifier"), rules(findings));
        assertFinding(
            findings.getLast(), wording, "xref:../README",
            "Section reference '../README-guideline-writing.adoc#direct-verbs' needs a qualifier on one side only, "
                + "such as 'the section', or concise explicit link text"
        );
    }

    @Test
    void retainsTheExistingSameSectionAndGeneratedTargetFindings() {
        String wording = DECLARATION.replace("#sources[Sources]", "#_about_the_document[About the Document]");
        List<JsonNode> findings = findings(prepared(wording));
        assertEquals(List.of("Markup.ExplicitAnchors", "Markup.SelfReference"), rules(findings));
        assertFinding(
            findings.getFirst(), wording, "xref:notes",
            "Reference to an identifier the renderer generated from a heading, "
                + "which retitling that heading breaks without a word of warning"
        );
        assertFinding(
            findings.getLast(), wording, "xref:notes",
            "Cross-reference to 'notes.en.adoc#_about_the_document' targets the heading of the section "
                + "the reference stands in, so it navigates nowhere"
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Source Records", "Source\nRecords"})
    void recognizesTheCompleteMultiwordSectionTitle(String title) {
        String wording = DECLARATION.replace("#sources[Sources]", "#source-records[" + title + "]");
        List<JsonNode> findings = findings(withNamedSection(wording));
        assertEquals(List.of(RULE), rules(findings));
        assertFinding(findings.getFirst(), wording, "edit", ADVICE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Sources", "Source Records if the editor agrees"})
    void doesNotTreatAnAlteredLabelAsTheEstablishedSectionName(String label) {
        String wording = DECLARATION.replace("#sources[Sources]", "#source-records[" + label + "]");
        assertEquals(List.of(), findings(withNamedSection(wording)));
    }

    @Test
    @SneakyThrows
    void preservesTheExactDeclaredNameAndRestoresOrdinaryWording() {
        CommandRun run = prepared(DECLARATION);
        List<JsonNode> original = findings(run);
        assertEquals(List.of(RULE), rules(original));
        Path vocabulary = this.root.resolve(".adocent/vocabulary.txt");
        String saved = Files.readString(vocabulary);
        Files.writeString(vocabulary, saved + "I'll edit\n");
        assertEquals(List.of(), findings(run));
        Files.writeString(vocabulary, saved);
        assertEquals(original, findings(run));
    }

    @Test
    @SneakyThrows
    void preservesTheDetachedAnchorErrorWithoutGuessingItsAssociation() {
        CommandRun run = prepared(DECLARATION);
        Path input = this.root.resolve(INCLUDED);
        Files.writeString(
            input, Files.readString(input).replace("[[sources]]\n== Sources", "[[sources]]\n\n== Sources")
        );
        assertExpected(
            findings(run), List.of(
                new Expected(
                    BIBLIOGRAPHY, SOURCE_ANCHOR, 1, "The bibliography anchor is detached from its section heading"
                )
            )
        );
    }

    @Test
    @SneakyThrows
    void doesNotAttachAnUnrelatedExplicitAnchorToAGeneratedHeading() {
        String wording = DECLARATION.replace("#sources[", "#_sources[");
        CommandRun run = prepared(wording);
        Path input = this.root.resolve(INCLUDED);
        Files.writeString(
            input, Files.readString(input).replace(
                "[[sources]]\n== Sources", "== Sources\n\n[[_sources]]The index names the section."
            )
        );
        List<JsonNode> findings = findings(run);
        Document document = model();
        assertEquals(
            1, document.reading().headings().orElseThrow().stream()
                .filter(heading -> heading.identifier().filter("_sources"::equals).isPresent()).count()
        );
        assertEquals(1, document.markup().anchors().stream().filter(anchor -> "_sources".equals(anchor.id())).count());
        assertExpected(
            findings, List.of(
                new Expected(
                    BIBLIOGRAPHY, SOURCE_ANCHOR, 1,
                    "The source records require a \"Sources\" section with \"[[sources]]\" directly above its heading"
                ),
                new Expected(
                    BIBLIOGRAPHY, COLLIDING_ANCHOR, 1,
                    "The line inside the bibliography is neither an entry item nor a field of one"
                ),
                new Expected(
                    "Markup.AnchorFormat", COLLIDING_ANCHOR, 1,
                    "Anchor identifier '_sources' stands outside the lowercase kebab-case "
                        + "every identifier is written in"
                ),
                new Expected(
                    "Markup.RenderDiagnostics", COLLIDING_ANCHOR, 1,
                    "The renderer complained while reading the document: id assigned to anchor already in use: _sources"
                )
            )
        );
    }

    @Test
    @SneakyThrows
    void preservesDuplicateTargetErrorsWithoutSelectingTheFirstHeading() {
        CommandRun run = prepared(DECLARATION);
        Path input = this.root.resolve(INCLUDED);
        Files.writeString(
            input, Files.readString(input).replace(
                "[[sources]]\n== Sources",
                "[[sources]]\n== Sources\n\nThe extra section holds a record.\n\n[[sources]]\n== Sources"
            )
        );
        List<JsonNode> findings = findings(run);
        List<ParsedHeading> headings = model().reading().headings().orElseThrow().stream()
            .filter(heading -> heading.identifier().filter("sources"::equals).isPresent()).toList();
        assertEquals(2, headings.size());
        assertEquals("Sources", headings.getFirst().rendered());
        assertExpected(
            findings, List.of(
                new Expected(
                    "Structure.AboutSection", ABOUT_HEADING, 1,
                    "The document.about required document fragment is written where it does not belong"
                ),
                new Expected(
                    BIBLIOGRAPHY, EXTRA_TEXT, 1,
                    "The line inside the bibliography is neither an entry item nor a field of one"
                ),
                new Expected(
                    BIBLIOGRAPHY, DUPLICATE_HEADING, 1,
                    "A section is opened after the bibliography, which closes the document"
                ),
                new Expected(
                    "Markup.RenderDiagnostics", DUPLICATE_HEADING, 1,
                    "The renderer complained while reading the document: id assigned to section already in use: sources"
                ),
                new Expected(
                    "Structure.DuplicateHeading", DUPLICATE_HEADING, 4,
                    "Heading repeats the content and the level of an earlier heading: Sources"
                ),
                new Expected(
                    BIBLIOGRAPHY, MISPLACED_RECORD, 1,
                    "The source record is outside the canonical Sources section"
                )
            )
        );
    }

    @Test
    @SneakyThrows
    void bindsTheActualExplicitAnchorsToTheirNativeHeadings() {
        prepared(DECLARATION);
        Document document = model();
        List<ParsedHeading> headings = document.reading().headings().orElseThrow().stream()
            .filter(heading -> heading.identifier().filter("sources"::equals).isPresent()).toList();
        assertEquals(1, headings.size());
        assertEquals("[[sources]]", document.source().at(headings.getFirst().position() - 1).text());
        List<ReferenceDocument> guides = document.markup().structure().orElseThrow().references().documents().stream()
            .filter(candidate -> candidate.input().equals(Path.of(GUIDE))).toList();
        assertEquals(1, guides.size());
        ReferenceDocument guide = guides.getFirst();
        List<ParsedHeading> guideHeadings = guide.headings().stream()
            .filter(heading -> heading.identifier().filter("direct-verbs"::equals).isPresent()).toList();
        assertEquals(1, guideHeadings.size());
        List<Anchor> anchors = guide.anchors().stream().filter(anchor -> "direct-verbs".equals(anchor.id())).toList();
        assertEquals(1, anchors.size());
        assertEquals(Path.of(GUIDE), anchors.getFirst().span().path());
        assertEquals(guideHeadings.getFirst().position() - 1, anchors.getFirst().span().startLine());
        assertTrue(Files.readString(this.root.resolve(GUIDE)).lines().noneMatch(line -> line.startsWith("include::")));
    }

    @Test
    @SneakyThrows
    void keepsOnePhysicalEditingVerbInDistinctNativeContextsAndRestoresIt() {
        String editing = "edit the " + SECTION + " section\nto follow " + GUIDELINE + ".";
        String wording = ". I'll\n" + APPLICATION + "\n\n. The editor said I'll\n" + APPLICATION;
        CommandRun run = prepared(wording);
        Path occurrence = this.root.resolve("bibliography/editing.adoc");
        Files.writeString(occurrence, editing + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, wording.replace(APPLICATION, editing));
        List<BodyParagraph> contexts = model().markup().structure().orElseThrow().references().paragraphs().stream()
            .filter(body -> body.paragraph().text().contains("section to follow")).toList();
        assertEquals(2, contexts.size());
        assertTrue(contexts.getFirst().position() < contexts.getLast().position());
        List<JsonNode> original = findings(run);
        assertEquals(List.of(RULE), rules(original));
        JsonNode finding = original.getFirst();
        assertEquals("bibliography/editing.adoc", finding.get("path").asString());
        assertEquals(1, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(ADVICE, finding.get("message").asString());
        String other = editing.replace("notes.en.adoc#", "other.adoc#");
        Files.writeString(occurrence, other + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, wording.replace(APPLICATION, other));
        assertEquals(List.of(), findings(run));
        Files.writeString(occurrence, editing + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, wording.replace(APPLICATION, editing));
        assertEquals(original, findings(run));
    }

    @ParameterizedTest
    @ValueSource(strings = {"other-guide.adoc#direct-verbs", "sources"})
    @SneakyThrows
    void restoresTheGuidelineIdentityAfterAnOtherTargetMutation(String target) {
        CommandRun run = prepared(DECLARATION);
        Path input = this.root.resolve(INCLUDED);
        Files.writeString(
            input, Files.readString(input).replace(
                "== About the Document",
                ". The rule in " + GUIDELINE + " requires direct verbs.\n\n== About the Document"
            ).replace("The gate is open.footnote:", ". The gate is open.footnote:")
        );
        List<JsonNode> original = findings(run);
        assertEquals(List.of(RULE), rules(original));
        String saved = Files.readString(input);
        String other = DECLARATION.replace("../README-guideline-writing.adoc#direct-verbs", target);
        Files.writeString(input, saved.replace(DECLARATION, other));
        QualifierRetirementCommandTest.configured(run, ENGLISH, other);
        assertEquals(
            1, model().markup().structure().orElseThrow().references().documents().stream()
                .filter(candidate -> candidate.input().equals(Path.of(GUIDE))).count()
        );
        assertEquals(List.of(), findings(run));
        Files.writeString(input, saved);
        QualifierRetirementCommandTest.configured(run, ENGLISH, DECLARATION);
        assertEquals(original, findings(run));
    }

    @SneakyThrows
    private CommandRun prepared(String wording) {
        CommandRun run = QualifierRetirementCommandTest.prepared(this.root, ENGLISH, wording);
        Files.writeString(
            this.root.resolve("documents/other.adoc"),
            "= Other\n\n[[sources]]\n== Sources\n\nThe record lists the sources.\n"
        );
        Files.writeString(
            this.root.resolve("documents/other-guide.adoc"),
            "= Inspection Guideline\n\n[[direct-verbs]]\n== Inspection\n\nThe inspector records the pressure.\n"
        );
        return run;
    }

    @SneakyThrows
    private CommandRun withNamedSection(String wording) {
        CommandRun run = prepared(wording);
        Path input = this.root.resolve(INCLUDED);
        Files.writeString(
            input, Files.readString(input).replace(
                "== About the Document",
                "[[source-records]]\n== Source Records\n\nThe record lists the sources.\n\n== About the Document"
            )
        );
        return run;
    }

    private Document model() {
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(
            repository, repository.required(this.root.resolve(ArchiveIdentityCommandTest.document(ENGLISH))),
            Language.ENGLISH
        ).model();
    }

    private static List<JsonNode> findings(CommandRun run) {
        return CitationFormCommandTest.findings(run, ENGLISH);
    }

    private static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }

    @SneakyThrows
    private void assertFinding(JsonNode finding, String sentence, String token, String message) {
        String opening = sentence.lines().findFirst().orElseThrow();
        long line = Files.readString(this.root.resolve(INCLUDED)).lines()
            .takeWhile(written -> !written.equals(opening)).count() + 1;
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line, finding.get("line").asLong());
        assertEquals(sentence.indexOf(token) + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(message, finding.get("message").asString());
    }

    private static void assertExpected(List<JsonNode> findings, List<Expected> expected) {
        assertEquals(
            expected, findings.stream().map(
                finding -> new Expected(
                    finding.get("rule").asString(), finding.get("line").asInt(), finding.get("column").asInt(),
                    finding.get("message").asString()
                )
            ).toList()
        );
        findings.forEach(
            finding -> {
                assertEquals(INCLUDED, finding.get("path").asString());
                assertEquals("error", finding.get("severity").asString());
            }
        );
    }

    private record Expected(String rule, int line, int column, String message) {
    }
}
