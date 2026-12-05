package net.ghoula.sbt

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions

import sbt._
import sbt.Keys._
import sbt.internal.util.MessageOnlyException

import org.scalafmt.sbt.ScalafmtPlugin
import org.scalafmt.sbt.ScalafmtPlugin.autoImport._
import scalafix.sbt.ScalafixPlugin
import scalafix.sbt.ScalafixPlugin.autoImport._

object GhoulaPlugin extends AutoPlugin {

  object autoImport {
    val ghoulaScalaVersion =
      settingKey[String]("Scala version required by ghoula builds.")
    val ghoulaSbtVersion =
      settingKey[String]("sbt version required by ghoula builds.")
    val ghoulaJdkFloor =
      settingKey[String]("Lowest JDK version allowed in ghoula builds.")
    val ghoulaScalacOptionsExtra =
      settingKey[Seq[String]]("Compiler options appended after the shared ghoula base.")
    val ghoulaScalafixStrict =
      settingKey[Boolean]("Use the strict scalafix options for main sources.")
    val ghoulaCheckVersions =
      taskKey[Unit]("Fail when sbt, Scala or the JDK does not match the ghoula constants.")
    val ghoulaConfigs =
      taskKey[Unit]("Write the target/ghoula scalafmt and scalafix configuration files.")
  }

  import autoImport._

  override def trigger = allRequirements
  override def requires = ScalafmtPlugin && ScalafixPlugin

  override def buildSettings: Seq[Setting[?]] = Seq(
    ghoulaScalaVersion := "3.9.0",
    ghoulaSbtVersion := "2.1.2",
    ghoulaJdkFloor := "25.0.5.1",
    ghoulaScalacOptionsExtra := Seq.empty,
    ghoulaScalafixStrict := false,
    ThisBuild / scalacOptions ++= Seq(
      "-deprecation",
      "-feature",
      "-Werror",
      "-Wunused:all",
      "-no-indent"
    ),
    ThisBuild / semanticdbEnabled := true,
    ThisBuild / semanticdbVersion := scalafixSemanticdb.revision,
    ThisBuild / javacOptions ++= Seq("--release", "25"),
    ThisBuild / ghoulaConfigs := Def.uncached {
      val base = (ThisBuild / baseDirectory).value
      val out = base / "target" / "ghoula"
      val scalafixOverride = base / "project" / "ghoula.scalafix.conf"
      val strict = ghoulaScalafixStrict.value
      IO.createDirectory(out)
      writeGeneratedConfig(
        "ghoula/.scalafmt.conf",
        "",
        base / "project" / "ghoula.scalafmt.conf",
        out / ".scalafmt.conf"
      )
      writeGeneratedConfig(
        "ghoula/.scalafix.conf",
        if (strict) "" else relaxation,
        scalafixOverride,
        out / ".scalafix.conf"
      )
      writeGeneratedConfig(
        "ghoula/.scalafix.conf",
        relaxation,
        scalafixOverride,
        out / ".scalafix-test.conf"
      )
    }
  )

  override def projectSettings: Seq[Setting[?]] = Seq(
    scalacOptions ++= ghoulaScalacOptionsExtra.value,
    ghoulaCheckVersions := {
      val expectedSbt = ghoulaSbtVersion.value
      val expectedScala = ghoulaScalaVersion.value
      val expectedJdk = ghoulaJdkFloor.value
      val actualSbt = sbtVersion.value
      val actualScala = scalaVersion.value
      val actualJdk = java.lang.Runtime.version().toString

      val sbtMismatch =
        Option.when(actualSbt != expectedSbt)(s"sbt: expected $expectedSbt, actual $actualSbt")
      val scalaMismatch =
        Option.when(actualScala != expectedScala)(
          s"Scala: expected $expectedScala, actual $actualScala"
        )
      val jdkMismatch =
        Option.when(jdkBelowFloor(actualJdk, expectedJdk))(
          s"JDK: expected at least $expectedJdk, actual $actualJdk"
        )

      val mismatches = Seq(sbtMismatch, scalaMismatch, jdkMismatch).flatten
      if (mismatches.nonEmpty)
        throw new MessageOnlyException(
          ("ghoula version check failed:" +: mismatches.map("  - " + _)).mkString("\n")
        )
    },
    scalafmtConfig := {
      (ThisBuild / ghoulaConfigs).value
      (ThisBuild / baseDirectory).value / "target" / "ghoula" / ".scalafmt.conf"
    },
    scalafixConfig :=
      Some((ThisBuild / baseDirectory).value / "target" / "ghoula" / ".scalafix.conf"),
    Test / scalafixConfig :=
      Some((ThisBuild / baseDirectory).value / "target" / "ghoula" / ".scalafix-test.conf"),
    scalafmtAll := scalafmtAll.dependsOn(ThisBuild / ghoulaConfigs).value,
    scalafmtCheckAll := scalafmtCheckAll.dependsOn(ThisBuild / ghoulaConfigs).value,
    Compile / scalafmtSbt := (Compile / scalafmtSbt).dependsOn(ThisBuild / ghoulaConfigs).value,
    Compile / scalafmtSbtCheck :=
      (Compile / scalafmtSbtCheck).dependsOn(ThisBuild / ghoulaConfigs).value,
    Test / scalafmtSbt := (Test / scalafmtSbt).dependsOn(ThisBuild / ghoulaConfigs).value,
    Test / scalafmtSbtCheck :=
      (Test / scalafmtSbtCheck).dependsOn(ThisBuild / ghoulaConfigs).value,
    scalafixAll := scalafixAll.dependsOn(ThisBuild / ghoulaConfigs).evaluated
  )

  override def globalSettings: Seq[Setting[?]] = Seq(
    Global / onLoad := (Global / onLoad).value.compose { state =>
      val base = state.configuration.baseDirectory
      val conflicts = Seq(".scalafmt.conf", ".scalafix.conf")
        .map(base / _)
        .filter(_.isFile)
      if (conflicts.nonEmpty) {
        val details = conflicts.map { file =>
          val name = file.getName
          val generated = new File(base, "target/ghoula/" + name)
          s"${file.getAbsolutePath} conflicts with the generated ${generated.getAbsolutePath}; " +
            s"remove $name and put overrides in project/ghoula$name."
        }
        throw new MessageOnlyException(
          ("ghoula configuration guard failed:" +: details.map("  - " + _)).mkString("\n")
        )
      }
      state
    }
  )

  private def jdkBelowFloor(actual: String, floor: String): Boolean =
    java.lang.Runtime.Version.parse(actual).compareTo(java.lang.Runtime.Version.parse(floor)) < 0

  private val relaxation =
    "DisableSyntax.noVars = false\nDisableSyntax.noThrows = false"

  private def writeGeneratedConfig(
      resource: String,
      middle: String,
      overrideFile: File,
      output: File
  ): Unit = {
    val base = readResource(resource)
    val middleBytes = middle.getBytes(StandardCharsets.UTF_8)
    val overrideBytes =
      if (overrideFile.isFile) Files.readAllBytes(overrideFile.toPath) else Array.emptyByteArray
    val content = joinSegments(Seq(base, middleBytes, overrideBytes))
    val directory = output.toPath.getParent
    val temp = Files.createTempFile(directory, output.getName + ".", ".tmp")
    try {
      Files.write(temp, content)
      try
        Files.move(
          temp,
          output.toPath,
          StandardCopyOption.ATOMIC_MOVE,
          StandardCopyOption.REPLACE_EXISTING
        )
      catch {
        case _: AtomicMoveNotSupportedException =>
          Files.move(temp, output.toPath, StandardCopyOption.REPLACE_EXISTING)
      }
      try
        Files.setPosixFilePermissions(
          output.toPath,
          PosixFilePermissions.fromString("rw-r--r--")
        )
      catch {
        case _: UnsupportedOperationException => ()
      }
      ()
    } finally {
      Files.deleteIfExists(temp)
      ()
    }
  }

  private def joinSegments(segments: Seq[Array[Byte]]): Array[Byte] =
    segments
      .filter(_.nonEmpty)
      .reduceOption { (left, right) =>
        if (left.last == '\n'.toByte) left ++ right
        else left ++ Array('\n'.toByte) ++ right
      }
      .getOrElse(Array.emptyByteArray)

  private def readResource(resource: String): Array[Byte] = {
    val stream = getClass.getClassLoader.getResourceAsStream(resource)
    if (stream == null)
      sys.error(s"ghoula: bundled resource /$resource is missing")
    try stream.readAllBytes()
    finally stream.close()
  }
}
