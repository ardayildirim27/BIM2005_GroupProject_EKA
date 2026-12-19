#!/bin/sh
# ----------------------------------------------------------------------------
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License.  You may obtain a copy of the License at
#
#    http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.
# ----------------------------------------------------------------------------
# Apache Maven Wrapper startup batch script (only-script mode)

set -eu

MAVEN_WRAPPER_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
PROPS_FILE="$MAVEN_WRAPPER_DIR/.mvn/wrapper/maven-wrapper.properties"

if [ ! -f "$PROPS_FILE" ]; then
  echo "Error: Cannot find $PROPS_FILE" >&2
  exit 1
fi

distributionUrl="$(grep '^distributionUrl=' "$PROPS_FILE" | cut -d'=' -f2- | tr -d '\r')"
MAVEN_VERSION="$(printf '%s' "$distributionUrl" | sed -E 's|.*apache-maven-([0-9.]+)-bin\.zip|\1|')"
M2_HOME_WRAPPER="${HOME}/.m2/wrapper/dists/apache-maven-${MAVEN_VERSION}"
MVN_BIN="${M2_HOME_WRAPPER}/apache-maven-${MAVEN_VERSION}/bin/mvn"

if [ ! -x "$MVN_BIN" ]; then
  if command -v mvn >/dev/null 2>&1; then
    exec mvn "$@"
  fi
  echo "Downloading Apache Maven ${MAVEN_VERSION}..." >&2
  mkdir -p "$M2_HOME_WRAPPER"
  TMP_ZIP="${M2_HOME_WRAPPER}/maven.zip"
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL "$distributionUrl" -o "$TMP_ZIP"
  elif command -v wget >/dev/null 2>&1; then
    wget -qO "$TMP_ZIP" "$distributionUrl"
  else
    echo "Error: curl or wget is required to download Maven." >&2
    exit 1
  fi
  if command -v unzip >/dev/null 2>&1; then
    unzip -q -o "$TMP_ZIP" -d "$M2_HOME_WRAPPER"
  elif command -v jar >/dev/null 2>&1; then
    (cd "$M2_HOME_WRAPPER" && jar xf "$TMP_ZIP")
  else
    echo "Error: unzip or jar is required to extract Maven." >&2
    exit 1
  fi
  rm -f "$TMP_ZIP"
  chmod +x "$MVN_BIN"
fi

exec "$MVN_BIN" "$@"
