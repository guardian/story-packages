import scala.sys.env

name := "story-packages"

version := "1.0.0"

maintainer := "CMS Fronts <aws-cms-fronts@theguardian.com>"

packageSummary := "Story packages"

packageDescription := "Guardian story packages editor"

scalaVersion := "2.13.18"

import sbt.Resolver

debianPackageDependencies := Seq("java11-runtime-headless")

javacOptions := Seq("-g","-encoding", "utf8")

Universal / javaOptions ++= Seq(
    "-Dpidfile.path=/dev/null",
    s"-J-Xloggc:/var/log/${packageName.value}/gc.log"
)

scalacOptions := Seq("-unchecked", "-deprecation", "-release:8",
      "-Xcheckinit", "-encoding", "utf8", "-feature", "-Xfatal-warnings")

Compile / doc / sources := Seq.empty

Compile / packageDoc / publishArtifact := false

val awsVersion = "1.12.770"
val awsV2Version = "2.57.9"
val capiModelsVersion = "53.0.0"
val json4sVersion = "4.0.7"

resolvers ++= Seq(
    Resolver.file("Local", file(Path.userHome.absolutePath + "/.ivy2/local"))(Resolver.ivyStylePatterns)
)

buildInfoPackage := "app"
buildInfoKeys += "gitCommitId" -> env.getOrElse("GITHUB_SHA", "Unknown")

lazy val jacksonVersion = "2.21.7"
lazy val jacksonAnnotationsVersion = "2.21"

// This version's Jawn dependency version has CVE-2026-61814 and CVE-2026-59990 fixed
dependencyOverrides += "io.circe" %% "circe-parser" % "0.14.17"

// these Jackson dependencies are required to resolve issues in Play 2.8.x https://github.com/orgs/playframework/discussions/11222
val jacksonOverrides = Seq(
    "com.fasterxml.jackson.core" % "jackson-core"  % jacksonVersion,
    "com.fasterxml.jackson.core" % "jackson-annotations"  % jacksonAnnotationsVersion,
    "com.fasterxml.jackson.datatype" % "jackson-datatype-jdk8" % jacksonVersion,
    "com.fasterxml.jackson.datatype" % "jackson-datatype-jsr310" % jacksonVersion,
    "com.fasterxml.jackson.module" %% "jackson-module-scala" % jacksonVersion,
    "com.fasterxml.jackson.core" % "jackson-databind" % jacksonVersion
)

libraryDependencies ++= jacksonOverrides ++  Seq(
    ws,
    filters,
    "org.jsoup" % "jsoup" % "1.24.1",
    "software.amazon.awssdk" % "kinesis" % awsV2Version,
    "software.amazon.awssdk" % "cloudwatch" % awsV2Version,
    "software.amazon.awssdk" % "dynamodb-enhanced" % awsV2Version,
    "software.amazon.awssdk" % "s3" % awsV2Version,
    "software.amazon.awssdk" % "sts" % awsV2Version,
    "com.gu" %% "content-api-models-scala" % capiModelsVersion,
    "com.gu" %% "content-api-models-json" % capiModelsVersion,
    "com.gu" %% "content-api-client-aws" % "1.0.1",
    "com.gu.etag-caching" %% "aws-s3-sdk-v2" % "19.0.2",
    "com.gu" %% "fapi-client-play30" % "47.2.4",
    "com.gu" %% "pan-domain-auth-play_3-0" % "23.1.0",
    "com.gu" %% "editorial-permissions-client" % "6.0.2",
    "com.gu" %% "story-packages-model" % "2.2.0",
    "com.gu" %% "thrift-serializer" % "5.0.8",
    "commons-io" % "commons-io" % "2.21.0",
    "org.json4s" %% "json4s-native" % json4sVersion,
    "org.json4s" %% "json4s-jackson" % json4sVersion,
    "net.logstash.logback" % "logstash-logback-encoder" % "7.2",
    "org.playframework" %% "play-json" % "3.0.4",
    "org.julienrf" %% "play-json-derived-codecs" % "11.0.0",
    "org.scalatest" %% "scalatest" % "3.2.15" % "test"
)

lazy val root = (project in file(".")).enablePlugins(PlayScala, JDebPackaging, SystemdPlugin, BuildInfoPlugin)
