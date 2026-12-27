#!/usr/bin/env python3
"""
Reusable automatic semantic version & changelog manager for RHD 2D.

Single source of truth: version.properties
Also updates:
  - VERSIONING.md (appends chronological release bullet)
  - app/src/main/java/com/example/game/VersionHistoryModels.kt (appends VersionRecord)

Duplicate-batch prevention:
  Tracks the SHA-256 fingerprint of project source/resource files (excluding build outputs
  and version metadata itself) plus optional batch IDs in .version_batch_state.json.
  Running again on the same unchanged batch or repeated builds will NOT double-increment.
"""

from __future__ import annotations

import argparse
import dataclasses
import datetime as dt
import hashlib
import json
import os
import re
import subprocess
import sys
from pathlib import Path
from typing import Iterable, List, Optional, Tuple


DEFAULT_PUBLIC_PRESERVED = (
    "Preserved all 150 campaign stages, artwork, combat, controls, progression, "
    "inventory, saves, music, sound effects, and read-only Version History."
)

DEFAULT_INTERNAL_PRESERVED = (
    "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, "
    "saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History."
)

FORBIDDEN_PUBLIC_TERMS = (
    ".kt",
    ".kts",
    ".xml",
    ".md",
    ".properties",
    ".git",
    ".py",
    ".sh",
    "app/src/",
    "buildconfig",
    "datastore",
    "viewmodel",
    "mediaplayer",
    "battlefieldcanvas",
    "gameengine",
    "versionhistorymodels",
    "versionhistorysection",
    "android apk",
    "apk",
    "database",
    "api key",
    "token",
    "source-code",
    "source code",
    "compiled source",
    "versioncode",
    "script",
)

IGNORED_DIRS = {
    ".git",
    ".gradle",
    ".idea",
    "build",
    "__pycache__",
    ".pytest_cache",
    ".kotlin",
}

IGNORED_RELATIVE_PATHS = {
    "version.properties",
    "VERSIONING.md",
    "app/src/main/java/com/example/game/VersionHistoryModels.kt",
    ".version_batch_state.json",
}


@dataclasses.dataclass(frozen=True)
class VersionInfo:
    major: int
    minor: int
    patch: int
    version_code: int

    @property
    def version_name(self) -> str:
        return f"{self.major}.{self.minor}.{self.patch}"


@dataclasses.dataclass(frozen=True)
class VersionUpdateResult:
    bumped: bool
    reason: str
    previous_version: VersionInfo
    new_version: VersionInfo
    fingerprint: str
    batch_id: Optional[str]


def parse_version_properties(path: Path) -> VersionInfo:
    text = path.read_text(encoding="utf-8")
    values = {}
    for line in text.splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or "=" not in stripped:
            continue
        k, v = stripped.split("=", 1)
        values[k.strip()] = v.strip()
    try:
        return VersionInfo(
            major=int(values["VERSION_MAJOR"]),
            minor=int(values["VERSION_MINOR"]),
            patch=int(values["VERSION_PATCH"]),
            version_code=int(values["VERSION_CODE"]),
        )
    except (KeyError, ValueError) as exc:
        raise ValueError(f"Invalid version.properties at {path}: {exc}") from exc


def write_version_properties(path: Path, new_ver: VersionInfo) -> None:
    lines = path.read_text(encoding="utf-8").splitlines(keepends=True)
    replacements = {
        "VERSION_MAJOR": str(new_ver.major),
        "VERSION_MINOR": str(new_ver.minor),
        "VERSION_PATCH": str(new_ver.patch),
        "VERSION_CODE": str(new_ver.version_code),
    }
    updated = []
    seen = set()
    for line in lines:
        stripped = line.strip()
        matched_key = None
        if stripped and not stripped.startswith("#") and "=" in stripped:
            key = stripped.split("=", 1)[0].strip()
            if key in replacements:
                matched_key = key
        if matched_key is not None:
            newline = "\n" if line.endswith("\n") else ""
            updated.append(f"{matched_key}={replacements[matched_key]}{newline}")
            seen.add(matched_key)
        else:
            updated.append(line)
    for key, val in replacements.items():
        if key not in seen:
            updated.append(f"{key}={val}\n")
    path.write_text("".join(updated), encoding="utf-8")


def bump_semantic_version(current: VersionInfo, bump_type: str) -> VersionInfo:
    kind = bump_type.strip().lower()
    if kind == "patch":
        return VersionInfo(current.major, current.minor, current.patch + 1, current.version_code + 1)
    if kind == "minor":
        return VersionInfo(current.major, current.minor + 1, 0, current.version_code + 1)
    if kind == "major":
        return VersionInfo(current.major + 1, 0, 0, current.version_code + 1)
    raise ValueError(f"Unsupported bump type '{bump_type}'. Expected one of: patch, minor, major.")


def compute_workspace_fingerprint(root: Path) -> str:
    hasher = hashlib.sha256()
    file_entries: List[Tuple[str, Path]] = []
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = sorted(d for d in dirnames if d not in IGNORED_DIRS)
        rel_dir = Path(dirpath).relative_to(root)
        for fname in sorted(filenames):
            rel_path = (rel_dir / fname).as_posix()
            if rel_path.startswith("./"):
                rel_path = rel_path[2:]
            if rel_path in IGNORED_RELATIVE_PATHS:
                continue
            if fname.endswith(".tmp") or fname.endswith(".log"):
                continue
            file_entries.append((rel_path, Path(dirpath) / fname))
    file_entries.sort(key=lambda item: item[0])
    for rel_path, full_path in file_entries:
        hasher.update(rel_path.encode("utf-8"))
        hasher.update(b"\0")
        try:
            hasher.update(full_path.read_bytes())
        except OSError:
            pass
        hasher.update(b"\0")
    return hasher.hexdigest()


def kotlin_escape(text: str) -> str:
    return (
        text.replace("\\", "\\\\")
        .replace('"', '\\"')
        .replace("\n", " ")
        .replace("\r", " ")
        .strip()
    )


def validate_public_text(text: str, field_name: str) -> None:
    lowered = text.lower()
    for term in FORBIDDEN_PUBLIC_TERMS:
        if term in lowered:
            raise ValueError(
                f"Player-facing field '{field_name}' contains forbidden technical term '{term}'. "
                f"Keep player-facing notes readable and free of internal paths/code symbols."
            )


def load_state(state_path: Path) -> dict:
    if not state_path.exists():
        return {}
    try:
        return json.loads(state_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return {}


def save_state(state_path: Path, state: dict) -> None:
    state_path.write_text(json.dumps(state, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def append_versioning_md(
    versioning_md: Path,
    new_ver: VersionInfo,
    short_title: str,
    description: str,
) -> None:
    content = versioning_md.read_text(encoding="utf-8")
    entry_line = (
        f"- **{new_ver.version_name} (`versionCode = {new_ver.version_code}`)** — "
        f"**{short_title.strip()}**: {description.strip()}"
    )
    if f"**{new_ver.version_name} (`versionCode = {new_ver.version_code}`)**" in content:
        raise ValueError(f"VERSIONING.md already contains entry for {new_ver.version_name} (code {new_ver.version_code}).")

    # Insert immediately after the last historical version bullet, preserving any trailing sections.
    lines = content.splitlines(keepends=True)
    history_header_idx = None
    for idx, line in enumerate(lines):
        if line.strip().startswith("## Permanent Version History"):
            history_header_idx = idx
            break
    if history_header_idx is None:
        raise ValueError(f"Could not find '## Permanent Version History' section in {versioning_md}")

    insert_idx = history_header_idx + 1
    for idx in range(history_header_idx + 1, len(lines)):
        stripped = lines[idx].strip()
        if stripped.startswith("## "):
            break
        if stripped.startswith("- **"):
            insert_idx = idx + 1

    lines.insert(insert_idx, entry_line + "\n")
    versioning_md.write_text("".join(lines), encoding="utf-8")


def append_version_history_model(
    models_kt: Path,
    new_ver: VersionInfo,
    release_date: str,
    public_title: str,
    public_summary: str,
    public_description: str,
    public_category: str,
    internal_category: str,
    internal_title: str,
    internal_summary: str,
    internal_description: str,
    affected_features: Iterable[str],
    changed_files: Iterable[str],
    technical_notes: str,
) -> None:
    validate_public_text(public_title, "public_title")
    validate_public_text(public_summary, "public_summary")
    validate_public_text(public_description, "public_description")

    text = models_kt.read_text(encoding="utf-8")
    if f"versionCode = {new_ver.version_code}," in text:
        raise ValueError(f"VersionHistoryModels.kt already contains versionCode = {new_ver.version_code}.")

    anchor = "    ).sortedBy { it.versionCode }"
    anchor_idx = text.rfind(anchor)
    if anchor_idx == -1:
        raise ValueError(f"Could not find catalog closing anchor '{anchor}' in {models_kt}")

    features_list = list(affected_features) or ["Game Update"]
    files_list = list(changed_files) or ["version.properties", "VERSIONING.md"]

    features_kt = ", ".join(f'"{kotlin_escape(f)}"' for f in features_list)
    files_kt = ",\n                        ".join(f'"{kotlin_escape(f)}"' for f in files_list)

    record_block = f""",
        VersionRecord(
            versionName = "{new_ver.version_name}",
            versionCode = {new_ver.version_code},
            releaseDate = "{kotlin_escape(release_date)}",
            publicSummary = "{kotlin_escape(public_summary)}",
            publicPreservedSummary = "{kotlin_escape(DEFAULT_PUBLIC_PRESERVED)}",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.{public_category},
                    title = "{kotlin_escape(public_title)}",
                    description = "{kotlin_escape(public_description)}"
                )
            ),
            summary = "{kotlin_escape(internal_summary)}",
            preservedSystemsSummary = "{kotlin_escape(DEFAULT_INTERNAL_PRESERVED)}",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.{internal_category},
                    title = "{kotlin_escape(internal_title)}",
                    description = "{kotlin_escape(internal_description)}",
                    affectedFeatures = listOf({features_kt}),
                    changedFiles = listOf(
                        {files_kt}
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "{kotlin_escape(technical_notes)}"
                )
            )
        )"""

    # Ensure previous record closes cleanly right before `anchor`
    prefix = text[:anchor_idx].rstrip()
    suffix = "\n" + text[anchor_idx:]
    updated_text = prefix + record_block + suffix
    models_kt.write_text(updated_text, encoding="utf-8")


def detect_changed_files_for_notes(root: Path) -> List[str]:
    git_dir = root / ".git"
    if git_dir.exists():
        try:
            res = subprocess.run(
                ["git", "status", "--porcelain"],
                cwd=str(root),
                capture_output=True,
                text=True,
                check=False,
            )
            if res.returncode == 0 and res.stdout.strip():
                paths = []
                for line in res.stdout.splitlines():
                    p = line[3:].strip().split(" -> ")[-1]
                    if p and p not in {".version_batch_state.json"}:
                        paths.append(p)
                if paths:
                    return paths[:12]
        except OSError:
            pass
    return [
        "version.properties",
        "VERSIONING.md",
        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
    ]


def apply_version_update(
    root: Path,
    bump_type: str = "patch",
    title: str = "Gameplay & Visual Maintenance",
    summary: str = "",
    public_title: str = "",
    public_summary: str = "",
    public_description: str = "",
    affected_features: Optional[List[str]] = None,
    changed_files: Optional[List[str]] = None,
    technical_notes: str = "Automated semantic version increment batch.",
    batch_id: Optional[str] = None,
    release_date: Optional[str] = None,
    force: bool = False,
    dry_run: bool = False,
) -> VersionUpdateResult:
    props_path = root / "version.properties"
    md_path = root / "VERSIONING.md"
    models_path = root / "app/src/main/java/com/example/game/VersionHistoryModels.kt"
    state_path = root / ".version_batch_state.json"

    current = parse_version_properties(props_path)
    fingerprint = compute_workspace_fingerprint(root)
    state = load_state(state_path)

    if not force:
        if batch_id and state.get("last_batch_id") == batch_id:
            return VersionUpdateResult(
                bumped=False,
                reason="duplicate_batch_id",
                previous_version=current,
                new_version=current,
                fingerprint=fingerprint,
                batch_id=batch_id,
            )
        if state.get("last_batch_fingerprint") == fingerprint and state.get("last_version_code") == current.version_code:
            return VersionUpdateResult(
                bumped=False,
                reason="unchanged_workspace_batch",
                previous_version=current,
                new_version=current,
                fingerprint=fingerprint,
                batch_id=batch_id,
            )

    new_ver = bump_semantic_version(current, bump_type)
    eff_date = release_date or dt.date.today().isoformat()

    bump_kind = bump_type.strip().lower()
    if bump_kind == "patch":
        pub_cat = "GAMEPLAY_IMPROVEMENTS"
        int_cat = "IMPROVEMENTS"
    elif bump_kind == "minor":
        pub_cat = "NEW_FEATURES"
        int_cat = "NEW_FEATURES"
    else:
        pub_cat = "CONTENT_CHANGES"
        int_cat = "TECHNICAL_CHANGES"

    eff_title = title.strip()
    eff_summary = (summary or f"{eff_title} (v{new_ver.version_name}, versionCode {new_ver.version_code}).").strip()
    eff_pub_title = (public_title or eff_title).strip()
    eff_pub_summary = (public_summary or f"{eff_title} with preserved campaign, gear, and player progress.").strip()
    eff_pub_desc = (public_description or eff_pub_summary).strip()
    eff_files = changed_files if changed_files else detect_changed_files_for_notes(root)
    for required in ("version.properties", "VERSIONING.md", "app/src/main/java/com/example/game/VersionHistoryModels.kt"):
        if required not in eff_files:
            eff_files.append(required)

    # Validate before mutating any file so updates are atomic on error
    validate_public_text(eff_pub_title, "public_title")
    validate_public_text(eff_pub_summary, "public_summary")
    validate_public_text(eff_pub_desc, "public_description")

    if dry_run:
        return VersionUpdateResult(
            bumped=True,
            reason="dry_run",
            previous_version=current,
            new_version=new_ver,
            fingerprint=fingerprint,
            batch_id=batch_id,
        )

    write_version_properties(props_path, new_ver)
    append_versioning_md(md_path, new_ver, eff_title, eff_summary)
    append_version_history_model(
        models_kt=models_path,
        new_ver=new_ver,
        release_date=eff_date,
        public_title=eff_pub_title,
        public_summary=eff_pub_summary,
        public_description=eff_pub_desc,
        public_category=pub_cat,
        internal_category=int_cat,
        internal_title=eff_title,
        internal_summary=eff_summary,
        internal_description=eff_summary,
        affected_features=affected_features or [eff_title],
        changed_files=eff_files,
        technical_notes=technical_notes,
    )

    save_state(
        state_path,
        {
            "last_batch_fingerprint": fingerprint,
            "last_batch_id": batch_id,
            "last_version_name": new_ver.version_name,
            "last_version_code": new_ver.version_code,
            "updated_at": eff_date,
        },
    )

    return VersionUpdateResult(
        bumped=True,
        reason="incremented",
        previous_version=current,
        new_version=new_ver,
        fingerprint=fingerprint,
        batch_id=batch_id,
    )


def run_git_pre_commit(root: Path, bump_type: str, title: str) -> int:
    res = subprocess.run(
        ["git", "diff", "--cached", "--name-only"],
        cwd=str(root),
        capture_output=True,
        text=True,
        check=False,
    )
    if res.returncode != 0:
        print("update_version.py: unable to inspect staged Git changes.", file=sys.stderr)
        return 1
    staged = [line.strip() for line in res.stdout.splitlines() if line.strip()]
    non_version_staged = [p for p in staged if p not in IGNORED_RELATIVE_PATHS]
    if not non_version_staged:
        print("update_version.py: no non-version staged files; skipping automatic version increment.")
        return 0

    staged_hash = hashlib.sha256("\n".join(sorted(staged)).encode("utf-8")).hexdigest()[:16]
    result = apply_version_update(
        root=root,
        bump_type=bump_type,
        title=title,
        summary=f"{title} across {len(non_version_staged)} updated file(s).",
        public_title=title,
        public_summary="Applied gameplay refinements and stability updates while keeping all campaign progress and settings intact.",
        public_description="Delivered polished gameplay adjustments and reliability improvements across active missions.",
        changed_files=non_version_staged,
        batch_id=f"git-staged-{staged_hash}",
    )
    if result.bumped:
        subprocess.run(
            [
                "git",
                "add",
                "version.properties",
                "VERSIONING.md",
                "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                ".version_batch_state.json",
            ],
            cwd=str(root),
            check=True,
        )
        print(
            f"update_version.py: bumped {result.previous_version.version_name} "
            f"({result.previous_version.version_code}) -> {result.new_version.version_name} "
            f"({result.new_version.version_code}) and staged updated files."
        )
    else:
        print(f"update_version.py: skipped ({result.reason}).")
    return 0


def main(argv: Optional[List[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Automatic semantic version & changelog updater for RHD 2D.")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent, help="Project root directory")
    parser.add_argument("--bump", choices=["patch", "minor", "major"], default="patch", help="Semantic bump type (default: patch)")
    parser.add_argument("--title", default="Gameplay & Visual Polish", help="Short developer/changelog title")
    parser.add_argument("--summary", default="", help="Internal changelog summary")
    parser.add_argument("--public-title", default="", help="Player-facing change title")
    parser.add_argument("--public-summary", default="", help="Player-facing summary (non-technical)")
    parser.add_argument("--public-description", default="", help="Player-facing change detail (non-technical)")
    parser.add_argument("--feature", action="append", dest="features", help="Affected feature tag (repeatable)")
    parser.add_argument("--file", action="append", dest="files", help="Changed file path (repeatable)")
    parser.add_argument("--notes", default="Automated version update via scripts/update_version.py.", help="Internal technical notes")
    parser.add_argument("--batch-id", default=None, help="Explicit batch identifier to guarantee idempotency")
    parser.add_argument("--date", default=None, help="Release date YYYY-MM-DD (default: today)")
    parser.add_argument("--force", action="store_true", help="Force version increment even if workspace fingerprint matches")
    parser.add_argument("--dry-run", action="store_true", help="Calculate version bump without modifying files")
    parser.add_argument("--git-hook", action="store_true", help="Run inside Git pre-commit hook")
    args = parser.parse_args(argv)

    root = args.root.resolve()
    if args.git_hook:
        return run_git_pre_commit(root, args.bump, args.title)

    try:
        result = apply_version_update(
            root=root,
            bump_type=args.bump,
            title=args.title,
            summary=args.summary,
            public_title=args.public_title,
            public_summary=args.public_summary,
            public_description=args.public_description,
            affected_features=args.features,
            changed_files=args.files,
            technical_notes=args.notes,
            batch_id=args.batch_id,
            release_date=args.date,
            force=args.force,
            dry_run=args.dry_run,
        )
    except ValueError as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1

    if result.bumped:
        action = "Would bump" if args.dry_run else "Bumped"
        print(
            f"{action} version: {result.previous_version.version_name} (code {result.previous_version.version_code}) "
            f"-> {result.new_version.version_name} (code {result.new_version.version_code})"
        )
    else:
        print(
            f"Skipped duplicate version increment ({result.reason}); keeping "
            f"{result.previous_version.version_name} (code {result.previous_version.version_code})."
        )
    return 0


if __name__ == "__main__":
    sys.exit(main())
