/*
 *  Copyright 2021-2026 Disney Streaming
 *
 *  Licensed under the Tomorrow Open Source Technology License, Version 1.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *     https://disneystreaming.github.io/TOST-1.0.txt
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package smithy4s.codegen
package internals

import alloy.openapi._
import smithy4s.codegen.CodegenEntry.FromDisk
import smithy4s.codegen.CodegenEntry.FromMemory
import smithy4s.codegen.transformers._
import software.amazon.smithy.model.Model
import software.amazon.smithy.model.SourceLocation
import software.amazon.smithy.model.node.Node
import software.amazon.smithy.model.shapes.ModelSerializer
import software.amazon.smithy.model.transform.ModelTransformer
import software.amazon.smithy.openapi.OpenApiConfig

import scala.jdk.CollectionConverters._
import scala.util.matching.Regex

private[codegen] object CodegenImpl { self =>

  def generate(args: CodegenArgs): CodegenResult = {
    val smithyBuild = args.smithyBuild
      .map(os.read)
      .map(SmithyBuild.readJson(_))
    val (classloader, model): (ClassLoader, Model) = internals.ModelLoader.load(
      args.specs.map(_.toIO).toSet,
      args.dependencies,
      args.repositories,
      withBuiltinTransformers(args.transformers),
      args.discoverModels,
      args.localJars,
      args.allowDefaultRepositories
    )

    val (scalaFiles, smithyResources) = if (!args.skipScala) {
      val originalNamespaces =
        CodegenImpl.filteredNamespaces(model, args.allowedNS, args.excludedNS)
      val codegenResult = CodegenImpl.generate(model, originalNamespaces)
      val scalaFiles = codegenResult.map { case (relPath, result) =>
        val fileName = result.name + ".scala"
        val scalaFile = (args.output / relPath / fileName)
        CodegenEntry.FromMemory(scalaFile, result.content)
      }
      val packageConfig = PackageConfig.load(model.getMetadata().asScala.toMap)
      val renderedPackages: Map[String, String] = originalNamespaces
        .map(ns => ns -> packageConfig.remap(ns))
        .filter { case (k, v) => k != v }
        .toMap
      // when args.specs and originalNamespaces are empty
      // we produce two files that are essentially empty
      val skipResource =
        args.skipResources || (args.specs.isEmpty && originalNamespaces.isEmpty)
      val resources = if (!skipResource) {
        SmithyResources.produce(
          args.resourceOutput,
          args.specs,
          originalNamespaces,
          renderedPackages
        )
      } else List.empty[CodegenEntry]
      (scalaFiles, resources)
    } else (List.empty, List.empty)

    val openApiFiles = if (!args.skipOpenapi) {
      val openApiConfig: Unit => OpenApiConfig = _ =>
        smithyBuild
          .flatMap(_.getPlugin[SmithyBuildPlugin.OpenApi])
          .map(_.config)
          .getOrElse(new OpenApiConfig())

      val packageConfig =
        PackageConfig.load(model.getMetadata().asScala.toMap)
      val argsAllowedNS =
        args.allowedNS.map(_.map(NamespacePattern.fromString))
      val allowedNS: Option[Set[NamespacePattern]] =
        (argsAllowedNS, packageConfig.allowedNamespaces) match {
          case (None, m) if m.isEmpty => None
          case (a, m)                 => Some(a.getOrElse(Set.empty) ++ m)
        }
      val excludedNS =
        args.excludedNS
          .getOrElse(Set.empty)
          .map(NamespacePattern.fromString) ++ packageConfig.excludedNamespaces

      val allNamespaces =
        model.getShapeIds().asScala.map(_.getNamespace()).toSet
      val isAllowed: String => Boolean = str =>
        allowedNS.map(_.exists(_.matches(str))).getOrElse(true)
      val notExcluded: String => Boolean = str =>
        !excludedNS.exists(_.matches(str))
      // Upstream jars already contain the specs of the namespaces they generated
      val alreadyGenerated =
        CodegenRecord.recordsFromModel(model).flatMap(_.namespaces).toSet
      val openApiNamespaces = allNamespaces.filter(namespace =>
        isAllowed(namespace) && notExcluded(namespace) &&
          !alreadyGenerated(namespace)
      )
      alloy.openapi
        .convertWithConfig(
          model,
          Some(openApiNamespaces).filter(_ != allNamespaces),
          openApiConfig,
          classloader
        )
        .map { case OpenApiConversionResult(_, serviceId, outputString) =>
          val name = serviceId.getNamespace() + "." + serviceId.getName()
          val openapiFile = (args.resourceOutput / (name + ".json"))
          CodegenEntry.FromMemory(openapiFile, outputString)
        }
    } else List.empty

    val protoFiles = if (!args.skipProto) {
      smithytranslate.proto3.SmithyToProtoCompiler.compile(model).map {
        renderedProto =>
          val protoFile = (args.resourceOutput / renderedProto.path)
          CodegenEntry.FromMemory(protoFile, renderedProto.contents)
      }
    } else List.empty

    CodegenResult(
      sources = scalaFiles,
      resources = openApiFiles ++ protoFiles ++ smithyResources
    )
  }

  def write(result: CodegenResult): Set[os.Path] = {
    def entryToDisk(entry: CodegenEntry): Unit = entry match {
      case FromMemory(path, content) =>
        os.write.over(path, content, createFolders = true)
        ()
      case FromDisk(path, sourceFile) =>
        os.copy.over(
          from = sourceFile,
          to = path,
          replaceExisting = true,
          createFolders = true
        )
    }

    val sourcesPaths = result.sources.map { e =>
      entryToDisk(e)
      e.toPath
    }
    val resourcesPaths = result.resources.map { e =>
      entryToDisk(e)
      e.toPath
    }

    (sourcesPaths ++ resourcesPaths).toSet
  }

  private[internals] def filteredNamespaces(
      model: Model,
      allowedNS: Option[Set[String]],
      excludedNS: Option[Set[String]]
  ): List[String] = {
    val namespaces = model
      .shapes()
      .iterator()
      .asScala
      .map(_.getId().getNamespace())
      .toSet

    val reserved =
      Set(
        "alloy",
        "alloy.common",
        "alloy.proto",
        "smithy4s.api",
        "smithy4s.meta",
        "smithytranslate"
      )

    // Retrieving metadata that indicates what has already been generated by Smithy4s
    // in upstream jars.
    val alreadyGenerated: Set[String] = {
      val records = CodegenRecord.recordsFromModel(model)

      val allGenerated: Seq[String] = records.flatMap { r =>
        r.namespaces
      }
      val allGeneratedSet = allGenerated.toSet

      // If there are any duplicates then the set will be smaller than the list
      if (allGeneratedSet.size != allGenerated.size) {
        // There are duplicates. Find the duplicates and their source, then throw an exception
        val duplicates: Seq[(String, Seq[SourceLocation])] = records
          .flatMap { r =>
            r.namespaces.map(ns => ns -> r.source)
          }
          .groupBy(_._1)
          .collect {
            case (s, l) if l.size > 1 => (s, l)
          } // just the duplicates
          .map { sl => sl._1 -> sl._2.map(_._2) }
          .toSeq
          .sortBy(_._1)

        throw RepeatedNamespaceException(duplicates)
      }

      allGeneratedSet
    }

    // Combine allowed/excluded namespaces from CodegenArgs with any
    // allowed/excludedNamespaces from smithy4sCodegen metadata (union semantics)
    val packageConfig =
      PackageConfig.load(model.getMetadata().asScala.toMap)
    val excluded =
      excludedNS
        .getOrElse(Set.empty)
        .map(NamespacePattern.fromString) ++ packageConfig.excludedNamespaces
    val argsAllowed = allowedNS.map(_.map(NamespacePattern.fromString))
    val allowed: Option[Set[NamespacePattern]] =
      (argsAllowed, packageConfig.allowedNamespaces) match {
        case (None, m) if m.isEmpty => None
        case (a, m)                 => Some(a.getOrElse(Set.empty) ++ m)
      }

    val filtered = allowed match {
      case Some(allowedNamespaces) =>
        namespaces
          .filter(namespace =>
            allowedNamespaces.exists(_.matches(namespace)) && !excluded.exists(
              _.matches(namespace)
            )
          )
          .filterNot(alreadyGenerated)
      case None =>
        namespaces
          .filterNot(_.startsWith("aws."))
          .filterNot(_.startsWith("smithy.api"))
          .filterNot(ns => reserved.exists(ns.startsWith))
          .filterNot(namespace => excluded.exists(_.matches(namespace)))
          .filterNot(alreadyGenerated)
    }

    filtered.toList
  }

  private[internals] def generate(
      model: Model,
      namespaces: List[String]
  ): List[(os.RelPath, Renderer.Result)] = {
    val compilationUnits = namespaces.map(ns => SmithyToIR(model, ns))
    val packageObjectNamespaces = compilationUnits.collect {
      case compilationUnit
          if CollisionAvoidance.generatesPackageObject(compilationUnit) =>
        compilationUnit.remappedNamespace
    }.toSet

    compilationUnits.flatMap { cu =>
      val amended = CollisionAvoidance(cu, packageObjectNamespaces)
      Renderer(amended).map { result =>
        val relPath =
          os.RelPath(result.namespace.split('.').toIndexedSeq, ups = 0)
        (relPath, result)
      }
    }
  }

  def dumpModel(args: DumpModelArgs): String = {
    val (_, model) = ModelLoader.load(
      args.specs.map(_.toIO).toSet,
      args.dependencies,
      args.repositories,
      withBuiltinTransformers(args.transformers),
      discoverModels = false,
      args.localJars,
      args.allowDefaultRepositories
    )
    val flattenedModel =
      ModelTransformer.create().flattenAndRemoveMixins(model)

    Node.prettyPrintJson(
      ModelSerializer.builder().build.serialize(flattenedModel)
    )
  }

  private def withBuiltinTransformers(
      transformers: List[String]
  ): List[String] =
    transformers :+
      AwsConstraintsRemover.name :+
      AwsStandardTypesTransformer.name :+
      OpenEnumTransformer.name :+
      KeepOnlyMarkedShapes.name :+
      ValidatedNewtypesTransformer.name
}

case class RepeatedNamespaceException(
    duplicates: Seq[(String, Seq[SourceLocation])]
) extends IllegalStateException(
      RepeatedNamespaceException.createMessage(duplicates)
    )

object RepeatedNamespaceException {
  private def createMessage(
      duplicates: Seq[(String, Seq[SourceLocation])]
  ): String = {
    val duplicateMessages = duplicates.map { d =>
      s"${d._1} is contained in ${d._2.size} artifacts:\n  ${d._2.mkString("\n  ")}"
    }
    s"""Multiple artifact manifests cannot contain generated code for the same namespace:
       | ${duplicateMessages.mkString("\n")}""".stripMargin
  }
}

/**
  * This matcher supports following syntax:
  * - a.b.c - exact match, will match only 'a.b.c'
  * - a.b.* - will match a.b followed with some segments.
  * - a.b* - like above, but will also match a.b
  */
private[internals] final case class NamespacePattern private (pattern: String) {
  import NamespacePattern._
  private val regexPattern =
    new Regex(
      pattern
        .split("\\.")
        .map {
          case "*"                      => "[\\w\\.]*"
          case wildcardSegment(segment) => s"$segment([\\w\\.])*"
          case validSegment(segment)    => segment
          // negative lookahead without a value - the pattern will always fail because the pattern is incorrect
          case _ => "(?!)"
        }
        .mkString("^", "\\.", "$")
    )

  def matches(namespace: String): Boolean =
    regexPattern.pattern.matcher(namespace).matches()
}

private[internals] object NamespacePattern {
  val wildcardSegment = "([a-zA-Z][\\w]*)\\*".r
  val validSegment = "([a-zA-Z][\\w]*)".r
  def fromString(str: String): NamespacePattern = new NamespacePattern(str)
}
