package eu.ciechanowiec.adocent.rule.markup.syntax;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * HTTP/1.1 framing is decided over every line-ending reading and only for HTTP/1.x start lines.
 *
 * <p>The verdicts pair each accepted stream with a near variant that no reading frames, and match the
 * in-process strict llhttp oracle retained in logs/code-syntax-2026-09-24/http-probe01, except where
 * that parser is stricter than RFC 9112: unregistered method tokens and bare line feeds in requests.
 */
class HttpStreamTest {

    private static final String FRAMES = "frames";

    private static final String FAULT = "fault";

    private static final String UNASSESSED = "unassessed";

    private static final String BODY = "{\"a\": true}";

    private static final int MANY = 5000;

    private static final long SMALL_STACK = 256L * 1024;

    private static final int LONG_RUN = 100_000;

    private static final int RESPONSES = 20_000;

    private static final int LONG_LINE = 1_000_000;

    private static final char CONTROL = 0x7F;

    private static final String LAST = "\n0\n";

    private static final String MULTILINE = "{\n\"a\": true\n}";

    @ParameterizedTest
    @MethodSource("streams")
    void reportsOnlyStreamsThatNoReadingFrames(String verdict, String text) {
        HttpStream stream = new HttpStream(text);
        String first = Stream.of(text.split("\n", -1)).filter(line -> !line.isBlank()).findFirst().orElse("");
        String observed = stream.fault(Language.ENGLISH).map(_ -> FAULT)
            .orElse(HttpHead.opening(first).isPresent() ? FRAMES : UNASSESSED);
        assertEquals(verdict, observed, text);
    }

    @Test
    void namesAndPlacesTheUnframedBodyOfTheIncompleteGuidelineRequest() {
        SyntaxFault fault = new HttpStream(
            """
                POST /api/orders HTTP/1.1
                Host: shop.example.com
                Content-Type: application/json
                Authorization: Bearer eyJhbGciOi...

                {"customer_id": "C-4711"}\
                """
        ).fault(Language.ENGLISH).orElseThrow();
        assertEquals(5, fault.line());
        assertEquals(
            "does not frame as HTTP/1.1 messages under any LF or CRLF reading: content after a request that declares "
                + "neither Content-Length nor Transfer-Encoding is neither a request line nor a status line",
            fault.reason()
        );
    }

    @Test
    void namesContentAfterAFramedMessageWithoutBlamingTheFramedMessage() {
        SyntaxFault fault = new HttpStream("GET /a HTTP/1.1\nHost: x\nContent-Length: 0\n\nGET /b HTTP1.1\nHost: x")
            .fault(Language.ENGLISH).orElseThrow();
        assertEquals(4, fault.line());
        assertTrue(
            fault.reason().endsWith("content after a complete message is neither a request line nor a status line")
        );
    }

    @Test
    void namesTheFramingFaultInTheLanguageOfTheCheckedText() {
        SyntaxFault fault = new HttpStream("POST /a HTTP/1.0\nContent-Length: 9\n\nab").fault(Language.POLISH)
            .orElseThrow();
        assertEquals(
            "nie dzieli się na komunikaty HTTP/1.0 przy żadnym odczycie końców wierszy LF ani CRLF: treść jest "
                + "krótsza niż jej Content-Length",
            fault.reason()
        );
    }

    @Test
    void namesTheVersionTheBlockOpensWith() {
        SyntaxFault fault = new HttpStream("POST /a HTTP/1.0\nContent-Length: 9\n\nab").fault(Language.ENGLISH)
            .orElseThrow();
        assertEquals(
            "does not frame as HTTP/1.0 messages under any LF or CRLF reading: the body is shorter than its "
                + "Content-Length",
            fault.reason()
        );
    }

    @Test
    void placesAFieldFaultAtItsOwnLineAfterLeadingBlankLines() {
        assertEquals(
            4, new HttpStream("\n\nGET /a HTTP/1.1\nHost: x\nHost : y").fault(Language.ENGLISH).orElseThrow().line()
        );
        assertEquals(
            2, new HttpStream("\n\nPOST /a HTTP/1.1\nHost: x\nContent-Length: 99\n\nab").fault(Language.ENGLISH)
                .orElseThrow().line()
        );
    }

    @Test
    @SneakyThrows
    void framesThousandsOfMessagesFieldsAndChunksOnABoundedStack() {
        String requests = "GET /a HTTP/1.1\nHost: x\n\n".repeat(MANY);
        String fields = "GET /a HTTP/1.1\n" + "X-Field: value\n".repeat(MANY);
        String chunks = "POST /a HTTP/1.1\nTransfer-Encoding: chunked\n\n" + "1\na\n".repeat(MANY) + "0\n";
        String responses = "HTTP/1.1 100 Continue\n\n".repeat(MANY) + "HTTP/1.1 200 OK\nContent-Length: 2\n\nok";
        List<Optional<SyntaxFault>> faults = new CopyOnWriteArrayList<>();
        Thread reader = new Thread(
            null, () -> Stream.of(requests, fields, chunks, responses)
                .forEach(text -> faults.add(new HttpStream(text).fault(Language.ENGLISH))), "bounded", SMALL_STACK
        );
        reader.start();
        reader.join();
        assertEquals(List.of(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()), faults);
    }

    @Test
    void recognisesStartLinesAtManyOffsetsOfOneLongLineInOnePass() {
        StringBuilder text = new StringBuilder();
        int header = "HTTP/1.1 200 OK\nContent-Length: 0000000000\n\n".length();
        int line = RESPONSES * header;
        for (int response = 0; response < RESPONSES; response++) {
            int length = line - (response + 1) * header + response + 1;
            text.append("HTTP/1.1 200 OK%nContent-Length: %010d%n%n".formatted(length));
        }
        text.repeat("x", LONG_LINE);
        SyntaxFault fault = new HttpStream(text.toString()).fault(Language.ENGLISH).orElseThrow();
        assertEquals(RESPONSES * 3, fault.line());
    }

    @Test
    void readsLongWhitespaceRunsInOnePass() {
        String run = " \t".repeat(LONG_RUN);
        SyntaxFault fault = new HttpStream("GET /a HTTP/1.1\nX: a" + run + CONTROL + run + "b").fault(Language.ENGLISH)
            .orElseThrow();
        assertEquals(1, fault.line());
        assertTrue(new HttpStream("GET /a HTTP/1.1\nX: a" + run + "b" + run).fault(Language.ENGLISH).isEmpty());
        assertTrue(
            new HttpStream("HTTP/1.1 200" + run.replace("\t", " ") + "\n\nok").fault(Language.ENGLISH).isEmpty()
        );
    }

    private static Stream<Arguments> streams() {
        return Stream.of(
            requests(), lengths(), codings(), startLines(), fields(), responses()
        ).flatMap(cases -> cases);
    }

    private static Stream<Arguments> requests() {
        return Stream.of(
            Arguments.of(FRAMES, "GET /health HTTP/1.1\nHost: example.com"),
            Arguments.of(FRAMES, "GET /health HTTP/1.1\nHost: example.com\n"),
            Arguments.of(FRAMES, "GET /a HTTP/1.1\nHost: x\n\nGET /b HTTP/1.1\nHost: x"),
            Arguments.of(FRAMES, "GET /a HTTP/1.0"),
            Arguments.of(FRAMES, "GET /a HTTP/1.1\nHost: x\nHost: y"),
            Arguments.of(FRAMES, "FROB /a HTTP/1.1\nHost: x"),
            Arguments.of(FRAMES, "get /a HTTP/1.1\nHost: x"),
            Arguments.of(FRAMES, "GET /a HTTP/1.1\nHost: x\n\nHTTP/1.1 200 OK\nContent-Length: 2\n\nok"),
            Arguments.of(FRAMES, "GET /a HTTP/1.1\nHost: x\n\nHTTP/1.1 200\nContent-Type: text/plain\n\nok"),
            Arguments.of(
                FRAMES, """
                    GET /a HTTP/1.1
                    Host: x

                    HTTP/1.1 200 OK
                    Content-Length: 2

                    ok

                    GET /b HTTP/1.1
                    Host: x

                    HTTP/1.1 200 OK
                    Content-Length: 2

                    ok"""
            ),
            Arguments.of(FAULT, "GET /a HTTP/1.1\nHost: x\n\n" + BODY)
        );
    }

    private static Stream<Arguments> lengths() {
        String head = "POST /a HTTP/1.1\nHost: x\nContent-Length: ";
        return Stream.of(
            Arguments.of(FRAMES, head + "11\n\n" + BODY),
            Arguments.of(FRAMES, head + "15\n\n" + MULTILINE),
            Arguments.of(FRAMES, head + "13\n\n" + MULTILINE),
            Arguments.of(FRAMES, head + "14\n\n" + MULTILINE),
            Arguments.of(FRAMES, head + "11, 11\n\n" + BODY),
            Arguments.of(FAULT, head + "5\n\n{\"a\": true, \"b\": false}"),
            Arguments.of(FAULT, head + "100\n\n" + BODY),
            Arguments.of(FAULT, head + "ten\n\n0123456789"),
            Arguments.of(FAULT, head + "11, 12\n\n" + BODY),
            Arguments.of(FAULT, head + "99999999999999999999\n\n" + BODY)
        );
    }

    private static Stream<Arguments> codings() {
        String head = "POST /a HTTP/1.1\nHost: x\nTransfer-Encoding: ";
        return Stream.of(
            Arguments.of(FRAMES, head + "chunked\n\nb\n" + BODY + LAST),
            Arguments.of(FRAMES, head + "gzip, chunked\n\nb;name=value\n" + BODY + "\n0\nExpires: never\n"),
            Arguments.of(FRAMES, head + "chunked,\n\nb\n" + BODY + LAST),
            Arguments.of(FRAMES, head + ", chunked , ,\n\nb\n" + BODY + LAST),
            Arguments.of(FRAMES, head + "chunked\n\n00000000000000000b\n" + BODY + LAST),
            Arguments.of(FAULT, head + "chunked\n\nfffffffffffffffffff\n" + BODY + LAST),
            Arguments.of(FAULT, head + ",\n\nabc"),
            Arguments.of(FRAMES, head + "chunked;x=\"a,b\"\n\nb\n" + BODY + LAST),
            Arguments.of(FRAMES, head + "chunked;x=\"ab\"\n\nb\n" + BODY + LAST),
            Arguments.of(FRAMES, head + "chunked;x=\"a\\\",b\"\n\nb\n" + BODY + LAST),
            Arguments.of(FAULT, head + "gzip;x=\"a,chunked;b\"\n\nb\n" + BODY + LAST),
            Arguments.of(FRAMES, head + "chunked;x=\"a,b\n\nnot a chunk"),
            Arguments.of(FAULT, head + "chunked;x=\"a,b\nHost : x\n\nnot a chunk"),
            Arguments.of(FAULT, "GET /a HTTP/1.1\nContent-Length: 1\n\nabc\n\n" + head + "chunked;x=\"a\n\nz"),
            Arguments.of(FAULT, head + "chunked\n\n3\n" + BODY + LAST),
            Arguments.of(FAULT, head + "chunked\n\nzz\n" + BODY + LAST),
            Arguments.of(FAULT, head + "chunked\nContent-Length: 16\n\nb\n" + BODY + LAST),
            Arguments.of(FAULT, head + "gzip\n\nabc"),
            Arguments.of(FAULT, "POST /a HTTP/1.0\nTransfer-Encoding: chunked\n\n0\n")
        );
    }

    private static Stream<Arguments> startLines() {
        return Stream.of(
            Arguments.of(UNASSESSED, "POST /a HTTP1.1\nHost: x"),
            Arguments.of(UNASSESSED, "GET /a http/1.1\nHost: x"),
            Arguments.of(UNASSESSED, "GET /a b HTTP/1.1\nHost: x"),
            Arguments.of(UNASSESSED, "GET  /a HTTP/1.1\nHost: x"),
            Arguments.of(UNASSESSED, "GET /a HTTP/2.0\nHost: x"),
            Arguments.of(UNASSESSED, "HTTP/2 200\ncontent-type: application/json\n\n{}"),
            Arguments.of(UNASSESSED, "HTTP/1.1 20 OK\nA: b"),
            Arguments.of(UNASSESSED, "HTTP/1.1 2000\nA: b"),
            Arguments.of(UNASSESSED, "Authorization: Bearer abc"),
            Arguments.of(UNASSESSED, ":method: GET\n:path: /a"),
            Arguments.of(UNASSESSED, "GET /users/42"),
            Arguments.of(UNASSESSED, "\n\n"),
            Arguments.of(FAULT, "GET /a HTTP/1.1\nHost: x\n\nGET /b HTTP1.1\nHost: x")
        );
    }

    private static Stream<Arguments> fields() {
        String head = "GET /a HTTP/1.1\nHost: x\n";
        return Stream.of(
            Arguments.of(FRAMES, head + "X-Empty:"),
            Arguments.of(FRAMES, head + "Authorization: Bearer eyJ..."),
            Arguments.of(FRAMES, head + "X-Name: Łódź"),
            Arguments.of(FAULT, "GET /a HTTP/1.1\nHost : x"),
            Arguments.of(FAULT, head + "X-Long: a\n b"),
            Arguments.of(FAULT, "GET /a HTTP/1.1\nHost x"),
            Arguments.of(FAULT, head + "X-Bad: a\rX-Next: b")
        );
    }

    private static Stream<Arguments> responses() {
        return Stream.of(
            Arguments.of(FRAMES, "HTTP/1.1 201 Created\nLocation: /o/1\nContent-Type: application/json\n\n" + BODY),
            Arguments.of(FRAMES, "HTTP/1.1 204\nDate: x"),
            Arguments.of(FRAMES, "HTTP/1.1 200\nContent-Type: text/plain\n\nok"),
            Arguments.of(FRAMES, "HTTP/1.1 200 OK\nContent-Length: 2\n\nok\nHTTP/1.1 200 OK\nContent-Length: 2\n\nok"),
            Arguments.of(FRAMES, "HTTP/1.1 200 OK\nContent-Length: 2\n\nok\n\nHTTP/1.1 204"),
            Arguments.of(FRAMES, "HTTP/1.1 100 Continue\n\nHTTP/1.1 200 OK\nContent-Length: 2\n\nok"),
            Arguments.of(FRAMES, "HTTP/1.1 200 OK\nContent-Length: 8\n\n{\"a\": 1}"),
            Arguments.of(FRAMES, "HTTP/1.1 200 OK\nContent-Length: 1234"),
            Arguments.of(FRAMES, "HTTP/1.1 200 OK\nContent-Length: 13\n\n" + MULTILINE),
            Arguments.of(FRAMES, "HTTP/1.1 200 OK\nTransfer-Encoding: gzip\n\nabc"),
            Arguments.of(FRAMES, "HTTP/1.1 200 OK\nTransfer-Encoding: gzip;x=\"a,chunked;b\"\n\nabc"),
            Arguments.of(FAULT, "HTTP/1.1 200 OK\nTransfer-Encoding: gzip, chunked;b\n\nabc"),
            Arguments.of(FRAMES, "HTTP/1.1 200 OK\nTransfer-Encoding: chunked\n\n2\nok\n0\n"),
            Arguments.of(FAULT, "HTTP/1.1 204 No Content\n\n{\"a\": 1}"),
            Arguments.of(FAULT, "HTTP/1.1 200 OK\nContent-Length: 2\n\n{\"a\": 1}"),
            Arguments.of(FAULT, "HTTP/1.1 200 OK\nContent-Length: 2\nTransfer-Encoding: chunked\n\n2\nok\n0\n"),
            Arguments.of(FAULT, "HTTP/1.0 200 OK\nTransfer-Encoding: chunked\n\n2\nok\n0\n")
        );
    }
}
