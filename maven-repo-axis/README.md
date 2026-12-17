# Patched Apache Axis 1.4 for CVE-2026-90436

CVE-2026-90436 (CVSS 9.8): in Apache Axis 1.x, deserialization of an inbound
SOAP `<Fault>` whose `<detail>` carries an `<exceptionName>` element loads
the named class **with initialization** and, if a `<data>` element is also
present, instantiates it through its `String` constructor before any type
check. An unauthenticated remote caller can therefore run static
initializers / constructors of arbitrary classpath classes (e.g. Spring
`ClassPathXmlApplicationContext`) — remote code execution, reachable
pre-authentication because the fault is parsed while the engine resolves
the target service. Axis 1.x is EOL and no fixed release exists; the
upstream fix is commit `41f3b4e8d04e310ca81f86b92630ab2c11d608bd` in
`apache/axis-axis1-java`.

## What is in this directory

`axis/axis/1.4-CVE-2026-90436/axis-1.4-CVE-2026-90436.jar` is a build of the
stock `axis:axis:1.4` jar with that upstream fix backported to the 1.4
sources. Only three classes differ from the stock jar:

- `org.apache.axis.message.SOAPFaultDetailsBuilder` — loads the
  `exceptionName` class **without initializing it**
  (`ClassUtils.forName(name, false)`) and only accepts it if it is an
  `org.apache.axis.AxisFault` subtype.
- `org.apache.axis.message.SOAPFaultBuilder` — the reflective
  `String`-constructor branch in `createFault()` is gated on the fault
  class being an `AxisFault` subtype, so a non-fault class is never
  constructed.
- `org.apache.axis.utils.ClassUtils` — new `forName(String, boolean)`
  overload; the existing three-arg overload now honors its `init` flag
  (previously ignored) instead of always initializing.

The patched 1.4 sources are under `src/` (full files, license headers
retained). Legitimate custom-fault deserialization (genuine `AxisFault`
subtypes) still works. `build-patched-axis.sh` rebuilds the jar from a
stock `axis-1.4.jar` plus those sources (JDK 8, `-source/-target 1.6`).

## How the build consumes it

The root `pom.xml` declares this directory as a Maven repository
(`file://${maven.multiModuleProjectDirectory}/maven-repo-axis`), and the
modules that used `axis:axis:1.4` (`helium-webapp`, `helium-ws`,
`helium-plugin-impl`, `helium-selenium-integraciones`, `helium-selenium`)
now depend on `axis:axis:1.4-CVE-2026-90436`. The distinct version makes
sure a stale stock 1.4 jar in a developer's local repository is never used
by accident, and the deployed `helium.war` ships
`WEB-INF/lib/axis-1.4-CVE-2026-90436.jar` instead of the vulnerable jar.
Migrating the remaining Axis 1.x client/server code to Axis 2/CXF is still
the long-term recommendation; this backport closes the CVE in the
meantime.

Regression test: `helium-webapp/src/test/java/test/faults/TestFaultClassInstantiation.java`
(adapts the upstream regression test).

Note: on a clean local Maven cache, run the first build without `-o`
(offline mode refuses to consult even `file:` repositories until the
artifact is cached); subsequent offline builds work from the cache.
