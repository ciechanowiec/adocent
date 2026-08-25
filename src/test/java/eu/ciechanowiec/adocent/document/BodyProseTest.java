package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.ListItem;
import eu.ciechanowiec.adocent.api.Paragraph;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BodyProseTest {

    @Test
    void readsTheTitleOfABlockAsProseOfItsOwn(@TempDir Path workspace) {
        List<Paragraph> paragraphs = new Fixtures(workspace).parsed(
            "book.adoc",
            """
                = Title

                .A titled paragraph
                The prose the title belongs to.

                .A titled listing
                [source,java]
                ----
                int answer = 42;
                ----
                """,
            Language.ENGLISH
        ).body().paragraphs();
        assertEquals(
            List.of("A titled paragraph", "The prose the title belongs to.", "A titled listing"),
            paragraphs.stream().map(Paragraph::text).toList()
        );
        assertEquals(Fixtures.span("book.adoc 3:2-3:19"), paragraphs.getFirst().span());
        assertEquals(Fixtures.span("book.adoc 6:2-6:17"), paragraphs.getLast().span());
    }

    @Test
    void readsTheProseOfAQuotedBlockWithoutTheQuoteAroundIt(@TempDir Path workspace) {
        List<Paragraph> paragraphs = new Fixtures(workspace).parsed(
            "book.adoc",
            """
                = Title

                [quote,Somebody]
                ____
                A quoted sentence.
                ____
                """,
            Language.ENGLISH
        ).body().paragraphs();
        assertEquals(List.of("A quoted sentence."), paragraphs.stream().map(Paragraph::text).toList());
        assertEquals(Fixtures.span("book.adoc 5:1-5:18"), paragraphs.getFirst().span());
    }

    @Test
    void countsHowDeeplyAListItemIsNested(@TempDir Path workspace) {
        List<ListItem> items = new Fixtures(workspace).parsed(
            "book.adoc",
            """
                = Title

                * outer item
                ** inner item
                *** innermost item
                """,
            Language.ENGLISH
        ).body().listItems();
        assertEquals(List.of(1, 2, 3), items.stream().map(ListItem::depth).toList());
        assertEquals(
            List.of("outer item", "inner item", "innermost item"),
            items.stream().map(item -> item.header().map(Paragraph::text).orElseThrow()).toList()
        );
        assertEquals(Optional.of("**"), Optional.of(items.get(1).marker()));
    }
}
