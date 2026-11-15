package checkversions;

import checkversions.model.GavPattern;
import checkversions.model.Ignored;
import checkversions.model.Outdated;
import checkversions.model.UpToDate;
import checkversions.model.VersionSelection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Checks a collection of dependencies against the versions that are available in the repositories.
 */
public enum VersionChecker {
    ;

    private static final Comparator<Outdated> OUTDATED_ORDER = Comparator.comparing(Outdated::groupId)
            .thenComparing(Outdated::artifactId)
            .thenComparing(Outdated::version);

    private static final Comparator<Ignored> IGNORED_ORDER = Comparator.comparing(Ignored::groupId)
            .thenComparing(Ignored::artifactId)
            .thenComparing(Ignored::version);

    private static final Comparator<UpToDate> UP_TO_DATE_ORDER = Comparator.comparing(UpToDate::groupId)
            .thenComparing(UpToDate::artifactId)
            .thenComparing(UpToDate::version);

    /**
     * Checks code and plugin dependencies and reports the result. A dependency is outdated when a newer version is
     * available than the one that is currently used.
     *
     * @param codeDependencies the dependencies of the code
     * @param pluginDependencies the dependencies of the plugins
     * @param lookup provides the available versions of a dependency
     * @param exclusions dependencies that should not be checked at all
     * @param ignored dependencies whose outdated version is tolerated
     * @param selection which published versions may be selected as the latest version
     * @param warnUnusedPatterns whether to warn about patterns that did not match anything
     * @param printOutdated whether to log every outdated dependency
     * @param printIgnored whether to log every ignored outdated dependency
     * @param printUpToDate whether to log every dependency that is up to date
     * @param log the logger to write to
     * @return true when at least one dependency is outdated
     */
    public static boolean checkAll(final Collection<? extends CheckedDependency> codeDependencies,
                                   final Collection<? extends CheckedDependency> pluginDependencies,
                                   final VersionLookup lookup, final Set<GavPattern> exclusions,
                                   final Set<GavPattern> ignored, final VersionSelection selection,
                                   final boolean warnUnusedPatterns, final boolean printOutdated,
                                   final boolean printIgnored, final boolean printUpToDate, final Logger log) {
        final var matchedExclusions = new HashSet<GavPattern>();
        final var matchedIgnored = new HashSet<GavPattern>();
        final var checkedCode = filter(codeDependencies, exclusions, matchedExclusions);
        final var checkedPlugin = filter(pluginDependencies, exclusions, matchedExclusions);

        final var hasFailed = check(checkedCode, lookup, ignored, selection, printOutdated, printIgnored,
                printUpToDate, matchedIgnored, log)
                | check(checkedPlugin, lookup, ignored, selection, printOutdated, printIgnored, printUpToDate,
                matchedIgnored, log);

        final var examined = codeDependencies.size() + pluginDependencies.size();
        if (examined != 0 && warnUnusedPatterns) {
            warnUnusedPatterns(log, "exclusions", exclusions, matchedExclusions, "dependency");
            warnUnusedPatterns(log, "ignored", ignored, matchedIgnored, "outdated dependency");
        }
        return hasFailed;
    }

    private static boolean check(final Collection<? extends CheckedDependency> dependencies, final VersionLookup lookup,
                                 final Set<GavPattern> ignoredPatterns, final VersionSelection selection,
                                 final boolean printOutdated, final boolean printIgnored, final boolean printUpToDate,
                                 final Set<GavPattern> matchedIgnored, final Logger log) {
        final var outdated = new ArrayList<Outdated>();
        final var ignoredOutdated = new ArrayList<Ignored>();
        final var upToDate = new ArrayList<UpToDate>();
        var unknown = 0;

        for (final var dependency : dependencies) {
            final var availableVersions = lookup.availableVersions(dependency);
            final var latest = VersionComparator.latest(availableVersions, selection);

            if (latest.isEmpty()) {
                unknown++;
                log.warn("Could not determine the latest version of " + gav(dependency) + "; skipping");
                continue;
            }

            if (VersionComparator.isNewer(latest.get(), dependency.version())) {
                final var pattern = findMatch(dependency, ignoredPatterns);
                if (pattern != null) {
                    matchedIgnored.add(pattern);
                    ignoredOutdated.add(new Ignored(dependency.groupId(), dependency.artifactId(),
                            dependency.version(), latest.get(), pattern));
                } else {
                    outdated.add(new Outdated(dependency.groupId(), dependency.artifactId(),
                            dependency.version(), latest.get()));
                }
            } else {
                upToDate.add(new UpToDate(dependency.groupId(), dependency.artifactId(), dependency.version(),
                        latest.get()));
            }
        }

        outdated.sort(OUTDATED_ORDER);
        ignoredOutdated.sort(IGNORED_ORDER);
        upToDate.sort(UP_TO_DATE_ORDER);

        if (!dependencies.isEmpty()) {
            log.info("Checked " + dependencies.size() + " dependency(ies), found " + outdated.size()
                    + " outdated dependency(ies) and " + ignoredOutdated.size() + " ignored outdated dependency(ies).");
            if (unknown != 0)
                log.info("Could not determine the latest version for " + unknown + " dependency(ies).");
        }

        if (printOutdated) {
            for (final var dependency : outdated)
                log.warn(dependency.toMessage());
        }
        if (printIgnored) {
            for (final var dependency : ignoredOutdated)
                log.warn(dependency.toMessage());
        }
        if (printUpToDate) {
            for (final var dependency : upToDate)
                log.info(dependency.toMessage());
        }

        return !outdated.isEmpty();
    }

    /**
     * Removes excluded dependencies from a collection and records which exclusions matched.
     *
     * @param artifacts the dependencies to filter
     * @param exclusions the exclusion patterns
     * @param matched receives the patterns that matched at least one dependency
     * @return the dependencies that are not excluded
     */
    public static Set<CheckedDependency> filter(final Collection<? extends CheckedDependency> artifacts,
                                                final Set<GavPattern> exclusions,
                                                final Set<GavPattern> matched) {
        if (exclusions == null || exclusions.isEmpty()) return new HashSet<>(artifacts);

        final var filtered = new HashSet<CheckedDependency>();
        for (final var artifact : artifacts) {
            final var pattern = findMatch(artifact, exclusions);
            if (pattern == null) filtered.add(artifact);
            else matched.add(pattern);
        }
        return filtered;
    }

    /**
     * Finds the first pattern that matches the dependency.
     *
     * @param artifact the dependency
     * @param patterns the patterns to test
     * @return the matching pattern, or {@code null} when none matches
     */
    public static GavPattern findMatch(final CheckedDependency artifact, final Set<GavPattern> patterns) {
        if (patterns == null) return null;
        for (final var pattern : patterns) {
            if (pattern.matches(artifact)) return pattern;
        }
        return null;
    }

    /**
     * Finds the first pattern that matches the given coordinates.
     *
     * @param groupId the group id
     * @param artifactId the artifact id
     * @param version the version
     * @param patterns the patterns to test
     * @return the matching pattern, or {@code null} when none matches
     */
    public static GavPattern findMatch(final String groupId, final String artifactId, final String version,
                                       final Set<GavPattern> patterns) {
        if (patterns == null) return null;
        for (final var pattern : patterns) {
            if (pattern.matches(groupId, artifactId, version)) return pattern;
        }
        return null;
    }

    private static void warnUnusedPatterns(final Logger log, final String what, final Set<GavPattern> patterns,
                                          final Set<GavPattern> matched, final String target) {
        if (patterns == null) return;
        for (final var pattern : patterns) {
            if (!matched.contains(pattern))
                log.warn("The " + what + " pattern '" + pattern + "' from " + pattern.source()
                        + " did not match any " + target);
        }
    }

    private static String gav(final CheckedDependency dependency) {
        return dependency.groupId() + ":" + dependency.artifactId() + ":" + dependency.version();
    }

}
