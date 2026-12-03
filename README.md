# sbt-ghoula

sbt 2 plugin for ghoula builds. It pins the toolchain versions, checks them, and
generates the scalafmt and scalafix configuration from a bundled base plus a
per-repository override.

## Versions

The plugin requires sbt 2.1.2, Scala 3.9.0 and JDK 25.0.5 or newer. The consumer
keeps `scalaVersion` in `build.sbt` and `sbt.version` in
`project/build.properties`. `ghoulaCheckVersions` compares both values and
`java.lang.Runtime.version()` against the plugin constants and fails the build
with every mismatch:

```
ghoula version check failed:
  - sbt: expected 2.1.2, actual 2.0.10
  - Scala: expected 3.9.0, actual 3.8.3
```

The plugin is built with sbt 2.1.2 and Scala 3.9.0. sbt 2.0.x ships Scala 3.8.x
and cannot read the plugin's TASTy; the build fails before any task runs. Vaire,
the only 2.0.10 consumer, is out of scope for 0.1.0.

## Add the plugin

GitHub Packages hosts the plugin. Add the resolver and the plugin to
`project/plugins.sbt`:

```scala
resolvers += "GitHub Packages" at "https://maven.pkg.github.com/hakimjonas/sbt-ghoula"

addSbtPlugin("net.ghoula" % "sbt-ghoula" % "0.1.0")
```

The artifact is `net.ghoula:sbt-ghoula_sbt2_3:0.1.0`.

## Credentials

GitHub Packages requires a token with `read:packages` to consume the plugin and
`write:packages` to publish it. A private repository also requires `repo`.

For consumption, add credentials to `project/plugins.sbt`:

```scala
credentials += Credentials(
  "GitHub Package Registry",
  "maven.pkg.github.com",
  sys.env.getOrElse("GITHUB_USER", "hakimjonas"),
  sys.env("GITHUB_TOKEN")
)
```

Do not commit the token.

## Generated configuration

`ghoulaConfigs` writes:

- `target/ghoula/.scalafmt.conf`
- `target/ghoula/.scalafix.conf`

Each file is the bundled base followed by the contents of an optional override:

- `project/ghoula.scalafmt.conf`
- `project/ghoula.scalafix.conf`

The override is appended after the base. HOCON keeps the last value for a
scalar and merges objects, so a repository can replace `maxColumn` or one
`DisableSyntax` flag without copying the base.

`scalafmtAll`, `scalafmtCheckAll`, `scalafmtSbt`, `scalafmtSbtCheck` and
`scalafixAll` run `ghoulaConfigs` first. `clean; scalafmtCheckAll` in one
invocation regenerates the files.

A root `.scalafmt.conf` or `.scalafix.conf` fails the build. Put overrides in
the `project/ghoula.*` files instead. The build names the conflicting file and
the generated replacement.

## Provisional bundled configuration

The bundled `ghoula/.scalafmt.conf` and `ghoula/.scalafix.conf` are byte-for-byte
copies of the sarati configuration as of 2026-12-03. Their content is decided in
a later increment. This release uses them to exercise the generation and wiring.
