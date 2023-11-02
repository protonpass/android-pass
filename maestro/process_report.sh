#!/bin/bash

function join_by {
  local IFS="$1"
  shift
  echo "$*"
}

# Define a function to process each report and create a JSON summary
process_report() {
  report_file="$1"
  summary_json="summary_$(basename "$report_file" .txt)_$(date '+%Y-%m-%d').json"
  total_passed=0
  total_failed=0
  items=()

  # Read the input file line by line
  while IFS= read -r line; do
    # Split each line into two parts using ':' as the delimiter
    IFS=: read -r item result <<<"$line"

    # Check the result and update the variables accordingly
    if [ "$result" == "PASSED" ]; then
      total_passed=$((total_passed + 1))
    elif [ "$result" == "FAILED" ]; then
      total_failed=$((total_failed + 1))
    fi

    # Add the item to the array
    items+=("{\"key\":\"$item\",\"value\":\"$result\"}")
  done <"$report_file"
  itemsFormatted=$(join_by , "${items[@]}")
  # Create the final JSON output
  output="{\"total_passed\":$total_passed, \"total_failed\":$total_failed, \"items\":[$itemsFormatted]}"
  echo "$output" >"$summary_json"

  echo "Summary JSON generated for $report_file: $summary_json"
}

# Process all files matching the naming pattern
for report_file in *_report.txt; do
  if [ -f "$report_file" ]; then
    process_report "$report_file"
  fi
done
