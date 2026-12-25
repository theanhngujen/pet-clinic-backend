#!/usr/bin/env bash
# PreToolUse hook: refuses a Bash command that starts with a cd into a folder of the checkout. The folder stays for the
# commands after it, whose paths from the root then no longer exist.
input=$(cat)
if grep -qE '"command": *"\s*cd +(\\")?(\./)?(src|docs|config|scripts|deploy|target)(/|\\"| |;|&|\\n|")' <<<"$input"; then
  echo "This cd would last for the commands after it. Send it in a subshell, ( cd src/main && ... ), or use paths from the root of the checkout." >&2
  exit 2
fi
