#!/bin/bash

set -u

REPORT_FILE="firefox_report.txt"

# check if the script has received at least one parameter
if [ $# -eq 0 ]; then
    echo "Invalid usage. Usage: ./runFirefoxTests.sh <base_url>"
    exit 1
fi

BASE_URL="${1}"


echo -n "" > "${REPORT_FILE}"

while read -r line; do
    if [ -z "${line}" ]; then
        continue
    fi

    url="${BASE_URL}/${line}"
    echo "Running test for ${line}: ${url}"
    maestro test -e "URL=${url}" firefox-autofill-test.yaml

    if [ $? -ne 0 ]; then
        echo "${line}: FAILED" >> "${REPORT_FILE}"
    else
        echo "${line}: PASSED" >> "${REPORT_FILE}"
    fi

done < login_urls.txt

