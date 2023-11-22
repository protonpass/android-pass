#!/bin/bash

# Get the script's directory and repository root
SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
REPORTS_DIR="${SCRIPT_DIR}/../../autofill-reporter/public/reports"

# Function to join array elements with a given separator
function join_by {
  local IFS="$1"
  shift
  echo "$*"
}

# Function to process each report and create a JSON summary
process_report() {
  report_file="$1"

  # Generate date_key, file_name, and output file names
  date_key=$(date '+%Y-%m-%d')
  file_name=$(basename "$report_file" .txt)
  daily_report_json="${REPORTS_DIR}/${file_name}_${date_key}.json"
  aggregated_report_json="${REPORTS_DIR}/${file_name}_aggregated.json"

  echo "Daily report path: $daily_report_json"
  echo "Aggregated report path: $aggregated_report_json"

  items=()
  aggregated_report_output=()

  # Initialize counters for "PASSED" and "FAILED"
  PASSED=0
  FAILED=0

  # Read the input file line by line
  while IFS= read -r line; do
    # Split each line into two parts using ':' as the delimiter
    IFS=: read -r item result <<<"$line"

    # Count the number of occurrences of "PASSED" and "FAILED"
    if [[ "$result" == "PASSED" ]]; then
      ((PASSED++))
    elif [[ "$result" == "FAILED" ]]; then
      ((FAILED++))
    fi

    # Add the item to the array
    items+=("{\"key\":\"$item\",\"value\":\"$result\"}")
  done <"$report_file"
  itemsFormatted=$(join_by , "${items[@]}")

  # Create the final JSON daily_report_output
  daily_report_output="{\"items\":[$itemsFormatted]}"
  echo "$daily_report_output" >"$daily_report_json"
  echo "Summary JSON generated for $report_file: $daily_report_json"

  # Append the aggregated data for the current date
  aggregated_report_output="{ \"$date_key\": {\"PASSED\": $PASSED, \"FAILED\": $FAILED} }"

  # Check if the aggregated report file exists
  if [ -f "$aggregated_report_json" ]; then
    # Merge the existing aggregated data with the new data using jq
    jq -s '.[0] + .[1]' "$aggregated_report_json" <(echo "$aggregated_report_output") >temp_aggregated_report.json
    mv temp_aggregated_report.json "$aggregated_report_json"
  else
    # If the aggregated report file doesn't exist, create it
    echo "$aggregated_report_output" >"$aggregated_report_json"
  fi
  echo "Aggregated data appended to $aggregated_report_json"
}

# Process all files matching the naming pattern
for report_file in *_report.txt; do
  if [ -f "$report_file" ]; then
    echo "Processing report file: $report_file"
    process_report "$report_file"
  fi
done
