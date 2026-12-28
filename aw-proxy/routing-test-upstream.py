import json
import os
from http.server import BaseHTTPRequestHandler, HTTPServer


class EchoHandler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path == "/auth/swagger-ui.html":
            self.send_response(302)
            self.send_header("Location", "/auth/swagger-ui/index.html")
            self.end_headers()
            return
        self.respond()

    def do_POST(self):
        self.respond()

    def respond(self):
        body = self.rfile.read(int(self.headers.get("Content-Length", 0)))
        response = json.dumps({
            "upstream": os.environ["UPSTREAM_NAME"],
            "method": self.command,
            "path": self.path,
            "body": body.decode("utf-8"),
            "host": self.headers.get("Host"),
            "forwarded_host": self.headers.get("X-Forwarded-Host"),
            "forwarded_port": self.headers.get("X-Forwarded-Port"),
            "forwarded_proto": self.headers.get("X-Forwarded-Proto"),
        }).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(response)))
        self.end_headers()
        self.wfile.write(response)

    def log_message(self, format, *args):
        # Keep the test fixture quiet; routing assertions report unexpected responses.
        pass


HTTPServer(("0.0.0.0", 8080), EchoHandler).serve_forever()  # NOSONAR: isolated test network.
