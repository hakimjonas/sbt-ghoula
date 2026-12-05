# sbt-ghoula

sbt 2 plugin for ghoula builds. It pins the toolchain versions, checks them,
supplies the shared compiler settings, and generates the scalafmt and scalafix
configuration from a bundled base plus a per-repository override.

## Versions

The plugin requires sbt 2.1.2, Scala 3.9.0 and JDK 25.0.5.1 or newer. The consumer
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
the only 2.0.10 consumer, is out of scope for this increment.

## Add the plugin

GitHub Packages hosts the plugin. Add the resolver and the plugin to
`project/plugins.sbt`:

```scala
resolvers += "GitHub Packages" at "https://maven.pkg.github.com/hakimjonas/sbt-ghoula"

addSbtPlugin("net.ghoula" % "sbt-ghoula" % "0.1.4")
```

The artifact is `net.ghoula:sbt-ghoula_sbt2_3:0.1.4`.

## Bundled plugin dependencies

The plugin depends on six sbt plugins. Consumers keep `.enablePlugins(...)` and
their own settings; the plugin supplies the plugin versions.

| plugin | version |
| --- | --- |
| `org.scalameta:sbt-scalafmt` | 2.6.2 |
| `ch.epfl.scala:sbt-scalafix` | 0.14.10 |
| `org.scalameta:sbt-mdoc` | 2.10.0 |
| `com.typesafe:sbt-mima-plugin` | 1.2.1 |
| `com.github.sbt:sbt-jmh` | 0.4.9 |
| `org.scoverage:sbt-scoverage` | 2.4.4 |

## Credentials

GitHub Packages requires a token with `read:packages` to consume the plugin and
`write:packages` to publish it. An unauthenticated GET of the published POM
returns 401, so a public package still needs a token. A private repository also
requires `repo`.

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

## Compiler settings

The plugin adds five options at `ThisBuild / scalacOptions`:

- `-deprecation`
- `-feature`
- `-Werror`
- `-Wunused:all`
- `-no-indent`

A repository keeps its difference in `ghoulaScalacOptionsExtra`, which is
appended at project scope:

```scala
lazy val root = (project in file("."))
  .settings(
    ghoulaScalacOptionsExtra := Seq("-unchecked")
  )
```

The plugin also sets `ThisBuild / semanticdbEnabled := true`,
`ThisBuild / semanticdbVersion := scalafixSemanticdb.revision`, and
`ThisBuild / javacOptions ++= Seq("--release", "25")`.

The append values that reproduce the seven repositories as of this increment:

| repository | append beyond the base |
| --- | --- |
| sarati | `-unchecked -Wrecurse-with-default -language:strictEquality -Yexplicit-nulls -Wsafe-init` |
| eru | `-Wrecurse-with-default` |
| valar | `-unchecked` |
| rumil | `-unchecked -Yexplicit-nulls -language:strictEquality -Wsafe-init -Wvalue-discard -Wconf:id=E198:s -explain -new-syntax -source:future` |
| eru-http | `-encoding UTF-8 -Wvalue-discard -Wrecurse-with-default -Yexplicit-nulls -new-syntax -source:future -release:25` |
| vaire | `-Wrecurse-with-default -language:strictEquality -Yexplicit-nulls` |
| melian | `-unchecked -Yexplicit-nulls -language:strictEquality -Wsafe-init -Wvalue-discard -Wrecurse-with-default` |

`Test / scalacOptions` and `Compile / scalacOptions` assignments remain per
repository; the plugin does not define those scopes. A project-level
`scalacOptions := ...` or `javacOptions := ...` still wins over the build-level
base.

## Generated configuration

`ghoulaConfigs` is a build-level task at `ThisBuild / ghoulaConfigs`. It writes:

- `target/ghoula/.scalafmt.conf`
- `target/ghoula/.scalafix.conf` for main sources
- `target/ghoula/.scalafix-test.conf` for Test sources

`ghoulaScalafixStrict` defaults to false. The main scalafix file is the strict
base, then this relaxation block when the flag is false, then
`project/ghoula.scalafix.conf` when it exists:

```
DisableSyntax.noVars = false
DisableSyntax.noThrows = false
```

The test scalafix file always contains the relaxation block, then the same
override. An override is appended last, so it wins over the base and the
relaxation.

Set the flag to true in a repository that passes the strict rules:

```scala
ThisBuild / ghoulaScalafixStrict := true
```

Each file is written to a temporary file in `target/ghoula` and moved into
place with an atomic move. The per-project scalafmt and scalafix tasks depend
on `ThisBuild / ghoulaConfigs`.

The scalafmt base and both scalafix bases are followed by the repository
override files:

- `project/ghoula.scalafmt.conf`
- `project/ghoula.scalafix.conf` (used by both scalafix files)

HOCON keeps the last value for a scalar and merges objects, so a repository can
replace `maxColumn` or one `DisableSyntax` flag without copying the base.

`scalafmtAll`, `scalafmtCheckAll`, `scalafmtSbt`, `scalafmtSbtCheck` and
`scalafixAll` run `ghoulaConfigs` first. `clean; scalafmtCheckAll` in one
invocation regenerates the files.

A root `.scalafmt.conf` or `.scalafix.conf` fails the build. Put overrides in
the `project/ghoula.*` files instead. The build names the conflicting file and
the generated replacement.

## Bundled configuration

The bundled `ghoula/.scalafix.conf` is the strict base: the eight rules shared
by the seven repositories, every `DisableSyntax` flag set to true, and
`OrganizeImports.groups = ["*", "re:(javax?|scala)\\.", "net.ghoula"]`.

The bundled `ghoula/.scalafmt.conf` is a byte-for-byte copy of the sarati
configuration as of 2026-12-03. Its content is decided in a later increment.
