#!/bin/bash

set -uo pipefail

SCRIPT_DIR=$( cd -- "$( dirname -- "${BASH_SOURCE[0]}" )" &> /dev/null && pwd )
REPO_ROOT=$(echo "${SCRIPT_DIR}" | sed 's:maestro::g')

if [ $# -lt 1 ] || ([ "${1}" != "x86" ] && [ "${1}" != "arm" ]); then
  echo "Invalid usage. Usage: ./setupDevice.sh <x86|arm> [--skip-chrome]"
  exit 1
fi

# Check if --skip-chrome is the last parameter
if [ $# -eq 2 ] && [ "${2}" == "--skip-chrome" ]; then
  echo "Skipping Chrome setup"
  skipChrome=1
else
  skipChrome=0
fi

APK_SUFFIX="${1}"

AUTOFILL_SAMPLE_APP_PACKAGE_NAME="proton.android.pass.autofill.sample"

E2E_PACKAGE_NAME="proton.android.pass.autofill.e2e"
E2E_SERVICE_NAME="${E2E_PACKAGE_NAME}/proton.android.pass.autofill.ProtonPassAutofillService"

APK_DIR="${SCRIPT_DIR}/apk"

BUCKET_URL="https://storage.googleapis.com/pass_test_browser_apks"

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

case "${APK_SUFFIX}" in
    x86) chromeHash="${CHROME_HASH_X86}"; firefoxHash="${FIREFOX_HASH_X86}";;
    arm) chromeHash="${CHROME_HASH_ARM}"; firefoxHash="${FIREFOX_HASH_ARM}";;
    *)   exit 1
esac

# Make sure maestro is installed
if ! command -v maestro --help &> /dev/null; then
  echo "Could not find maestro. Make sure it is installed and in your PATH"
  exit 1
fi

# Setup APKs
mkdir -p "${APK_DIR}"

if [ $skipChrome -eq 0 ]; then
  if [ ! -f "${APK_DIR}/${CHROME_APK_NAME}" ]; then
    echo "Downloading Chrome APK"
    wget -O "${APK_DIR}/${CHROME_APK_NAME}" "${CHROME_APK_URL}"
  fi
  echo "${chromeHash} ${APK_DIR}/${CHROME_APK_NAME}" | sha256sum -c -
fi

if [ ! -f "${APK_DIR}/${FIREFOX_APK_NAME}" ]; then
  echo "Downloading Firefox APK"
  wget -O "${APK_DIR}/${FIREFOX_APK_NAME}" "${FIREFOX_APK_URL}"
fi
echo "${firefoxHash} ${APK_DIR}/${FIREFOX_APK_NAME}" | sha256sum -c -

# Check if there is any adb device connected. Otherwise exit
if [ -z "$(adb devices | grep -v "List of devices attached" | grep -v "daemon started successfully")" ]; then
  echo "No ADB device connected"
  exit 1
fi

# Check if the e2e app is installed in the device
e2eInstalled=$(adb shell pm list packages | grep "${E2E_PACKAGE_NAME}")
if [ -z "${e2eInstalled}" ]; then
  echo "E2E app is not installed in the device. Installing..."
  pushd $REPO_ROOT || exit 1
  ./gradlew pass:autofill:e2e-app:installDevDebug || exit 1
  popd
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
  pushd $REPO_ROOT || exit 1
  ./gradlew pass:autofill:test-app:installDebug || exit 1
  popd
fi

# Uninstall chrome and firefox if they are installed in the device
if [ $skipChrome -eq 0 ]; then
  chromeInstalled=$(adb shell pm list packages | grep "${CHROME_PACKAGE_NAME}")
  if [ ! -z "${chromeInstalled}" ]; then
    echo "Uninstalling chrome"
    adb uninstall "${CHROME_PACKAGE_NAME}" || exit 1
  fi
  adb install "${APK_DIR}/${CHROME_APK_NAME}"
fi

firefoxInstalled=$(adb shell pm list packages | grep "${FIREFOX_PACKAGE_NAME}")
if [ ! -z "${firefoxInstalled}" ]; then
  echo "Uninstalling Firefox"
  adb uninstall "${FIREFOX_PACKAGE_NAME}" || exit 1
fi
adb install "${APK_DIR}/${FIREFOX_APK_NAME}"

# Execute the setup process for the browsers
echo "Setting up Firefox"
maestro test "${SCRIPT_DIR}/firefox-setup.yaml"

if [ $skipChrome -eq 0 ]; then
  echo "Setting up Chrome"
  maestro test "${SCRIPT_DIR}/chrome-setup.yaml"
fi

echo "Device setup done"
