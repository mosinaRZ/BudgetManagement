"""Runs the 4 -> 5 migration against real SQLite, on the exported version-4 schema."""
import json
import pathlib
import re
import sqlite3
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOURCE = ROOT / "app/src/main/java/ir/hamedan/budgetmanagement/data/local/Schema5.kt"
SCHEMA_4 = next((ROOT / "app/schemas").glob("*/4.json"))


class Migration4To5Test(unittest.TestCase):
    def test_keeps_existing_goals_and_adds_an_empty_schedule(self):
        db = sqlite3.connect(":memory:")
        for entity in json.loads(SCHEMA_4.read_text())["database"]["entities"]:
            name = entity["tableName"]
            db.execute(entity["createSql"].replace("${TABLE_NAME}", name))
        db.execute("INSERT INTO saving_goals (id, title, targetAmount, currentAmount, monthlyAmount, icon, "
                   "lastAutoDepositTimestamp, createdAt, updatedAt) VALUES ('g', 't', 10, 4, 1, 'x', 7, 8, 9)")
        for statement in re.findall(r'"(ALTER[^"]*)"', SOURCE.read_text(encoding="utf-8")):
            db.execute(statement)
        self.assertEqual((4, 7, 0, 0, 0), db.execute(
            "SELECT currentAmount, lastAutoDepositTimestamp, depositDay, depositMinute, depositScheduledAt "
            "FROM saving_goals").fetchone())


if __name__ == "__main__":
    unittest.main()
