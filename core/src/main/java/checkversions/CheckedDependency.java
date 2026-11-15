package checkversions;

/**
 * A dependency that can be checked for being outdated.
 */
public interface CheckedDependency {

    /**
     * Returns the group id of the dependency.
     *
     * @return the group id
     */
    String groupId();

    /**
     * Returns the artifact id of the dependency.
     *
     * @return the artifact id
     */
    String artifactId();

    /**
     * Returns the version that is currently used.
     *
     * @return the current version
     */
    String version();

}
