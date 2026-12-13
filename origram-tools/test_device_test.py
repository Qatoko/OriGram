import contextlib
from io import StringIO
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import device_test
from device_metrics import display_info, frame_stats, memory_stats, startup_times


class DeviceWorkflowTest(unittest.TestCase):
    def test_remembered_phone_is_reconnected_at_the_new_mdns_address(self):
        def fake_adb(*args, **kwargs):
            calls.append(args[1:])
            if args[1:] == ("devices", "-l"):
                return ("List of devices attached\n192.168.0.4:42000 device model:Infinix_X6873\n"
                        if ("connect", "192.168.0.4:42000") in calls else "List of devices attached\n")
            if args[1:] == ("mdns", "services"):
                return ("adb-other-random _adb-tls-connect._tcp 192.168.0.6:37000\n"
                        "adb-testserial-random _adb-tls-pairing._tcp 192.168.0.4:37001\n"
                        "adb-testserial-random _adb-tls-connect._tcp 192.168.0.4:42000\n")
            if args[-1] == "getprop ro.product.model":
                return "Infinix X6873\n"
            if args[-1] == "getprop ro.serialno":
                return "testserial\n"
            if args[1:] == ("connect", "192.168.0.4:42000"):
                return "connected\n"
            self.fail(f"unexpected ADB call: {args}")

        calls = []
        with tempfile.TemporaryDirectory() as directory:
            local = Path(directory)
            (local / "device.json").write_text(json.dumps({"hardware": "testserial"}))
            with patch.object(device_test, "STATE", local), patch.object(device_test, "run", fake_adb):
                self.assertEqual(device_test.find_device("adb.exe", None).serial, "192.168.0.4:42000")
        self.assertEqual([call for call in calls if call[0] == "connect"], [("connect", "192.168.0.4:42000")])

    def test_screen_action_stops_before_adb_without_consent(self):
        with patch("sys.argv", ["device_test.py", "tap", "10", "20"]), contextlib.redirect_stderr(StringIO()):
            with patch.object(device_test, "windows_adb") as adb:
                self.assertEqual(device_test.main(), 1)
                adb.assert_not_called()

    def test_foreground_check_rejects_another_app(self):
        device = device_test.Device("adb.exe", "fixture")
        with patch.object(device, "shell", return_value="  mCurrentFocus=Window{1 u0 other.app/.Main}\n"):
            with self.assertRaises(RuntimeError):
                device.foreground()

    def test_default_install_keeps_data(self):
        device = device_test.Device("adb.exe", "fixture")
        args = device_test.argparse.Namespace(command="install")
        with patch.object(device, "command", return_value="Success\n") as adb:
            with patch.object(device_test, "wsl_path", return_value=r"C:\test space\app.apk"):
                device_test.use_device(device, args, {"path": "/test space/app.apk"})
        adb.assert_called_once_with("install", "-r", r"C:\test space\app.apk", timeout=180)

    def test_launcher_is_restricted_to_origram_package(self):
        device = device_test.Device("adb.exe", "fixture")
        component = "org.origram.messenger/org.telegram.ui.LaunchActivity"
        with patch.object(device, "shell", return_value=f"priority=0\n{component}\n") as shell:
            self.assertEqual(device_test.launcher(device), component)
        self.assertEqual(shell.call_args.args[-2:], ("-p", "org.origram.messenger"))


class DeviceMetricsTest(unittest.TestCase):
    def test_active_display_and_startup(self):
        modes = ('DisplayDeviceInfo{"phone", modeId 4, supportedModes '
                 '[{id=1, width=1224, height=2720, fps=144.00002}, '
                 '{id=4, width=1224, height=2720, fps=60.0}], type INTERNAL}')
        self.assertEqual(display_info(modes), {"physical_px": [1224, 2720],
                                               "refresh_hz": 60.0, "supported_hz": [60.0, 144.0]})
        self.assertEqual(startup_times("Status: ok\nLaunchState: COLD\nTotalTime: 430\nWaitTime: 460\n"),
                         {"launch_state": "COLD", "TotalTime_ms": 430, "WaitTime_ms": 460})

    def test_flagged_frames_are_ignored_and_deadlines_use_device_timestamps(self):
        profile = (
            "Total frames rendered: 4\nJanky frames: 1 (25%)\nNumber Missed Vsync: 1\n"
            "---PROFILEDATA---\n"
            "Flags,IntendedVsync,FrameCompleted,FrameDeadline,\n"
            "0,1000000000,1006000000,1008333333,\n"
            "0,1008333333,1023333333,1016666666,\n"
            "1,1016666666,1040000000,1025000000,\n"
            "0,1025000000,1028000000,9223372036854775807,\n"
            "---PROFILEDATA---\n"
        )
        result = frame_stats(profile)
        self.assertEqual(result["recent_frame_count"], 3)
        self.assertEqual(result["recent_frames_with_deadline"], 2)
        self.assertEqual(result["recent_frames_over_deadline"], 1)
        self.assertEqual(result["gfxinfo_counters"]["missed_vsync"], 1)
        self.assertIsNone(frame_stats("")["app_completion_ms"])

    def test_memory_summary_preserves_unknown_fields(self):
        self.assertEqual(memory_stats("  TOTAL PSS: 100 TOTAL RSS: 120 TOTAL SWAP PSS: 4\n"),
                         {"total_pss_kib": 100, "total_rss_kib": 120, "total_swap_pss_kib": 4})
        self.assertIsNone(memory_stats("No process found")["total_pss_kib"])


if __name__ == "__main__":
    unittest.main()
