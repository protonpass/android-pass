#!/bin/bash

set -u

SCRIPT_DIR=$( cd -- "$( dirname -- "${BASH_SOURCE[0]}" )" &> /dev/null && pwd )
REPO_ROOT=$(echo "${SCRIPT_DIR}" | sed 's:maestro::g')

REPORT_FILE="${REPO_ROOT}/maestro/firefox_report.txt"
URLS_FILE="${REPO_ROOT}/maestro/login_urls.txt"
TEST_FILE="${REPO_ROOT}/maestro/firefox-autofill-test.yaml"

# check if the script has received at least one parameter
if [ $# -lt 1 ]; then
    echo "Invalid usage. Usage: ./runFirefoxTests.sh <base_url> [offset]"
    exit 1
fi

BASE_URL="${1}"
OFFSET="${2:-0}"  # Set default value of OFFSET to 0 if not provided

echo -n "" > "${REPORT_FILE}"

# Read URLs file starting from the specified offset
line_number=0
while IFS= read -r line; do
    ((line_number++))
    if [ "${line_number}" -lt "${OFFSET}" ]; then
        continue
    fi

    if [ -z "${line}" ]; then
        continue
    fi

    url="${BASE_URL}/${line}"
    echo "Running test for ${line}: ${url}"
    maestro test -e "URL=${url}" "${TEST_FILE}"

    if [ $? -ne 0 ]; then
        echo "${line}: FAILED" >> "${REPORT_FILE}"
    else
        echo "${line}: PASSED" >> "${REPORT_FILE}"
    fi
done < "${URLS_FILE}"
