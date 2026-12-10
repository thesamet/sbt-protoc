name := "sbt-protoc"

description := "SBT plugin for generating code from Protocol Buffer using protoc"

scalacOptions := Seq("-deprecation", "-unchecked")

scalacOptions ++= {
  scalaBinaryVersion.value match {
    case "2.12" =>
      Seq(
        "-Xsource:3",
        "-release:8",
        "-Xlint",
        "-Yno-adapted-args"
      )
    case _ =>
      Nil
  }
}

// Minimum supported sbt 2; raising this is a compatibility decision (see AGENTS.md).
def sbt2 = "2.1.0"

def sbt1ScriptedRunner = "1.13.1"

scalaVersion := "2.12.21"

crossScalaVersions := Seq("2.12.21", "3.9.0")

addSbtPlugin("com.github.sbt" % "sbt2-compat" % "0.2.0")

libraryDependencies ++= {
  val sbtV = (pluginCrossBuild / sbtBinaryVersion).value
  sbtV match {
    case "2" =>
      Seq(
        // https://github.com/scala/scala3/issues/18487
        "net.hamnaberg" %% "dataclass-annotation" % "0.3.0" % Provided
      )
    case _ =>
      val scalaV = (update / scalaBinaryVersion).value
      Seq(
        Defaults.sbtPluginExtra(
          "org.portable-scala" % "sbt-platform-deps" % "1.0.1",
          sbtV,
          scalaV
        )
      )
  }
}

libraryDependencies ++= Seq(
  "com.thesamet.scalapb" %% "protoc-bridge" % "0.10.0"
)

enablePlugins(SbtPlugin)

scriptedBufferLog := false

scriptedLaunchOpts += s"-Dplugin.version=${version.value}"

// Scripted uses its own control channel. Allow test JVMs to start without the
// optional sbt boot socket when Windows cannot create its named-pipe lock.
scriptedLaunchOpts += "-Dsbt.server.forcestart=true"

pluginCrossBuild / sbtVersion := {
  scalaBinaryVersion.value match {
    case "2.12" =>
      "1.9.9" // scala-steward:off
    case _ =>
      sbt2
  }
}

scriptedSbt := {
  scalaBinaryVersion.value match {
    case "2.12" =>
      sbt1ScriptedRunner
    case _ =>
      sbt2
  }
}

// Use the sbt 1 runner for Scala 2.12 even when the build runs on sbt 2.
// The runner supports glob assertions while scriptedSbt selects the sbt version
// launched in the fixtures, including sbt 1.9.9.
libraryDependencies := {
  val dependencies = libraryDependencies.value
  if (scalaBinaryVersion.value == "2.12")
    dependencies.map { dependency =>
      if (dependency.organization == "org.scala-sbt" && dependency.name == "scripted-sbt")
        dependency.withRevision(sbt1ScriptedRunner)
      else dependency
    }
  else dependencies
}

inThisBuild(
  List(
    organization := "com.thesamet",
    homepage     := Some(uri("https://github.com/thesamet/sbt-protoc")),
    licenses     := List(
      "Apache-2.0" ->
        uri("http://www.apache.org/licenses/LICENSE-2.0")
    ),
    developers := List(
      Developer(
        "thesamet",
        "Nadav Samet",
        "thesamet@gmail.com",
        uri("https://www.thesamet.com")
      )
    )
  )
)

TaskKey[Unit]("scriptedTestSbt2") := Def.taskDyn {
  val values = sbtTestDirectory.value
    .listFiles(_.isDirectory)
    .flatMap { dir1 =>
      dir1.listFiles(_.isDirectory).map { dir2 =>
        dir1.getName -> dir2.getName
      }
    }
    .toList
    .sorted
  val log                            = streams.value.log
  val exclude: Set[(String, String)] = Set(
    "compat"      -> "scalapb-0.10.3",
    "compat"      -> "scalapb-0.10.6",
    "compat"      -> "scalapb-0.9",
    "integration" -> "common-protos",
    "settings"    -> "caching",
    "settings"    -> "include-protos-in-jar",
    "settings"    -> "itconfig",
    "settings"    -> "non-jvm",
    "settings"    -> "protobuf-src",
    "settings"    -> "testconfig"
  )
  val args = values.filterNot(exclude).map { case (x1, x2) => s"${x1}/${x2}" }
  val arg  = args.mkString(" ", " ", "")
  log.info("scripted" + arg)
  scripted.toTask(arg)
}.value
