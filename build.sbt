ThisBuild / organization := "net.ghoula"
ThisBuild / version := "0.1.0"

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
      )
    )
  )
