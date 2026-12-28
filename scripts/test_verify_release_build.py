import unittest

import verify_release_build as check


class VerifyReleaseBuildTest(unittest.TestCase):
    def test_reports_removed_and_renamed_classes(self):
        mapping = "a.Kept -> a.Kept:\n    int f -> a\na.Renamed -> x.y:\n"
        self.assertEqual(
            ["a.Renamed: renamed to x.y", "a.Gone: removed by R8"],
            check.mapping_problems(mapping, ["a.Kept", "a.Renamed", "a.Gone"]),
        )

    def test_requires_the_native_library_for_every_phone_abi(self):
        self.assertEqual(1, len(check.apk_problems({"lib/arm64-v8a/libsqlcipher.so"})))

    def test_finds_every_worker_in_the_sources(self):
        names = {name.rsplit(".", 1)[1] for name in check.workers()}
        self.assertEqual(
            {"SyncWorker", "MonthlyGoalDepositWorker", "ProfileOccasionWorker",
             "DebtDueReminderWorker", "InactivityReminderWorker"},
            names,
        )


if __name__ == "__main__":
    unittest.main()
