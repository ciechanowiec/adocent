package eu.ciechanowiec.adocent.rule.markup.link;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Wrapped links, displayed link text and destinations leaving the document.
 */
class LinkRulesTest {

    private static final String TARGET = "Link leading away from the document ends its text without the caret that "
        + "requests a separate browsing context, so following it costs the reader their place in the document";

    private static final String BARE = "Bare address in prose states nothing about what stands at the other end of it";

    private static final String EMPTY = "Link with empty text displays its bare address, which states nothing about "
        + "what stands at the other end of it";

    private static final String HOLLOW_HERE = "Link text 'here' names neither a concept nor a claim, where the link "
        + "text is the name of the concept that the linked page describes or the phrase that the linked source "
        + "supports";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The vendor documents https://example.com/limits[the connection limit^].",
            "The vendor documents https://example.com/limits[the connection\nlimit for each tenant^].",
            "The vendor documents https://example.com/limits[the connection limit\nfor each\ntenant^].",
            "* The vendor documents https://example.com/limits[the connection\nlimit^].",
            "|===\n|The vendor documents https://example.com/limits[the connection\nlimit^].\n|===",
            "The team follows link:plans/delivery.html[the delivery plan^].",
            "The team follows link:plans/delivery.html[the delivery\nplan^].",
            "The team follows link:../archive/delivery.pdf[the previous plan^].",
            "The team follows link:https://example.com/plan[the delivery plan^].",
            "The team follows ftp://files.example.com/plan.pdf[the delivery plan^].",
            "The team follows link:#results[the delivery results].",
            "The team follows link:#results[the delivery results^].",
            "Questions go to link:mailto:office@example.com[the office].",
            "The vendor documents {url-limits}[the connection limit].",
            "The team follows link:{plans}/delivery.html[the delivery plan].",
            "The vendor documents https://example.com/limits[the connection limit^,role=external].",
            "The vendor documents https://example.com/limits[\"the limit, in full^\",role=external].",
            "The vendor documents https://example.com/limits[the setting timeout=30^].",
            "The team follows link:plans/delivery.html[the delivery plan,window=_blank].",
            "The team follows link:plans/delivery.html[the delivery plan, window=\"_blank\"].",
            "The team follows https://example.com/plan[the delivery plan,role=external,window=_blank].",
            "The vendor documents https://example.com/limits[_the connection limit_^].",
            "The address `https://example.com/limits` is shown as code.",
            "The address `https://example.com/limits[here]` is shown as code.",
            "// The vendor documents https://example.com/limits[here].",
            "----\nThe vendor documents https://example.com/limits[here] at https://example.com.\n----",
            "The vendor documents https://example.com/limits[__the connection limit__^].",
            "The build is image:https://example.com/badge.svg[Build status] today.",
            "image::https://example.com/diagram.png[Delivery diagram]",
            "The build is link:https://example.com/builds[image:https://example.com/badge.svg[Build status]^] today.",
            "The build is https://example.com/builds[image:badge.svg[Build status]^] today.",
            "[bibliography]\n== Sources\n\n* [[[limits]]] Vendor, https://example.com/limits",
            "[bibliography]\n== Sources\n\n* [[[limits]]] Vendor. Connection limits.\nhttps://example.com/limits"
        }
    )
    void acceptsLinksThatCarryTheirClaimAndCaret(String prose, @TempDir Path root) {
        assertEquals(List.of(), messages(root, prose, Language.ENGLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            ENGLISH|Notify https://www.acas.org.uk/notify/start[the [.abbr]#Acas# office about a claim^] first.|[]
            POLISH|Powiadom https://www.acas.org.uk/notify/start[biuro [.abbr]#Acas# o roszczeniu^] najpierw.|[]
            ENGLISH|Notify https://www.acas.org.uk/notify/start[the [.abbr]#Acas# office about a claim] first.|[T]
            POLISH|Powiadom https://www.acas.org.uk/notify/start[biuro [.abbr]#Acas# o roszczeniu] najpierw.|[T]
            ENGLISH|Ask https://acas.org.uk/contact[[.abbr]#Acas# [.abbr]#ACAS#^] or https://example.com[us].|[T]
            POLISH|Zapytaj https://acas.org.uk/contact[[.abbr]#Acas# [.abbr]#ACAS#^] lub https://example.com[nas].|[T]
            """
    )
    void readsTheCaretAfterARoleSpanInTheLinkText(Language language, String prose, String found, @TempDir Path root) {
        assertEquals(found.replace("T", target(language)), messages(root, prose, language).toString());
    }

    @Test
    void readsAWrappedLinkWithoutCaretAsOneLink(@TempDir Path root) {
        String prose = "The vendor documents https://example.com/limits[the connection\nlimit].";
        assertEquals(List.of(TARGET), messages(root, prose, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The team follows link:plans/delivery.html[the delivery plan].",
            "The team follows link:../archive/delivery.pdf[the previous plan].",
            "The team follows link:https://example.com/plan[the delivery plan].",
            "The team follows file:///srv/plans/delivery.pdf[the delivery plan].",
            "The team asks in irc://irc.example.com/team[the team channel].",
            "The team follows link:plans/delivery.html[the delivery plan,window=_self].",
            "The team follows https://example.com/plan[the delivery plan,window=_top].",
            "The team follows link:plans/delivery.html[the delivery plan^ ].",
            "The build is link:https://example.com/builds[image:https://example.com/badge.svg[Build status]] today."
        }
    )
    void rejectsLinksLeavingTheDocumentWithoutCaret(String prose, @TempDir Path root) {
        assertEquals(List.of(TARGET), messages(root, prose, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The vendor documents the limit https://example.com/limits[here^].",
            "The vendor documents the limit https://example.com/limits[_here_^].",
            "The vendor documents the limit https://example.com/limits[*here*^].",
            "The vendor documents the limit https://example.com/limits[__here__^].",
            "The vendor documents the limit https://example.com/limits[#here#^].",
            "The vendor documents the limit https://example.com/limits[ here ^]."
        }
    )
    void rejectsHollowTextAfterItsMarkupIsTakenOut(String prose, @TempDir Path root) {
        assertEquals(List.of(HOLLOW_HERE), messages(root, prose, Language.ENGLISH));
    }

    @Test
    void rejectsHollowTextWrappedAcrossLines(@TempDir Path root) {
        String prose = "The vendor documents the limit on https://example.com/limits[this\npage^].";
        assertEquals(
            List.of(
                "Link text 'this page' names neither a concept nor a claim, where the link text is the name of the "
                    + "concept that the linked page describes or the phrase that the linked source supports"
            ),
            messages(root, prose, Language.ENGLISH)
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsPolishHollowTextInEitherLanguage(Language language, @TempDir Path root) {
        String prose = """
            Dostawca opisuje limit https://example.com/limits[_tutaj_^].
            Dostawca opisuje limit na https://example.com/limits[tej stronie^].""";
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(MarkupTextMessage.HOLLOW_LINK, language, "tutaj"),
                WordingCatalog.carried().formatted(MarkupTextMessage.HOLLOW_LINK, language, "tej stronie")
            ),
            messages(root, prose, language)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The vendor documents the limit https://example.com/limits[^].",
            "The vendor documents the limit https://example.com/limits[window=_blank]."
        }
    )
    void rejectsEmptyTextThatDisplaysTheAddress(String prose, @TempDir Path root) {
        assertEquals(List.of(EMPTY), messages(root, prose, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The team follows link:plans/delivery.html[].",
            "The vendor documents the limit https://example.com/limits[]."
        }
    )
    void rejectsEmptyTextWithoutCaretUnderBothRules(String prose, @TempDir Path root) {
        assertEquals(List.of(EMPTY, TARGET), messages(root, prose, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The files are at https://example.com/report today.",
            "The files are at ftp://files.example.com/report.pdf today.",
            "The files are at irc://irc.example.com/team today.",
            "The files are at file:///srv/report.pdf today.",
            "* [[[limits]]] Vendor, https://example.com/limits\n* The files are at https://example.com/report today.",
            "The vendor documents https://example.com/limits[the connection\n\nlimit^]."
        }
    )
    void rejectsBareAddresses(String prose, @TempDir Path root) {
        assertEquals(List.of(BARE), messages(root, prose, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "* The vendor documents https://example.com/limits[the connection\n* limit^].",
            "|===\n|The vendor documents https://example.com/limits[the connection\n|limit^].\n|===",
            "The vendor documents https://example.com/limits[the connection\n== Limit^]"
        }
    )
    void endsLinkTextAtABlockBoundary(String prose, @TempDir Path root) {
        assertEquals(List.of(BARE), messages(root, prose, Language.ENGLISH));
    }

    @Test
    void keepsAddressesInAttributeAndBibliographyEntries(@TempDir Path root) {
        String prose = """
            :url-limits: https://example.com/limits

            The vendor documents the connection limit.

            [[sources]]
            == Sources

            . [[limits,Limits]]_Connection Limits_
            [horizontal.source-fields]
            Type:: Web page
            URL:: https://example.com/limits
            """;
        assertEquals(List.of(), messages(root, prose, Language.ENGLISH));
    }

    @Test
    void placesAFindingOnTheLineAndColumnThatWriteIt(@TempDir Path root) {
        String bare = "and the files are at https://example.com/report today.";
        String wrapped = "on https://example.com/limits[the connection";
        String prose = "The first sentence stands alone,\n" + bare + "\nThe vendor documents the limit\n" + wrapped
            + "\nlimit].";
        List<Finding> found = findings(root, prose, Language.ENGLISH);
        assertEquals(List.of(BARE, TARGET), found.stream().map(Finding::message).toList());
        int opening = "= Link Examples\n\n".lines().toList().size() + 1;
        assertEquals(
            List.of(opening + 1, opening + 3), found.stream().map(Finding::span).map(SourceSpan::startLine).toList()
        );
        assertEquals(
            List.of(bare.indexOf("https") + 1, wrapped.indexOf("https") + 1),
            found.stream().map(Finding::span).map(SourceSpan::startColumn).toList()
        );
    }

    @Test
    @SneakyThrows
    void reportsAnIncludedLinkInTheFileThatWritesIt(@TempDir Path root) {
        Path included = Path.of("links.adoc");
        String written = "The team follows link:plans/delivery.html[the delivery\nplan].\n";
        Files.writeString(root.resolve(included), written);
        List<Finding> found = findings(root, "include::links.adoc[]", Language.ENGLISH);
        assertEquals(List.of(TARGET), found.stream().map(Finding::message).toList());
        assertEquals(included, found.getFirst().span().path());
        assertEquals(1, found.getFirst().span().startLine());
        assertEquals(written.indexOf("link:") + 1, found.getFirst().span().startColumn());
    }

    /*
     * An attribute entry isn't prose, wherever an included file moves it in the expanded sources.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void readsNoBareAddressInAnAttributeEntryBelowAnInclude(Language language, @TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "Alfa.\n\n".repeat(4));
        String prose = "include::part.adoc[]\n\n:address: https://example.com/limits\n\nBeta.";
        assertEquals(List.of(), messages(root, prose, language));
    }

    /*
     * The run under a title written on two lines belongs to the title, so a link after it is read,
     * while the same run under a block attribute line or a paragraph line of another length opens a
     * listing whose links stay unread.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|NAME<n>----<n><n>The vendor documents https://example.com/limits[the connection limit].|1",
            "ENGLISH|NAME<n>----<n>The vendor documents https://example.com/limits[the connection limit].|1",
            "ENGLISH|[source]<n>--------<n>The vendor documents https://example.com/limits[the limit].<n>--------|0",
            "ENGLISH|A paragraph line.<n>----<n>The vendor documents https://example.com/limits[the limit].<n>----|0",
            "POLISH|NAZWA<n>-----<n><n>Dostawca opisuje https://example.com/limits[limit połączeń].|1",
            "POLISH|NAZWA<n>-----<n>Dostawca opisuje https://example.com/limits[limit połączeń].|1",
            "POLISH|[source]<n>--------<n>Dostawca opisuje https://example.com/limits[limit].<n>--------|0",
            "POLISH|Akapit tekstu.<n>----<n>Dostawca opisuje https://example.com/limits[limit].<n>----|0"
        }
    )
    void readsTheLinksUnderATitleWrittenOverAnUnderline(
        Language language, String prose, long expected, @TempDir Path root
    ) {
        List<String> found = messages(root, prose.replace("<n>", "\n"), language);
        assertEquals(expected, found.stream().filter(target(language)::equals).count(), prose);
    }

    @ParameterizedTest
    @ValueSource(strings = {"<text>", "<text> [.abbr]#Acas#", "[.abbr]#Acas# <text>", "<text> [open"})
    void readsALinkTextOfAnyLength(String shown, @TempDir Path root) {
        String link = "The vendor documents https://example.com/limits[" + shown.replace(
            "<text>", "retained ".repeat(12_000).strip()
        );
        assertEquals(List.of(), messages(root, link + "^].", Language.ENGLISH));
        assertEquals(List.of(TARGET), messages(root, link + "].", Language.ENGLISH));
    }

    private static String target(Language language) {
        return WordingCatalog.carried().text(MarkupTextMessage.SAME_TAB, language);
    }

    private static List<String> messages(Path root, String prose, Language language) {
        return findings(root, prose, language).stream().map(Finding::message).toList();
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, String prose, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Link Examples\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), language).parsed();
        List<BuiltInCheck> checks = List.of(new LinkText(), new ExternalLinkTarget());
        return checks.stream().flatMap(check -> check.findings(document).stream()).toList();
    }
}
