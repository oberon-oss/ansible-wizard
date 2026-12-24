import json
import os
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path
from urllib.parse import urlsplit


PROXY_DIR = Path(__file__).resolve().parent
COMPOSE_FILE = PROXY_DIR / "compose.routing-test.yaml"
PROJECT_NAME = f"ansible-wizard-proxy-routing-test-{os.getpid()}"
PORT = os.environ.get("PROXY_ROUTING_TEST_PORT", "18081")
BASE_URL = f"http://127.0.0.1:{PORT}"
HOST_HEADER = f"ansible-wizard.test:{PORT}"


def compose(*arguments, check=True):
    subprocess.run(
        ["docker", "compose", "-p", PROJECT_NAME, "-f", str(COMPOSE_FILE), *arguments],
        check=check,
        cwd=PROXY_DIR,
    )


def validate_template():
    template = (PROXY_DIR / "default.conf").read_text()
    for upstream in ("GUI", "BACKEND", "AUTH"):
        variable = f"{upstream}_UPSTREAM"
        assert "${" + variable + "}" not in template, f"Use unbraced ${variable} in default.conf"
        assert "$" + variable in template, f"Missing ${variable} in default.conf"


def request(path, method="GET", body=None):
    request = urllib.request.Request(
        BASE_URL + path,
        data=body,
        method=method,
        headers={"Host": HOST_HEADER, "Content-Type": "application/json"},
    )
    opener = urllib.request.build_opener(NoRedirectHandler)
    try:
        response = opener.open(request, timeout=3)
    except urllib.error.HTTPError as error:
        response = error
    return response.status, response.headers, response.read()


class NoRedirectHandler(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, response, code, message, headers, new_url):
        return None


def assert_echo(path, expected_upstream, expected_path, method="GET", body=None):
    status, _, content = request(path, method=method, body=body)
    assert status == 200, (path, status, content)
    response = json.loads(content)
    assert response["upstream"] == expected_upstream, response
    assert response["path"] == expected_path, response
    assert response["method"] == method, response
    assert response["body"] == (body or b"").decode("utf-8"), response
    assert response["host"] == HOST_HEADER, response
    assert response["forwarded_host"] == HOST_HEADER, response
    assert response["forwarded_port"] == PORT, response
    assert response["forwarded_proto"] == "http", response


def assert_redirect(path, expected_status, expected_location):
    status, headers, _ = request(path)
    assert status == expected_status, (path, status, headers)
    location = urlsplit(headers.get("Location", ""))
    assert location.path == expected_location, (path, headers)
    if location.netloc:
        assert location.netloc == HOST_HEADER, (path, headers)


def assert_status(path, expected_status):
    status, _, content = request(path)
    assert status == expected_status, (path, status, content)


def wait_for_proxy():
    for _ in range(60):
        try:
            responses = [request(path)[0] for path in (
                "/ansible-wizard/api/ready",
                "/ansible-wizard/auth/ready",
                "/ansible-wizard/ready",
            )]
            if responses == [200, 200, 200]:
                return
        except (OSError, TimeoutError):
            pass
        time.sleep(1)
    raise RuntimeError("The proxy did not become available")


def run_tests():
    wait_for_proxy()
    assert_redirect("/", 302, "/ansible-wizard/")
    assert_redirect("/ansible-wizard", 301, "/ansible-wizard/")
    assert_redirect("/ansible-wizard/api", 301, "/ansible-wizard/api/")
    assert_redirect("/ansible-wizard/auth", 301, "/ansible-wizard/auth/")
    assert_status("/api/v1/ansible-user", 404)
    assert_status("/auth/login", 404)
    assert_status("/anible-wizard/swagger-ui.html", 404)

    assert_echo("/ansible-wizard/?page=1", "gui", "/ansible-wizard/?page=1")
    assert_echo("/ansible-wizard/api/v1/ansible-user?page=1", "backend",
                "/ansible-wizard/api/v1/ansible-user?page=1")
    assert_echo("/ansible-wizard/auth/login?source=swagger", "auth", "/auth/login?source=swagger",
                method="POST", body=b'{"username":"dev"}')
    assert_redirect("/ansible-wizard/auth/swagger-ui.html", 302,
                    "/ansible-wizard/auth/swagger-ui/index.html")
    assert_echo("/ansible-wizard/swagger-ui.html?deepLinking=true", "backend",
                "/ansible-wizard/swagger-ui.html?deepLinking=true")
    assert_echo("/ansible-wizard/v3/api-docs?group=default", "backend",
                "/ansible-wizard/v3/api-docs?group=default")
    assert_echo("/ansible-wizard/apiary/resource", "gui", "/ansible-wizard/apiary/resource")
    assert_echo("/ansible-wizard/authentic/resource", "gui", "/ansible-wizard/authentic/resource")
    assert_echo("/ansible-wizard/swagger-ui-private", "gui", "/ansible-wizard/swagger-ui-private")


if __name__ == "__main__":
    try:
        validate_template()
        compose("up", "--build", "--detach")
        run_tests()
        print("Proxy routing integration tests passed")
    finally:
        compose("down", "--volumes", "--remove-orphans", check=False)