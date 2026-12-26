package eu.ciechanowiec.adocent.watch;

import java.util.Optional;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * What an open preview is told about the run, all of it at once.
 *
 * <p>Every change of the run is sent as the whole state rather than as the change, so a preview that
 * missed a change, or opened late, still shows what is true now. The state is a value, and each
 * change of the run gives the state that follows it.
 *
 * @param document  the document, named the way the person wrote it
 * @param rendering the latest successful rendering, if there is one yet
 * @param update    whether an update is running, and what stopped the latest one when it failed
 * @param lint      whether the lint of the latest rendering is running, and what stopped the latest
 *                  one when it ended without a verdict
 * @param findings  the findings of the latest finished lint, if any finished yet
 * @param stopped   whether the run stopped
 */
record PreviewState(
    String document, Optional<ShownRendering> rendering, Activity update, Activity lint,
    Optional<ShownFindings> findings,
    boolean stopped
) {

    /**
     * The state of a run that hasn't rendered anything yet.
     *
     * @param document the document, named the way the person wrote it
     * @return the state
     */
    static PreviewState initial(String document) {
        return new PreviewState(document, Optional.empty(), Activity.idle(), Activity.idle(), Optional.empty(), false);
    }

    PreviewState updateStarted() {
        return new PreviewState(
            this.document(), this.rendering(), this.update().started(), this.lint(), this.findings(), this.stopped()
        );
    }

    PreviewState rendered(ShownRendering shown) {
        return new PreviewState(
            this.document(), Optional.of(shown), Activity.idle(), this.lint().started(), this.findings(), this.stopped()
        );
    }

    PreviewState failed(String reason) {
        return new PreviewState(
            this.document(), this.rendering(), this.update().failed(reason), this.lint(), this.findings(),
            this.stopped()
        );
    }

    /**
     * Ends an update that rendered nothing new and failed in nothing, such as one whose state the
     * files left before it rendered.
     *
     * @return the state following the update
     */
    PreviewState settled() {
        return new PreviewState(
            this.document(), this.rendering(), this.update().ended(), this.lint(), this.findings(), this.stopped()
        );
    }

    PreviewState linted(ShownFindings found) {
        return new PreviewState(
            this.document(), this.rendering(), this.update(), Activity.idle(), Optional.of(found), this.stopped()
        );
    }

    PreviewState unlinted(String reason) {
        return new PreviewState(
            this.document(), this.rendering(), this.update(), this.lint().failed(reason), this.findings(),
            this.stopped()
        );
    }

    PreviewState closed() {
        return new PreviewState(
            this.document(), this.rendering(), this.update().ended(), this.lint().ended(), this.findings(), true
        );
    }

    /**
     * Writes the state the way an open preview reads it.
     *
     * @return the state as one JSON object
     */
    String json() {
        JsonMapper mapper = JsonMapper.shared();
        ObjectNode written = mapper.createObjectNode();
        written.put("document", this.document());
        this.rendering().ifPresent(shown -> shown.written(written.putObject("rendering")));
        written.put("updating", this.update().running());
        this.update().failure().ifPresent(reason -> written.put("failure", reason));
        written.put("linting", this.lint().running());
        this.findings().ifPresent(found -> found.written(written.putObject("lint")));
        this.lint().failure().ifPresent(reason -> written.put("lintFailure", reason));
        written.put("stopped", this.stopped());
        return mapper.writeValueAsString(written);
    }
}
