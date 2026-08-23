package eu.ciechanowiec.adocent.cli;

record Outcome(ExitCode code, String output, String diagnostics) {

    boolean silentOnStandardOutput() {
        return this.output().isEmpty();
    }

    long diagnosticLines() {
        return this.diagnostics().lines().count();
    }
}
