#!/usr/bin/env python3
"""Destructive regression fixtures ONLY in a new disposable database on localhost."""
import os
from pathlib import Path
import shutil
import subprocess
import uuid

ROOT = Path(__file__).resolve().parents[1]
BACKEND = ROOT / "backend"
ENV = os.environ.copy()
HOST = ENV.get("PGHOST", "127.0.0.1")
if HOST not in ("localhost", "127.0.0.1"):
    raise SystemExit("Regression fixtures require a disposable LOCAL PostgreSQL server")
ENV["PGHOST"] = HOST
ENV.setdefault("PGPORT", "5432")
ENV.setdefault("PGUSER", "postgres")
ENV.setdefault("PGPASSWORD", "disposable-test-password")
ENV["PGCONNECT_TIMEOUT"] = "5"
PSQL = shutil.which("psql")
if not PSQL:
    raise SystemExit("Install PostgreSQL client tools (psql)")
DATABASE = "orbit_adoption_test_" + uuid.uuid4().hex


def sql(query, database=DATABASE):
    result = subprocess.run([PSQL, "-X", "-v", "ON_ERROR_STOP=1", "-At", "-d", database, "-c", query],
                            env=ENV, capture_output=True, text=True, timeout=30)
    if result.returncode:
        raise AssertionError(result.stderr)
    return result.stdout.strip()


subprocess.run(["./mvnw", "-q", "dependency:build-classpath", "-Dmdep.outputFile=target/adoption-classpath.txt",
                "-Dmdep.includeScope=runtime"], cwd=BACKEND, check=True)
classpath = (BACKEND / "target/adoption-classpath.txt").read_text().strip()
classes = BACKEND / "target/adoption-test-classes"
classes.mkdir(exist_ok=True)
subprocess.run(["javac", "--release", "17", "-proc:none", "-cp", classpath, "-d", str(classes),
                "tools/AdoptLegacySchema.java"], cwd=BACKEND, check=True)


def adopt(mode, success, host=HOST, backup=True):
    env = {**ENV, "DB_URL": f"jdbc:postgresql://{HOST}:{ENV['PGPORT']}/{DATABASE}",
           "DB_USERNAME": ENV["PGUSER"], "DB_PASSWORD": ENV["PGPASSWORD"]}
    env.pop("ORBIT_ADOPTION_BACKUP_CONFIRMED", None)
    if backup:
        env["ORBIT_ADOPTION_BACKUP_CONFIRMED"] = "yes"
    result = subprocess.run(["java", "-cp", str(classes) + os.pathsep + classpath,
                             "AdoptLegacySchema", mode, host, DATABASE], cwd=BACKEND,
                            env=env, capture_output=True, text=True, timeout=90)
    assert (result.returncode == 0) == success, result.stdout + result.stderr


def unchanged():
    assert sql("SELECT to_regclass('public.flyway_schema_history') IS NULL") == "t"
    assert sql("SELECT count(*) FROM pg_indexes WHERE schemaname='public' AND indexname='idx_boards_user'") == "0"
    assert sql("SELECT count(*) FROM pg_namespace WHERE nspname LIKE 'orbit_adoption_%'") == "0"


try:
    sql(f'CREATE DATABASE "{DATABASE}"', "postgres")
    for name in ("V1__orbit_schema.sql", "V2__task_offline_mutations.sql", "V3__task_resume_note.sql"):
        sql((BACKEND / "src/main/resources/db/migration" / name).read_text())
    sql("""
        INSERT INTO users(id,email,password_hash,display_name,current_energy_level)
        VALUES ('11111111-1111-1111-1111-111111111111','fixture@example.test','fixture','Fixture','MEDIUM');
        INSERT INTO tasks(id,user_id,title,status,urgency,energy_required,resume_note)
        VALUES ('22222222-2222-2222-2222-222222222222','11111111-1111-1111-1111-111111111111',
                'Ghi việc tiếng Việt','TODO','MEDIUM','LOW','Mở lại trang 2');
        ALTER TABLE users ALTER COLUMN created_at TYPE timestamp(6) with time zone;
        ALTER TABLE calendar_connections DROP CONSTRAINT calendar_connections_user_id_fkey;
        ALTER TABLE refresh_tokens DROP CONSTRAINT refresh_tokens_user_id_fkey;
        ALTER TABLE password_reset_tokens DROP CONSTRAINT password_reset_tokens_user_id_fkey;
        DROP INDEX idx_boards_user, idx_tasks_user, idx_tasks_board, idx_subtasks_task, idx_focus_sessions_user_created;
    """)
    before = sql("SELECT md5(row_to_json(t)::text) FROM tasks t")
    adopt("check", True, backup=False)
    unchanged()
    print("PASS check rolls back all DDL and creates no history")
    adopt("apply", False, host="wrong-host.invalid")
    adopt("apply", False, backup=False)
    unchanged()
    print("PASS wrong target / missing backup confirmation refused")
    sql("ALTER TABLE tasks ALTER COLUMN sync_version DROP NOT NULL")
    adopt("apply", False)
    unchanged()
    sql("ALTER TABLE tasks ALTER COLUMN sync_version SET NOT NULL")
    print("PASS unknown schema drift refused before baseline")
    sql("""INSERT INTO refresh_tokens VALUES ('33333333-3333-3333-3333-333333333333',
        '44444444-4444-4444-4444-444444444444','fixture',now())""")
    adopt("apply", False)
    unchanged()
    assert sql("SELECT count(*) FROM refresh_tokens") == "1"
    sql("DELETE FROM refresh_tokens")
    print("PASS orphan FK rejects adoption and rolls back earlier indexes")
    # Equivalent Hibernate index names must not create duplicates.
    sql("CREATE INDEX legacy_board_owner ON boards(user_id)")
    adopt("apply", True)
    assert sql("SELECT count(*) FROM pg_indexes WHERE schemaname='public' AND indexname='idx_boards_user'") == "0"
    assert sql("SELECT version || '|' || type || '|' || success FROM flyway_schema_history") == "3|BASELINE|true"
    assert sql("SELECT md5(row_to_json(t)::text) FROM tasks t") == before
    adopt("apply", True)
    assert sql("SELECT count(*) FROM flyway_schema_history") == "1"
    assert sql("SELECT md5(row_to_json(t)::text) FROM tasks t") == before
    print("PASS baseline V3, semantic index reuse, data preservation and repeat apply")
finally:
    sql(f'DROP DATABASE IF EXISTS "{DATABASE}" WITH (FORCE)', "postgres")
