#!/usr/bin/env bash
set -euo pipefail

# Installs a Git pre-commit hook that invokes scripts/update_version.py once per commit batch.
# Usage:
#   bash scripts/install_hooks.sh            # auto-detects .git at repo root
#   bash scripts/install_hooks.sh /path/to/repo

REPO_ROOT="${1:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)}"
GIT_DIR="$REPO_ROOT/.git"

if [ ! -d "$GIT_DIR" ]; then
  echo "No .git directory found at $GIT_DIR."
  echo "If you export/clone RHD into a Git repository, re-run 'bash scripts/install_hooks.sh'."
  echo "In non-Git AI Studio environments, invoke 'python3 scripts/update_version.py' once after each completed batch."
  exit 0
fi

HOOKS_DIR="$GIT_DIR/hooks"
mkdir -p "$HOOKS_DIR"
HOOK_PATH="$HOOKS_DIR/pre-commit"

cat > "$HOOK_PATH" <<'HOOK_EOF'
#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(git rev-parse --show-toplevel)"
if [ "${RHD_SKIP_AUTO_VERSION:-0}" = "1" ]; then
  exit 0
fi

BUMP_TYPE="${RHD_VERSION_BUMP:-patch}"
TITLE="${RHD_VERSION_TITLE:-Update & Improvements}"

python3 "$REPO_ROOT/scripts/update_version.py" \
  --root "$REPO_ROOT" \
  --git-hook \
  --bump "$BUMP_TYPE" \
  --title "$TITLE"
HOOK_EOF

chmod +x "$HOOK_PATH"
echo "Installed automatic versioning pre-commit hook at $HOOK_PATH"
