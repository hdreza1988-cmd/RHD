#!/usr/bin/env python3
"""Unit tests for scripts/update_version.py and scripts/install_hooks.sh."""

from __future__ import annotations

import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import update_version as uv  # noqa: E402


REPO_ROOT = Path(__file__).resolve().parent.parent


class UpdateVersionTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp_dir = Path(tempfile.mkdtemp(prefix="rhd_ver_test_"))
        (self.tmp_dir / "app/src/main/java/com/example/game").mkdir(parents=True)
        shutil.copy2(REPO_ROOT / "version.properties", self.tmp_dir / "version.properties")
        shutil.copy2(REPO_ROOT / "VERSIONING.md", self.tmp_dir / "VERSIONING.md")
        shutil.copy2(
            REPO_ROOT / "app/src/main/java/com/example/game/VersionHistoryModels.kt",
            self.tmp_dir / "app/src/main/java/com/example/game/VersionHistoryModels.kt",
        )
        # Seed a mock source file so workspace fingerprint tracks real edits
        (self.tmp_dir / "app/src/main/java/com/example/Dummy.kt").write_text("val v = 1\n", encoding="utf-8")

    def tearDown(self) -> None:
        shutil.rmtree(self.tmp_dir, ignore_errors=True)

    def test_patch_minor_major_and_history_preservation(self) -> None:
        initial = uv.parse_version_properties(self.tmp_dir / "version.properties")

        # 1. Default PATCH bump
        res_patch = uv.apply_version_update(
            root=self.tmp_dir,
            bump_type="patch",
            title="Desert Polish",
            public_summary="Polished desert terrain details and stability.",
            public_description="Improved desert surface shading and combat clarity.",
            release_date="2026-12-24",
        )
        self.assertTrue(res_patch.bumped)
        self.assertEqual(res_patch.new_version.major, initial.major)
        self.assertEqual(res_patch.new_version.minor, initial.minor)
        self.assertEqual(res_patch.new_version.patch, initial.patch + 1)
        self.assertEqual(res_patch.new_version.version_code, initial.version_code + 1)

        # 2. Simulate new batch edit -> MINOR bump resets PATCH=0 and increments CODE
        (self.tmp_dir / "app/src/main/java/com/example/Dummy.kt").write_text("val v = 2\n", encoding="utf-8")
        res_minor = uv.apply_version_update(
            root=self.tmp_dir,
            bump_type="minor",
            title="Feature Expansion",
            public_summary="Added new desert landmarks and weather polish.",
            public_description="Added upgraded desert ruins and dust effects.",
            release_date="2026-12-24",
        )
        self.assertTrue(res_minor.bumped)
        self.assertEqual(res_minor.new_version.minor, initial.minor + 1)
        self.assertEqual(res_minor.new_version.patch, 0)
        self.assertEqual(res_minor.new_version.version_code, initial.version_code + 2)

        # 3. Simulate new batch edit -> MAJOR bump resets MINOR=0, PATCH=0 and increments CODE
        (self.tmp_dir / "app/src/main/java/com/example/Dummy.kt").write_text("val v = 3\n", encoding="utf-8")
        res_major = uv.apply_version_update(
            root=self.tmp_dir,
            bump_type="major",
            title="Major Architecture Milestone",
            public_summary="Introduced next-generation campaign visuals.",
            public_description="Overhauled battlefield visual engine across campaigns.",
            release_date="2026-12-24",
        )
        self.assertTrue(res_major.bumped)
        self.assertEqual(res_major.new_version.major, initial.major + 1)
        self.assertEqual(res_major.new_version.minor, 0)
        self.assertEqual(res_major.new_version.patch, 0)
        self.assertEqual(res_major.new_version.version_code, initial.version_code + 3)

        # Verify historical entries preserved in VERSIONING.md and VersionHistoryModels.kt
        md_text = (self.tmp_dir / "VERSIONING.md").read_text(encoding="utf-8")
        self.assertIn("**1.0.0 (`versionCode = 1`)**", md_text)
        self.assertIn(f"**{res_patch.new_version.version_name} (`versionCode = {res_patch.new_version.version_code}`)**", md_text)
        self.assertIn(f"**{res_major.new_version.version_name} (`versionCode = {res_major.new_version.version_code}`)**", md_text)

        kt_text = (self.tmp_dir / "app/src/main/java/com/example/game/VersionHistoryModels.kt").read_text(encoding="utf-8")
        self.assertIn('versionName = "1.0.0"', kt_text)
        self.assertIn(f'versionName = "{res_major.new_version.version_name}"', kt_text)
        self.assertIn(f"versionCode = {res_major.new_version.version_code},", kt_text)

    def test_duplicate_batch_prevention_and_privacy_validation(self) -> None:
        first = uv.apply_version_update(
            root=self.tmp_dir,
            bump_type="patch",
            title="Unique Change Batch",
            public_summary="Smoothed battlefield transitions and desert stones.",
            batch_id="batch-alpha-1",
            release_date="2026-12-24",
        )
        self.assertTrue(first.bumped)

        # Running again on the exact same unchanged workspace does NOT bump
        second = uv.apply_version_update(
            root=self.tmp_dir,
            bump_type="patch",
            title="Unique Change Batch",
            public_summary="Smoothed battlefield transitions and desert stones.",
            release_date="2026-12-24",
        )
        self.assertFalse(second.bumped)
        self.assertEqual(second.reason, "unchanged_workspace_batch")
        self.assertEqual(second.new_version, first.new_version)

        # Even if workspace changes, reusing same batch_id does NOT bump
        (self.tmp_dir / "app/src/main/java/com/example/Dummy.kt").write_text("val v = 99\n", encoding="utf-8")
        third = uv.apply_version_update(
            root=self.tmp_dir,
            bump_type="patch",
            title="Duplicate Batch ID",
            public_summary="Smoothed battlefield transitions and desert stones.",
            batch_id="batch-alpha-1",
            release_date="2026-12-24",
        )
        self.assertFalse(third.bumped)
        self.assertEqual(third.reason, "duplicate_batch_id")

        # Forbidden internal terms in player-facing text must be rejected before mutating files
        before_ver = uv.parse_version_properties(self.tmp_dir / "version.properties")
        with self.assertRaises(ValueError):
            uv.apply_version_update(
                root=self.tmp_dir,
                bump_type="patch",
                title="Leaky Summary",
                public_summary="Updated VersionHistoryModels.kt and BuildConfig for this release.",
            )
        after_ver = uv.parse_version_properties(self.tmp_dir / "version.properties")
        self.assertEqual(before_ver, after_ver)

    def test_install_hooks_creates_pre_commit_when_git_dir_exists(self) -> None:
        (self.tmp_dir / ".git").mkdir()
        (self.tmp_dir / "scripts").mkdir()
        shutil.copy2(REPO_ROOT / "scripts/update_version.py", self.tmp_dir / "scripts/update_version.py")
        shutil.copy2(REPO_ROOT / "scripts/install_hooks.sh", self.tmp_dir / "scripts/install_hooks.sh")

        res = subprocess.run(
            ["bash", str(self.tmp_dir / "scripts/install_hooks.sh"), str(self.tmp_dir)],
            capture_output=True,
            text=True,
            check=False,
        )
        self.assertEqual(res.returncode, 0, msg=res.stderr)
        hook = self.tmp_dir / ".git/hooks/pre-commit"
        self.assertTrue(hook.exists())
        self.assertTrue(os.access(hook, os.X_OK))
        self.assertIn("scripts/update_version.py", hook.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
