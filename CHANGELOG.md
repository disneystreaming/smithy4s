## Maintainers' notice

This file serves as a template for release notes in GitHub releases.
When adding entries, please treat them as if they could end up in a release any time. This makes it much easier for us to make frequent releases!

Thank you!

# 0.19.15
- codegen: Fix `alloy#structurePattern` refinements naming their target by its raw shape id, in [#2052](https://github.com/disneystreaming/smithy4s/pull/2052), fixing [#2050](https://github.com/disneystreaming/smithy4s/issues/2050). When the target's namespace had a package mapping or prefix, or its name was not capitalised, the refinement referred to a type that is not generated, and the generated code did not compile.
- Fix `@length` on strings and string enums to count code points instead of UTF-16 chars, as smithy-java does, in [#2049](https://github.com/disneystreaming/smithy4s/pull/2049), fixing [#1260](https://github.com/disneystreaming/smithy4s/issues/1260). A character outside the Basic Multilingual Plane, such as an emoji, used to count as two.
- dynamic: Fix `DynamicSchemaIndex.loadModel` taking quadratic time in the size of the model. `NodeToDocument` built every object node into a `ListMap`, whose builder scans all existing keys on each insert, and the serialized model's `shapes` object holds every shape in the model. Object nodes are now built into a `VectorMap`, which keeps member order (a `ListMap` is still used on Scala 2.12, which doesn't have `VectorMap`). On a real model with about 235,000 shapes, 25,000 schemas and 450 services, `loadModel` went from about 5s to about 1s.
- Cache the hash codes of composite schemas (structures, unions, collections, maps, options, bijections and refinements). They were recomputed structurally on every call, and since [#2025](https://github.com/disneystreaming/smithy4s/pull/2025) dynamic schemas share the schemas of shapes referenced from several places, so hashing a schema visited every path through it, which can be exponential in its depth. Schemas are hashed whenever they're used as keys in a `CompilationCache`, e.g. when building codecs or clients. On a real model with about 25,000 schemas and 450 services, compiling Document codecs for every operation with a shared cache went from about 800ms to under 100ms.
- codegen: Write the `META-INF/smithy/manifest` resource in a stable order. Smithy files found in a spec directory were listed in the order the filesystem returned them, which differs between machines (e.g. macOS and Linux), and lines were joined with the platform's line separator. The same inputs could therefore produce different resource bytes on different machines, which defeated build caches keyed on content (such as sbt 2's remote cache). The files are now sorted by path and the lines are always joined with `\n`, in [#2045](https://github.com/disneystreaming/smithy4s/pull/2045).
- sbt: On sbt 2, the cache keys of `smithy4sCodegen` and `smithy4sGeneratedSmithyFiles` no longer contain absolute paths, so generated code is reused from the cache by other checkouts of a build (e.g. git worktrees) and by other machines, such as CI runners sharing a remote cache, fixing [#2053](https://github.com/disneystreaming/smithy4s/issues/2053). Previously the cache only worked within a single directory. Paths outside of sbt's `rootPaths` (the build, its output directory, the coursier cache...) still tie the entry to the machine. The keys now also include the smithy4s version, and the names of the files in the input directories: renaming one used to restore the outputs with the old name.
- Fix `LocalTime.fromJava` dropping the hour and the minute (`13:26:51` became `00:00:51`, which also made `LocalTime.now()` wrong), and `OffsetDateTime.toJava` shifting the local date-time by the offset (`2025-08-15T20:26:51+02:00` became `2025-08-15T22:26:51+02:00`), fixing [#1917](https://github.com/disneystreaming/smithy4s/issues/1917). Both are JVM-only conversions.

# 0.19.14
- codegen: Render typeclass instances (from `@typeclass` traits) in a stable order, sorted by the typeclass trait's shape id. They used to be rendered in hash-map order, which changed between JVM runs because trait hash codes depend on an enum's identity hash, so a shape with more than one typeclass trait could produce different code from the same model. That defeated build caches keyed on the generated sources.
- sbt: On sbt 2, `smithy4sCodegen` and `smithy4sGeneratedSmithyFiles` now use sbt's native task cache instead of the plugin's own input/output stores, and `smithyBuild` defaults to `Def.uncached`, in [#2024](https://github.com/disneystreaming/smithy4s/pull/2024). The tasks still return the configured files, including when `smithy4sOutputDir` or `smithy4sResourceDir` point outside `rootOutputDirectory`. On a cache hit, deleted or replaced generated files are restored without rerunning generation. Generated files under `rootOutputDirectory` can be links into sbt's shared cache and must not be edited in place. As with any sbt 2 cached task, `clean` does not discard the cache on sbt 2.0.x (sbt 2.1.0 and later invalidate it); use `cleanFull` to force regeneration. sbt 1 behavior is unchanged. Two things change for sbt 2 users: the minimum supported sbt 2 version is now 2.0.4, and builds that replace `smithyBuild`, `smithy4sCodegen` or `smithy4sGeneratedSmithyFiles` must wrap their definition in `Def.uncached`, because `@transient` is gone from these keys. See the [installation docs](https://disneystreaming.github.io/smithy4s/docs/overview/installation).
- codegen: Render constraint traits applied directly to enum shapes as schema validations in [#2033](https://github.com/disneystreaming/smithy4s/pull/2033), fixing [#1825](https://github.com/disneystreaming/smithy4s/issues/1825). Dynamic schemas apply the same validations, including for open enum unknown values.
- codegen: Fix `@preserveKeyOrder` maps rendering `ListMap` or `SeqMap` according to the Scala version running the code generator instead of the target Scala version, which made code generated by the sbt plugin fail to compile in Scala 2.13 and Scala 3 projects, fixing [#2031](https://github.com/disneystreaming/smithy4s/issues/2031). The sbt and Mill plugins now pass the project's `scalaVersion` to codegen, and the CLI accepts a `--target-scala-version` option.
- Bump http4s to 0.23.39, which fixes published security advisories in Ember and the client middleware, in [#2028](https://github.com/disneystreaming/smithy4s/pull/2028).
- codegen: OpenAPI specs are no longer generated for namespaces that an upstream module already generated code for, like the Scala code for them, in [#2013](https://github.com/disneystreaming/smithy4s/pull/2013). The upstream jar already contains these specs, so downstream modules shipped copies of specs they don't own ([#2011](https://github.com/disneystreaming/smithy4s/issues/2011)). This changes what downstream modules generate: one that relied on getting an upstream service's spec can depend on the upstream jar instead.
- sbt: Add a `smithy4sGenerateOpenApiSpecs` setting to turn off OpenAPI spec generation, e.g. for a project that only needs a client, mirroring the Mill plugin's `generateOpenApiSpecs` ([#1853](https://github.com/disneystreaming/smithy4s/issues/1853)), in [#2012](https://github.com/disneystreaming/smithy4s/pull/2012).
- aws: Only send `X-Amz-Target` for the awsJson protocols, in [#2009](https://github.com/disneystreaming/smithy4s/pull/2009). The signer added it to every request, restJson1, restXml and the query protocols included, although only awsJson routes on it. The others route on the method and path or the `Action` parameter, so a server that routes on the header first (fakecloud, for one) rejected, for instance, every SES v2 call with `UnknownOperationException`.
- Fix errors thrown for invalid json for new primitive types in [#2010](https://github.com/disneystreaming/smithy4s/pull/2010).
- codegen: Bump coursier-interface to 1.0.30 and drop the inlined repository parsing code (added in [#1995](https://github.com/disneystreaming/smithy4s/pull/1995)) in favour of `coursierapi.RepositoryParser`.
- dynamic: Fix `DynamicSchemaIndex.load` taking exponential time on models where shapes are referenced from several places. Schemas weren't cached, so every reference to a shape rebuilt the whole tree below it (a chain of 20 structures, each referencing the next one twice, took about 2s to load and doubled with each extra level; on a real model with about 25,000 schemas and 600 services, loading went from about 7s to under 0.5s). Each shape's schema is now built once and shared by everything that references it, in [#2025](https://github.com/disneystreaming/smithy4s/pull/2025).

# 0.19.13
- dynamic: Add `DynamicSchemaIndex.loadModel(model, applySchemaRefinements: Boolean)` overload. When `applySchemaRefinements = true`, constraint traits (`@length`, `@range`, `@pattern`, ...) are reified into schema refinements instead of being kept just as hints, matching the behaviour of codegen-produced schemas.
- aws: Resolve the SigV4 signing name and the endpoint host independently in [#1596](https://github.com/disneystreaming/smithy4s/pull/1596). The signing name now comes from `aws.auth#sigv4`'s `name`, while the host keeps using `endpointPrefix`, falling back to `arnNamespace` when it is absent. Both previously used `endpointPrefix`, so services where the two differ were rejected with "Credential should be scoped to correct service" ([#1568](https://github.com/disneystreaming/smithy4s/issues/1568)), and services without an `endpointPrefix` derived the host from the *operation* name, e.g. `ListRegions.us-east-1.amazonaws.com` ([#1532](https://github.com/disneystreaming/smithy4s/issues/1532)).
- codegen: Skip traits from the `aws.endpoints` namespace when generating hints. They have no published Scala bindings, so services carrying them (e.g. the AWS Account API, via `aws.endpoints#standardPartitionalEndpoints`) generated code that did not compile. This mirrors the existing treatment of `smithy.rules`.

# 0.19.12
- http4s: Fix the configured `FieldFilter` not being applied when a server encodes response metadata (e.g. HTTP headers) in [#1992](https://github.com/disneystreaming/smithy4s/pull/1992). `SimpleRestJsonBuilder.withFieldFilter(...)` now affects response header/metadata encoding on the server, matching the behavior already present on the client request side.
- codegen: Fix `BigInteger`/`BigDecimal` default values and `@range` bounds losing precision when they don't fit in an `Int`/`Double` (e.g. `4294967296` becoming `0`, `9007199254740993` becoming `9007199254740992`), in [#2002](https://github.com/disneystreaming/smithy4s/pull/2002), fixing [#2001](https://github.com/disneystreaming/smithy4s/issues/2001). Values are now carried exactly and rendered as `scala.math.BigDecimal("...")`/`scala.math.BigInt("...")` string literals. Integer `Document` defaults beyond the `Long` range are rendered with `Document.fromBigDecimal` instead of wrapping. As a side effect, `@range` bounds on integer literals now print without a trailing `.0` in validation error messages (e.g. `Input must be >= 1` instead of `>= 1.0`).
- Fix `@range` validation losing precision by converting every value through `Double` before comparing it to the bounds, in [#2004](https://github.com/disneystreaming/smithy4s/pull/2004), fixing [#2003](https://github.com/disneystreaming/smithy4s/issues/2003). `Long` values above 2^53, `BigInt` values beyond the double range (which used to be rejected as infinity) and `BigDecimal` values are now compared exactly. The matching codegen fix for `@range` bounds rendered through `Double` is in [#2002](https://github.com/disneystreaming/smithy4s/pull/2002). Validation messages for integral inputs no longer render a trailing `.0` (e.g. `but was 11` instead of `but was 11.0`).
- Fix `@http` routes never matching when a greedy label (`{foo+}`) is followed by a static segment (e.g. `/base/{foo+}/end`) in [#1998](https://github.com/disneystreaming/smithy4s/pull/1998). `matchPath` only accumulated greedy segments when the greedy label was the last path segment, so such routes always 404'd.

# 0.19.11

- codegen: Fix an `IllegalAccessError` (e.g. `class ...IncludeClosures cannot access its abstract superclass ...BackwardCompatHelper`) that could occur during `smithy4sCodegen` when a project dependency pulled a different version of a Smithy library (`smithy-build`, `smithy-model`, etc.) than the one bundled with the codegen plugin. The model-loading `URLClassLoader` used the plugin classloader as its parent, so a duplicate copy of a plugin-provided module on the child loader could split a package across two classloaders and break package-private access. The codegen now drops any dependency already provided by the parent classloader (tracked via the new `BuildInfo.codegenDependencies`) from the child classloader, so Smithy versions no longer need to be aligned between the plugin and the project's dependencies.

# 0.19.10

-  Fix codegen bug where string literals containing both `$` and `"` generated code that failed to compile on Scala 2.12 

# 0.19.9

- Support `@structurePattern` targeting unions using `{label}` and `{value}` magic identifiers in [#1978](https://github.com/disneystreaming/smithy4s/pull/1978)
- Fix `ClassCastException` when encoding non-empty `Document` arrays in [#1981](https://github.com/disneystreaming/smithy4s/pull/1981). The `decodeValue` method's final `Arrays.copyOf(arr, i)` call compiles to the erased `Arrays.copyOf(Object[], int)` overload, and since its result flows directly into `ArraySeq.unsafeWrapArray(Object)`, the compiler omits the checkcast back to `Document[]`. Bytecode rewriters (shading/proguard) can expose this, resulting in an `ArraySeq` backed by `Object[]` at runtime. Extends the fix for [#1158](https://github.com/disneystreaming/smithy4s/issues/1158).

# 0.19.8

- Support SBT 2.0 in [#1974](https://github.com/disneystreaming/smithy4s/pull/1974)

# 0.19.7

- codegen: Add a way to opt out of coursier's default repositories (e.g. Maven Central, ivy2Local) when resolving codegen dependencies. Sbt: set `smithy4sAllowDefaultRepositories := false`. Mill: override `def smithy4sAllowDefaultRepositories = false`. CLI: pass `--no-default-repositories` to `generate`/`dump-model`. Useful for users behind an internal repository proxy that mirrors Maven Central. Defaults to `true` for backwards compatibility. See [#1969](https://github.com/disneystreaming/smithy4s/issues/1969).

# 0.19.6

- Relax default filter in codegen module to allow generating namespaces that start with `smithy.` as long as they are not `smithy.api` in [#1968](https://github.com/disneystreaming/smithy4s/pull/1968)

# 0.19.5 

- Port of [#1950](https://github.com/disneystreaming/smithy4s/pull/1950) to 0.19 series
  codegen: Add `smithy4sCodegen` metadata key for render-time package remapping. Supports `packagePrefix` (prepend a prefix to all generated packages), `packageMappings` (per-namespace overrides), and `excludedNamespaces` (skip namespaces from codegen). See [Package Remapping](https://disneystreaming.github.io/smithy4s/docs/codegen/customisation/package-remapping) for details.
- codegen: Add `allowedNamespaces` field to the `smithy4sCodegen` Smithy metadata key — restricts codegen to the listed namespace patterns. When the build-tool `allowedNamespaces` / `excludedNamespaces` settings are also set, the two sources are unioned.
- codegen: Deprecate the build-tool `allowedNamespaces` / `excludedNamespaces` settings (sbt `smithy4sAllowedNamespaces` / `smithy4sExcludedNamespaces`, the equivalent mill targets, and the CLI `--allowed-ns` / `--excluded-ns` flags) in favor of the `smithy4sCodegen` Smithy metadata key.

# 0.19.4

- Add documentation for `UrlForm` serialization in [#1929](https://github.com/disneystreaming/smithy4s/pull/1929)
- smithy4s-cats: provide transformations for EitherT in [#1932](https://github.com/disneystreaming/smithy4s/pull/1932)
- Fix `scalapb-runtime` dependency in [#1945](https://github.com/disneystreaming/smithy4s/pull/1945)
- Fix link to alloy protobuf traits documentation in [#1947](https://github.com/disneystreaming/smithy4s/pull/1947)
- Add an `@smithy4s.meta#unpackedOutput` trait that can be used to avoid packing an operation's output up in an additional case class in user code in [#1934](https://github.com/disneystreaming/smithy4s/pull/1934)

# 0.19.3

- Fix codegen bug when structure member had format trait applied in [#1949](https://github.com/disneystreaming/smithy4s/pull/1949)

# 0.19.2

- Update Scala Native to 0.5.x in [#1914](https://github.com/disneystreaming/smithy4s/pull/1914)
- Support AWS's official Smithy models distribution in [#1920](https://github.com/disneystreaming/smithy4s/pull/1920)
- Add an input to allow publishing any PR's snapshot in [#1921](https://github.com/disneystreaming/smithy4s/pull/1921)

# 0.19.1

- Bump Alloy to 0.3.38 in [#1919](https://github.com/disneystreaming/smithy4s/pull/1919)

# 0.19.0

## Binary-Compatible-Friendly Codegen Enabled in Core Module in [#1900](https://github.com/disneystreaming/smithy4s/pull/1900)

Now `alloy` and `smithy` namespaces and sub-namespaces are generated in core with binary-compatible-friendly mode enabled.

## Add Mill 1.x support

The Mill codegen plugin now supports Mill 1.x (tested with 1.1.2), in addition to the existing Mill 0.11.x and 0.12.x support.

## Cross-compile codegen module against Scala 3

The codegen module is now cross-compiled against Scala 3 (3.3.x LTS), in addition to Scala 2.12 and 2.13.

## Move `transform` from algebra traits into extension methods

The `transform` method that used to be generated as a `final def` in the service algebras, is now available as an extension method. For Scala 2.12 compatibility, we generate an additional variant for `F[_]`-shaped instances and `F[_, _]`-shaped instances, in addition to the default one with `F[_, _, _, _, _]`. [#1735](https://github.com/disneystreaming/smithy4s/pull/1735/)

## Add OptionalTag

Add `OptionalTag` trait and add the tag to `Schema.OptionSchema` to allow Option-like types to be efficiently created.

## Add support for `@alloy#preserveKeyOrder` trait

Any map types that are annotated with `@alloy#preserveKeyOrder` will be rendered as a `SeqMap` in Scala 2.13+ and `ListMap` in Scala 2.12 instead of a `Map` so that key order is preserved.

## Add MapTag

Add `MapTag` trait to allow creation of Map-like types to be efficiently created.

## Unseal CollectionTag

Make `CollectionTag` just a trait instead of a sealed trait to allow third party libraries to implement their own `CollectionTag` so that collections
can be built efficiently. Existing and new usages of CollectionTags that start getting exhaustivity errors can handle unknown subtypes by using the CollectionTag instance's methods, such as `iterator` and `fromIterator`.

## Documentation fix

Prevent documentation from being generated for case class when the field are not generated because they're annotated with `@streaming`

## Reworked enumerations / the EnumerationSchema to eliminate a OOM pitfall and improve ergonomics of SchemaVisitor

## Remove localhost from default URI in [#1341](https://github.com/disneystreaming/smithy4s/pull/1341)

Previously, URIs constructed with a base URI of `/` would have `localhost` as the host. In some cases, that may not be desirable, such as in the case of frontend clients that want to reuse the window's origin. This is now fixed: hostnames are optional in the smithy4s URI model, and default to `None`.

## Smart constructors for `@adt` union members have been renamed in [#1370](https://github.com/disneystreaming/smithy4s/pull/1370)

Previously they'd be named after the **member target**, now they will use the name of the member itself (same as in the case of non-ADT unions).

## Made `EncoderK`'s second type parameter a type member in [#1519](https://github.com/disneystreaming/smithy4s/pull/1519)

There's usually only one instance of `EncoderK[F, A]` for a particular `F[_]`, and interpreters don't need to know what `A` is. For convenience, the type parameter has been moved to a type member.

## Remove `smithy4sRenderOptics` setting from SBT and Mill plugins  in [#1566](https://github.com/disneystreaming/smithy4s/pull/1566)

Optics can still be rendered using metadata (global) and traits (selective), the only thing that's been removed is configuration in the build tool.

## Removed `UnknownErrorResponse` in [#1570](https://github.com/disneystreaming/smithy4s/pull/1570)

The error type `smithy4s.http.UnknownErrorResponse` has been replaced with `smithy4s.http.RawErrorResponse`, which provides a more accurate description of an error response that failed to decode, including a full representation of the response code, headers, body and the discriminator if one was found.

## ⚠️ Behavior Change: Handling of `@default(null)` and `@nullable` in [#1667](https://github.com/disneystreaming/smithy4s/pull/1667)

The behavior of `@default(null)` has changed to better align with Smithy semantics.

- **With `@nullable`**:
  - Renders `smithy.api#default` as `Default(Document.DNull)`.
  - Scala field uses `Nullable` with default `Nullable.Null`.

- **Without `@nullable`**:
  - **Breaking change**: previously generated non-optional Scala fields with type-specific defaults (e.g., `0`, `false`).
  - Now generates **optional (`Option`) fields without default**.
  - Still renders `Default(Document.DNull)` to preserve model fidelity.
  - The underlying value type in `@sparse` collections are now rendered as `Nullable` rather than `Option`

- **In smithy4s-core**:
  - `Document.DNull` is interpreted as `Nullable.Null` when `@nullable` is present.
  - Otherwise, it's treated as the absence of a value.

## `Bijection` does no longer extends `Function` in [#1794](https://github.com/disneystreaming/smithy4s/pull/1794)
Prevents using it as an implicit conversion in Scala 2

## Enable `-Xsource:3` for scala 2.13 in [#1878](https://github.com/disneystreaming/smithy4s/pull/1878)

## Surjection no longer extends `Function` in [#1887](https://github.com/disneystreaming/smithy4s/pull/1887)

Prevents using it as an implicit conversion in Scala 2

## Generate meta trait service implementations

The handwritten Java `TraitService` implementations for all smithy4s meta traits in the protocol module have been removed and are now generated by smithy4s itself. This should not affect users who are not programmatically using those traits directly. (see [#1901](https://github.com/disneystreaming/smithy4s/pull/1901))

# 0.18.53

* codegen: Add `smithy4sCodegen` metadata key for render-time package remapping. Supports `packagePrefix` (prepend a prefix to all generated packages), `packageMappings` (per-namespace overrides), and `excludedNamespaces` (skip namespaces from codegen). See [Package Remapping](https://disneystreaming.github.io/smithy4s/docs/codegen/customisation/package-remapping) for details.

# 0.18.50

* Add effectful `make` overloads to `UnaryClientCompiler` and `UnaryClientEndpoint` accepting `Response => F[Boolean]`

# 0.18.49

* mill codegen plugin: now supports Mill 1.x (tested with 1.1.1), in addition to the existing Mill 0.11.x and 0.12.x support
* codegen: Cross comple codegen module against Scala 3
* codegen: Fix `Long` literal rendering to add `L` suffix, preventing `integer number too large` compilation errors for values exceeding `Int.MaxValue` in [#1898](https://github.com/disneystreaming/smithy4s/pull/1898)

# 0.18.48

* codegen: Update codegen of numbers when using dynamic bindings in [#1886](https://github.com/disneystreaming/smithy4s/pull/1886)
* codegen: Add type params to `struct` and `union` in codegen schemas in [#1893](https://github.com/disneystreaming/smithy4s/pull/1893)

# 0.18.47

* core: Add `asSurjection` method to `ValidatedNewtype` class (see [#1873](https://github.com/disneystreaming/smithy4s/pull/1873))

# 0.18.46

* core: Set the Accept header via the HttpUnaryClientCodecs  (see [#1864](https://github.com/disneystreaming/smithy4s/pull/1864))

# 0.18.45

* Avoid an overloaded method issue in calls to `Schema#error` in [#1861](https://github.com/disneystreaming/smithy4s/pull/1861)

# 0.18.44

* Avoid a name shadowing issue in which an operation with an `alg` parameter would cause compilation errors in generated code in [#1859](https://github.com/disneystreaming/smithy4s/pull/1859).
* Avoid an issue in which `SurfaceError` transformations would throw a `MatchError` upon being called for an operation that doesn't declare errors in [#1846](https://github.com/disneystreaming/smithy4s/pull/1846).
* Add option to configure Dynamic Hint Bindings via Smithy metadata in [#1848](https://github.com/disneystreaming/smithy4s/pull/1848)

# 0.18.43

* Add support for generating dynamic hint bindings in [#1816](https://github.com/disneystreaming/smithy4s/pull/1816)
* codegen: Allow `alloy.openapi.*` namespaces by default [#1822](https://github.com/disneystreaming/smithy4s/pull/1822)
* Properly encode special characters when converting HttpUri to Java URI [#1832](https://github.com/disneystreaming/smithy4s/pull/1832)

# 0.18.42

* Fix for hints in union->unit case in [#1808](https://github.com/disneystreaming/smithy4s/pull/1808)

# 0.18.41

* codegen: Avoid collision with `Schema.*` methods in certain cases of ADT unions in [#1789](https://github.com/disneystreaming/smithy4s/pull/1789)
* http4s: Revert the default behavior of URL path encoding in [#1793](https://github.com/disneystreaming/smithy4s/pull/1793)

# 0.18.40 (broken)

* codegen: Add support for [bincompat-friendly code generation mode](https://disneystreaming.github.io/smithy4s/docs/codegen/customisation/binary-compatibility) in [#1737](https://github.com/disneystreaming/smithy4s/pull/1737/) + [#1780](https://github.com/disneystreaming/smithy4s/pull/1780).
* core: fix [#1663](https://github.com/disneystreaming/smithy4s/issues/1663) by reworking how path segments are encoded to conform with the Smithy spec in [#1668](https://github.com/disneystreaming/smithy4s/issues/1668)
* aws-http4s: fix AWS request signing for URIs with encoded path segments in [#1668](https://github.com/disneystreaming/smithy4s/issues/1668)
* json: support open lenient unions, fix #1713 in [#1782](https://github.com/disneystreaming/smithy4s/pull/1782)

# 0.18.39

* http4s: Partially fix [#1619](https://github.com/disneystreaming/smithy4s/issues/1619) by checking request query parameters against the static query parameters in [#1743](https://github.com/disneystreaming/smithy4s/pull/1743)
* http4s: fix [#1567](https://github.com/disneystreaming/smithy4s/issues/1567), fix [#1753](https://github.com/disneystreaming/smithy4s/issues/1753)  by sorting the endpoints according to Smithy's URI pattern specificity rules in [#1766](https://github.com/disneystreaming/smithy4s/pull/1766)
* http4s: always set JSON maxArity to Int.MaxValue on the client side, as this mechanism was intended to protect server-side and is very detrimental to clients.
* codegen: Add HTTP method and pattern to Scaladoc (fixes [#728](https://github.com/disneystreaming/smithy4s/issues/728)) in [#1764](https://github.com/disneystreaming/smithy4s/pull/1764)

# 0.18.38

**WARNING**: This release includes a later version of [Alloy](https://github.com/disneystreaming/alloy) which has a new Org `io.github.disneystreaming` . As a result multiple instances of Alloy on the classpath may not be evicted and can produce errors.
* core: Fix Hints methods to distinguish member and target hints (fixes [#1658](https://github.com/disneystreaming/smithy4s/issues/1658)) in [#1756](https://github.com/disneystreaming/smithy4s/pull/1756)
* http4s: onError method added to the RouteBuilder in [#1755](https://github.com/disneystreaming/smithy4s/pull/1755)
* codegen: Add fromStringOrUnknown and fromIntOrUnknown methods to Open Enums (fixes [#1626](https://github.com/disneystreaming/smithy4s/issues/1626) in [#1759](https://github.com/disneystreaming/smithy4s/pull/1759))

# 0.18.37

* json: Allow decoding nulls for optional fields in defaults (fixes [#1581](https://github.com/disneystreaming/smithy4s/issues/1581)) in [#1744](https://github.com/disneystreaming/smithy4s/pull/1744)
* codegen: Fix generating empty defaults on blob shapes in [#1744](https://github.com/disneystreaming/smithy4s/pull/1744)
* http: Add mapping between HttpUri and java.net.URI in [#1719](https://github.com/disneystreaming/smithy4s/pull/1719)
* codegen: Add an STDERR log message when a codegen-time model transformation is requested but not found in [#1726](https://github.com/disneystreaming/smithy4s/pull/1726)
* codegen: Don't generate code for mixins that aren't structs in [#1445](https://github.com/disneystreaming/smithy4s/pull/1445)
* mill-plugin: Add support for 0.12 in [#1728](https://github.com/disneystreaming/smithy4s/pull/1728)

# 0.18.36

* codegen: Pass the correct ClassLoader to prevent validators/transformers from breaking on externally-defined trait classes in [#1709](https://github.com/disneystreaming/smithy4s/pull/1709)

# 0.18.35

* json, documents: Add support for `@jsonUnknown` in unions (Open Unions) in [#1677](https://github.com/disneystreaming/smithy4s/pull/1677)
* codegen: Prevent `StackOverflowError` in dealing with recursive collection traits in [#1708](https://github.com/disneystreaming/smithy4s/pull/1708)

# 0.18.34

* codegen-cli: Ensure the command returns a failing exit code if command line arguments aren't valid in [#1694](https://github.com/disneystreaming/smithy4s/pull/1694).
* codegen: Mixins - fix several bugs and a performance regression in [#1701](https://github.com/disneystreaming/smithy4s/pull/1701).

# 0.18.33

* codegen: Fix an issue in which using UUIDs as trait or default values would prevent code generation in [#1685](https://github.com/disneystreaming/smithy4s/pull/1685)
* general: Update dependencies across the board in [#1686](https://github.com/disneystreaming/smithy4s/pull/1686)
* http: Update `HttpUnaryServerRouter#partialFunction` to remove ambiguity between the two methods

# 0.18.32

* codegen: Fix an issue in which smithy4s-protocol would conflict with its previous versions if they're in the dependencies
* codegen: Add a missing space in the type annotations of smart constructors in [#1674](https://github.com/disneystreaming/smithy4s/pull/1674)
* codegen: More expressive namespace patterns in [#1649](https://github.com/disneystreaming/smithy4s/pull/1649)
* http4s: Allow users to enable encoding of Smithy errors prior to applying endpoint-specific middleware in [#1669](https://github.com/disneystreaming/smithy4s/pull/1669)
* codegen: Increase determinism in the order of appearance of generated Hints (representation of Smithy traits) in [#1679](https://github.com/disneystreaming/smithy4s/pull/1679)
* codegen: Allow transitive mixins to be added to the supertypes of an `@adt` union's corresponding Scala trait in [#1673](https://github.com/disneystreaming/smithy4s/pull/1673)

# 0.18.31

* Fix an issue with `FieldFilter`'s handling of optional fields that aren't represented by an actual `Option` (e.g. bijections) in [#1662](https://github.com/disneystreaming/smithy4s/pull/1662)

# 0.18.30

* Add utilities for Service.Builder in [#1644](https://github.com/disneystreaming/smithy4s/pull/1644)
* Use correct cross path for protobuf-runtime-scala in [#1648](https://github.com/disneystreaming/smithy4s/pull/1648)
* Force rendering package object when a validated newtype is present in [#1656](https://github.com/disneystreaming/smithy4s/pull/1656)
* Improve performance of ADT trait validator on larger Smithy models in [#1573](https://github.com/disneystreaming/smithy4s/pull/1573)
* Move memoization of default values from Field to Schema in [#1651](https://github.com/disneystreaming/smithy4s/pull/1651)
* Add support for more flexible encoding of defaults in [#1652](https://github.com/disneystreaming/smithy4s/pull/1652). This brings `FieldFilter` abstraction that replaces `explicitDefaultsEncoding`.

# 0.18.29

* Fix for decoding of required nullable fields and some combinations of refinements with nullable fields (see [#1637](https://github.com/disneystreaming/smithy4s/pull/1637))

# 0.18.28

* Better support for timestamps before Linux Epoch and trimming the Timestamp nanosecond part (see [#1623](https://github.com/disneystreaming/smithy4s/pull/1623))
* Adds a special for AWS request signing when S3 is being used (see see [#1605](https://github.com/disneystreaming/smithy4s/pull/1605))

# 0.18.27

* Fix for how `NaN` is handled for `Float` and `Double` inside of the `MetadataDecoder` and `Range` constraint `RefinementProvider`

# 0.18.26

* Optimises the conversion of empty smithy4s.Blob to fs2.Stream, to avoid performance degradation in Ember (see [#1609](https://github.com/disneystreaming/smithy4s/pull/1609))
* Adds utility types for working with endpoint handlers (see [#1612](https://github.com/disneystreaming/smithy4s/pull/1612))
* Add a more informative error message for repeated namespaces (see [#1608](https://github.com/disneystreaming/smithy4s/pull/1608)).
* Adds `com.disneystreaming.smithy4s:smithy4s-protocol` dependency to the generation of `smithy-build.json` in the `smithy4sUpdateLSPConfig` tasks of the codegen plugins (see [#1610](https://github.com/disneystreaming/smithy4s/pull/1610)).
* Fix for the lenient union decoding [bug](https://github.com/disneystreaming/smithy4s/issues/1617) (see[#1620](https://github.com/disneystreaming/smithy4s/pull/1620)).

# 0.18.25

* Add A flag to allow for numerics to be decoded from JSON strings (in smithy4s-json).
* Fixes issues in which applications of some Smithy traits would be incorrectly rendered in Scala code (see [#1602](https://github.com/disneystreaming/smithy4s/pull/1602)).
* Fixes an issue in which refinements wouldn't work on custom simple shapes (newtypes) (see [#1595](https://github.com/disneystreaming/smithy4s/pull/1595))
* Fixes a regression from 0.18.4 which incorrectly rendered default values for certain types (see [#1593](https://github.com/disneystreaming/smithy4s/pull/1593))
* Fixes an issue in which union members targetting Unit would fail to compile when used as traits (see [#1600](https://github.com/disneystreaming/smithy4s/pull/1600)).
* Make the `transform` method in generated `*Gen` algebras final. This should make it possible to derive e.g. `FunctorK` instances in cats-tagless automatically (see [#1588](https://github.com/disneystreaming/smithy4s/pull/1588)).
* Fixes commons.toKebabCase() sometimes drops the first letter (see [#1603](https://github.com/disneystreaming/smithy4s/pull/1603)).

# 0.18.24

* Adds missing nanoseconds in Document encoding of EPOCH_SECOND timestamps
* Add support for `alloy#jsonUnknown`, allowing structures to capture unknown JSON fields in one of their members.
* Add `getMessage` implementation in `Smithy4sThrowable` which will be overridden in cases where the error structure contains a message field, but otherwise will be used to prevent a useless `null` result when `getMessage` is called.

# 0.18.23

## Validated newtypes [#1454](https://github.com/disneystreaming/smithy4s/pull/1454)

Add support for rendering constrained newtypes over Smithy primitives as validated newtypes. These types now have an `apply` method which returns either an error or a validated value.

# 0.18.22

* Add support for `@default` for `Timestamp` fields in https://github.com/disneystreaming/smithy4s/pull/1557

# 0.18.21

## Documentation fix

* Addition of a new `@scalaImport` trait to provide a mechanism to add additional imports to the generated code. Read the new [docs](https://disneystreaming.github.io/smithy4s/docs/codegen/customisation/scala-imports) for more info (see https://github.com/disneystreaming/smithy4s/pull/1550).
* Added support for parsing timestamps without seconds in https://github.com/disneystreaming/smithy4s/pull/1553.

# 0.18.20

* Change semantics of `Blob.equals` - Blobs do not take underlying type into consideration, just bytes in https://github.com/disneystreaming/smithy4s/pull/1526

# 0.18.19 - binary-breaking changes in `core`

**WARNING**: This release includes binary-breaking changes in the `core` module. This is indirectly caused by an upstream change in [smithy-lang/smithy](https://github.com/smithy-lang/smithy/).

In the vast majority of applications using Smithy4s, it will not cause runtime issues. However, in the unlikely event that you have custom interpreters that query the `.breakingChanges` field of a `Trait` hint, or have that field populated by a non-stdlib trait/hint, you'll have to ensure that all the libraries pulled by your application are compiled against smithy4s 0.18.19 or above.

In sbt, you can check what versions of smithy4s are used by your dependencies using the `whatDependsOn` task.

We apologize for the inconvenience.

## Changes

* `smithy4sUpdateLSPConfig`: Replace `imports` with `sources` to be more in line with idiomatic smithy-build config in https://github.com/disneystreaming/smithy4s/pull/1518 (see https://github.com/disneystreaming/smithy4s/issues/1459)
* Update smithy: 1.45.0 to 1.49.0 (binary breaking) in https://github.com/disneystreaming/smithy4s/pull/1485
* Rendered type aliases are now sorted alphabetically in https://github.com/disneystreaming/smithy4s/pull/1523
* Add handlers construct to facilitate the decoupling of operation implementations in https://github.com/disneystreaming/smithy4s/pull/1522
* Improve cache in code generation (sbt) in https://github.com/disneystreaming/smithy4s/pull/1499

# 0.18.18

* Fix an issue in the ADT trait validators that would sometimes fail validation while they shouldn't. https://github.com/disneystreaming/smithy4s/pull/1514

# 0.18.17

* Constraints applied to list or map members are now correctly rendered in the generated code.
* Makes the json decoding of tagged-unions lenient for AWS
* Fix an issue with duplicated entries in generated smithy-build.json file (#1491)
* Add support for passing custom OpenAPI config via a `smithy-build.json` file
* Fix a bug when using `adt` with mixins, see #1457

# 0.18.16

* Fixes bug leading to refined case-class fields being rendered with default values of the wrong type
* Adds a `smithy4s-protobuf` module, containing derivation logic for protobuf codecs. See https://github.com/disneystreaming/smithy4s/pull/1455
* Add support for converting smithy4s services and schemas to smithy models
* Add `smithy4s.meta#only` annotation allowing to filter operations in
services, intended to reduce the amount of code generated from AWS specs

# 0.18.15

* Add support for injecting endpoint-specific middlewares in AWS clients
* Fixes a bug in the parsing of AWS credentials files

# 0.18.14

* Add support for decoding Document representations of untagged unions
* Update aws-http4s clients using json to have a maxArity of Int.MaxValue

# 0.18.13

* Enable generation of protobuf specifications from smithy specifications.
* modify logic to guarantee that rendered and dynamic enum values respect the ordering from the specification.

# 0.18.12

* fix issue where schemas for fields of generated big structs (over 22 fields in size) would not be ordered correctly

# 0.18.11

* smithy4s Structure schemas are now retaining the original order of fields, as per the specification.
* Added a utility method, `Schema.transformTransitivelyK`, to help in recursively transforming schemas.
In addition, the semantics of `transformHintsTransitively` have been changed: the transformation no longer modifies the hints on the result of the `total` function.
* smithy4s-core now contains the generated code for the alloy.proto namespace

# 0.18.10

* Bumps alloy to 0.3.1. This is required as otherwise the `alloy#nullable` hints get filtered out when using SimpleRestJsonBuilder.

# 0.18.9

* Fix bug that would lead to special characters being escaped in XML attributes, which are already quoted
* Generalise implementation of `@httpResponseCode` to later allow for its use in error responses.
* Fix in Bijection#identity which caused and infinite recursion, fixed in [1401](https://github.com/disneystreaming/smithy4s/pull/1401)
* Adds a `Field#addHints(hints: Hints)` method
* Adds a `Hints.dynamic(bindings: (String, Document)*)` hints creation method
* Adds a `smithy4s.Document.syntax` object, the contents of which can be imported to facilitate the instantiation of documents.

* Added support for `@nullable` on fields, to allow absent values to be handled differently from explicit null

# 0.18.8

* Fix collision avoidance algorithm to cover Scala 3 keywords

# 0.18.7

* Added support for `@httpResponseCode` on newtypes (integer shapes that aren't exactly `smithy.api#Integer`), as well as refinements (e.g. ints with a `@range` constraint).

# 0.18.6

* If a Smithy trait, being a structure shape, had a Scala keyword in its member names, compilation of the generated would fail. In addition, enumeration values that matched a known keyword would have their name erroneously escaped with an underscore in the string literal.
These are now fixed in [#1344](https://github.com/disneystreaming/smithy4s/pull/1344).

* Smithy4s specific logic to extract manifest from jars should not run on jar. Fixed in [#1351](https://github.com/disneystreaming/smithy4s/pull/1351).

* In some concurrent scenarios, especially those of concurrent initialization of objects (e.g. tests), your application would previously be at risk of deadlocking due to [#537](https://github.com/disneystreaming/smithy4s/issues/537). This is now fixed by suspending evaluation of hints in companion objects using the `.lazily` construct: see [#1326](https://github.com/disneystreaming/smithy4s/pull/1326).

* Allow to configure how the default values (and nulls for optional fields) are rendered. Fixed in [#1315](https://github.com/disneystreaming/smithy4s/pull/1315)

# 0.18.5

* When encoding to `application/x-www-form-urlencoded`, omit optional fields set to the field's default value.

# 0.18.4

* Changes the behaviour of `Field#getUnlessDefault` and `Field#foreachUnlessDefault` to always take the value into consideration when the `smithy.api#required` trait
is present on the field. This leads to field values being always serialised even when their values match their defaults, as this abides by least-surprise-principle.

* Fix sbt `smithy4sUpdateLSPConfig` and mill `smithy4s.codegen.LSP/updateConfig` rendering of repositories.


# 0.18.3

* Support constraint traits on members targeting enums

Although it's weird to allow it, it is actually supported in Smithy.

* Tweak operation schema `*Input` and `*Output` functions

Some schema visitor will adjust their behaviour if a shape is the input or the output of an operation. For this reason we have a `InputOutput` class with a `Input` and `Output` hint that you can add to schemas to adjust the behaviour. `OperationSchema` has functions to work on input schemas and output schemas of an operation. This change makes these functions automatically add the relevant hint.

* OptionDefaultVisitor supports bijection

When the schema for the member of a structure is a bijection, and the structure is meant to be decoded from metadata (like http headers), optionality was disregarded. This was making optional member required when decoding.

* Fixing AwsInstanceMetadata codec in [#1266](https://github.com/disneystreaming/smithy4s/pull/1266)

Resolves an issue in which AWS credentials would be decoded using the wrong timestamp format, affecting AWS clients on EC2/ECS.

* Render explicit type annotations for some methods that were missing them in [#1272](https://github.com/disneystreaming/smithy4s/pull/1272)

This resolves a problem in which type inference would have different results between Scala 2.13 and 3.x, causing an error on Scala 2.13 under the `-Xsource:3` flag.

* Override `toString` on error shapes

Default `toString` implementation on `Throwable` prints the class name, instead, we decided to rely on a custom `toString` implementation.

# 0.18.2

## Expose UrlForm.parse and UrlFormDecodeError

In 0.18.0, support was added for `application/x-www-form-urlencoded` data. But, many of its related constructs were private, they are now public for users to access them directly.
https://github.com/disneystreaming/smithy4s/pull/1254


# 0.18.1

## Open enum support in Dynamic module

In 0.18.0, support was added for [open enums](https://disneystreaming.github.io/smithy4s/docs/codegen/customisation/open-enums) in smithy4s-generated code. This release extends that support to runtime (dynamic) schemas.

## Fixed a bug preventing a model pre-processor from being exercised

This model-preprocessor aims at removing constraints from output types in AWS specs (as AWS doesn't seem to respect said constraints)
https://github.com/disneystreaming/smithy4s/pull/1251

# 0.18.0

## Behavioural changes

The default timestamp format in Json serialisation is now `EPOCH_SECONDS`. This change is motivated by a desire to align with AWS and to improve
our compatibility with their tooling. Timestamps shapes (or members pointing to timestamp shapes) now will need to be annotated with `@timestampFormat("DATE_TIME")`
in order to retrieve the previous behaviour.

## Significant rewrite of the abstractions.

The abstractions that power smithy4s have been overhauled to facilitate integration with other protocols than simpleRestJson and other http libraries than http4s.
Many levels of the library has been impacted in significant ways, which is likely to break a great many third-party integrations. The amount of breaking
changes is too large to list exhaustively, therefore only a highlight is provided in this changelog.

* `smithy4s.schema.Field` is no longer a GADT differentiating from required/optional fields. There is now a `smithy4s.schema.Schema.OptionSchema` GADT member instead, which was required to support some traits.
* `smithy4s.schema.Schema.UnionSchema` now references an ordinal function, as opposed to the previous dispatch function.
* `smithy4s.Endpoint` now contains a `smithy4s.schema.OperationSchema`, which is a construct gathering all schemas related to an operation.
* `smithy4s.Service` now allows to get an ordinal value out of a reified operation, thus making it easier to dispatch it to the correct handler.
* `smithy4s.Service` now contains some methods for instantiation of services from an endpoint compilers.
* Two new packages in `core` have appeared : `smithy4s.server` and `smithy4s.client`, each containing protocol-agnostic constructs that aim at taking care of some of the complexity of integrating libraries/protocols with smithy4s.
* A `smithy4s.capability.MonadThrowLike` and `smith4s.capability.Zipper` types have been created, unlocking the writing of generic functions that benefits integrations
with various third-party libraries.
* `smithy4s.http.HttpRequest` and `smithy4s.http.HttpResponse` types have been created.
* `smithy4s.http.HttpUnaryClientCodecs` and `smithy4s.http.HttpUnaryServerCodecs` are new constructs that aim at facilitating the integration of http-protocols. In particular, they take care of a fair amount of complexity related to handling `smithy.api#http*` traits (including the reconciliation of data coming from http metadata and http bodies).
* Overall, the amount of code in the `smithy4s-http4s` module has drastically diminished, as the constructs necessary for the generalisation of the http-related logic have been created. We (maintainers) love http4s, and are not planning on publicly maintaining any other integration, but we are responsible for other integrations in our work ecosystem. Therefore, generalising what we can makes our jobs easier, but also should allow for third parties to have an easier time integrating their http-libraries of choice with Smithy4s.

### Highlight : schema partitioning

The most ground-breaking change of 0.18, which is crucial for how things are now implemented, is the addition of a `smithy4s.schema.SchemaPartition` utility that allow to split schemas into sub-schemas that each take care of the subset of the data. This mechanism allows to completely decouple the (de)serialisation of http bodies from the decoding of http metadata. This means, for instance, that JSON serialisation no longer has to be aware of traits such as `httpHeader`, `httpQuery`, `httpLabel`. This greatly facilitates the integration of other serialisation technologies (XML, URL Form, etc) as these no longer has to contain convoluted logic related to which fields should be skipped during (de)-serialisation.

As a result, the **smithy4s-json** module has been rewritten. In particular, the code it contains is now held in the `smithy4s.json` package, since it is no longer coupled with http-semantics. The `smithy4s.json.Json` object has also been created to provide high-level methods facilitating the encoding/decoding of generated types into json, which is helpful for a number of usecases that fall out of the server/client bindings.

## Features

### AWS SDK support.

Smithy4s' coverage of the AWS protocols has increased drastically. Now, the vast majority of services and operations are supported. This does mean that Smithy4s can effectively be used as a cross-platform AWS SDK (with caveats), delegating to `http4s` for transport.

The Smithy4s build plugins now also come with utilities to facilitate the code-generation from AWS service specifications.

Please refer yourself to the relevant [documentation page](https://disneystreaming.github.io/smithy4s/docs/protocols/aws/aws).

### Build plugins

Smithy has support in IDE via the smithy-language-server. The language server uses a configuration file to understand your project. In 0.18, our build plugins for `sbt` and `mill` can generate that configuration file for you. Use the following commands depending on the build tool you use, for `sbt`: `sbt smithy4sUpdateLSPConfig` and for `mill`: `mill smithy4s.codegen.LSP/updateConfig`.


### Mill

The `mill` plugin is build for version `0.11.0`. The changes to the API are solely results of this migration.

The most important migration bits:

1. Change from `def smithy4sInputDirs: mill.define.Sources` to `def smithy4sInputDirs: mill.define.Target[Seq[PathRef]]`
2. Change from `def manifest: T[mill.modules.Jvm.JarManifest]` to `def manifest: T[mill.api.JarManifest]`
3. Change from `def smithy4sAllExternalDependencies: T[Agg[Dep]]` to `def smithy4sAllExternalDependencies: T[Agg[BoundDep]]`

### Cats Module

Addition of a cats module to contain `SchemaVisitor` implementations of commonly-used cats typeclasses. Currently included are `cats.Show` and `cats.Hash` (note that `cats.Eq` is provided by the `cats.Hash` implementation).

See https://github.com/disneystreaming/smithy4s/pull/921

### Structure Patterns

Allows for marking string types with the `alloy#structurePattern` trait. This trait indicates that a given pattern, with parameters, applies to a given string and that this string should
actually be parsed into a structure where the members of the structure are derived from the parameters in the string pattern.

See https://github.com/disneystreaming/smithy4s/pull/942

### Non-Orphan Typeclass Instances

Allows creating implicit typeclass instances in the companion objects in the smithy4s-generated code. This is useful for creating instances of
typeclasses such as `cats.Show`, `cats.Eq` or any others you may be using.

See https://github.com/disneystreaming/smithy4s/pull/912

### smithy4s.Blob

`smithy4s.ByteArray` has been deprecated in favor of `smithy4s.Blob`. This new type is more flexible, in that it can be backed by byte arrays and byte buffers alike.
Additionally, it allows for O(1) concatenation. This change is motivated by a desire to ease integration with third party libraries whilst reducing the need of copies of binary data.

### Smithy4s Optics Instances

When the smithy4sRenderOptics setting is enabled, Lenses and Prisms will be rendered in the companion objects of the generated code when appropriate.

See https://github.com/disneystreaming/smithy4s/pull/1103

### Open Enumerations

Introduces alternative code generation for enums and intEnums when they are marked with the `alloy#openEnum` trait.

See https://github.com/disneystreaming/smithy4s/pull/1137

### Union Projections and Visitors

Added convenient methods for working with unions including projectors for each union alternative and a visitor in union companion objects that can be passed to each union's new `accept` method.

See https://github.com/disneystreaming/smithy4s/pull/1144

### Sparse collections

The `sparse` trait is now supported, allowing for the modelling of collections with null values. Its presence leads to the code-generation of `List[Option[A]]` and `Map[String, Option[A]]`.

See https://github.com/disneystreaming/smithy4s/pull/993

### Xml support

The `smithy4s-xml` now exists, containing utilities to parse XML blobs into the generated data classes, and render XML from the generated data classes. This serde logic abides by the rules described in the the official [smithy documentation](https://smithy.io/2.0/spec/protocol-traits.html?highlight=xml#xml-bindings).

### application/x-www-form-urlencoded support

The `smithy4s-core` now contains utilities to parse [application/x-www-form-urlencoded](https://developer.mozilla.org/en-US/docs/Web/HTTP/Methods/POST) payloads into the generated data classes, and render those payloads same payloads the generated data classes. This encoding allows for a few customisation, driven by [alloy traits](https://github.com/disneystreaming/alloy#alloyurlformflattened).

See https://github.com/disneystreaming/smithy4s/pull/1113

# 0.17.20

* Add empty line separating generated case classes from their companion objects in [#1175](https://github.com/disneystreaming/smithy4s/pull/1175)

# 0.17.19

This release brings in a smithy-model update, which resolves some issues that would've prevented code generation from succeeding. [#1164](https://github.com/disneystreaming/smithy4s/pull/1164)

# 0.17.18

Fixes a `ClassCastException` in document encoding in [#1161](https://github.com/disneystreaming/smithy4s/pull/1161)

# 0.17.17

More permissive test for HEAD requests in [#1157](https://github.com/disneystreaming/smithy4s/pull/1157)

# 0.17.16

Fixes a bug where HEAD responses contained an empty {} in the body (where there should be no body present). [#1149](https://github.com/disneystreaming/smithy4s/pull/1149)

# 0.17.15

Updates to fix compile errors when intEnum shapes are used as traits. [#1139](https://github.com/disneystreaming/smithy4s/pull/1139)

# 0.17.14

* Only transform AWS shapes named after standard shapes in [#1127](https://github.com/disneystreaming/smithy4s/pull/1127)
* Fixes AWS AwsStandardTypesTransformer bug by in [1129](https://github.com/disneystreaming/smithy4s/pull/1129)

# 0.17.13

* Backports Service interpreter logic introduced in [#908](https://github.com/disneystreaming/smithy4s/pull/908).
* Fixes rendering of deprecated annotations in mixins in [#1123](https://github.com/disneystreaming/smithy4s/pull/1123)

# 0.17.12

* Remove reserved types in https://github.com/disneystreaming/smithy4s/pull/1052

Remove a legacy mechanism of dealing with name conflicts in generated types. Fixes [#1051](https://github.com/disneystreaming/smithy4s/issues/1051)

* Flatten AWS newtypes in https://github.com/disneystreaming/smithy4s/pull/1110

Adjusts the rendering of Smithy shapes from AWS specs, as it would've often been inconvenient due to the change above.

* Bump webjar dependency to 0.47 in https://github.com/disneystreaming/smithy4s/pull/1100

Updates a previously frozen dependency to alleviate potential security issues.

# 0.17.11

This is mostly a bugfix and cleanup release.

* [aws] Keep casing in file credential provider in https://github.com/disneystreaming/smithy4s/pull/1076

Resolves a case-sensitivity issue in the file-based AWS credentials provider.

* Deprecate `ClientBuilder.use`, add `.make` in https://github.com/disneystreaming/smithy4s/pull/1073

Deprecates a method - the migration path would be just to move to another one with the same shape.

* Error transformations as middleware in https://github.com/disneystreaming/smithy4s/pull/1084

Changes the error transformation logic in the http4s servers so that it's implemented using the (public) per-endpoint middleware construct.

# 0.17.10

* Revert original behavior where middleware get all errors in https://github.com/disneystreaming/smithy4s/pull/1034

This change adds a fix for an accidental behavior change around error handling/capture in middlewares.

## Other changes

* Adding a comment in flatMapErrors in https://github.com/disneystreaming/smithy4s/pull/1030

# 0.17.9

* Update smithy-model to 1.31.0, alloy to 0.2.2 in https://github.com/disneystreaming/smithy4s/pull/1022

# 0.17.8

* backport of [improve: fallback unspecified members of deprecated trait to N/A] in https://github.com/disneystreaming/smithy4s/pull/989
* Dynamic module guide in https://github.com/disneystreaming/smithy4s/pull/960
* Add an option to encode missing fields as nulls in https://github.com/disneystreaming/smithy4s/pull/995

# 0.17.7

Make sure error handling logic in routing is applied before and after middleware application .

* Add course link to learning resources in https://github.com/disneystreaming/smithy4s/pull/965
* Http4s: pre- and post-error handling middleware in https://github.com/disneystreaming/smithy4s/pull/877

# 0.17.6

This release is backward binary-compatible with the previous releases from the 0.17.x lineage.

## Bug fixes

* Fixes a [bug](https://github.com/disneystreaming/smithy4s/pull/898) related to swagger-ui redirects that would occur with empty paths.
* Fixes a [bug](https://github.com/disneystreaming/smithy4s/pull/904) related to the undocumented "dynamic" module not respecting the order of fields specified in smithy models

# 0.17.5

This release is backward binary-compatible with the previous releases from the 0.17.x lineage.
However, the generated code produced by this version is not entirely source-compatible with the previous version.
More info below.

## Possible breaking changes

This version introduces changes in how the code is rendered that may result in some breakage in userland. We've
carefully architected the changes to reduce the likelihood of breakage happening.

A number of constructs are now rendered not in the companion object of the generated service, but rather in the companion
object of the reified operation type. These constructs include the error types that get generated by operations.

This change has been performed in order to eliminate the risk of collision between the generated types and some type
members present in the `smithy4s.Service` interface. This collision, when it happened, was making the code impossible to
compile.

In order to reduce breakage around the error types (which are likely to be used in userland), we have decided to generate
aliases at the location where they used to live. The generated code should not break source compatibility in the large
majority of usage of Smithy4s.

A small minority of users may have to change how they access the generated constructs they may have depended on. **This is unlikely**,
as the constructs in question are used internally by interpreters via interfaces that haven't changed, and they are not constructs
that are advertised in our documentation. We only expect some possible breakage in advanced usage performed by a handful of
people.

See:
* https://github.com/disneystreaming/smithy4s/pull/859
* https://github.com/disneystreaming/smithy4s/pull/848
* https://github.com/disneystreaming/smithy4s/pull/847

## Behavioural changes

### Adjust encoding/decoding HTTP query parameters

Changed the handling of the `httpQueryParams` (plural) trait so that possible `httpQuery`-annotated fields do not take priority
over it **during decoding**. This means that `httpQueryParams` receive the whole set of query parameters, which may induce duplication
with the value contained by overlapping `httpQuery`-annotated fields.

On the encoding side, the behaviour is that `httpQuery` fields have priority over `httpQueryParams` fields.

This is a more faithful implementation of [the spec](https://smithy.io/2.0/spec/http-bindings.html?highlight=httpquery#httpqueryparams-trait).

See https://github.com/disneystreaming/smithy4s/pull/827


## Improvements

### Validate model for codegen after transformations

Adds logic to validate the model after pre-processing model transformations (before the code-generation)

See https://github.com/disneystreaming/smithy4s/pull/821

### Support time zones in `DATE_TIME` parsing

AWS has changed the Smithy specification of the `DATE_TIME` timestamp format to precise that numeric offsets should be handled.
This is now the case.

See https://github.com/disneystreaming/smithy4s/pull/844

### Dynamic: Add `metadata` method

The currently undocumented `dynamic` module has received an improvement allowing to access the metadata
of the loaded models via its platform-agnostic interface.

See https://github.com/disneystreaming/smithy4s/pull/823


## Bug fixes

### Http4s client body

Empty bodies are now correctly using the built-in `withEmptyBody` of Http4s, which correctly removes
the `Content-Type` header from the request upon usage. This solves issues when Smithy4s is being called
(or calling) strict clients/servers that check this type of thing.

See https://github.com/disneystreaming/smithy4s/pull/826

### Handle NaN and Infinity in AWS JSON codecs

The AWS Json protocols specify that `NaN`, `Infinity` and `-Infinity` are valid values for `Double` and `Float` types.
This is now handled.

See https://github.com/disneystreaming/smithy4s/pull/822

### Better handling of special characters when loading Smithy models from dependencies

A bug was preventing dependencies that would have special characters in their absolute paths to be loaded successfully.
This is now fixed.

See https://github.com/disneystreaming/smithy4s/pull/850

### Http4s client: Support `Byte` parameters in paths

`Byte` fields are now correctly supported when used by an `httpLabel` member.

See https://github.com/disneystreaming/smithy4s/pull/819

# 0.17.4

This release is backward binary-compatible with the previous releases from the 0.17.x lineage.

## Improvements

### More efficient Json parsing of ArraySeq

See https://github.com/disneystreaming/smithy4s/pull/806

### Fix parsing logic of AWS credentials file to allow for comments

See https://github.com/disneystreaming/smithy4s/pull/811

### Add documentation on how to point AWS clients to local environments

See https://github.com/disneystreaming/smithy4s/pull/812

# 0.17.3

This release is backward binary-compatible with the previous releases from the 0.17.x lineage.

## User-facing features

### Addition of an new `@adt` trait to streamline the inlining of structures as sealed-trait members

Under certain conditions, it is now possible to annotate union shapes with `@adt`, which has the effect of inlining
all the structure shapes under it directly in the companion object of the union, as opposed to create `Case`-suffixed
wrappers. Additionally, when a union is annotated with `@adt`, the intersection of mixin shapes that are applied to every member of the union is now used as Scala-level mixin traits. This facilitates object-oriented usage of Smithy4s.

Read the new docs for more info.

See https://github.com/disneystreaming/smithy4s/pull/787

### Scaladoc now gets generated

Smithy `@documentation` traits (which has syntactic sugar in the form of triple-slashes-prefixed comments) is now used to generate Scaladoc above the relevant data-types, interfaces and methods that get generated in Smithy4s.

https://github.com/disneystreaming/smithy4s/pull/731

Thank you @zetashift for this awesome contribution and @msosnicki for this valuable contribution !

### Scala 3 wildcards now get generated when relevant.

Under conditions which should automatically be propagated from the build-tool to the code-generation,
Scala 3 wildcards now get generated instead of Scala 2 wildcards. This makes user experience better on
Scala 3, as syntax deprecation warnings will no longer be issued.

Thank you @albertpchen for this awesome contribution !

See https://github.com/disneystreaming/smithy4s/pull/736

### Simpler AWS clients

It is now possible to directly instantiate AWS clients against a Monadic context, which makes for a better
UX when calling unary request/response operations. When using that mode, stream operations being called
such clients will fail with a raised exception.

See https://github.com/disneystreaming/smithy4s/pull/744

### AWS config file credentials providers

It is now possible to load credentials from an AWS-compliant configuration file (typically found under ~/.aws/credentials).
This is wired by default in the clients, and has lower precedence than the other providers.

### Improve docs

We've improved and added new sections to the documentation, in particular around AWS SDK usage and model pre-processing.
## Bug fixes

### Null default value traits are now correctly handled

The default trait allows for not setting a value. Now, the absence of value (ie null) in the
default trait at the smithy level translates to the correct "zero" value of the target type.

See https://github.com/disneystreaming/smithy4s/pull/782

### Decoding Document.DNull to Optional fields now works correctly

Null documents were not being decoded as `None`, but rather were leading to decoding failures
when decoding data types from `smithy4s.Document`

See https://github.com/disneystreaming/smithy4s/pull/725

### Fix the JS source-map URI

The URI was previously using the wrong relative path

See https://github.com/disneystreaming/smithy4s/pull/740

### Traits applied on collection members now leads to hints being correctly generated

See https://github.com/disneystreaming/smithy4s/pull/769

### Defaults are not ignored in refinements

Loading a smithy 1.0 model with smithy 2.0 tooling (which Smithy4s uses) leads to the automatic
addition of "default" traits on some shapes and members. When combined with refinements, this had
the side effect of treating the refined type as required when it should be in fact optional.
It's all the more confusing that there is no mechanism in place to reconcile refinement logic,
with default values, as refinement logic is expressed in run-time code whereas default value validation
is expressed in build-time code.

See https://github.com/disneystreaming/smithy4s/pull/795

## Other notable changes

### Performance improvements of the json parsing logic

Yet another awesome contribution from @plokhotnyuk to shave allocations off the Json parsing logic, leading
to performance improvements.

See https://github.com/disneystreaming/smithy4s/pull/764

### Compliance tests

Our implementation of our `alloy#simpleRestJson` protocol is now derived automatically from test specifications
written in [Smithy itself](https://github.com/disneystreaming/alloy/tree/main/modules/protocol-tests/resources/META-INF/smithy)

See:
* https://github.com/disneystreaming/smithy4s/pull/715
* https://github.com/disneystreaming/smithy4s/pull/747

This also paves the road for testing our implementation of the AWS protocols using official tests, which are located
[there]

### Generic logic against smithy4s-generated enumerations is now easier to write

Some tweaks were made to the `smithy4s.Enumeration.Value` interface to allow for more generic logic using enumerations.

See https://github.com/disneystreaming/smithy4s/pull/794

# 0.17.2

This release is backward binary-compatible with the previous releases from the 0.17.x lineage.

## User-facing features

### Scala 3 unions support for operation errors

See https://github.com/disneystreaming/smithy4s/pull/707

In order to render Operation errors as Scala 3 union types, a following metadata flag needs to be added: `metadata smithy4sErrorsAsScala3Unions = true` (in any of the smithy files that are used for code generation).

### Source-mapping github paths are now automatically added during scala-js compilation

This will make it easier to run front-end debuggers on webpage build with smithy4s-issued clients

See https://github.com/disneystreaming/smithy4s/pull/706

### Addition of Transformation.apply utilty method :

it's now possible to invoke transformations more conveniently in polymorhic code, via a method in the `Transformation` companion object

See https://github.com/disneystreaming/smithy4s/pull/681

## Bug fixes

### Static query params are now handled correctly

It is now possible to define static query parameters when using the http trait :

```smithy
@http(method: "GET", uri: "/foo?bar=baz)
operation Foo {}
```

### Service interfaces now receive the set of all operations tied to resources transitively tied to the service

For instance, when running the code-generator, the `Library` interface will now receive a `getBook` method, which
wasn't previously the case

```smithy
service Library {
  resources: [Book]
}

resource Book {
  read: GetBook
}

@readonly
operation GetBook {
}
```

### Other fixes and improvements :

See https://github.com/disneystreaming/smithy4s/pull/689

* Various codegen fixes and improvements  by @Baccata in https://github.com/disneystreaming/smithy4s/pull/677
* fix for timestamp format issue for aws tests by @yisraelU in https://github.com/disneystreaming/smithy4s/pull/675
* Make whitespace around colons consistent by @kubukoz in https://github.com/disneystreaming/smithy4s/pull/682
* Add resource operations to generated service by @Baccata in https://github.com/disneystreaming/smithy4s/pull/686
* fix path segment parsing when suffixed with query by @yisraelU in https://github.com/disneystreaming/smithy4s/pull/689
* Compliancetests fixes improvements by @yisraelU in https://github.com/disneystreaming/smithy4s/pull/680
* restructured timeout call and attemptNarrow by @yisraelU in https://github.com/disneystreaming/smithy4s/pull/708
* [compliance tests] addresses timeouts on the server side  by @yisraelU in https://github.com/disneystreaming/smithy4s/pull/712
* Fix ShapeId.parse not working for valid shapes by @kubukoz in https://github.com/disneystreaming/smithy4s/pull/714
* codegen cli should use a non-zero exit code when failing by @daddykotex in https://github.com/disneystreaming/smithy4s/pull/713



# 0.17.0

This 0.17.0 release of Smithy4s brings a number of improvements on the abstractions implemented by the generated code, in particular in terms of flexibility and user experience.

This release also aims at bringing inter-operability with other tools and projects that Disney Streaming is putting forward to reinforce the Smithy ecosystem, such as [smithy-translate](https://github.com/disneystreaming/smithy-translate/) and [alloy](https://github.com/disneystreaming/alloy).

In order to achieve these improvements, we've had to break a number of things at different levels. This release is therefore neither source nor binary compatible with the previous ones, and also forces the user to update their Smithy specifications.

## Breaking changes

### Smithy-level breaking changes

See https://github.com/disneystreaming/smithy4s/pull/561

The Smithy shapes that were previously residing under `smithy4s.api` namespace have moved to the `alloy` namespace. Alloy is a standalone library containing Smithy shapes and validators, defined [here](https://github.com/disneystreaming/alloy).

The reason for us to bring this change is to have a language specific location to define shapes that are relevant to the protocols/runtime-behaviours we're putting forward, that could be used by tooling working with other languages than Scala. It was important for us to lose the `4s` suffix, which is short for `for Scala`.

This change implies, for instance, that any use of `smithy4s.api#simpleRestJson` in your specification will have to be replaced by `alloy#simpleRestJson`.

Note that this change, in use cases that follow our documentation, should have no visible effect in the Scala code.

### Build-plugins breaking changes (SBT/mill)

#### Multiple input directories

See https://github.com/disneystreaming/smithy4s/pull/587

The `smithy4sInputDir` setting/task in SBT/mill has been replaced by `smithy4sInputDirs`, allowing the user to set several directories where the plugins should look for Smithy files.

#### Change in smithy-library dependency resolution

See https://github.com/disneystreaming/smithy4s/pull/607

We've changed the smithy-sharing mechanism to do two things:

1. By default, any dependency declared "normally" in SBT or mill, by means or `libraryDepedencies ++=` or `def ivyDeps`, will be inspected for Smithy files after being resolved. This means that, for instance, if your application has a runtime dependency on a library that was built with Smithy4s and contains Smithy files, your local specs can use the code defined in these Smithy files to create or annotate new shapes. You no longer need to declare those using `% Smithy4s` or `def smithy4sIvyDeps`: these are now reserved for libraries containing Smithy files that you **do not want your application's runtime to depend on**.
2. Libraries built by Smithy4s automatically track the dependencies that they used during their own code-generation, by storing some metadata in their Jar's manifests. By default, the Smithy4s plugins will also pull those dependencies (which will have been declared upstream using `% Smithy4s` in SBT or `def smithy4sIvyDeps` in mill), for your project's code generation. This facilitates the transitivity of specification-holding artifacts. This mechanism is used, for instance, to communicate to users projects the fact that Smithy4s depends on shapes that are defined in the [alloy](https://github.com/disneystreaming/alloy) library, and that these shapes should be made available to user projects, without impacting the user's application runtime, and without requiring any setup from the user.

### Normal-usage breaking changes in the generated code

See https://github.com/disneystreaming/smithy4s/pull/599

Depending on your setup, it may be a breaking change, but `@deprecated` Smithy-traits now translate to the `@deprectated` Scala annotation in the generated code. For instance, if you used `@enum` heavily, you'll probably deprecation warnings in your console when compiling. Depending on your `scalacOptions`, it is possible that these warnings turn into errors. If you want to silence these particular errors while upgrading, you can do the following:

```sbt
scalacOptions ++= Seq(
  "-Wconf:msg=object Enum in package api is deprecated:silent",
  "-Wconf:msg=type Enum in package api is deprecated:silent",
  // for Scala 3
  "-Wconf:msg=object Enum in package smithy.api is deprecated:silent",
  "-Wconf:msg=type Enum in package smithy.api is deprecated:silent"
)
```

### Normal-usage source breaking changes

See https://github.com/disneystreaming/smithy4s/pull/569

If you use Smithy4s in the ways that were previously advertised in the documentation, you may have to perform some small adjustments.

In particular, the `simpleRestJson` extension method that was added to implementations of service-interfaces generated by Smithy4s is now removed, in favour of the `SimpleRestJsonBuilder` construct (which now works for any `service` Smithy shape that will have been annotated with `alloy#simpleRestJson`).

Additionally, some methods that were deprecated in 0.16.x releases [have been removed](https://github.com/disneystreaming/smithy4s/pull/589).

### Advanced usage breaking changes

The abstractions that the generated code implements and that the runtime interpreters use have undergone some massive changes.

Non-exhaustive list of symbol renames :

| old                               | new                               |
| --------------------------------- | --------------------------------- |
| smithy4s.Monadic                  | smithy4s.kinds.FunctorAlgebra     |
| smithy4s.Interpreter              | smithy4s.kinds.FunctorInterpreter |
| smithy4s.Service#asTransformation | toPolyFunction                    |
| smithy4s.Service#transform        | fromPolyFunction                  |
| smithy4s.PolyFunction             | smithy4s.kinds.PolyFunction       |
| smithy4s.Transformation           | smithy4s.kinds.PolyFunction5      |
| smithy4s.GenLift[F]#λ             | smithy4s.kinds.Kind1[F]#toKind5   |

#### Unification of the natural-transformations/polymorphic functions.

* Smithy4s makes a lot of use of polymorphic functions of various kinds. Those are now code-generated (see the `project/Boilerplate.scala` file) to ensure the consistency of the various ways they are being used. This means that `smithy4s.PolyFunction` has moved to `smithy4s.kinds.PolyFunction`, and that the previous `smithy4s.Transformation` is now `smithy4s.kinds.PolyFunction5`. This decision ripples in the `smithy4s.Service` interface, which now sports `toPolyFunction` and `fromPolyFunction` methods, allowing to turn a finally-encoded implementation into a final one. `smithy4s.kinds.PolyFunction2` is also a thing, and may be used in bi-functor contexts.
* `kind`-specific types were created to facilitate the "lift" of constructs to the right kinds. For instance, when inspecting the internals of this library, you might see things like `Kind1[IO]#toKind5` where it was previously `GenLift[IO]#λ`. We're hoping to convey meaning better, although this code is definitely still not trivial (and never will).
* `smithy4s.Transformation` is now a typeclass-like construct, which expresses the fact that a construct can be applied like a function. This construct is used by the `transform` method that is generated on service interfaces, which allows to apply custom behaviour generically on all method invocations in these interfaces.
* The `Service` interface takes a single `Alg` type parameter, the `Op` parameter has moved to type-member position, facilitating implicit search in some contexts (as well as the writing of some logic).
* A bunch of path-dependent type aliases were created in the `Service` interface.
* The `compliancetest` module has changed drastically in UX. For those not aware, this module allows to run tests written in Smithy against your own implementation of protocols. This will be useful for third-party libraries that implement `simpleRestJson` (or any other http/rest like protocol), to virtually get tests for free. We don't think this module had any users so far, but we'll slowly be porting some of our tests away from the `smithy4s` repository and into the `alloy` repository.

## User facing improvements

### Stubs

See https://github.com/disneystreaming/smithy4s/pull/595

It is now possible to quickly stub a service with a default value (`IO.stub` being a good candidate), which can be helpful for testing purposes. The resulting code looks like this :

```scala
import smithy4s.hello._
import cats.effect._
val stubbedHelloWorld: HelloWorldService[IO] = new HelloWorldService.Default[IO](IO.stub)
```

### Transformations, including bi-functors

See https://github.com/disneystreaming/smithy4s/pull/584

`smithy4s.Transformation`  has been revised to facilitate the integration with various shapes of transformations. It allows, in particular, to transform a service implementation by applying generic (but polymorphic) behaviour in all of its methods. For instance, this can be used to apply a timeout on all of the methods of a service, or retrying behaviour, etc ...

In particular, the `smithy4s.Transformation` companion object contains in particular `AbsorbError` and `SurfaceError` interfaces that developers can leverage to get their services to go from mono-functor (where all errors are treated as `Throwable`) to bi-functor (where errors are surfaced on a per-endpoint basis, forcing the developers to handle them one way or another), and vice-versa.

### Bi-functor-specialised type aliases

See https://github.com/disneystreaming/smithy4s/pull/584/files#diff-064c6fb10e5927021c4fdb928e68fd8594443b767c54bec7d3b4a424e087401bR26

The generated code now contains bi-functor-specialised `ErrorAware`type-aliases. Those, combined with the transformations described above, should make it easier to interop with Bi-functor constructs such as `EitherT` or `ZIO`.

### Endpoint Specific Middleware

See https://github.com/disneystreaming/smithy4s/pull/614

Adds the ability to have smithy4s-level middleware that is made aware of the `Server` and `Endpoint` for use in creating middleware implementations. This unlocks creating middleware that is aware of the Smithy traits (`Hints` in smithy4s) and shapes in your specification. This means the middleware can apply transformations based on traits applied in a Smithy specification and it can return error responses defined in the Smithy specification. An example of this is authentication. You are now able to create middleware that will check authentication on only the endpoints that require it AND you can return a smithy-defined error response when the authentication is not valid. See the [endpoint specific middleware guide](https://disneystreaming.github.io/smithy4s/docs/guides/endpoint-middleware) for more.


### Error Response Handling Improvements

See https://github.com/disneystreaming/smithy4s/pull/570

Streamlines and improves how error responses are mapped to their corresponding smithy4s-generated types. It now works such that IF no `X-Error-Type` header is found AND the status code doesn't map precisely to an error annotated with `@httpCode` AND exactly one error happens to have `@error("client")` without `@httpCode`, that error will be selected (provided the status code is in the 4xx range). Same for `@error("server")` and 5xx range. See the [error handling documentation](https://disneystreaming.github.io/smithy4s/docs/protocols/simple-rest-json/client#error-handling) for more.

### Support for more HTTP methods

Previously, smithy4s's `HttpEndpoint` was limited to supporting just a small subset of HTTP methods (`POST`, `GET`, `PATCH`, `PUT` and `DELETE`). This is now mitigated, and all other methods are accepted by `HttpEndpoint`, by means of an open-enumeration.

### Configurable maximum arity during Json parsing

See https://github.com/disneystreaming/smithy4s/pull/569

In order to mitigate known security problems, our json parsing logic has hard-limits over the number of elements it will parse from arrays
or maps, resulting in an error when receiving payloads with larger collections. Previously, this limit was hardcoded to 1024 elements per collection. This is now configurable, 1024 being the default.

### Polymorphic refinements

See https://github.com/disneystreaming/smithy4s/pull/649

Refinements applied on list/map shapes can now produce parameterised types. This allows, for instance, to have generic
refinements on `list` shapes that produce `cats.data.NonEmptyList` containing the same types of elements.
