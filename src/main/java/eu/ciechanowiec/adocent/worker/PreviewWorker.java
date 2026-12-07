package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.convert.ConversionRun;
import eu.ciechanowiec.adocent.convert.PreviewMark;
import eu.ciechanowiec.adocent.convert.PreviewRendering;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.RenderFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.StateUnseen;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.worker.CommittedPictures.PictureChanges;
import java.io.BufferedReader;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/**
 * The copy of adocent inside the runtime image, rendering and linting one document for a preview.
 *
 * <p>Each request names the states the watched files stood in when the host read them. The document
 * is rendered once the files are seen in those states here, and the rendering is answered at once,
 * together with how its source files and the images it shows differ from the last commit.
 * The same state is then put up for linting, and the lint is answered when it ends.
 *
 * <p>The worker reads requests until its standard input closes, which is how the host ends it, and a
 * host that ended without closing it closes it all the same by ending.
 *
 * @param document the document to render and lint
 * @param account  the account whose Git the lint asks about the ignore guarantee, and the rendering
 *                 about what differs from the last commit
 * @param patience how long to wait for the files to reach the states a request names
 * @param answers  where each answer is written, one line at a time
 */
public record PreviewWorker(SafePath document, HostAccount account, Duration patience, Consumer<String> answers) {

    /**
     * Serves requests until there are no more.
     *
     * <p>Answers stop before the lint is interrupted. A write already admitted finishes before this
     * method returns, so the caller can close its output, while a lint still computing is abandoned.
     *
     * @param requests the lines the host writes, one request to a line
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when a line holds no request
     */
    public void served(BufferedReader requests) {
        WorkerAnswers replies = new WorkerAnswers(this.answers());
        PreviewLint lint = new PreviewLint(
            ProjectRepository.requiredAt(this.document().value()), this.document(), this.account(), replies::written
        );
        // Resources close in reverse order: finish admitted writes before interruption can reach them.
        try (LintTurns<RenderedState> lints = new LintTurns<>(lint::linted); replies) {
            requests.lines().map(UpdateRequest::of).forEach(request -> this.answered(request, lints, replies));
        }
    }

    private void answered(UpdateRequest request, LintTurns<RenderedState> lints, WorkerAnswers replies) {
        Shown shown = new ArrivingFiles(this.root(), this.patience()).arrived(request.files())
            ? new Attempt<>(() -> this.rendered(request))
                .answered(reason -> Shown.unrendered(new RenderFailed(request.update(), reason)))
            : Shown.unrendered(new StateUnseen(request.update()));
        replies.written(shown.answer().line());
        shown.parsed().ifPresent(parsed -> lints.offer(new RenderedState(request, parsed)));
    }

    private Shown rendered(UpdateRequest request) {
        PreviewRendering rendering = new ConversionRun(this.rules(), this.document()).previewed();
        List<String> sources = rendering.marks().stream().map(PreviewMark::path).distinct().toList();
        PictureChanges pictures = new CommittedPictures(this.root(), this.account().git())
            .of(rendering.pictures(), request.committed());
        Rendered answer = new Rendered(
            request.update(), rendering.html(), marked(rendering.marks()), rendering.files(),
            changed(new CommittedChanges(this.root(), this.account().git()).of(sources)), pictures.written(),
            pictures.carried()
        );
        return new Shown(answer, Optional.of(rendering.parsed()));
    }

    private ProjectRuleSet rules() {
        return ProjectRuleSet.of(this.root());
    }

    private Path root() {
        return ProjectRepository.requiredAt(this.document().value()).root();
    }

    private static JsonNode marked(List<PreviewMark> marks) {
        ArrayNode written = JsonMapper.shared().createArrayNode();
        marks.forEach(mark -> written.addArray().add(mark.path()).add(mark.line()));
        return written;
    }

    private static JsonNode changed(List<SourceChange> changes) {
        ArrayNode written = JsonMapper.shared().createArrayNode();
        changes.forEach(change -> change.written(written));
        return written;
    }

    /*
     * What an update answered, and the parse it rendered from when it rendered. Only a state that
     * rendered is put up for linting, and it is linted from that parse.
     */
    private record Shown(WorkerAnswer answer, Optional<ParsedDocument> parsed) {

        private static Shown unrendered(WorkerAnswer answer) {
            return new Shown(answer, Optional.empty());
        }
    }
}
