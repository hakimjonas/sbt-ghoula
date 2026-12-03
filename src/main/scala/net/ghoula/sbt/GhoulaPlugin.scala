package net.ghoula.sbt

import java.io.File
import java.nio.file.Files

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
    val ghoulaCheckVersions =
      taskKey[Unit]("Fail when sbt, Scala or the JDK does not match the ghoula constants.")
    val ghoulaConfigs =
      taskKey[Unit]("Write target/ghoula/.scalafmt.conf and target/ghoula/.scalafix.conf.")
  }

  import autoImport._

  override def trigger = allRequirements
  override def requires = ScalafmtPlugin && ScalafixPlugin

  override def buildSettings: Seq[Setting[?]] = Seq(
    ghoulaScalaVersion := "3.9.0",
    ghoulaSbtVersion := "2.1.2",
    ghoulaJdkFloor := "25.0.5"
  )

  override def projectSettings: Seq[Setting[?]] = Seq(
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
    ghoulaConfigs := Def.uncached {
      val base = (ThisBuild / baseDirectory).value
      val out = base / "target" / "ghoula"
      IO.createDirectory(out)
      writeGeneratedConfig(
        "ghoula/.scalafmt.conf",
        base / "project" / "ghoula.scalafmt.conf",
        out / ".scalafmt.conf"
      )
      writeGeneratedConfig(
        "ghoula/.scalafix.conf",
        base / "project" / "ghoula.scalafix.conf",
        out / ".scalafix.conf"
      )
    },
    scalafmtConfig := {
      ghoulaConfigs.value
      (ThisBuild / baseDirectory).value / "target" / "ghoula" / ".scalafmt.conf"
    },
    scalafixConfig :=
      Some((ThisBuild / baseDirectory).value / "target" / "ghoula" / ".scalafix.conf"),
    scalafmtAll := scalafmtAll.dependsOn(ghoulaConfigs).value,
    scalafmtCheckAll := scalafmtCheckAll.dependsOn(ghoulaConfigs).value,
    Compile / scalafmtSbt := (Compile / scalafmtSbt).dependsOn(ghoulaConfigs).value,
    Compile / scalafmtSbtCheck :=
      (Compile / scalafmtSbtCheck).dependsOn(ghoulaConfigs).value,
    Test / scalafmtSbt := (Test / scalafmtSbt).dependsOn(ghoulaConfigs).value,
    Test / scalafmtSbtCheck :=
      (Test / scalafmtSbtCheck).dependsOn(ghoulaConfigs).value,
    scalafixAll := scalafixAll.dependsOn(ghoulaConfigs).evaluated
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

  private def writeGeneratedConfig(
      resource: String,
      overrideFile: File,
      output: File
  ): Unit = {
    val base = readResource(resource)
    val overrideBytes =
      if (overrideFile.isFile) Files.readAllBytes(overrideFile.toPath) else Array.emptyByteArray
    val separator =
      if (base.nonEmpty && overrideBytes.nonEmpty && base.last != '\n'.toByte)
        Array('\n'.toByte)
      else Array.emptyByteArray
    Files.write(output.toPath, base ++ separator ++ overrideBytes)
    ()
  }

  private def readResource(resource: String): Array[Byte] = {
    val stream = getClass.getClassLoader.getResourceAsStream(resource)
    if (stream == null)
      sys.error(s"ghoula: bundled resource /$resource is missing")
    try stream.readAllBytes()
    finally stream.close()
  }
}
