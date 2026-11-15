package checkversions;

import bobthebuildtool.pojos.buildfile.Dependency;
import bobthebuildtool.pojos.buildfile.Project;
import bobthebuildtool.pojos.error.DependencyResolutionFailed;
import bobthebuildtool.services.Log;
import checkversions.model.GavPattern;
import checkversions.model.VersionSelection;
import checkversions.util.DependencyResolution;
import jcli.annotations.CliOption;
import jcli.errors.InvalidCommandLine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static bobthebuildtool.services.Functions.isNullOrEmpty;

/**
 * Bob the build tool plugin that checks whether project dependencies are outdated.
 */
public enum BobPlugin {
    ;

    /**
     * Registers the {@code check-versions} command. This replaces the built-in command with the same name.
     *
     * @param project the project that is being built
     */
    public static void installPlugin(final Project project) {
        project.addCommand("check-versions", "Checks whether project dependencies are outdated", BobPlugin::checkVersions);
    }

    /**
     * The command line options of the {@code check-versions} command.
     */
    public static class CliCheckVersions {
        /** Comma separated exclusion patterns. */
        @CliOption(longName = "exclusions", defaultValue = "", description = "Comma separated exclusion patterns")
        public String exclusions;
        /** Comma separated ignored patterns. */
        @CliOption(longName = "ignored", defaultValue = "", description = "Comma separated ignored patterns")
        public String ignored;
        /** Fails the build when an outdated dependency is found. */
        @CliOption(longName = "fail-on-outdated", description = "Fails the build if outdated dependencies were found")
        public boolean failOnOutdated;
        /** Allows snapshots to be reported as the latest version. */
        @CliOption(longName = "allow-snapshots", description = "Allows snapshot versions to be the latest version")
        public boolean allowSnapshots;
        /** Allows prereleases to be reported as the latest version. */
        @CliOption(longName = "allow-prereleases", description = "Allows prerelease versions to be the latest version")
        public boolean allowPrereleases;
    }

    /**
     * Runs the outdated dependency check.
     *
     * @param project the project
     * @param environment the environment variables
     * @param args the command line arguments
     * @return the exit code
     * @throws InvalidCommandLine when the command line is invalid
     * @throws DependencyResolutionFailed when the dependencies cannot be resolved
     */
    public static int checkVersions(final Project project, final Map<String, String> environment, final String[] args)
            throws InvalidCommandLine, DependencyResolutionFailed {
        final var cli = jcli.CliParserBuilder.newCliParser(CliCheckVersions::new).name("check-versions").parse(args);

        final var exclusions = parsePatterns(cli.exclusions);
        final var ignored = parsePatterns(cli.ignored);

        final var dependencies = new ArrayList<CheckedDependency>();
        final var byGav = new HashMap<String, Dependency>();
        final var seen = new HashSet<String>();
        for (final var dependency : DependencyResolution.listProjectDependencies(project)) {
            if (isNullOrEmpty(dependency.repository)) continue;
            final var parts = dependency.repository.split(":");
            if (parts.length < 3) continue;

            final var groupId = parts[0];
            final var artifactId = parts[1];
            final var version = parts[parts.length - 1];
            final var checked = new BobCheckedDependency(groupId, artifactId, version);
            if (!seen.add(checked.gav())) continue;
            dependencies.add(checked);
            byGav.putIfAbsent(checked.gav(), dependency);
        }

        final VersionLookup lookup = dependency -> availableVersions(project, byGav.get(gav(dependency)));
        final var selection = new VersionSelection(cli.allowSnapshots, cli.allowPrereleases);

        final var hasFailed = VersionChecker.checkAll(dependencies, List.of(), lookup, exclusions, ignored, selection,
                true, true, true, false, new BobLogger());

        if (hasFailed && cli.failOnOutdated) {
            throw new IllegalStateException("Outdated dependencies found");
        }
        return 0;
    }

    private static List<String> availableVersions(final Project project, final Dependency dependency) {
        if (dependency == null) return List.of();

        try {
            final var type = dependency.toType();
            final var downloader = project.downloaders.get("repository".equals(type) ? "maven" : type);
            if (downloader == null || !downloader.supportsVersions()) return List.of();

            final var versions = downloader.listVersions(dependency);
            return versions == null || versions.versions == null ? List.of() : versions.versions;
        } catch (final Exception e) {
            Log.logWarning("Could not determine the available versions of " + dependency.repository + ": "
                    + e.getMessage());
            return List.of();
        }
    }

    private static Set<GavPattern> parsePatterns(final String value) {
        final var patterns = new HashSet<GavPattern>();
        for (final var pattern : GavPattern.split(value))
            patterns.add(new GavPattern(pattern, "the command line"));
        return patterns;
    }

    private static String gav(final CheckedDependency dependency) {
        return dependency.groupId() + ":" + dependency.artifactId() + ":" + dependency.version();
    }

    private record BobCheckedDependency(String groupId, String artifactId, String version)
            implements CheckedDependency {
        private String gav() {
            return groupId + ":" + artifactId + ":" + version;
        }
    }

    private static final class BobLogger implements Logger {
        @Override
        public void info(final String message) {
            Log.logInfo(message);
        }

        @Override
        public void warn(final String message) {
            Log.logWarning(message);
        }
    }

}
