#!/usr/bin/env bash
# PreToolUse hook: refuses a commit or pull request command that credits Claude, which .claude/settings.json turns off
# under "attribution". A squash merge would carry the trailer to main.
input=$(cat)
if grep -qE 'git[^;&|]* commit|gh pr (create|edit|merge)' <<<"$input" &&
  grep -qiE 'co-authored-by:[^<]*claude|noreply@anthropic\.com|generated with \[?claude' <<<"$input"; then
  echo "This repository keeps Claude out of commits and pull requests. Send the command again without that line." >&2
  exit 2
fi
