package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.lint.LintPreflight;
import eu.ciechanowiec.adocent.lint.LintResult;
import eu.ciechanowiec.adocent.output.FindingsJson;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The lint of one rendered state, run the way the lint command runs it.
 *
 * <p>The lint verifies what the lint command verifies before it reads a document, so a preview shows
 * the same findings, or the same reason there are none, as the command would. A state the files have
 * left is not linted at all, because the host has asked for the update of the state they are in now,
 * or is about to, and only the findings of that one are shown. A state that is still current is
 * linted from the parse its rendering made, which is a parse of the files as they stand.
 *
 * @param repository the project repository the document belongs to
 * @param document   the document to lint
 * @param account    the account whose Git the lint asks about the ignore guarantee
 * @param answers    where the answer about the lint is written, as one line
 */
record PreviewLint(ProjectRepository repository, SafePath document, HostAccount account, Consumer<String> answers) {

    /**
     * Lints the state a request rendered, unless the files have left it.
     *
     * @param rendered the state that rendered, with the parse it rendered from
     */
    void linted(RenderedState rendered) {
        UpdateRequest request = rendered.request();
        if (request.files().seenUnder(this.repository().root())) {
            WorkerAnswer answer = new Attempt<>(() -> this.findings(rendered))
                .answered(reason -> new LintFailed(request.update(), reason));
            this.answers().accept(answer.line());
        }
    }

    private WorkerAnswer findings(RenderedState rendered) {
        LintResult result = new LintPreflight(this.repository().root(), this.account().git())
            .checked(this.document(), rendered.parsed());
        JsonNode findings = JsonMapper.shared().readTree(new FindingsJson(result.findings()).text());
        return new Linted(rendered.request().update(), findings);
    }
}
