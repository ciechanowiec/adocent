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
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;

/**
 * The web server the preview is shown from, on the loopback interface of the host alone.
 *
 * <p>The server answers for the page that holds the preview, for the states sent to it, for the
 * latest rendering, for the local files that rendering refers to, and for the images it shows as the
 * last commit holds them, and refuses everything else. A committed image is addressed by the name of
 * its Git object rather than by a path, so its address reaches nothing but the bytes held for it.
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

    private static final int NOT_FOUND = 404;

    private static final int NOT_ALLOWED = 405;

    private static final int MISDIRECTED = 421;

    private static final int STOP_DELAY_SECONDS = 1;

    private static final Duration KEEP_ALIVE = Duration.ofSeconds(15);

    private static final PageAsset HOLDING_PAGE = new PageAsset("/watch/preview.html");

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
            HttpServer server = HttpServer.create(loopback(), 0);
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
    private static InetSocketAddress loopback() {
        try {
            return new InetSocketAddress(InetAddress.getByAddress(LOOPBACK_BYTES.clone()), 0);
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
        return "%s?update=%d".formatted(ServedAddress.of(this.renderingPath.substring(1)), update);
    }

    /**
     * Serves a new rendering in place of the one served before.
     *
     * <p>Every image that differs from the last commit is served as it is, even when the page shows it
     * through no address of its own, and as it was, for as long as this rendering is served.
     *
     * @param html     the rendering
     * @param pictures every image of the rendering that differs from the last commit
     * @param blobs    the Base64 bytes of each committed object the answer carries, by object name
     */
    void serving(String html, JsonNode pictures, JsonNode blobs) {
        this.page.set(
            Optional.of(
                new ServedPage(
                    html, this.references.of(html, pictures),
                    ServedPage.committedOf(Objects.requireNonNull(this.page.get())).next(pictures, blobs)
                )
            )
        );
    }

    /**
     * Names the committed objects whose bytes the served rendering holds.
     *
     * @return the name of every committed object held, which is none before the first rendering
     */
    Set<String> held() {
        return ServedPage.committedOf(Objects.requireNonNull(this.page.get())).held();
    }

    /**
     * Gives the images of the served rendering that differ from the last commit, as an open preview
     * loads them.
     *
     * @param pictures every image of the rendering that differs from the last commit
     * @param update   the number of the update that rendered the images
     * @return the images, with the addresses each is served at, as an array of objects
     */
    JsonNode shown(JsonNode pictures, long update) {
        return new ShownPictures(ServedPage.committedOf(Objects.requireNonNull(this.page.get())), update).of(pictures);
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
        Optional<Consumer<ServedExchange>> asset = Optional.of(path).filter("/"::equals).map(_ -> HOLDING_PAGE)
            .or(() -> PageAsset.at(path))
            .map(found -> served -> served.answered(found.type(), new CarriedResource(found.resource()).bytes()));
        return asset.or(() -> Optional.of(path).filter(EVENTS::equals).map(_ -> this::streamed))
            .or(() -> Optional.of(path).filter(this.renderingPath::equals).map(_ -> this::rendering))
            .or(() -> CommittedAddress.at(path).map(address -> served -> this.image(address.object(), served)))
            .orElseGet(() -> served -> this.file(path, served));
    }

    private void rendering(ServedExchange served) {
        Objects.requireNonNull(this.page.get()).ifPresentOrElse(
            shown -> served.answered(HOLDING_PAGE.type(), shown.html().getBytes(StandardCharsets.UTF_8)),
            () -> served.refused(NOT_FOUND)
        );
    }

    private void image(String object, ServedExchange served) {
        ServedPage.committedOf(Objects.requireNonNull(this.page.get())).at(object).ifPresentOrElse(
            image -> served.answered(image.type(), image.body()),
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
                body -> served.answered(new ContentType(candidate).value(), body),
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
}
