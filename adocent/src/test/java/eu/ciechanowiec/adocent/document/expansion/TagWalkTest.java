package eu.ciechanowiec.adocent.document.expansion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * A tag selection read the way Asciidoctor 2.0.26 reads it, one included file at a time.
 *
 * <p>Every expectation below is what the native Asciidoctor reader produced for the same
 * file and directive, recorded in the B27c native probes. The lines are what the document holds and
 * the complaints are what Asciidoctor warns about, so a selection that drifts from either shows a
 * reader something other than what adocent checked, or checks an empty snippet in silence.
 */
class TagWalkTest {

    private static final String TAG_A = "tag=a";

    private static final String TAG = "tag";

    private static final String SAMPLE = """
        import json
        from shop.client import Client

        # tag::store_order[]
        def store_order(order):
            return json.dumps(order)
        # end::store_order[]
        """;

    private static final String REGIONS = """
        # tag::a[]
        one
        # end::a[]
        # tag::b[]
        two
        # end::b[]
        # tag::c[]
        three
        # end::c[]
        """;

    private static final String NESTED = """
        # tag::a[]
        one
        # tag::b[]
        two
        # end::b[]
        three
        # end::a[]
        """;

    @ParameterizedTest
    @MethodSource("readings")
    void readsTheSelectionAndItsComplaintsAsAsciidoctorDoes(
        String attributes, String file, List<Integer> numbers, List<String> complaints
    ) {
        TagReading reading = IncludeSelection.of(attributes).reading(file.lines().toList());
        assertEquals(numbers, reading.numbers());
        assertEquals(complaints, reading.complaints());
    }

    @Test
    void takesTheDeclaredRegionOfAMatchingTagWithoutComplaint() {
        assertEquals(
            new TagReading(List.of(5, 6), List.of()),
            IncludeSelection.of("tag=store_order").reading(SAMPLE.lines().toList())
        );
    }

    /*
     * A name that differs from the declared one only in its spelling is still a name the file does not
     * declare. This is the case of a snippet naming StoreOrder where the file declares store_order,
     * which used to arrive as an empty listing with nothing said about it.
     */
    @Test
    void complainsAboutATagTheFileDeclaresUnderAnotherSpelling() {
        assertEquals(
            new TagReading(List.of(), List.of("declares no tag 'StoreOrder'")),
            IncludeSelection.of("tag=StoreOrder").reading(SAMPLE.lines().toList())
        );
    }

    @Test
    void takesALineRangePastTheEndOfTheFileAsNothingAndRaisesNothing() {
        assertEquals(
            new TagReading(List.of(), List.of()),
            IncludeSelection.of("lines=50..60").reading(SAMPLE.lines().toList())
        );
    }

    @Test
    void readsAWholeFileWithoutComplaintEvenWhenItsMarkersAreBroken() {
        assertEquals(
            new TagReading(List.of(1, 2), List.of()),
            IncludeSelection.of("").reading(List.of("# end::a[]", "# tag::b[]"))
        );
    }

    @Test
    void refusesTheNegationAndTheWildcardButNotAnUnusualPlainName() {
        assertEquals(
            List.of(
                Optional.of("is asked for with the unsupported include tag !a"),
                Optional.of("is asked for with the unsupported include tag **"),
                Optional.empty()
            ),
            Stream.of("tag=!a", "tags=a;**", "tag=a:b").map(IncludeSelection::of).map(IncludeSelection::unsupported)
                .toList()
        );
    }

    /*
     * A tag attribute holds one name whatever it is written with, so a semicolon or a comma inside it
     * is part of the name, and only a leading negation or a wildcard makes it a rule.
     */
    @Test
    void readsATagAttributeAsOneName() {
        assertEquals(
            List.of(
                new TagReading(List.of(), List.of("declares no tag 'a;b'")),
                new TagReading(List.of(2), List.of()),
                new TagReading(List.of(), List.of("declares no tag 'a;!b'"))
            ),
            List.of(
                IncludeSelection.of("tag=a;b").reading(REGIONS.lines().toList()),
                IncludeSelection.of("tag=\"a,b\"").reading(List.of("# tag::a,b[]", "comma", "# end::a,b[]")),
                IncludeSelection.of("tag=a;!b").reading(REGIONS.lines().toList())
            )
        );
    }

    /*
     * Asciidoctor replaces an attribute reference in the list before it reads a tag name, so a name
     * written with one is refused as it was before tags were compared, rather than looked for as
     * written and reported missing.
     */
    @Test
    void refusesATagNameHoldingAnAttributeReference() {
        assertEquals(
            List.of(
                Optional.of("is asked for with the unsupported include tag {t}"),
                Optional.of("is asked for with the unsupported include tag {t}")
            ),
            Stream.of("tag={t}", "tags=a;{t}").map(IncludeSelection::of).map(IncludeSelection::unsupported).toList()
        );
    }

    /*
     * The whitespace around a value is not part of it, but the whitespace a quoted value encloses is.
     */
    @Test
    void keepsTheWhitespaceAQuotedValueEncloses() {
        assertEquals(
            List.of(Map.of(TAG, " a"), Map.of(TAG, "a"), Map.of("tags", "a;b ")),
            Stream.of("tag=\" a\"", "tag= a ", "tags = 'a;b '").map(IncludeSelection::of)
                .map(IncludeSelection::attributes).toList()
        );
    }

    private static Stream<Arguments> readings() {
        return Stream.of(
            Arguments.of("tags=store_order;absent", SAMPLE, List.of(5, 6), List.of("declares no tag 'absent'")),
            Arguments.of("tags=x;a;y", REGIONS, List.of(2), List.of("declares no tags 'x, y'")),
            Arguments.of(
                TAG_A, "import json\n# tag::a[]\ndef a():\n    pass\n", List.of(3, 4),
                List.of("leaves the tag 'a' opened at line 2 unclosed")
            ),
            Arguments.of(
                TAG_A, "# tag::a[]\ndef a():\n    pass\n# end::b[]\n", List.of(2, 3),
                List.of("leaves the tag 'a' opened at line 1 unclosed")
            ),
            Arguments.of(
                TAG_A, "def a():\n    pass\n# end::a[]\n", List.of(),
                List.of("closes the tag 'a' at line 3, which no open tag of that name matches", "declares no tag 'a'")
            ),
            Arguments.of(
                "tags=a;b", "# tag::a[]\none\n# tag::b[]\ntwo\n# end::a[]\nthree\n# end::b[]\n", List.of(2, 4, 6),
                List.of("closes the tag 'a' at line 5 while the tag 'b' is open inside it")
            ),
            Arguments.of(TAG_A, "# tag::a[]\n# end::a[]\ndef b():\n    pass\n", List.of(), List.of()),
            Arguments.of(TAG_A, NESTED, List.of(2, 4, 6), List.of()),
            Arguments.of("tag=b", NESTED, List.of(4), List.of()),
            Arguments.of(
                TAG_A, "# tag::a[]\none\n# end::a[]\n# tag::a[]\ntwo\n# end::a[]\n", List.of(2, 5), List.of()
            ),
            Arguments.of("tag=a:b", "# tag::a:b[]\ndef a():\n    pass\n# end::a:b[]\n", List.of(2, 3), List.of()),
            Arguments.of("tags=\"a, b\"", REGIONS, List.of(2), List.of("declares no tag ' b'")),
            Arguments.of("tags=\"a;b,c\"", REGIONS, List.of(8), List.of("declares no tag 'a;b'")),
            Arguments.of("tag=a,tags=b", REGIONS, List.of(2), List.of()),
            Arguments.of("lines=2,tag=zzz", REGIONS, List.of(2), List.of())
        );
    }

    /*
     * A marker is recognized only where Asciidoctor recognizes one: after a character that is not a
     * word character and before the end of the line, a space or a carriage return. Every other line
     * that looks like a marker is an ordinary line, so the tag it seems to open is never opened.
     */
    @ParameterizedTest
    @MethodSource("unrecognized")
    void readsALineOnlyResemblingAMarkerAsAnOrdinaryLine(String opening) {
        assertEquals(
            new TagReading(
                List.of(),
                List.of("closes the tag 'a' at line 3, which no open tag of that name matches", "declares no tag 'a'")
            ),
            IncludeSelection.of(TAG_A).reading(List.of(opening, "content", "# end::a[]"))
        );
    }

    private static Stream<String> unrecognized() {
        return Stream.of("# mytag::a[]", "# étag::a[]", "x_tag::a[]", "#tag::a[]x", "# tag::a[]\t");
    }

    @Test
    void recognizesAMarkerFollowedByASpaceAndText() {
        assertEquals(
            new TagReading(List.of(2), List.of()),
            IncludeSelection.of(TAG_A).reading(List.of("#tag::a[] opens the region", "content", "# end::a[]"))
        );
    }
}
