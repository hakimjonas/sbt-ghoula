addSbtPlugin("org.scalameta" % "sbt-scalafmt" % "2.6.2")
addSbtPlugin("ch.epfl.scala" % "sbt-scalafix" % "0.14.10")

// Signing for Maven Central (`publishSigned`) and the Central Portal staging upload (`sonaRelease`).
addSbtPlugin("com.github.sbt" % "sbt-pgp" % "2.4.0")
