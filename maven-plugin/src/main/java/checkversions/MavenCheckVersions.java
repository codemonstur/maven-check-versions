package checkversions;

import checkversions.model.GavPattern;
import checkversions.model.VersionSelection;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.resolution.VersionRangeRequest;
import org.eclipse.aether.resolution.VersionRangeResolutionException;
import org.eclipse.aether.version.Version;

import javax.inject.Inject;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static java.util.Collections.emptySet;
import static org.apache.maven.plugins.annotations.LifecyclePhase.VALIDATE;
import static org.apache.maven.plugins.annotations.ResolutionScope.TEST;

/**
 * Maven plugin that checks whether the dependencies of a project are outdated.
 */
@Mojo(defaultPhase = VALIDATE, name = "check", threadSafe = true,
        requiresDependencyCollection = TEST, requiresDependencyResolution = TEST)
public final class MavenCheckVersions extends AbstractMojo {

    /** The project that is being built. */
    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    public MavenProject project;

    /** The current maven session. */
    @Parameter(defaultValue = "${session}", readonly = true, required = true)
    public MavenSession session;

    /** The repository system used to look up the published versions. */
    @Inject
    public RepositorySystem repositorySystem;

    /** Whether the check is enabled. */
    @Parameter(defaultValue = "true")
    public boolean enabled;

    /** Whether to log every outdated dependency. */
    @Parameter(defaultValue = "true")
    public boolean printOutdated;

    /** Whether to log every outdated dependency that is ignored. */
    @Parameter(defaultValue = "true")
    public boolean printIgnored;

    /** Whether to log every dependency that is up to date. */
    @Parameter(defaultValue = "false")
    public boolean printUpToDate;

    /** Whether to fail the build when an outdated dependency is found. */
    @Parameter(defaultValue = "true")
    public boolean failBuildOnOutdated;

    /** Whether to warn about configured patterns that did not match any dependency. */
    @Parameter(defaultValue = "true")
    public boolean warnUnusedPatterns;

    /** Whether to check the dependencies of the project. */
    @Parameter(defaultValue = "true")
    public boolean checkCodeDependencies;

    /** Whether to check the dependencies of the build plugins. */
    @Parameter(defaultValue = "false")
    public boolean checkPluginDependencies;

    /** Whether to include compile scoped dependencies. */
    @Parameter(defaultValue = "true")
    public boolean includeCompileDependencies;

    /** Whether to include runtime scoped dependencies. */
    @Parameter(defaultValue = "true")
    public boolean includeRuntimeDependencies;

    /** Whether to include provided scoped dependencies. */
    @Parameter(defaultValue = "false")
    public boolean includeProvidedDependencies;

    /** Whether to include test scoped dependencies. */
    @Parameter(defaultValue = "false")
    public boolean includeTestDependencies;

    /** Whether to include system scoped dependencies. */
    @Parameter(defaultValue = "false")
    public boolean includeSystemDependencies;

    /** Whether snapshot versions may be reported as the latest version. */
    @Parameter(defaultValue = "false")
    public boolean allowSnapshots;

    /** Whether prerelease versions may be reported as the latest version. */
    @Parameter(defaultValue = "false")
    public boolean allowPrereleases;

    /** Dependencies that should not be checked at all. */
    @Parameter
    public Set<String> exclusions;

    /** Dependencies whose outdated version is tolerated. */
    @Parameter
    public Set<String> ignored;

    /** Optional file with one exclusion pattern per line, {@code #} starts a comment. */
    @Parameter
    public File exclusionsFile;

    /** Optional file with one ignored pattern per line, {@code #} starts a comment. */
    @Parameter
    public File ignoredFile;

    private final ConcurrentHashMap<String, List<String>> versionCache = new ConcurrentHashMap<>();

    /**
     * Runs the check.
     *
     * @throws MojoFailureException when the check is configured incorrectly or outdated dependencies are found and
     *                              the build is configured to fail
     */
    @Override
    public void execute() throws MojoFailureException {
        if (!enabled) return;

        if (isNonAggregatingModule()) {
            getLog().debug("Skipping the version check on non-aggregating module " + project.getArtifactId());
            return;
        }

        final var parsedExclusions = parsePatterns("exclusions", exclusions, exclusionsFile,
                "checkversions.exclusions");
        final var parsedIgnored = parsePatterns("ignored", ignored, ignoredFile, "checkversions.ignored");

        final var codeDependencies = checkCodeDependencies
                ? toCheckedDependencies(loadCodeDependencies())
                : List.<CheckedDependency>of();
        final var pluginDependencies = checkPluginDependencies
                ? toCheckedDependencies(loadPluginDependencies())
                : List.<CheckedDependency>of();

        final VersionLookup lookup = dependency -> versionsOf(dependency.groupId(), dependency.artifactId());
        final var selection = new VersionSelection(allowSnapshots, allowPrereleases);

        final var hasFailed = VersionChecker.checkAll(codeDependencies, pluginDependencies, lookup, parsedExclusions,
                parsedIgnored, selection, warnUnusedPatterns, printOutdated, printIgnored, printUpToDate,
                new MavenLogger(getLog()));

        if (failBuildOnOutdated && hasFailed) {
            throw new MojoFailureException("Outdated dependencies found");
        }
    }

    /**
     * In a multi-module build the check runs only on the last project, and aggregates the dependencies of all
     * reactor modules there. Otherwise every module would report its own partial result.
     *
     * @return true when this project is not the aggregating project
     */
    private boolean isNonAggregatingModule() {
        final var projects = session.getProjects();
        if (projects == null || projects.size() <= 1) return false;
        final var lastProject = projects.get(projects.size() - 1);
        return lastProject == null || !project.getArtifactId().equals(lastProject.getArtifactId());
    }

    private List<String> versionsOf(final String groupId, final String artifactId) {
        return versionCache.computeIfAbsent(groupId + ":" + artifactId,
                key -> loadVersions(groupId, artifactId));
    }

    private List<String> loadVersions(final String groupId, final String artifactId) {
        try {
            final var artifact = new org.eclipse.aether.artifact.DefaultArtifact(groupId, artifactId, "", "jar",
                    "[0,)");
            final var request = new VersionRangeRequest(artifact, remoteRepositories(), null);
            final var result = repositorySystem.resolveVersionRange(session.getRepositorySession(), request);
            return result.getVersions().stream().map(Version::toString).toList();
        } catch (final VersionRangeResolutionException | IllegalArgumentException e) {
            getLog().debug("Could not resolve the available versions of " + groupId + ":" + artifactId + ": "
                    + e.getMessage());
            return List.of();
        }
    }

    private List<RemoteRepository> remoteRepositories() {
        final var repositories = new ArrayList<RemoteRepository>();
        final var projectRepositories = project.getRemoteProjectRepositories();
        if (projectRepositories != null) repositories.addAll(projectRepositories);
        final var pluginRepositories = project.getRemotePluginRepositories();
        if (pluginRepositories != null) repositories.addAll(pluginRepositories);
        return repositories.stream().distinct().toList();
    }

    private Set<Artifact> loadCodeDependencies() {
        final var artifacts = new ArrayList<Artifact>();
        for (final var moduleProject : projectsToCheck()) {
            final var resolvedArtifacts = moduleProject.getArtifacts();
            if (resolvedArtifacts != null) artifacts.addAll(resolvedArtifacts);
            final var dependencyArtifacts = moduleProject.getDependencyArtifacts();
            if (dependencyArtifacts != null) artifacts.addAll(dependencyArtifacts);
        }

        final var seen = new HashSet<String>();
        final var result = new LinkedHashSet<Artifact>();
        for (final var artifact : artifacts) {
            if (!selectArtifacts(artifact)) continue;
            final var key = artifact.getGroupId() + ":" + artifact.getArtifactId() + ":" + artifact.getVersion();
            if (seen.add(key)) result.add(artifact);
        }
        return result;
    }

    private Set<Artifact> loadPluginDependencies() {
        final var artifacts = new ArrayList<Artifact>();
        for (final var moduleProject : projectsToCheck()) {
            final var pluginArtifacts = moduleProject.getPluginArtifacts();
            if (pluginArtifacts != null) artifacts.addAll(pluginArtifacts);
        }

        final var seen = new HashSet<String>();
        final var result = new LinkedHashSet<Artifact>();
        for (final var artifact : artifacts) {
            final var key = artifact.getGroupId() + ":" + artifact.getArtifactId() + ":" + artifact.getVersion();
            if (seen.add(key)) result.add(artifact);
        }
        return result;
    }

    /**
     * Returns the projects whose dependencies should be checked. A multi-module build is aggregated so one run
     * covers every dependency.
     *
     * @return the projects to inspect
     */
    private List<MavenProject> projectsToCheck() {
        if (session.getProjects() != null && session.getProjects().size() > 1) {
            return session.getProjects();
        }
        final var collectedProjects = project.getCollectedProjects();
        if (collectedProjects != null && !collectedProjects.isEmpty()) {
            return collectedProjects;
        }
        return List.of(project);
    }

    /**
     * Returns whether an artifact is included by the configured scopes.
     *
     * @param artifact the artifact
     * @return true when the artifact should be checked
     */
    public boolean selectArtifacts(final Artifact artifact) {
        final var scope = artifact.getScope();
        if ("compile".equalsIgnoreCase(scope)) return includeCompileDependencies;
        if ("runtime".equalsIgnoreCase(scope)) return includeRuntimeDependencies;
        if ("provided".equalsIgnoreCase(scope)) return includeProvidedDependencies;
        if ("test".equalsIgnoreCase(scope)) return includeTestDependencies;
        if ("system".equalsIgnoreCase(scope)) return includeSystemDependencies;
        return false;
    }

    private List<CheckedDependency> toCheckedDependencies(final Set<Artifact> artifacts) {
        final var result = new ArrayList<CheckedDependency>();
        for (final var artifact : artifacts) {
            if (isReactorModule(artifact)) {
                getLog().debug("Skipping reactor module " + artifact.getGroupId() + ":" + artifact.getArtifactId());
                continue;
            }
            result.add(new MavenCheckedDependency(artifact.getGroupId(), artifact.getArtifactId(),
                    artifact.getVersion()));
        }
        result.sort(Comparator.comparing(CheckedDependency::groupId)
                .thenComparing(CheckedDependency::artifactId)
                .thenComparing(CheckedDependency::version));
        return result;
    }

    private boolean isReactorModule(final Artifact artifact) {
        for (final var moduleProject : projectsToCheck()) {
            if (moduleProject.getGroupId().equals(artifact.getGroupId())
                    && moduleProject.getArtifactId().equals(artifact.getArtifactId())) {
                return true;
            }
        }
        return false;
    }

    private static Set<GavPattern> parsePatterns(final String what, final Set<String> patterns, final File file,
                                                 final String property) throws MojoFailureException {
        final var parsedPatterns = new LinkedHashSet<GavPattern>();
        if (patterns != null) {
            for (final var pattern : patterns)
                parsedPatterns.add(parsePattern(what, pattern, "the configuration"));
        }
        if (file != null) parsedPatterns.addAll(readPatternFile(what, file));
        parsedPatterns.addAll(readPatternProperty(what, property));
        return parsedPatterns;
    }

    private static GavPattern parsePattern(final String what, final String pattern, final String source)
            throws MojoFailureException {
        try {
            return new GavPattern(pattern, source);
        } catch (final IllegalArgumentException e) {
            throw new MojoFailureException("Invalid " + what + " pattern '" + pattern + "', " + e.getMessage()
                    + ". Every field supports the wildcards '*' and '?', and the version field supports maven"
                    + " version ranges like '[1.0,2.0)'.", e);
        }
    }

    private static Set<GavPattern> readPatternFile(final String what, final File file) throws MojoFailureException {
        if (!file.isFile())
            throw new MojoFailureException("The " + what + " file '" + file + "' does not exist");

        try {
            final var parsedPatterns = new LinkedHashSet<GavPattern>();
            for (final var line : Files.readAllLines(file.toPath())) {
                final var pattern = line.trim();
                if (pattern.isEmpty() || pattern.startsWith("#")) continue;
                parsedPatterns.add(parsePattern(what, pattern, "'" + file + "'"));
            }
            return parsedPatterns;
        } catch (final IOException e) {
            throw new MojoFailureException("Failed to read the " + what + " file '" + file + "'", e);
        }
    }

    private static Set<GavPattern> readPatternProperty(final String what, final String property)
            throws MojoFailureException {
        final var value = System.getProperty(property);
        if (value == null || value.isBlank()) return emptySet();

        final var parsedPatterns = new LinkedHashSet<GavPattern>();
        for (final var pattern : splitPatterns(value))
            parsedPatterns.add(parsePattern(what, pattern, "'" + property + "'"));
        return parsedPatterns;
    }

    /**
     * Splits a comma separated list of patterns. Commas inside a version range like {@code [1.0,2.0)} do not split.
     *
     * @param value the comma separated list
     * @return the individual patterns
     */
    public static List<String> splitPatterns(final String value) {
        return GavPattern.split(value);
    }

    /**
     * Finds the first configured pattern that matches an artifact.
     *
     * @param artifact the artifact
     * @param patterns the patterns
     * @return the matching pattern, or {@code null} when none matches
     */
    public static GavPattern findMatch(final Artifact artifact, final Set<GavPattern> patterns) {
        return VersionChecker.findMatch(artifact.getGroupId(), artifact.getArtifactId(), artifact.getVersion(),
                patterns);
    }

    private record MavenCheckedDependency(String groupId, String artifactId, String version)
            implements CheckedDependency {
    }

    private record MavenLogger(org.apache.maven.plugin.logging.Log log) implements Logger {
        @Override
        public void info(final String message) {
            log.info(message);
        }

        @Override
        public void warn(final String message) {
            log.warn(message);
        }
    }

}
