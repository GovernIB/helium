#!/bin/bash
# Rebuilds axis-1.4-CVE-2026-90436.jar from the pristine Apache Axis 1.4 jar
# plus the patched sources under src/ (CVE-2026-90436 backport of upstream
# commit 41f3b4e8d04e310ca81f86b92630ab2c11d608bd applied to the 1.4 sources).
#
# Usage:  ./build-patched-axis.sh [path-to-axis-1.4.jar]
# Default axis jar: ~/.m2/repository/axis/axis/1.4/axis-1.4.jar
# Requires a JDK 8 javac (to emit 1.6 bytecode like the stock jar / helium).
set -eu

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
AXIS_JAR="${1:-$HOME/.m2/repository/axis/axis/1.4/axis-1.4.jar}"
OUT_DIR="$SCRIPT_DIR/axis/axis/1.4-CVE-2026-90436"
OUT_JAR="$OUT_DIR/axis-1.4-CVE-2026-90436.jar"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

[ -f "$AXIS_JAR" ] || { echo "stock axis-1.4.jar not found: $AXIS_JAR" >&2; exit 1; }

JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
command -v "$JAVAC" >/dev/null 2>&1 || JAVAC=javac
JAR="${JAVA_HOME:+$JAVA_HOME/bin/}jar"
command -v "$JAR" >/dev/null 2>&1 || JAR=jar

# Compile classpath: stock axis jar + the jars its sources reference,
# taken from the local Maven repository.
M2="${MAVEN_REPO:-$HOME/.m2/repository}"
CP="$AXIS_JAR"
for j in \
  "$M2/axis/axis-jaxrpc/1.4/axis-jaxrpc-1.4.jar" \
  "$M2/org/apache/axis/axis-jaxrpc/1.4/axis-jaxrpc-1.4.jar" \
  "$M2/org/apache/axis/axis-saaj/1.4/axis-saaj-1.4.jar" \
  "$M2/axis/axis-wsdl4j/1.5.1/axis-wsdl4j-1.5.1.jar" \
  "$M2/commons-logging/commons-logging/1.1.1/commons-logging-1.1.1.jar" \
  "$M2/commons-discovery/commons-discovery/0.2/commons-discovery-0.2.jar" \
  "$M2/javax/mail/mail/1.4/mail-1.4.jar" \
  "$M2/javax/activation/activation/1.1/activation-1.1.jar" \
  "$M2/javax/xml/jaxrpc-api/1.1/jaxrpc-api-1.1.jar" \
  "$M2/wsdl4j/wsdl4j/1.6.3/wsdl4j-1.6.3.jar" ; do
  [ -f "$j" ] && CP="$CP:$j"
done

mkdir -p "$WORK/classes"
"$JAVAC" -source 1.6 -target 1.6 -nowarn -cp "$CP" -d "$WORK/classes" \
  "$SCRIPT_DIR/src/org/apache/axis/message/SOAPFaultBuilder.java" \
  "$SCRIPT_DIR/src/org/apache/axis/message/SOAPFaultDetailsBuilder.java" \
  "$SCRIPT_DIR/src/org/apache/axis/utils/ClassUtils.java"

# Start from the pristine 1.4 jar and replace only the patched classes.
# (Everything else, including META-INF/MANIFEST.MF, stays byte-identical;
# zip entry timestamps differ from the stock jar, so the resulting file
# hash may differ on each rebuild while class contents are identical.)
cp "$AXIS_JAR" "$OUT_JAR"
( cd "$WORK/classes" && "$JAR" uf "$OUT_JAR" \
  org/apache/axis/message/SOAPFaultBuilder.class \
  org/apache/axis/message/SOAPFaultDetailsBuilder.class \
  org/apache/axis/utils/ClassUtils.class \
  'org/apache/axis/utils/ClassUtils$1.class' \
  'org/apache/axis/utils/ClassUtils$2.class' )

sha1sum "$OUT_JAR" | awk '{print $1}' > "$OUT_JAR.sha1"
echo "Built $OUT_JAR"
echo "sha1: $(cat "$OUT_JAR.sha1")"
