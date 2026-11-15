package checkversions;

import java.util.List;

/**
 * Provides the versions that are available for a dependency.
 */
@FunctionalInterface
public interface VersionLookup {

    /**
     * Returns every published version of the dependency. An empty list means that the available versions could
     * not be determined, in which case the dependency is skipped with a warning.
     *
     * @param dependency the dependency to look up
     * @return the available versions, never {@code null}
     */
    List<String> availableVersions(CheckedDependency dependency);

}
