"""Runs the 3 -> 4 migration and every DAO query against real SQLite.

It does not replace Room's own schema validation on a device; it catches SQL mistakes and data loss.
"""
import json
import pathlib
import re
import sqlite3
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOURCES = ROOT / "app/src/main/java/ir/hamedan/budgetmanagement/data/local"
SCHEMA_3 = next((ROOT / "app/schemas").glob("*/3.json"))
LITERAL = re.compile(r'"""(.*?)"""|"((?:[^"\\\n]|\\.)*)"', re.S)


def migration_statements():
    text = (SOURCES / "Schema4.kt").read_text(encoding="utf-8")
    body = text[text.index("listOf(") + len("listOf("):text.rindex(")")]
    statements, current = [], ""
    for line in body.splitlines():
        line = line.strip()
        current += "".join(m.group(2) or "" for m in LITERAL.finditer(line))
        if current and not line.endswith("+"):
            statements.append(current)
            current = ""
    return statements


def version_3():
    db = sqlite3.connect(":memory:")
    for entity in json.loads(SCHEMA_3.read_text())["database"]["entities"]:
        name = entity["tableName"]
        db.execute(entity["createSql"].replace("${TABLE_NAME}", name))
        for index in entity.get("indices", []):
            db.execute(index["createSql"].replace("${TABLE_NAME}", name))
    return db


class Migration3To4Test(unittest.TestCase):
    def test_keeps_existing_rows_and_adds_the_new_columns(self):
        db = version_3()
        db.execute("INSERT INTO sync_state (id, lastServerRevision, deviceId, accountUserId, syncSchemaVersion, "
                   "lastSuccessfulSyncAt, syncRequired) VALUES (1, 77, 'd', 'u', 1, 5, 0)")
        db.execute("INSERT INTO debt_payments (id, debtCreditId, deltaAmount, isSettled, operationType, "
                   "createdAt, updatedAt) VALUES ('p', 'x', 10, 0, 'DELTA', 1, 1)")
        for statement in migration_statements():
            db.execute(statement)
        self.assertEqual((77, None, 0), db.execute(
            "SELECT lastServerRevision, lastError, lastAttemptAt FROM sync_state").fetchone())
        self.assertEqual((10, None), db.execute(
            "SELECT deltaAmount, transactionId FROM debt_payments").fetchone())
        self.assertEqual(13, len(db.execute("PRAGMA table_info(sync_issues)").fetchall()))

    def test_every_dao_query_is_valid_on_version_4(self):
        db = version_3()
        for statement in migration_statements():
            db.execute(statement)
        checked = 0
        for source in (SOURCES / "dao").glob("*.kt"):
            text = source.read_text(encoding="utf-8")
            for match in re.finditer(r"@Query\s*\(\s*", text):
                literal = LITERAL.match(text, match.end())
                sql = literal.group(1) or literal.group(2)
                parameters = {name: 1 for name in re.findall(r":(\w+)", sql)}
                with self.subTest(source=source.name, sql=" ".join(sql.split())[:60]):
                    db.execute("EXPLAIN " + sql, parameters)
                    checked += 1
        self.assertGreater(checked, 40)


if __name__ == "__main__":
    unittest.main()
