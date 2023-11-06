#!/bin/bash

set -uo pipefail

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" &>/dev/null && pwd)
REPO_ROOT=$(echo "${SCRIPT_DIR}" | sed 's:maestro::g')
echo "REPO_ROOT: $REPO_ROOT"

if [ $# -lt 1 ] || ([ "${1}" != "x86" ] && [ "${1}" != "arm" ]); then
  echo "Invalid usage. Usage: ./setupDevice.sh <x86|arm> [--skip-chrome] [--skip-firefox] [--skip-brave] [--skip-build]"
  exit 1
fi

skipChrome=0
skipChromeInstallation=0
skipFirefox=0
skipBrave=0

skipBuild=0

for arg in "$@"; do
  case "$arg" in
  --skip-chrome)
    skipChrome=1
    ;;
  --skip-chrome-installation)
    skipChromeInstallation=1
    ;;
  --skip-firefox)
    skipFirefox=1
    ;;
  --skip-brave)
    skipBrave=1
    ;;
  --skip-build)
    skipBuild=1
    ;;
  esac
done

APK_SUFFIX="${1}"

E2E_PACKAGE_NAME="proton.android.pass.autofill.e2e"
E2E_SERVICE_NAME="${E2E_PACKAGE_NAME}/proton.android.pass.autofill.ProtonPassAutofillService"
E2E_APK_NAME="e2e-app-dev-debug.apk"
APK_DIR="${SCRIPT_DIR}/apk"

BUCKET_URL="https://storage.googleapis.com/pass_test_browser_apks"

AUTOFILL_SAMPLE_APP_PACKAGE_NAME="proton.android.pass.autofill.sample"
AUTOFILL_SAMPLE_APK_NAME="test-app-debug.apk"
AUTOFILL_SAMPLE_APK_URL="${BUCKET_URL}/${AUTOFILL_SAMPLE_APK_NAME}"

CHROME_PACKAGE_NAME="com.android.chrome"
CHROME_HASH_X86="710e31fa66aaab250ccc5f523a4540cb5e250e98927ed6010f2701948542b682"
CHROME_HASH_ARM="97683ffa9930ab73a2a8044c7e16c605340e8d92653bbcf5265c19e5c1448cc0"
CHROME_APK_NAME="com.android.chrome_114.0.5735.196-573519627_${APK_SUFFIX}.apk"
CHROME_APK_URL="${BUCKET_URL}/${CHROME_APK_NAME}"

FIREFOX_PACKAGE_NAME="org.mozilla.firefox"
FIREFOX_HASH_X86="13320e5238cc506a502ca05f1dc27dccde473e99811ef4c32061b29679f56e4b"
FIREFOX_HASH_ARM="6b416b301523d61fc81c3c4f934237a82250abd2460edbe10199c3a1f64b7a3c"
FIREFOX_APK_NAME="org.mozilla.firefox_114.2.0-2015957439_${APK_SUFFIX}.apk"
FIREFOX_APK_URL="${BUCKET_URL}/${FIREFOX_APK_NAME}"

BRAVE_PACKAGE_NAME="com.brave.browser"
BRAVE_HASH_X86="018c0fe1d0a1acc50ce212af35245f34ea5c51720457d34df1415e1350de92c6"
BRAVE_HASH_ARM="5a24080dec25d3443887257470329e286f26fd64bfc86abd0adb76cc7f145cc3"
BRAVE_APK_NAME="com.brave.browser_1.59.124-425912422_${APK_SUFFIX}.apk"
BRAVE_APK_URL="${BUCKET_URL}/${BRAVE_APK_NAME}"

case "${APK_SUFFIX}" in
x86)
  chromeHash="${CHROME_HASH_X86}"
  firefoxHash="${FIREFOX_HASH_X86}"
  braveHash="${BRAVE_HASH_X86}"
  ;;
arm)
  chromeHash="${CHROME_HASH_ARM}"
  firefoxHash="${FIREFOX_HASH_ARM}"
  braveHash="${BRAVE_HASH_ARM}"
  ;;
*) exit 1 ;;
esac

# Make sure maestro is installed
if ! command -v maestro --help &>/dev/null; then
  echo "Could not find maestro. Make sure it is installed and in your PATH"
  exit 1
fi

# Setup APKs
mkdir -p "${APK_DIR}"

if [ $skipChromeInstallation -eq 0 ]; then
  if [ ! -f "${APK_DIR}/${CHROME_APK_NAME}" ]; then
    echo "Downloading Chrome APK"
    wget -O "${APK_DIR}/${CHROME_APK_NAME}" "${CHROME_APK_URL}"
  fi
  echo "${chromeHash} ${APK_DIR}/${CHROME_APK_NAME}" | sha256sum -c -
fi

if [ $skipFirefox -eq 0 ]; then
  if [ ! -f "${APK_DIR}/${FIREFOX_APK_NAME}" ]; then
    echo "Downloading Firefox APK"
    wget -O "${APK_DIR}/${FIREFOX_APK_NAME}" "${FIREFOX_APK_URL}"
  fi
  echo "${firefoxHash} ${APK_DIR}/${FIREFOX_APK_NAME}" | sha256sum -c -
fi

if [ $skipBrave -eq 0 ]; then
  if [ ! -f "${APK_DIR}/${BRAVE_APK_NAME}" ]; then
    echo "Downloading Brave APK"
    wget -O "${APK_DIR}/${BRAVE_APK_NAME}" "${BRAVE_APK_URL}"
  fi
  echo "${braveHash} ${APK_DIR}/${BRAVE_APK_NAME}" | sha256sum -c -
fi

# Check if there is any adb device connected. Otherwise exit
if [ -z "$(adb devices | grep -v "List of devices attached" | grep -v "daemon started successfully")" ]; then
  echo "No ADB device connected"
  exit 1
fi

# Install updated E2E
if [ $skipBuild -eq 0 ]; then
  pushd $REPO_ROOT || exit 1
  ./gradlew pass:autofill:e2e-app:installDevDebug || exit 1
  popd
else
  PROJECT_ID="1454"

  if [ -z "$ANDROID_PASS_ACCESS_TOKEN" ]; then
    echo "ANDROID_PASS_ACCESS_TOKEN is not set."
    exit 1
  fi
  # Find the latest build job
  JOB_ID=$(curl --header "PRIVATE-TOKEN: $ANDROID_PASS_ACCESS_TOKEN" "https://gitlab.protontech.ch/api/v4/projects/$PROJECT_ID/jobs?per_page=50" | jq '.[] | select(.name == "build:e2e:debug") | .id' | head -n 1)
  echo "JOB_ID: $JOB_ID"

  if [ -z "$JOB_ID" ]; then
    echo "JOB_ID is empty"
    exit 1
  fi
  # Download the artifact
  curl --header "PRIVATE-TOKEN: $ANDROID_PASS_ACCESS_TOKEN" "https://gitlab.protontech.ch/api/v4/projects/$PROJECT_ID/jobs/$JOB_ID/artifacts" --output "${APK_DIR}/artifact.zip"

  # Unzip the artifact
  echo y | unzip -j  -d "${APK_DIR}" "${APK_DIR}/artifact.zip"
  rm "${APK_DIR}/artifact.zip"
  adb install "${APK_DIR}/${E2E_APK_NAME}"
fi

# Set the E2E app as the autofill provider
adb shell settings put secure autofill_service "${E2E_SERVICE_NAME}"
while true; do
  currentService=$(adb shell settings list secure | grep "autofill_service=" | cut -d'=' -f2)
  if [ "${currentService}" == "${E2E_SERVICE_NAME}" ]; then
    echo "Autofill service set to ${currentService}"
    break
  fi

  echo "Waiting for autofill service to be set"
  sleep 1
done

# Ensure Autofill sample app is also installed
autofillSampleInstalled=$(adb shell pm list packages | grep "${AUTOFILL_SAMPLE_APP_PACKAGE_NAME}")
if [ -z "${autofillSampleInstalled}" ]; then
  echo "Autofill sample app not installed. Installing..."
  if [ $skipBuild -eq 0 ]; then
    pushd $REPO_ROOT || exit 1
    ./gradlew pass:autofill:test-app:installDebug || exit 1
    popd
  else
    if [ ! -f "${APK_DIR}/${AUTOFILL_SAMPLE_APK_NAME}" ]; then
      echo "Downloading autofill sample APK"
      wget -O "${APK_DIR}/${AUTOFILL_SAMPLE_APK_NAME}" "${AUTOFILL_SAMPLE_APK_URL}"
    fi
    adb install "${APK_DIR}/${AUTOFILL_SAMPLE_APK_NAME}"
  fi
else
  echo "Autofill sample app already installed"
fi

# Uninstall browsers if they are installed in the device
if [ $skipChromeInstallation -eq 0 ]; then
  chromeInstalled=$(adb shell pm list packages | grep "${CHROME_PACKAGE_NAME}")
  if [ ! -z "${chromeInstalled}" ]; then
    echo "Uninstalling Chrome"
    adb uninstall "${CHROME_PACKAGE_NAME}" || exit 1
  fi
  echo "Installing Chrome"
  adb install "${APK_DIR}/${CHROME_APK_NAME}"
fi

if [ $skipFirefox -eq 0 ]; then
  firefoxInstalled=$(adb shell pm list packages | grep "${FIREFOX_PACKAGE_NAME}")
  if [ ! -z "${firefoxInstalled}" ]; then
    echo "Uninstalling Firefox"
    adb uninstall "${FIREFOX_PACKAGE_NAME}" || exit 1
  fi
  echo "Installing Firefox"
  adb install "${APK_DIR}/${FIREFOX_APK_NAME}"
fi

if [ $skipBrave -eq 0 ]; then
  braveInstalled=$(adb shell pm list packages | grep "${BRAVE_PACKAGE_NAME}")
  if [ ! -z "${braveInstalled}" ]; then
    echo "Uninstalling Brave"
    adb uninstall "${BRAVE_PACKAGE_NAME}" || exit 1
  fi
  echo "Installing Brave"
  adb install "${APK_DIR}/${BRAVE_APK_NAME}"
fi

# Execute the setup process for the browsers
if [ $skipFirefox -eq 0 ]; then
  echo "Setting up Firefox"
  maestro test "${SCRIPT_DIR}/firefox-setup.yaml"
fi

if [ $skipChrome -eq 0 ]; then
  echo "Setting up Chrome"
  maestro test "${SCRIPT_DIR}/chrome-setup.yaml"
fi

if [ $skipBrave -eq 0 ]; then
  echo "Setting up Brave"
  maestro test "${SCRIPT_DIR}/brave-setup.yaml"
fi

echo "Device setup done"
