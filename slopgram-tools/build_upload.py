#!/usr/bin/env python3
"""Compatibility entry point for the existing local build watcher."""
import runpy
from pathlib import Path

if __name__ == "__main__":
    runpy.run_path(str(Path(__file__).resolve().parents[1] / "origram-tools" / "build_upload.py"), run_name="__main__")
