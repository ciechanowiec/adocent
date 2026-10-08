package eu.ciechanowiec.adocent.watch;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The web server the preview is shown from, on the loopback interface of the host alone.
 *
 * <p>The server answers for the page that holds the preview, for the states sent to it, for the
 * latest rendering, and for the local files that rendering refers to, and refuses everything else.
 * A rendering is served at the address the HTML export would have beside the document, so every
 * relative reference in it resolves the way it resolves for the export.
 *
 * <p>A request addressed to any host but the loopback address and port of the server is refused. A
 * page of another site that points a host name of its own at the loopback address therefore reads
 * nothing, because the browser sends that host name with every request the page makes.
 */
final class PreviewServer implements AutoCloseable {

    private static final byte[] LOOPBACK_BYTES = {127, 0, 0, 1};

    private static final String EVENTS = "/_adocent/events";

    private static final String GET = "GET";

    private static final String HOST = "Host";

    private static final String EVENT_STREAM = "text/event-stream; charset=utf-8";

    private static final String PAGE = "text/html; charset=utf-8";

    private static final int NOT_FOUND = 404;

    private static final int NOT_ALLOWED = 405;

    private static final int MISDIRECTED = 421;

    private static final int STOP_DELAY_SECONDS = 1;

    private static final Duration KEEP_ALIVE = Duration.ofSeconds(15);

    private static final Map<String, Asset> ASSETS = Map.of(
        "/", new Asset("/watch/preview.html", PAGE),
        "/_adocent/preview.js", new Asset("/watch/preview.js", "text/javascript; charset=utf-8"),
        "/_adocent/navigation.js", new Asset("/watch/navigation.js", "text/javascript; charset=utf-8"),
        "/_adocent/connection.js", new Asset("/watch/connection.js", "text/javascript; charset=utf-8"),
        "/_adocent/preview.css", new Asset("/watch/preview.css", "text/css; charset=utf-8")
    );

    private final HttpServer server;

    private final ExecutorService handlers;

    private final ProjectRepository repository;

    private final String renderingPath;

    private final ServedReferences references;

    private final AtomicReference<Optional<ServedPage>> page;

    private final PreviewEvents events;

    private PreviewServer(HttpServer server, ProjectRepository repository, SafePath document, PreviewEvents events) {
        this.server = server;
        this.handlers = Executors.newVirtualThreadPerTaskExecutor();
        this.repository = repository;
        Path relative = repository.root().relativize(document.value());
        this.renderingPath = "/" + relative.toString().replaceFirst("\\.adoc$", ".html");
        this.references = new ServedReferences(repository.root(), document.value().resolveSibling(""));
        this.page = new AtomicReference<>(Optional.empty());
        this.events = events;
    }

    /**
     * Starts a server on a free port of the loopback interface.
     *
     * @param repository the project repository the document belongs to
     * @param document   the document the preview shows
     * @param events     the states sent to every open preview
     * @return the started server
     * @throws FailedRunException when the server can't start
     */
    static PreviewServer started(ProjectRepository repository, SafePath document, PreviewEvents events) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(loopback(), 0), 0);
            PreviewServer preview = new PreviewServer(server, repository, document, events);
            server.setExecutor(preview.handlers);
            server.createContext("/", preview::handled);
            server.start();
            return preview;
        } catch (IOException exception) {
            throw new FailedRunException("The preview server can't start on the loopback interface", exception);
        }
    }

    /*
     * The loopback address is written out as its four bytes, which name an address of the right
     * length, so the address is never looked up and a failure to make it is a broken runtime.
     */
    private static InetAddress loopback() {
        try {
            return InetAddress.getByAddress(LOOPBACK_BYTES.clone());
        } catch (UnknownHostException exception) {
            throw new IllegalStateException("The runtime refuses the loopback address", exception);
        }
    }

    /**
     * Gives the preview address.
     *
     * @return the address a browser opens the preview at
     */
    String address() {
        return "http://%s/".formatted(this.host());
    }

    /**
     * Gives the address one rendering is loaded from, relative to the preview address.
     *
     * @param update the number of the update that made the rendering
     * @return the address, which differs from update to update
     */
    String renderingUrl(long update) {
        String encoded = Arrays.stream(this.renderingPath.split("/"))
            .map(segment -> URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"))
            .collect(Collectors.joining("/"));
        return "%s?update=%d".formatted(encoded, update);
    }

    /**
     * Serves a new rendering in place of the one served before.
     *
     * @param html the rendering
     */
    void serving(String html) {
        this.page.set(Optional.of(new ServedPage(html, this.references.of(html))));
    }

    @Override
    public void close() {
        this.server.stop(STOP_DELAY_SECONDS);
        this.handlers.shutdownNow();
    }

    private String host() {
        return "%s:%d".formatted(
            this.server.getAddress().getAddress().getHostAddress(), this.server.getAddress().getPort()
        );
    }

    private void handled(HttpExchange exchange) {
        ServedExchange served = new ServedExchange(exchange);
        boolean addressed = Optional.ofNullable(exchange.getRequestHeaders().getFirst(HOST))
            .filter(this.host()::equals)
            .isPresent();
        if (addressed && GET.equals(exchange.getRequestMethod())) {
            this.routed(exchange.getRequestURI().getPath()).accept(served);
        } else if (addressed) {
            served.refused(NOT_ALLOWED);
        } else {
            served.refused(MISDIRECTED);
        }
    }

    private Consumer<ServedExchange> routed(String path) {
        Optional<Consumer<ServedExchange>> asset = Optional.ofNullable(ASSETS.get(path))
            .map(found -> served -> served.answered(found.type(), new CarriedResource(found.resource()).bytes()));
        return asset
            .or(() -> Optional.of(path).filter(EVENTS::equals).map(_ -> this::streamed))
            .or(() -> Optional.of(path).filter(this.renderingPath::equals).map(_ -> this::rendering))
            .orElseGet(() -> served -> this.file(path, served));
    }

    private void rendering(ServedExchange served) {
        Objects.requireNonNull(this.page.get()).ifPresentOrElse(
            shown -> served.answered(PAGE, shown.html().getBytes(StandardCharsets.UTF_8)),
            () -> served.refused(NOT_FOUND)
        );
    }

    private void file(String path, ServedExchange served) {
        Path candidate = this.repository.root().resolve(path.substring(1)).toAbsolutePath().normalize();
        Objects.requireNonNull(this.page.get())
            .filter(shown -> shown.files().contains(candidate))
            .flatMap(_ -> this.repository.verified(candidate))
            .map(SafePath::value)
            .filter(Files::isRegularFile)
            .flatMap(PreviewServer::read)
            .ifPresentOrElse(
                body -> served.answered(new MediaType(candidate).value(), body),
                () -> served.refused(NOT_FOUND)
            );
    }

    private void streamed(ServedExchange served) {
        served.opened(EVENT_STREAM).ifPresent(this::streamedInto);
    }

    private void streamedInto(OutputStream body) {
        try (PreviewSubscription subscription = this.events.subscribed(); OutputStream writing = body) {
            boolean open = true;
            while (open) {
                open = forwarded(subscription, writing);
            }
        } catch (IOException _) {
            // The browser went away, and the subscription is closed above.
        }
    }

    /*
     * Sends the next state, or a line a browser ignores when no state arrived for a while, so a
     * browser that went away is noticed by the write failing.
     */
    private static boolean forwarded(PreviewSubscription subscription, OutputStream body) {
        Optional<PreviewState> next = subscription.next(KEEP_ALIVE);
        String sent = next.map(state -> "event: state%ndata: %s%n%n".formatted(state.json())).orElse(": alive\n\n");
        try {
            body.write(sent.getBytes(StandardCharsets.UTF_8));
            body.flush();
            return next.filter(PreviewState::stopped).isEmpty();
        } catch (IOException _) {
            return false;
        }
    }

    private static Optional<byte[]> read(Path file) {
        try {
            return Optional.of(Files.readAllBytes(file));
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private record Asset(String resource, String type) {
    }

    private record ServedPage(String html, Set<Path> files) {

        ServedPage {
            files = Set.copyOf(files);
        }

        @Override
        public Set<Path> files() {
            return Set.copyOf(this.files);
        }
    }
}
