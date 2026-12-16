#!/bin/sh
# PostToolUse hook: compile and format the example that contains an edited Kotlin file.
# Runs: gradle clean compileKotlin -q --project-dir examples/<FOLDER>
#       ktlint "examples/<FOLDER>/**/*.kt" --format
#
# Requirements: sh, jq, gradle and ktlint on PATH.
# If any of them is missing (e.g. a cloud sandbox), the hook does nothing.
# Note: ktlint --format rewrites the edited files in place.

for cmd in jq gradle ktlint; do
  command -v "$cmd" >/dev/null 2>&1 || exit 0
done

input=$(cat)
file=$(printf '%s' "$input" | jq -r '.tool_input.file_path // .tool_response.filePath // empty' | tr -d '\r')

case "$file" in
  *.kt) ;;
  *) exit 0 ;;
esac

# Normalize Windows separators, then pick the directory just under examples/
path=$(printf '%s' "$file" | tr '\134' '/')
case "$path" in
  */examples/*) ;;
  *) exit 0 ;;
esac
folder=${path##*/examples/}
folder=${folder%%/*}
[ -n "$folder" ] || exit 0

root=${CLAUDE_PROJECT_DIR:-.}
cd "$root" || exit 0
dir="examples/$folder"
[ -d "$dir" ] || exit 0

out=$(gradle clean compileKotlin -q --project-dir "$dir" 2>&1)
if [ $? -ne 0 ]; then
  # exit code 2 feeds stderr back to Claude so it can fix the code
  printf 'gradle failed for %s\n%s\n' "$dir" "$out" >&2
  exit 2
fi
ktlint "$dir/**/*.kt" --format >/dev/null 2>&1
exit 0
