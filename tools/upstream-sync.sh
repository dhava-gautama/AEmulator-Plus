#!/bin/sh
# One-command upstream update for this fork.
#
#   sh tools/upstream-sync.sh [upstream-ref]
#
# Fetches the upstream remote, creates a sync branch from the current HEAD, merges the upstream ref, and runs the
# unit tests and a debug build when the merge is clean. It never force-pushes and never rewrites main. If the merge
# conflicts, it leaves the branch stopped so the conflict list can be reviewed; the policy is documented in
# docs/upstream-sync.md.
set -eu
remote=${UPSTREAM_REMOTE:-upstream}
ref=${1:-main}
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$root"
git fetch --tags "$remote"
target=$(git rev-parse "$remote/$ref")
short=$(git rev-parse --short "$target")
tag=$(git describe --tags --exact-match "$target" 2>/dev/null || true)
echo "upstream $remote/$ref -> $target ${tag:+($tag)}"
if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
  echo "working tree is dirty: commit or stash first" >&2
  exit 1
fi
branch="sync/upstream-${tag:-$short}"
if git show-ref --verify --quiet "refs/heads/$branch"; then
  echo "branch $branch already exists; switching to it" >&2
  git switch "$branch"
else
  git switch -c "$branch"
fi
if ! git merge --no-edit "$target"; then
  echo
  echo "merge stopped with conflicts. Review with: git status"
  echo "Policy: take upstream for generated/native/locale files; keep the personal files listed in docs/upstream-sync.md."
  exit 1
fi
echo "merge clean; running the regression suite"
exec sh gradlew --no-daemon testReleaseUnitTest assembleDebug
