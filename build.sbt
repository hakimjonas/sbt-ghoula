ThisBuild / organization := "org.ardaproject"
ThisBuild / organizationName := "Arda Project"
ThisBuild / version := "0.1.5"
ThisBuild / versionScheme := Some("early-semver")

// ===== Publishing Settings =====
//
// Maven Central (Central Portal) is the single publication target. Releases are staged locally
// and uploaded with `sonaRelease` (sbt 2.x built-in Central Portal support); artifacts are signed
// by sbt-pgp (`publishSigned`). Credentials are read automatically from SONATYPE_USERNAME /
// SONATYPE_PASSWORD.
ThisBuild / publishTo := {
  val centralSnapshots = "https://central.sonatype.com/repository/maven-snapshots/"
  if (isSnapshot.value) Some("central-snapshots" at centralSnapshots)
  else localStaging.value
}
ThisBuild / publishMavenStyle := true
ThisBuild / pomIncludeRepository := { _ => false }

ThisBuild / licenses := Seq("LGPL-3.0-or-later" -> uri("https://www.gnu.org/licenses/lgpl-3.0.txt"))
ThisBuild / homepage := Some(uri("https://ardaproject.org"))
ThisBuild / description := "sbt 2 plugin for ghoula builds: pins toolchain versions, supplies shared compiler settings, and generates scalafmt and scalafix configuration."
ThisBuild / developers := List(
  Developer("hakimjonas", "Hakim Jonas Ghoula", "hakim@ghoula.net", uri("https://github.com/hakimjonas"))
)
ThisBuild / scmInfo := Some(
  ScmInfo(uri("https://github.com/hakimjonas/sbt-ghoula"), "scm:git@github.com:hakimjonas/sbt-ghoula.git")
)

lazy val root = (project in file("."))
  .settings(
    name := "sbt-ghoula",
    sbtPlugin := true,
    libraryDependencies ++= Seq(
      Defaults.sbtPluginExtra(
        "org.scalameta" % "sbt-scalafmt" % "2.6.2",
        (sbtBinaryVersion).value,
        (scalaBinaryVersion).value
      ),
      Defaults.sbtPluginExtra(
        "ch.epfl.scala" % "sbt-scalafix" % "0.14.10",
        (sbtBinaryVersion).value,
        (scalaBinaryVersion).value
      ),
      Defaults.sbtPluginExtra(
        "org.scalameta" % "sbt-mdoc" % "2.10.0",
        (sbtBinaryVersion).value,
        (scalaBinaryVersion).value
      ),
      Defaults.sbtPluginExtra(
        "com.typesafe" % "sbt-mima-plugin" % "1.2.1",
        (sbtBinaryVersion).value,
        (scalaBinaryVersion).value
      ),
      Defaults.sbtPluginExtra(
        "com.github.sbt" % "sbt-jmh" % "0.4.9",
        (sbtBinaryVersion).value,
        (scalaBinaryVersion).value
      ),
      Defaults.sbtPluginExtra(
        "org.scoverage" % "sbt-scoverage" % "2.4.4",
        (sbtBinaryVersion).value,
        (scalaBinaryVersion).value
      )
    )
  )
