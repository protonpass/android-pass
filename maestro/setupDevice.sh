#!/bin/bash

set -uo pipefail

SCRIPT_DIR=$( cd -- "$( dirname -- "${BASH_SOURCE[0]}" )" &> /dev/null && pwd )
REPO_ROOT=$(echo "${SCRIPT_DIR}" | sed 's:maestro::g')

AUTOFILL_SAMPLE_APP_PACKAGE_NAME="proton.android.pass.autofill.sample"

E2E_PACKAGE_NAME="proton.android.pass.autofill.e2e"
E2E_SERVICE_NAME="${E2E_PACKAGE_NAME}/proton.android.pass.autofill.ProtonPassAutofillService"

APK_DIR="${SCRIPT_DIR}/apk"

BUCKET_URL="https://storage.googleapis.com/pass_test_browser_apks"

CHROME_PACKAGE_NAME="com.android.chrome"
CHROME_APK_NAME="com.android.chrome_114.0.5735.196-573519627.apk"
CHROME_APK_URL="${BUCKET_URL}/${CHROME_APK_NAME}"
CHROME_HASH="710e31fa66aaab250ccc5f523a4540cb5e250e98927ed6010f2701948542b682"

FIREFOX_PACKAGE_NAME="org.mozilla.firefox"
FIREFOX_APK_NAME="org.mozilla.firefox_114.2.0-2015957439.apk"
FIREFOX_APK_URL="${BUCKET_URL}/${FIREFOX_APK_NAME}"
FIREFOX_HASH="13320e5238cc506a502ca05f1dc27dccde473e99811ef4c32061b29679f56e4b"

# Make sure maestro is installed
if ! command -v maestro --help &> /dev/null; then
  echo "Could not find maestro. Make sure it is installed and in your PATH"
  exit 1
fi

# Setup APKs
mkdir -p "${APK_DIR}"

if [ ! -f "${APK_DIR}/${CHROME_APK_NAME}" ]; then
  echo "Downloading Chrome APK"
  wget -O "${APK_DIR}/${CHROME_APK_NAME}" "${CHROME_APK_URL}"
fi
echo "${CHROME_HASH} ${APK_DIR}/${CHROME_APK_NAME}" | sha256sum -c -

if [ ! -f "${APK_DIR}/${FIREFOX_APK_NAME}" ]; then
  echo "Downloading Firefox APK"
  wget -O "${APK_DIR}/${FIREFOX_APK_NAME}" "${FIREFOX_APK_URL}"
fi
echo "${FIREFOX_HASH} ${APK_DIR}/${FIREFOX_APK_NAME}" | sha256sum -c -

# Check if there is any adb device connected. Otherwise exit
if [ -z "$(adb devices | grep -v "List of devices attached" | grep -v "daemon started successfully")" ]; then
  echo "No ADB device connected"
  exit 1
fi

# Check if the e2e app is installed in the device
e2eInstalled=$(adb shell pm list packages | grep "${E2E_PACKAGE_NAME}")
if [ -z "${e2eInstalled}" ]; then
  echo "E2E app is not installed in the device"
  exit 1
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
  echo "Autofill sample app not installed"
  exit 1
fi

# Uninstall chrome and firefox if they are installed in the device
chromeInstalled=$(adb shell pm list packages | grep "${CHROME_PACKAGE_NAME}")
if [ ! -z "${chromeInstalled}" ]; then
  echo "Uninstalling chrome"
  adb uninstall "${CHROME_PACKAGE_NAME}" || true
fi

firefoxInstalled=$(adb shell pm list packages | grep "${FIREFOX_PACKAGE_NAME}")
if [ ! -z "${firefoxInstalled}" ]; then
  echo "Uninstalling Firefox"
  adb uninstall "${FIREFOX_PACKAGE_NAME}" || true
fi

# Install the browsers to be tested
adb install "${APK_DIR}/${CHROME_APK_NAME}"
adb install "${APK_DIR}/${FIREFOX_APK_NAME}"

# Execute the setup process for the browsers
echo "Setting up Firefox"
maestro test "${SCRIPT_DIR}/firefox-setup.yaml"

echo "Device setup done"
