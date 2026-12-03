ThisBuild / organization := "net.ghoula"
ThisBuild / version := "0.1.0"
ThisBuild / publishMavenStyle := true
ThisBuild / publishTo :=
  Some("GitHub Packages" at "https://maven.pkg.github.com/hakimjonas/sbt-ghoula")
ThisBuild / credentials ++= ghoulaCredentials

lazy val ghoulaCredentials: Seq[Credentials] =
  sys.env.get("GITHUB_TOKEN") match {
    case Some(token) =>
      Seq(
        Credentials(
          "GitHub Package Registry",
          "maven.pkg.github.com",
          "hakimjonas",
          token
        )
      )
    case None =>
      val file = Path.userHome / ".sbt" / "credentials"
      if (file.isFile) Seq(Credentials(file)) else Seq.empty
  }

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
