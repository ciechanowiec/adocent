package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.host.ControlledFiles;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IgnoredPaths;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.lint.LintResult;
import eu.ciechanowiec.adocent.lint.LintRun;
import eu.ciechanowiec.adocent.output.FindingsJson;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The lint of one rendered state, run the way the lint command runs it.
 *
 * <p>The lint verifies what the lint command verifies before it reads a document, so a preview shows
 * the same findings, or the same reason there are none, as the command would. A state the files have
 * left is not linted at all, because the host has asked for the update of the state they are in now,
 * or is about to, and only the findings of that one are shown.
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
     * @param request the request whose state rendered
     */
    void linted(UpdateRequest request) {
        if (request.files().seenUnder(this.repository().root())) {
            WorkerAnswer answer = new Attempt<>(() -> this.findings(request))
                .answered(reason -> new LintFailed(request.update(), reason));
            this.answers().accept(answer.line());
        }
    }

    private WorkerAnswer findings(UpdateRequest request) {
        new ControlledFiles(this.repository().root()).verified();
        new IgnoredPaths(this.repository(), this.account().git()).verified();
        LintResult result = new LintRun(ProjectRuleSet.of(this.repository().root()), this.document()).result();
        JsonNode findings = JsonMapper.shared().readTree(new FindingsJson(result.findings()).text());
        return new Linted(request.update(), findings);
    }
}
