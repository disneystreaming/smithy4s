@transient lazy val installNativeChecks = taskKey[Unit]("Load native cache assertions on sbt2 only")
@transient lazy val checkOutputs = taskKey[Unit]("Check that codegen writes to this checkout")
@transient lazy val checkSecondCheckout = taskKey[Unit]("Run codegen in a copy of this build")

ThisBuild / checkSecondCheckout := {
  assert(!sbtVersion.value.startsWith("2."), "The sbt2 native cache assertions were not loaded")
}

lazy val root = (project in file("."))
  .enablePlugins(Smithy4sCodegenPlugin)
  .settings(
    scalaVersion := "2.13.18",
    // Outside of rootOutputDirectory, unlike the resources and the metadata
    Compile / smithy4sOutputDir := baseDirectory.value / "outside-src",
    installNativeChecks := {
      if (sbtVersion.value.startsWith("2.")) {
        val base = baseDirectory.value
        IO.copyFile(base / "native-check.sbt2", base / "zz-native-check.sbt")
      }
    },
    checkOutputs := {
      val files = (Compile / smithy4sCodegen).value
      val modelFile = IO.listFiles(baseDirectory.value / "src/main/smithy").head
      val sourceDir = (Compile / smithy4sOutputDir).value.toPath
      val resourceDir = (Compile / smithy4sResourceDir).value.toPath.resolve("META-INF/smithy")
      val expectedFiles = Set(
        sourceDir.resolve("cache/test/Alpha.scala"),
        resourceDir.resolve(modelFile.getName),
        resourceDir.resolve("generated-metadata.smithy"),
        resourceDir.resolve("smithy4s.tracking.smithy"),
        resourceDir.resolve("manifest")
      ).map(_.toAbsolutePath.normalize())
      val actualFiles = files.map(_.toPath.toAbsolutePath.normalize()).toSet
      assert(actualFiles == expectedFiles, s"Expected $expectedFiles, got $actualFiles")
      assert(files.forall(_.isFile), s"Missing outputs: $files")
      val model = IO.read(modelFile)
      val member = if (model.contains("second")) "second" else "first"
      assert(IO.read(files.find(_.getName == "Alpha.scala").get).contains(member))
      assert(IO.read(files.find(_.getName == modelFile.getName).get) == model)
    }
  )
