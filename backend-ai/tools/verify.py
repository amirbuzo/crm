"""Run the assistant tests with a temporary PostgreSQL 16 cluster and JDK 25."""
import os
import secrets
import subprocess
import time
import uuid
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]


def docker(*args, env=None, input_text=None, quiet=False):
    subprocess.run(
        ["docker", *args], check=True, text=True, input=input_text, env=env,
        stdout=subprocess.DEVNULL if quiet else None,
    )


def main():
    name = "crm-ai-test-" + uuid.uuid4().hex[:12]
    reader_password = secrets.token_hex(24)
    env = dict(os.environ, POSTGRES_PASSWORD=secrets.token_hex(24),
               AI_TEST_DB_PASSWORD=reader_password,
               AI_TEST_DATABASE_URL=f"jdbc:postgresql://{name}:5432/crm_ai_test")
    env["AI_TEST_ADMIN_PASSWORD"] = env["POSTGRES_PASSWORD"]
    docker("network", "create", name, quiet=True)
    try:
        docker("run", "-d", "--rm", "--network", name, "--name", name,
               "--tmpfs", "/var/lib/postgresql/data", "-e", "POSTGRES_PASSWORD",
               "-e", "POSTGRES_DB=crm_ai_test", "postgres:16-alpine", env=env, quiet=True)
        try:
            for _ in range(60):
                if subprocess.run(["docker", "exec", name, "pg_isready", "-h",
                                   "127.0.0.1", "-U", "postgres", "-d", "crm_ai_test"],
                                  stdout=subprocess.DEVNULL).returncode == 0:
                    break
                time.sleep(1)
            else:
                raise RuntimeError("Test database did not become ready within 60 seconds")
            sql = (ROOT / "sql/test-fixture.sql").read_text(encoding="utf-8")
            sql += "\n\\set ai_password '" + reader_password + "'\n"
            sql += (ROOT / "sql/grants.sql").read_text(encoding="utf-8")
            docker("exec", "-i", name, "psql", "-Xq", "-v", "ON_ERROR_STOP=1",
                   "-U", "postgres", "-d", "crm_ai_test", input_text=sql)
            docker("run", "--rm", "--network", name,
                   "--mount", f"type=bind,source={ROOT},target=/build",
                   "--mount", "type=volume,source=backend-ai-maven-cache,target=/root/.m2",
                   "-w", "/build", "-e", "AI_TEST_DATABASE_URL", "-e", "AI_TEST_DB_PASSWORD",
                   "-e", "AI_TEST_ADMIN_PASSWORD", "maven:3.9-eclipse-temurin-25",
                   "mvn", "-q", "verify", env=env)
        finally:
            docker("rm", "-f", name, quiet=True)
    finally:
        docker("network", "rm", name, quiet=True)


if __name__ == "__main__":
    main()
