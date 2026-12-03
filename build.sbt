ThisBuild / organization := "net.ghoula"
ThisBuild / version := "0.1.0"

lazy val root = (project in file("."))
  .settings(
    name := "sbt-ghoula",
    sbtPlugin := true
  )
