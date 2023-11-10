#!/bin/bash

set -u

SCRIPT_DIR=$( cd -- "$( dirname -- "${BASH_SOURCE[0]}" )" &> /dev/null && pwd )
REPO_ROOT=$(echo "${SCRIPT_DIR}" | sed 's:maestro::g')

REPORT_FILE="${REPO_ROOT}/maestro/firefox_report_$(date '+%Y-%m-%d').txt"
URLS_FILE="${REPO_ROOT}/maestro/login_urls.txt"
TEST_FILE="${REPO_ROOT}/maestro/firefox-autofill-test.yaml"

# Set default values
USE_HOSTS=false
LOCAL_IP=""
OFFSET=0

# Function to display script usage
usage() {
    echo "Invalid usage. Usage: ./runFirefoxTests.sh [--with-hosts] <ip> [offset]"
    echo "Options:"
    echo "  --with-hosts  configure hosts in emulator"
    exit 1
}

# Process command line arguments
while [ $# -gt 0 ]; do
    case $1 in
        --with-hosts)
            USE_HOSTS=true
            shift
            ;;
        *)
            break
            ;;
    esac
done

# Check if the script has received at least one parameter
if [ $# -lt 1 ]; then
    usage
fi

LOCAL_IP="$1"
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
    domain=$LOCAL_IP

    if [ "$USE_HOSTS" = true ]; then
        domain=$(echo "$line" | tr -d '[:punct:]')
        adb pull "etc/hosts"
        sed -i '' "3s/.*/$LOCAL_IP    $domain/" hosts
        adb push "hosts" etc/hosts
    fi

    url="http://$domain:7890/${line}"
    echo "Running test for ${line}: ${url}"
    maestro test -e "URL=${url}" "${TEST_FILE}"

    if [ $? -ne 0 ]; then
        echo "${line}:FAILED" >> "${REPORT_FILE}"
    else
        echo "${line}:PASSED" >> "${REPORT_FILE}"
    fi
done < "${URLS_FILE}"
