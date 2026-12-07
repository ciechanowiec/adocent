package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PreviewServerTest {

    private static final int OK = 200;

    private static final int NOT_FOUND = 404;

    private static final int NOT_ALLOWED = 405;

    private static final String CONTENT_TYPE = "Content-Type";

    private static final String HTML = "text/html; charset=utf-8";

    private static final String RENDERING = "<html><body><img src=\"images/picture.png\"></body></html>";

    private static final String OBJECT = "0123456789abcdef0123456789abcdef01234567";

    private static final JsonNode NONE = JsonMapper.shared().createArrayNode();

    private static final JsonNode BLOBS_NONE = JsonMapper.shared().createObjectNode();

    private static final JsonNode CHANGED = JsonMapper.shared().readTree(
        "[{\"path\":\"docs/images/picture.png\",\"was\":\"%s\",\"uses\":[[\"docs/guide.adoc\",2]]}]".formatted(OBJECT)
    );

    private static final JsonNode CARRIED = JsonMapper.shared().readTree(
        "{\"%s\":\"%s\"}".formatted(
            OBJECT, Base64.getEncoder().encodeToString("committed".getBytes(StandardCharsets.US_ASCII))
        )
    );

    @Test
    @SneakyThrows
    void listensOnTheLoopbackInterfaceAlone(@TempDir Path root) {
        try (PreviewServer server = started(root)) {
            assertTrue(server.address().matches("http://127\\.0\\.0\\.1:\\d+/"), server.address());
        }
    }

    @Test
    @SneakyThrows
    void servesThePageHoldingThePreviewAndItsAssets(@TempDir Path root) {
        try (PreviewServer server = started(root)) {
            HttpResponse<String> page = get(server, "");
            assertEquals(OK, page.statusCode());
            assertTrue(page.body().contains("adocent-frame-a"), page.body());
            assertEquals("no-store", page.headers().firstValue("Cache-Control").orElseThrow());
            assertEquals(HTML, page.headers().firstValue(CONTENT_TYPE).orElseThrow());
            assertTrue(page.body().contains("/_adocent/main.js"), page.body());
            assertTrue(get(server, "_adocent/main.js").body().contains("started"));
            assertTrue(get(server, "_adocent/controller.js").body().contains("subscribed"));
            HttpResponse<String> connection = get(server, "_adocent/connection.js");
            assertTrue(connection.body().contains("EventSource"));
            assertEquals(
                "text/javascript; charset=utf-8", connection.headers().firstValue(CONTENT_TYPE).orElseThrow()
            );
            HttpResponse<String> navigation = get(server, "_adocent/navigation.js");
            assertEquals(OK, navigation.statusCode());
            assertEquals(
                "text/javascript; charset=utf-8", navigation.headers().firstValue(CONTENT_TYPE).orElseThrow()
            );
            assertEquals(
                "text/css; charset=utf-8",
                get(server, "_adocent/preview.css").headers().firstValue(CONTENT_TYPE).orElseThrow()
            );
            assertTrue(get(server, "_adocent/frame.css").body().contains("adocent-marker"));
        }
    }

    @Test
    @SneakyThrows
    void refusesAnAssetTheArchiveDoesNotCarry(@TempDir Path root) {
        try (PreviewServer server = started(root)) {
            assertEquals(NOT_FOUND, get(server, "_adocent/absent.js").statusCode());
            assertEquals(NOT_FOUND, get(server, "_adocent/preview.html").statusCode());
            assertEquals(NOT_FOUND, get(server, "_adocent/Main.js").statusCode());
            assertEquals(NOT_FOUND, get(server, "_adocent/watch.ts").statusCode());
        }
    }

    @Test
    @SneakyThrows
    void servesTheLatestRenderingWhereTheExportWouldStand(@TempDir Path root) {
        try (PreviewServer server = started(root)) {
            assertEquals(NOT_FOUND, get(server, "docs/guide.html").statusCode());
            server.serving(RENDERING, NONE, BLOBS_NONE);
            HttpResponse<String> rendering = get(server, "docs/guide.html?update=3");
            assertEquals(RENDERING, rendering.body());
            assertEquals(HTML, rendering.headers().firstValue(CONTENT_TYPE).orElseThrow());
            assertEquals("/docs/guide.html?update=3", server.renderingUrl(3));
        }
    }

    @Test
    @SneakyThrows
    void servesAFileTheRenderingRefersTo(@TempDir Path root) {
        Files.createDirectories(root.resolve("docs/images"));
        Files.write(root.resolve("docs/images/picture.png"), new byte[] {1, 2, 3});
        try (PreviewServer server = started(root)) {
            server.serving(RENDERING, NONE, BLOBS_NONE);
            HttpResponse<String> picture = get(server, "docs/images/picture.png");
            assertEquals(OK, picture.statusCode());
            assertEquals("image/png", picture.headers().firstValue(CONTENT_TYPE).orElseThrow());
        }
    }

    @Test
    @SneakyThrows
    void refusesEveryFileTheRenderingDoesNotReferTo(@TempDir Path root) {
        Files.createDirectories(root.resolve("docs/images"));
        Files.writeString(root.resolve("docs/secret.txt"), "secret");
        try (PreviewServer server = started(root)) {
            server.serving(RENDERING, NONE, BLOBS_NONE);
            assertEquals(
                List.of(NOT_FOUND, NOT_FOUND, NOT_FOUND),
                Stream.of("docs/secret.txt", "docs/images/picture.png", "docs/images/../secret.txt")
                    .map(path -> get(server, path).statusCode())
                    .toList()
            );
        }
    }

    @Test
    @SneakyThrows
    void servesAnImageAsTheLastCommitHoldsItUnderTheNameOfItsObject(@TempDir Path root) {
        try (PreviewServer server = started(root)) {
            server.serving(RENDERING, CHANGED, CARRIED);
            HttpResponse<String> committed = get(server, "_adocent/committed/" + OBJECT);
            assertEquals(OK, committed.statusCode());
            assertEquals("committed", committed.body());
            assertEquals("image/png", committed.headers().firstValue(CONTENT_TYPE).orElseThrow());
            assertEquals("no-store", committed.headers().firstValue("Cache-Control").orElseThrow());
        }
    }

    @Test
    @SneakyThrows
    void keepsTheBytesOfAnImageForAsLongAsARenderingShowsIt(@TempDir Path root) {
        try (PreviewServer server = started(root)) {
            server.serving(RENDERING, CHANGED, CARRIED);
            server.serving(RENDERING, CHANGED, BLOBS_NONE);
            assertEquals(Set.of(OBJECT), server.committed().held());
            assertEquals("committed", get(server, "_adocent/committed/" + OBJECT).body());
            server.serving(RENDERING, NONE, BLOBS_NONE);
            assertEquals(Set.of(), server.committed().held());
            assertEquals(NOT_FOUND, get(server, "_adocent/committed/" + OBJECT).statusCode());
        }
    }

    @Test
    @SneakyThrows
    void refusesACommittedAddressNamingNoHeldObject(@TempDir Path root) {
        try (PreviewServer server = started(root)) {
            server.serving(RENDERING, CHANGED, CARRIED);
            assertEquals(
                List.of(NOT_FOUND, NOT_FOUND, NOT_FOUND, NOT_FOUND),
                Stream.of(
                    "_adocent/committed/fedcba9876543210fedcba9876543210fedcba98",
                    "_adocent/committed/" + OBJECT.toUpperCase(Locale.ROOT),
                    "_adocent/committed/" + OBJECT.substring(1),
                    "_adocent/committed/../docs/guide.html"
                ).map(path -> get(server, path).statusCode()).toList()
            );
        }
    }

    @Test
    @SneakyThrows
    void servesAChangedImageThePageShowsThroughNoAddressOfItsOwn(@TempDir Path root) {
        Files.createDirectories(root.resolve("docs/images"));
        Files.writeString(root.resolve("docs/images/drawing.svg"), "<svg/>");
        Files.writeString(root.resolve("outside.svg"), "<svg/>");
        JsonNode inline = JsonMapper.shared().readTree(
            "[{\"path\":\"docs/images/drawing.svg\",\"uses\":[]},"
                + "{\"path\":\"../outside.svg\",\"uses\":[]},{\"path\":3}]"
        );
        try (PreviewServer server = started(root)) {
            server.serving("<html><body><svg></svg></body></html>", inline, BLOBS_NONE);
            HttpResponse<String> drawing = get(server, "docs/images/drawing.svg?update=2");
            assertEquals(OK, drawing.statusCode());
            assertEquals("image/svg+xml", drawing.headers().firstValue(CONTENT_TYPE).orElseThrow());
            assertEquals(NOT_FOUND, get(server, "outside.svg").statusCode());
        }
    }

    @Test
    @SneakyThrows
    void refusesARequestAddressedToAnotherHost(@TempDir Path root) {
        try (PreviewServer server = started(root); Socket socket = connected(server)) {
            socket.getOutputStream().write(
                "GET / HTTP/1.1\r%nHost: rebound.example:%d\r%nConnection: close\r%n\r%n"
                    .formatted(socket.getPort()).getBytes(StandardCharsets.US_ASCII)
            );
            socket.getOutputStream().flush();
            String status = Optional.ofNullable(
                new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII)
                ).readLine()
            ).orElse("");
            assertTrue(status.contains(" 421"), status);
        }
    }

    @Test
    @SneakyThrows
    void refusesEveryMethodButGet(@TempDir Path root) {
        try (PreviewServer server = started(root); HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> posted = client.send(
                HttpRequest.newBuilder(URI.create(server.address())).POST(HttpRequest.BodyPublishers.ofString("x"))
                    .build(),
                HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(NOT_ALLOWED, posted.statusCode());
        }
    }

    @Test
    @SneakyThrows
    void sendsTheStatesOfTheRunUntilItStops(@TempDir Path root) {
        PreviewEvents events = new PreviewEvents(PreviewState.initial("guide.adoc"));
        try (PreviewServer server = started(root, events); HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<Stream<String>> stream = client.send(
                HttpRequest.newBuilder(URI.create(server.address() + "_adocent/events")).build(),
                HttpResponse.BodyHandlers.ofLines()
            );
            assertTrue(stream.headers().firstValue(CONTENT_TYPE).orElseThrow().startsWith("text/event-stream"));
            events.changed(PreviewState::closed);
            List<String> data = stream.body().filter(line -> line.startsWith("data: ")).toList();
            assertTrue(data.getLast().contains("\"stopped\":true"), data.toString());
        }
    }

    @Test
    @SneakyThrows
    void sendsTheLatestStateWhenAPreviewReconnects(@TempDir Path root) {
        PreviewEvents events = new PreviewEvents(PreviewState.initial("guide.adoc"));
        try (PreviewServer server = started(root, events)) {
            assertEquals("data: " + events.latest().json(), firstEvent(server));
            events.changed(PreviewState::updateStarted);
            events.changed(state -> state.failed("The document changed while the preview was disconnected"));
            assertEquals("data: " + events.latest().json(), firstEvent(server));
        }
    }

    @SneakyThrows
    private static String firstEvent(PreviewServer server) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(server.address() + "_adocent/events"))
            .timeout(Duration.ofSeconds(10)).build();
        try (
            HttpClient client = HttpClient.newHttpClient();
            Stream<String> lines = client.send(request, HttpResponse.BodyHandlers.ofLines()).body()
        ) {
            return lines.filter(line -> line.startsWith("data: ")).findFirst().orElseThrow();
        }
    }

    @SneakyThrows
    private static Socket connected(PreviewServer server) {
        URI address = URI.create(server.address());
        return new Socket(address.getHost(), address.getPort());
    }

    private static PreviewServer started(Path root) {
        return started(root, new PreviewEvents(PreviewState.initial("guide.adoc")));
    }

    @SneakyThrows
    private static PreviewServer started(Path root, PreviewEvents events) {
        Files.createDirectories(root.resolve(".git"));
        Files.createDirectories(root.resolve("docs"));
        Files.writeString(root.resolve("docs/guide.adoc"), "= Guide\n");
        ProjectRepository repository = new ProjectRepository(root);
        SafePath document = repository.required(root.resolve("docs/guide.adoc"));
        return PreviewServer.started(repository, document, events);
    }

    @SneakyThrows
    private static HttpResponse<String> get(PreviewServer server, String path) {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            return client.send(
                HttpRequest.newBuilder(URI.create(server.address() + path)).timeout(Duration.ofSeconds(10)).build(),
                HttpResponse.BodyHandlers.ofString()
            );
        }
    }
}
