"""Exercise the deployed container mode, wallet CLI, and persistent storage."""

import argparse
import http.client
import json
import re
import secrets
import subprocess
import time
import urllib.request
import uuid


def docker(*args, stdin=None):
    result = subprocess.run(
        ["docker", *args], input=stdin, text=True, capture_output=True, timeout=60
    )
    if result.returncode:
        raise RuntimeError(f"docker {args[0]} failed: {result.stderr.strip()}")
    return result.stdout


def check_health(container):
    binding = docker("port", container, "8080/tcp").strip()
    url = f"http://{binding}/health"
    for attempt in range(30):
        try:
            with urllib.request.urlopen(url, timeout=1) as response:
                if response.status != 200 or json.load(response) != {"status": "UP"}:
                    raise RuntimeError("Unexpected response from /health")
            return
        except (OSError, http.client.HTTPException):
            if attempt == 29:
                raise
            time.sleep(1)


def cli(container, lines):
    return docker(
        "exec", "-i", container, "java", "-cp", "/opt/app/application.jar", "org.example.Main",
        stdin="\n".join(lines) + "\n",
    )


def check_wallet(output):
    for line in ("Вы вошли как e2e.", "Общий доход: 100.0", "Общие расходы: 35.0"):
        if line not in output.splitlines():
            raise AssertionError(f"Missing line: {line}\n{output}")
    if not re.search(r"^Еда\s*\|\s*35\s*\|\s*30\s*\|\s*-5\s*$", output, re.MULTILINE):
        raise AssertionError(f"Unexpected category budget\n{output}")


def test_image(image):
    run_id = uuid.uuid4().hex
    volume = f"finance-e2e-{run_id}"
    first, second = f"{volume}-first", f"{volume}-second"
    password = secrets.token_urlsafe(24)
    docker("volume", "create", volume)
    try:
        for container in (first, second):
            docker(
                "run", "--pull=never", "-d", "--name", container, "-p", "127.0.0.1::8080",
                "--mount", f"type=volume,source={volume},target=/data", image, "serve",
            )
            check_health(container)
            print(f"{container}: /health returned UP", flush=True)
            if container == first:
                output = cli(container, [
                    "register", "e2e", password, "login", "e2e", password,
                    "income-category", "Зарплата", "income", "Зарплата", "100",
                    "expense-category", "Еда", "budget", "Еда", "30",
                    "expense", "Еда", "35", "report", "exit",
                ])
                if "бюджет категории «Еда» превышен на 5" not in output:
                    raise AssertionError(f"Missing budget alert\n{output}")
            else:
                output = cli(container, ["login", "e2e", password, "report", "exit"])
            check_wallet(output)
            print(output[output.index("Общий доход:"):].rstrip(), flush=True)
            docker("rm", "-f", container)
    finally:
        subprocess.run(["docker", "rm", "-f", first, second], capture_output=True, timeout=20)
        docker("volume", "rm", volume)
    print("E2E passed: registration, transactions, budget alert, and wallet restore.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("image", help="Tag of a Docker image available locally")
    test_image(parser.parse_args().image)
