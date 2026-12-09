---
sidebar_label: AWS
title: AWS
---

**WARNING: READ THE FOLLOWING, AND USE WITH CAUTION**

Smithy4s provides functions to create AWS clients from generated code. As of 0.18, Smithy4s supports (at least partially) all AWS protocols that are publicly documented.

Our implementation of the AWS protocols is tested against the official [compliance-tests](https://github.com/smithy-lang/smithy/tree/main/smithy-aws-protocol-tests/model), which gives us a reasonable level of confidence that most of the (de)serialisation logic involved when communicating with AWS is correct. Our implementation of the AWS signature algorithm (which is required for AWS to authenticate requests) is tested against the Java implementation used by the official AWS SDK.

### What is missing ?

* streaming operations (such as S3 `putObject`, `getObject`, or Kinesis' `subscribeToShard`) are currently unsupported.
* [service-specific customisations](https://smithy.io/2.0/aws/customizations/index.html)  are currently unsupported.
* **users should not use smithy4s to get data into/out of AWS S3**

### Note on pre-built artifacts

We (the Smithy4s maintainers) **do not** intend to publish pre-generated artifacts containing the AWS clients, there's a lot of nuance there and maintainance burden that we do not have the capacity to assume. In particular, backward binary compatibility of the generated code is impossible to guarantee at this time.

## Setup

### SBT

In `build.sbt`

```scala
libraryDependencies ++= Seq(
  // or smithy4s-aws-kernel if you want the minimal compilable unit
  "com.disneystreaming.smithy4s" %% "smithy4s-aws-http4s" % smithy4sVersion.value
)
// The `AWS` object contains a list of references to artifacts that contain specifications to AWS services.
smithy4sAwsSpecEntries ++= Seq(AWS.dynamodb)
```

Alternatively, you can depend on the official AWS model artifacts directly :

```scala
libraryDependencies ++= Seq(
  // version sourced from the plugin
  "com.disneystreaming.smithy4s" %% "smithy4s-aws-http4s" % smithy4sVersion.value,
  "software.amazon.api.models" % "dynamodb" % AWS.dynamodb._2 % Smithy4s
)
```

Note: each AWS service has its own independent version. The `AWS` object in the plugin provides per-service coordinates as `(name, version)` tuples.

### Mill

In `build.sc`

```scala
import $ivy.`com.disneystreaming.smithy4s::smithy4s-mill-codegen-plugin::@VERSION@`
import smithy4s.codegen.mill._

object foo extends Smithy4sModule {
  override def scalaVersion = "2.13.18"
  override def ivyDeps = Agg(
    ivy"com.disneystreaming.smithy4s::smithy4s-aws-http4s:${smithy4sVersion()}",
  )
  override def smithy4sAwsSpecEntries = T(Seq(AWS.dynamodb))
}
```


## Example usage

In your Scala code:

```scala mdoc:compile-only
import cats.effect._
import org.http4s.ember.client.EmberClientBuilder

import smithy4s.aws._ // AWS specific interpreters
import com.amazonaws.dynamodb._ // Generated code from specs.

object Main extends IOApp.Simple {

  def run = resource.use { case (dynamodb) =>
    dynamodb
      .listTables(limit = Some(ListTablesInputLimit(10)))
      .flatMap(IO.println(_))
  }

  val resource: Resource[IO, DynamoDB[IO]] =
    for {
      httpClient <- EmberClientBuilder.default[IO].build
      awsEnv <- AwsEnvironment.default(httpClient, AwsRegion.US_EAST_1)
      dynamodb <- AwsClient(DynamoDB, awsEnv)
    } yield dynamodb

}

```

## Note on where to find the AWS specifications

AWS publishes official Smithy model artifacts to Maven Central under the `software.amazon.api.models` group. Each service has its own artifact and independent version:

* SBT : `"software.amazon.api.models" % s"${service_name}" % version`
* Mill : `ivy"software.amazon.api.models:$service_name:$version"`

The artifacts are sourced from the [aws/api-models-aws](https://github.com/aws/api-models-aws) GitHub repository, which is updated daily.

The `AWS` object provided by the smithy4s plugin contains per-service coordinates as `(name, version)` tuples, so you can write `smithy4sAwsSpecEntries ++= Seq(AWS.dynamodb)` and the plugin resolves the correct Maven coordinates automatically.

The older `smithy4sAwsSpecs` setting (a list of plain artifact names, e.g. `smithy4sAwsSpecs ++= Seq("dynamodb")`) is still supported for backward compatibility. It resolves each service version from the AWS models BOM pinned by `smithy4sAwsSpecsVersion`, so prefer `smithy4sAwsSpecEntries`.

## Service summary

Below you'll find a generated summary of the AWS services and their supported protocols.

```scala mdoc:passthrough
smithy4s.aws.docs.AwsServiceList.renderServiceList()
```
