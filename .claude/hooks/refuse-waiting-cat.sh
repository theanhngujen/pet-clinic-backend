#!/usr/bin/env bash
# PreToolUse hook: refuses a Bash command with a "cat > file" that has neither a heredoc nor a pipe before it. It waits
# for input that never comes, until the command times out.
input=$(cat)
# The command on lines of its own. What a heredoc holds is text, not a command.
waiting=$(sed -E 's/.*"command": *"(([^"\\]|\\.)*)".*/\1/; s/\\n/\n/g; s/\\t/ /g; s/\\"/"/g' <<<"$input" | awk '
  end != "" { line = $0; gsub(/^[ \t]+|[ \t\r]+$/, "", line); if (line == end) end = ""; next }
  { gsub(/<<</, " ") }
  /(^|[;&]|\|\|)[ \t]*cat[ \t]*>>?[ \t]*("[^"]*"|[^ \t;|&<>]+)([ \t]*2>[ \t]*[^ \t;|&]+)?[ \t]*(;|&&|$)/ { print; exit }
  match($0, /<<-?[ \t]*["'\''\\]?[A-Za-z_]+/) { end = substr($0, RSTART, RLENGTH); gsub(/[^A-Za-z_]/, "", end) }
')
if [[ -n $waiting ]]; then
  echo "This cat has no input, so the command would wait until it times out: $waiting" >&2
  echo "Give it a heredoc, or leave it out. To empty a file, use : > file." >&2
  exit 2
fi
