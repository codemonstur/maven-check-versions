package checkversions.util;

import bobthebuildtool.pojos.buildfile.Dependency;
import bobthebuildtool.pojos.buildfile.Project;
import bobthebuildtool.pojos.error.DependencyResolutionFailed;
import bobthebuildtool.utils.TreeNode;
import bobthebuildtool.utils.TreeRoot;

import java.util.ArrayList;
import java.util.List;

import static bobthebuildtool.services.Functions.isNullOrEmpty;
import static bobthebuildtool.services.repository.DependencyResolver.resolveDependencies;

/**
 * Helpers for working with the dependency tree of a bob project.
 */
public enum DependencyResolution {
    ;

    /**
     * Resolves the project dependencies and returns them as a flat list.
     *
     * @param project the project
     * @return every direct and transitive dependency
     * @throws DependencyResolutionFailed when the dependencies cannot be resolved
     */
    public static List<Dependency> listProjectDependencies(final Project project) throws DependencyResolutionFailed {
        return flattenTree(resolveDependencies(project));
    }

    private static List<Dependency> flattenTree(final TreeRoot<Project, Dependency> tree) {
        final var list = new ArrayList<Dependency>();
        for (final var child : tree.children)
            flattenTree(list, child);
        return list;
    }

    private static void flattenTree(final List<Dependency> list, final TreeNode<Dependency> node) {
        list.add(node.value);
        if (!isNullOrEmpty(node.children)) {
            for (final var child : node.children)
                flattenTree(list, child);
        }
    }

}
