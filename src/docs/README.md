# maven-check-versions

A Maven plugin and a bob plugin that check whether the dependencies of a project are outdated.

The project is split into three modules:

- `core` (`check-versions-core`) contains the version comparison, the pattern matching and the reporting logic.
  It has no dependency on Maven's plugin API and can be reused by other front ends.
- `maven-plugin` (`maven-check-versions`) is the Maven plugin. The `check` goal binds to the `validate` phase and
  resolves the available versions through Maven's repository system.
- `bobplugin` (`check-versions-bobplugin`) is the bob the build tool plugin. It registers the `check-versions`
  command and resolves the available versions through bob's repository downloaders.

## Documentation

- [README](../README.md) for usage and the configuration settings.
- [US-1](userstories/US-1.md) for the user story of the initial release.
- [Release notes](releases/release-1.0.0.txt) for the changes in the first release.

## Building

```sh
make build
make test
make validate
```

Set `SKIP_BOBPLUGIN=1` to leave the bobplugin out of the build, for example on a machine that does not have the
bobthebuildtool artifacts available.
