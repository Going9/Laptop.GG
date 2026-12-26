from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import base64
import hashlib
import json
import re
import shutil
import socket
import subprocess
import tempfile
import threading
import time
import unittest
import urllib.error
import urllib.request

ROOT = Path(__file__).resolve().parents[2]


class Backend(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'

    def respond(self, status, body, content_type='text/plain; charset=utf-8'):
        data = body.encode('utf-8')
        self.send_response(status)
        self.send_header('Content-Type', content_type)
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        if self.command != 'HEAD':
            try:
                self.wfile.write(data)
            except (BrokenPipeError, ConnectionResetError):
                pass

    def do_GET(self):
        if self.path == '/':
            self.respond(200, 'app-home-ok')
        elif self.path == '/not-found':
            self.respond(404, 'app-404-body')
        elif self.path == '/error':
            self.respond(500, 'app-500-body')
        elif self.path == '/unavailable':
            self.respond(503, 'app-503-body')
        elif self.path == '/slow':
            time.sleep(0.6)
            self.respond(200, 'app-slow')
        elif self.path.startswith('/api/'):
            self.respond(200, '{"ok":true}', 'application/json')
        elif self.path.startswith('/actuator/'):
            self.respond(204, '')
        else:
            self.respond(200, 'app-other')

    def do_POST(self):
        length = int(self.headers.get('Content-Length', '0'))
        if length:
            self.rfile.read(length)
        self.respond(200, 'app-post-ok')

    do_HEAD = do_GET

    def log_message(self, *args):
        pass


class TestBackendServer(ThreadingHTTPServer):
    allow_reuse_address = True
    daemon_threads = True


@unittest.skipUnless(shutil.which('nginx'), 'nginx executable is required')
class MaintenanceNginxTest(unittest.TestCase):
    def setUp(self):
        self.backend = TestBackendServer(('127.0.0.1', 0), Backend)
        self.backend_port = self.backend.server_port
        self.backend_thread = threading.Thread(target=self.backend.serve_forever, daemon=True)
        self.backend_thread.start()
        self.temporary = tempfile.TemporaryDirectory()
        self.folder = Path(self.temporary.name)
        self.nginx = None
        self.port = None

    def tearDown(self):
        self.stop_backend()
        self.stop_nginx()
        self.temporary.cleanup()

    def start_backend(self):
        self.backend = TestBackendServer(('127.0.0.1', self.backend_port), Backend)
        self.backend_thread = threading.Thread(target=self.backend.serve_forever, daemon=True)
        self.backend_thread.start()

    def stop_backend(self):
        if getattr(self, 'backend', None) is not None:
            self.backend.shutdown()
            self.backend.server_close()
            self.backend = None
            self.backend_thread.join(timeout=5)

    def start_nginx(self):
        folder = self.folder
        snippets = folder / 'snippets'
        logs = folder / 'logs'
        www = folder / 'www'
        for directory in (snippets, logs, www, folder / 'body', folder / 'proxy', folder / 'fastcgi', folder / 'uwsgi', folder / 'scgi'):
            directory.mkdir(parents=True)
        shutil.copy(ROOT / 'ops/nginx/laptopgg-headers.conf', snippets / 'laptopgg-headers.conf')
        proxy = (ROOT / 'ops/nginx/laptopgg-proxy.conf').read_text()
        proxy = proxy.replace('127.0.0.1:8080', f'127.0.0.1:{self.backend_port}')
        proxy = proxy.replace('proxy_read_timeout 30s;', 'proxy_read_timeout 200ms;')
        (snippets / 'laptopgg-proxy.conf').write_text(proxy)
        shutil.copy(ROOT / 'ops/nginx/maintenance.html', www / 'maintenance.html')
        site = (ROOT / 'ops/nginx/laptopgg.conf').read_text()
        with socket.socket() as probe:
            probe.bind(('127.0.0.1', 0))
            port = probe.getsockname()[1]
        self.port = port
        site = site.replace('listen 80;', f'listen 127.0.0.1:{port};')
        site = site.replace('/etc/nginx/snippets/', f'{snippets}/')
        site = site.replace('/var/log/nginx/', f'{logs}/')
        site = site.replace('/var/www/laptopgg', str(www))
        (folder / 'site.conf').write_text(site)
        config = folder / 'nginx.conf'
        config.write_text(f'''
pid {folder}/nginx.pid;
error_log stderr warn;
events {{ worker_connections 64; }}
http {{
    access_log off;
    client_body_temp_path {folder}/body;
    proxy_temp_path {folder}/proxy;
    fastcgi_temp_path {folder}/fastcgi;
    uwsgi_temp_path {folder}/uwsgi;
    scgi_temp_path {folder}/scgi;
    include {ROOT}/ops/nginx/laptopgg-http.conf;
    include {folder}/site.conf;
}}
''')
        self.nginx = subprocess.Popen(
            ['nginx', '-p', str(folder), '-c', str(config), '-g', 'daemon off; master_process off;'],
            stdout=subprocess.DEVNULL, stderr=subprocess.PIPE)
        deadline = time.monotonic() + 5
        while True:
            try:
                response = self.request('/')
                if response.status == 200:
                    response.close()
                    return
                response.close()
            except urllib.error.URLError:
                pass
            if self.nginx.poll() is not None or time.monotonic() >= deadline:
                if self.nginx.poll() is not None:
                    _, errors = self.nginx.communicate(timeout=5)
                    self.fail('nginx did not start: ' + errors.decode())
                self.fail('nginx did not become ready')
            time.sleep(0.05)

    def stop_nginx(self):
        if getattr(self, 'nginx', None) is not None:
            self.nginx.terminate()
            self.nginx.communicate(timeout=5)
            self.nginx = None

    def request(self, path='/', method='GET', body=None):
        request = urllib.request.Request(
            f'http://127.0.0.1:{self.port}{path}', data=body, method=method,
            headers={'Accept': '*/*'})
        try:
            return urllib.request.urlopen(request, timeout=3)
        except urllib.error.HTTPError as error:
            return error

    def body(self, response):
        try:
            return response.read().decode('utf-8')
        finally:
            response.close()

    def assert_security_headers(self, response, style_hash):
        headers = response.headers
        self.assertEqual(headers.get('X-Content-Type-Options'), 'nosniff')
        self.assertEqual(headers.get('X-Frame-Options'), 'DENY')
        self.assertEqual(headers.get('Referrer-Policy'), 'strict-origin-when-cross-origin')
        self.assertEqual(headers.get('Permissions-Policy'), 'camera=(), microphone=(), geolocation=()')
        self.assertEqual(headers.get('Strict-Transport-Security'), 'max-age=86400')
        csp = headers.get('Content-Security-Policy')
        self.assertIsNotNone(csp)
        self.assertIn("default-src 'self'", csp)
        self.assertIn("script-src 'self' https://static.cloudflareinsights.com;", csp)
        self.assertIn("connect-src 'self' https://cloudflareinsights.com;", csp)
        self.assertIn(f"style-src 'self' '{style_hash}';", csp)
        self.assertIn("object-src 'none'", csp)
        self.assertIn("frame-ancestors 'none'", csp)
        self.assertNotIn("'unsafe-inline'", csp)

    def assert_maintenance_headers(self, response, style_hash):
        self.assertEqual(response.headers.get('Retry-After'), '30')
        self.assertEqual(response.headers.get('Cache-Control'), 'no-store')
        self.assert_security_headers(response, style_hash)

    def test_maintenance_page_when_app_is_down_and_normal_passthrough_when_up(self):
        site_config = (ROOT / 'ops/nginx/laptopgg.conf').read_text()
        self.assertNotIn('proxy_intercept_errors on', site_config)
        self.assertEqual(site_config.count('proxy_next_upstream off;'), 2)
        self.assertEqual(site_config.count('error_page 502 504 =503'), 2)
        page = (ROOT / 'ops/nginx/maintenance.html').read_text()
        style = re.search(r'<style>(.*?)</style>', page, re.S).group(1)
        style_hash = 'sha256-' + base64.b64encode(hashlib.sha256(style.encode('utf-8')).digest()).decode()

        self.start_nginx()
        try:
            # App is up: normal responses and app-generated errors pass through unchanged.
            response = self.request('/')
            self.assertEqual(response.status, 200)
            self.assertEqual(self.body(response), 'app-home-ok')
            self.assert_security_headers(response, style_hash)
            self.assertIsNone(response.headers.get('Retry-After'))

            for path, status, body in [('/not-found', 404, 'app-404-body'),
                                       ('/error', 500, 'app-500-body'),
                                       ('/unavailable', 503, 'app-503-body')]:
                response = self.request(path)
                self.assertEqual(response.status, status, path)
                self.assertEqual(self.body(response), body, path)
                self.assert_security_headers(response, style_hash)
                self.assertIsNone(response.headers.get('Retry-After'), path)

            api_ok = self.request('/api/laptops')
            self.assertEqual(api_ok.status, 200)
            self.assertEqual(self.body(api_ok), '{"ok":true}')
            crawl_up = self.request('/api/crawl/check')
            self.assertEqual(crawl_up.status, 404)
            self.body(crawl_up)
            actuator_up = self.request('/actuator/health')
            self.assertEqual(actuator_up.status, 204)
            self.body(actuator_up)

            # Nginx-generated 504 from an upstream read timeout also maps to 503 maintenance.
            response = self.request('/slow')
            self.assertEqual(response.status, 503)
            self.assertTrue(response.headers.get('Content-Type', '').startswith('text/html'))
            self.assert_maintenance_headers(response, style_hash)
            self.assertIn('업데이트하고 있어요. 저절로 다시 열려요.', self.body(response))

            # App is down: connection failure produces the 503 maintenance responses.
            self.stop_backend()
            response = self.request('/')
            self.assertEqual(response.status, 503)
            self.assertTrue(response.headers.get('Content-Type', '').startswith('text/html'))
            self.assert_maintenance_headers(response, style_hash)
            body = self.body(response)
            self.assertIn('Laptop.GG', body)
            self.assertIn('잠시 뒤 다시 열려요', body)
            self.assertIn('업데이트하고 있어요. 저절로 다시 열려요.', body)
            self.assertIn('<meta http-equiv="refresh" content="10">', body)
            self.assertIn('<meta name="robots" content="noindex">', body)
            self.assertNotIn('잠시 뒤 뒤로 가서 다시 눌러 주세요.', body)
            self.assertNotIn('<script', body)

            head = self.request('/', method='HEAD')
            self.assertEqual(head.status, 503)
            self.assert_maintenance_headers(head, style_hash)
            self.assertEqual(self.body(head), '')

            post = self.request('/recommends/interpret', method='POST', body=b'text=hello')
            self.assertEqual(post.status, 503)
            self.assertTrue(post.headers.get('Content-Type', '').startswith('text/html'))
            self.assert_maintenance_headers(post, style_hash)
            post_body = self.body(post)
            self.assertIn('잠시 뒤 다시 열려요', post_body)
            self.assertIn('업데이트하고 있어요. 잠시 뒤 뒤로 가서 다시 눌러 주세요.', post_body)
            self.assertNotIn('저절로 다시 열려요.', post_body)
            self.assertNotIn('http-equiv="refresh"', post_body)
            self.assertNotIn('content="10"', post_body)

            api = self.request('/api/laptops')
            self.assertEqual(api.status, 503)
            self.assertTrue(api.headers.get('Content-Type', '').startswith('application/json'))
            self.assert_maintenance_headers(api, style_hash)
            api_body = self.body(api)
            payload = json.loads(api_body)
            self.assertEqual(payload['error'], 'maintenance')
            self.assertLess(len(api_body), 100)

            crawl = self.request('/api/crawl/check')
            self.assertEqual(crawl.status, 404)
            self.assertNotIn('잠시 뒤 다시 열려요', self.body(crawl))

            actuator = self.request('/actuator/health')
            self.assertEqual(actuator.status, 502)
            self.assertNotIn('잠시 뒤 다시 열려요', self.body(actuator))

            # App returns: the next refresh opens the normal page again.
            self.start_backend()
            response = self.request('/')
            self.assertEqual(response.status, 200)
            self.assertEqual(self.body(response), 'app-home-ok')
        finally:
            self.stop_nginx()


if __name__ == '__main__':
    unittest.main()
