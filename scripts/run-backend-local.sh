#!/usr/bin/env bash
# Run from any directory; command-line properties keep private DB settings
# from accidentally switching a local SQLite run to PostgreSQL.
set -euo pipefail

orbit_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$orbit_root/backend"

if ! command -v java >/dev/null 2>&1; then
  echo "Cần cài JDK 17 trở lên để chạy backend." >&2
  exit 1
fi

exec ./mvnw spring-boot:run \
  -Dspring-boot.run.profiles=sqlite \
  "-Dspring-boot.run.arguments=--spring.datasource.url=\"jdbc:sqlite:${ORBIT_SQLITE_PATH:-orbit-local.sqlite}?foreign_keys=on&busy_timeout=5000\" --spring.datasource.driver-class-name=org.sqlite.JDBC --spring.datasource.username= --spring.datasource.password= --spring.jpa.properties.hibernate.dialect=org.hibernate.community.dialect.SQLiteDialect --server.address=127.0.0.1 --server.port=${ORBIT_LOCAL_PORT:-8080} --orbit.mail.mode=development"
