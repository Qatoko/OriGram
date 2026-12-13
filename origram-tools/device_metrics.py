"""Parse the bounded Android diagnostics used by device_test.py."""

import csv
import re
import statistics


def display_info(output):
    panel = next((line for line in output.splitlines()
                  if "DisplayDeviceInfo{" in line and "type INTERNAL" in line), "")
    active = re.search(r"\bmodeId (\d+)", panel)
    modes = {int(mode): (int(width), int(height), round(float(rate), 2))
             for mode, width, height, rate in re.findall(
                 r"\{id=(\d+), width=(\d+), height=(\d+), fps=([\d.]+)", panel)}
    mode = modes.get(int(active[1])) if active else None
    current = re.search(r"mActiveSfDisplayMode=DisplayMode\{[^\n]*peakRefreshRate=([\d.]+)", output)
    return {
        "physical_px": list(mode[:2]) if mode else None,
        "refresh_hz": mode[2] if mode else float(current[1]) if current else None,
        "supported_hz": sorted({item[2] for item in modes.values()}),
    }


def startup_times(output):
    status = re.search(r"(?m)^Status:\s*(\S+)", output)
    if status is None or status[1] != "ok":
        raise ValueError("am start -W не подтвердил запуск OriGram.")
    result = {key + "_ms": int(value) for key, value in
              re.findall(r"(?m)^(TotalTime|WaitTime|ThisTime):\s*(\d+)", output)}
    state = re.search(r"(?m)^LaunchState:\s*(\S+)", output)
    if state:
        result["launch_state"] = state[1]
    return result


def percentiles(values):
    if not values:
        return None
    ordered = sorted(values)
    # Interpolate for short captures, including a one-frame sample.
    result = {}
    for percentile in (50, 90, 95, 99):
        rank = (len(ordered) - 1) * percentile / 100
        lower = int(rank)
        fraction = rank - lower
        upper = min(lower + 1, len(ordered) - 1)
        result[f"p{percentile}"] = round(ordered[lower] * (1 - fraction) + ordered[upper] * fraction, 2)
    return result


def frame_stats(output):
    durations = []
    overruns = []
    for index, block in enumerate(output.split("---PROFILEDATA---")):
        if index % 2 == 0:
            continue
        for row in csv.DictReader(block.strip().splitlines()):
            try:
                flags = int(row["Flags"])
                intended = int(row["IntendedVsync"])
                completed = int(row["FrameCompleted"])
            except (TypeError, ValueError, KeyError):
                continue
            if flags or not 0 < intended <= completed < 2**63 - 1:
                continue
            durations.append((completed - intended) / 1e6)
            deadline = (row.get("FrameDeadline") or "").strip()
            if deadline.isdecimal() and intended < int(deadline) < 2**63 - 1:
                overruns.append((completed - int(deadline)) / 1e6)
    counters = {}
    for label, key in {
        "Total frames rendered": "rendered",
        "Janky frames": "janky",
        "Janky frames (legacy)": "janky_legacy",
        "Number Missed Vsync": "missed_vsync",
    }.items():
        counts = re.findall(rf"(?m)^\s*{re.escape(label)}:\s*(\d+)\b", output)
        counters[key] = sum(map(int, counts)) if counts else None
    return {
        "gfxinfo_counters": counters,
        "recent_frame_count": len(durations),
        "app_completion_ms": percentiles(durations),
        "recent_frames_with_deadline": len(overruns),
        "recent_frames_over_deadline": sum(value > 0 for value in overruns) if overruns else None,
        "app_deadline_overrun_ms": percentiles(overruns),
    }


def memory_stats(output):
    columns = {
        "total_pss_kib": r"(?m)^\s*TOTAL PSS:\s*(\d+)",
        "total_rss_kib": r"(?m)^.*?\bTOTAL RSS:\s*(\d+)",
        "total_swap_pss_kib": r"(?m)^.*?\bTOTAL SWAP PSS:\s*(\d+)",
    }
    stats = {}
    for key, pattern in columns.items():
        samples = re.findall(pattern, output)
        stats[key] = sum(map(int, samples)) if samples else None
    return stats


def launch_summary(samples):
    values = [sample["TotalTime_ms"] for sample in samples if sample.get("TotalTime_ms", 0) > 0]
    return {
        "samples": samples,
        "total_time_ms": {
            "min": min(values), "median": statistics.median(values), "max": max(values),
        } if values else None,
    }
