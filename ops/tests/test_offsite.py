import hashlib
import json
import os
from pathlib import Path
import shutil
import stat
import subprocess
import tempfile
import threading
import time
import unittest
from http.server import BaseHTTPRequestHandler, HTTPServer

OPS = Path(__file__).resolve().parents[1]
OFFSITE = OPS / 'postgres/offsite-backup.sh'
RESTORE = OPS / 'postgres/restore.sh'
CHECK_AGE = OPS / 'postgres/check-backup-age.sh'
NOTIFY = OPS / 'alert/notify.sh'


@unittest.skipUnless(shutil.which('gpg'), 'gpg is required')
class OffsiteTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.key_dir = Path(tempfile.mkdtemp(prefix='laptopgg-gpg-'))
        cls.gnupg_home = cls.key_dir / 'gnupg'
        cls.gnupg_home.mkdir(mode=0o700)
        env = {**os.environ, 'GNUPGHOME': str(cls.gnupg_home)}
        subprocess.run(
            ['gpg', '--batch', '--passphrase', '', '--quick-gen-key',
             'LaptopGG Test <test@example.invalid>', 'rsa2048', 'encr', '1d'],
            check=True, capture_output=True, env=env,
        )
        cls.public_key = cls.key_dir / 'recipient.asc'
        exported = subprocess.run(
            ['gpg', '--batch', '--armor', '--export', 'test@example.invalid'],
            check=True, capture_output=True, env=env,
        )
        cls.public_key.write_bytes(exported.stdout)

    @classmethod
    def tearDownClass(cls):
        subprocess.run(
            ['gpgconf', '--homedir', str(cls.gnupg_home), '--kill', 'gpg-agent'],
            capture_output=True,
        )
        shutil.rmtree(cls.key_dir, ignore_errors=True)

    def make_dump(self, folder, age_seconds=0):
        backups = folder / 'backups'
        backups.mkdir(exist_ok=True)
        dump = backups / 'laptopgg-20261225T000000.000000000Z.dump'
        dump.write_bytes(b'PGDMP-synthetic-' + os.urandom(16))
        stamp = time.time() - age_seconds
        os.utime(dump, (stamp, stamp))
        return dump

    def fake_rclone(self, folder):
        binary = folder / 'rclone'
        log = folder / 'rclone.log'
        binary.write_text(
            '#!/usr/bin/env python3\n'
            'import os, sys\n'
            "with open(os.environ['RCLONE_TEST_LOG'], 'a') as f:\n"
            "    f.write(' '.join(sys.argv[1:]) + '\\n')\n"
        )
        binary.chmod(0o755)
        return log

    def offsite_env(self, folder, **overrides):
        env = {
            **os.environ,
            'PATH': str(folder) + ':' + os.environ['PATH'],
            'LAPTOPGG_BACKUP_DIR': str(folder / 'backups'),
            'OFFSITE_DIR': str(folder / 'offsite'),
            'OFFSITE_GPG_RECIPIENT_FILE': str(self.public_key),
        }
        for key in ['OFFSITE_RCLONE_REMOTE', 'OFFSITE_RETENTION_DAYS']:
            env.pop(key, None)
        env.update(overrides)
        return env

    def decrypt(self, encrypted, output):
        subprocess.run(
            ['gpg', '--batch', '--quiet', '--no-tty', '--decrypt',
             '--output', str(output), str(encrypted)],
            check=True, capture_output=True,
            env={**os.environ, 'GNUPGHOME': str(self.gnupg_home)},
        )
        return output.read_bytes()

    def test_encrypts_latest_dump_with_checksum_and_decrypts_to_original(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            dump = self.make_dump(folder)
            rclone_log = self.fake_rclone(folder)
            result = subprocess.run(
                ['bash', str(OFFSITE)], capture_output=True, text=True,
                env=self.offsite_env(folder, RCLONE_TEST_LOG=str(rclone_log)),
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            offsite = folder / 'offsite'
            encrypted = offsite / (dump.name + '.gpg')
            checksum = offsite / (dump.name + '.gpg.sha256')
            self.assertTrue(encrypted.is_file())
            self.assertTrue(checksum.is_file())
            self.assertEqual(stat.S_IMODE(encrypted.stat().st_mode), 0o600)
            self.assertEqual(stat.S_IMODE(checksum.stat().st_mode), 0o600)
            digest = hashlib.sha256(encrypted.read_bytes()).hexdigest()
            checksum_text = checksum.read_text()
            self.assertTrue(checksum_text.startswith(digest + '  ' + encrypted.name))
            decrypted = self.decrypt(encrypted, folder / 'decrypted.dump')
            self.assertEqual(decrypted, dump.read_bytes())
            self.assertFalse(rclone_log.exists())

    def test_old_dump_is_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            self.make_dump(folder, age_seconds=27 * 3600)
            result = subprocess.run(
                ['bash', str(OFFSITE)], capture_output=True, text=True,
                env=self.offsite_env(folder),
            )
            self.assertNotEqual(result.returncode, 0)
            self.assertFalse(list((folder / 'offsite').glob('*.gpg')) if (folder / 'offsite').exists() else [])

    def test_retention_removes_expired_copies_and_keeps_latest(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            dump = self.make_dump(folder)
            offsite = folder / 'offsite'
            offsite.mkdir(mode=0o700)
            expired = []
            for days, stamp in [(60, '20260101T000000.000000000Z'), (40, '20260102T000000.000000000Z')]:
                archive = offsite / f'laptopgg-{stamp}.dump.gpg'
                sha = offsite / (archive.name + '.sha256')
                archive.write_bytes(b'old')
                sha.write_text('old')
                old_time = time.time() - days * 86400
                os.utime(archive, (old_time, old_time))
                os.utime(sha, (old_time, old_time))
                expired.append((archive, sha))
            result = subprocess.run(
                ['bash', str(OFFSITE)], capture_output=True, text=True,
                env=self.offsite_env(folder, OFFSITE_RETENTION_DAYS='30'),
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            for archive, sha in expired:
                self.assertFalse(archive.exists())
                self.assertFalse(sha.exists())
            latest = offsite / (dump.name + '.gpg')
            self.assertTrue(latest.exists())
            self.assertTrue((offsite / (dump.name + '.gpg.sha256')).exists())

    def test_no_configuration_sends_nothing(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            self.make_dump(folder)
            rclone_log = self.fake_rclone(folder)
            env = self.offsite_env(
                folder,
                OFFSITE_RCLONE_REMOTE='remote:bucket',
                RCLONE_TEST_LOG=str(rclone_log),
            )
            env.pop('OFFSITE_GPG_RECIPIENT_FILE')
            result = subprocess.run(
                ['bash', str(OFFSITE)], capture_output=True, text=True, env=env,
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertFalse(rclone_log.exists())
            self.assertFalse((folder / 'offsite').exists())

    def test_rclone_uploads_only_when_remote_is_configured(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            dump = self.make_dump(folder)
            rclone_log = self.fake_rclone(folder)
            result = subprocess.run(
                ['bash', str(OFFSITE)], capture_output=True, text=True,
                env=self.offsite_env(
                    folder,
                    OFFSITE_RCLONE_REMOTE='remote:bucket/laptopgg',
                    RCLONE_TEST_LOG=str(rclone_log),
                ),
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            calls = rclone_log.read_text()
            self.assertIn(dump.name + '.gpg', calls)
            self.assertIn('remote:bucket/laptopgg/' + dump.name + '.gpg', calls)

    def test_alert_sends_json_and_never_logs_webhook_url(self):
        received = {}

        class Handler(BaseHTTPRequestHandler):
            def do_POST(self):
                length = int(self.headers['Content-Length'])
                received['path'] = self.path
                received['content_type'] = self.headers['Content-Type']
                received['body'] = self.rfile.read(length)
                self.send_response(204)
                self.end_headers()

            def log_message(self, *args):
                pass

        server = HTTPServer(('127.0.0.1', 0), Handler)
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            with tempfile.TemporaryDirectory() as temporary:
                folder = Path(temporary)
                logger_log = folder / 'logger.log'
                logger = folder / 'logger'
                logger.write_text(
                    '#!/usr/bin/env python3\n'
                    'import os, sys\n'
                    "with open(os.environ['LOGGER_TEST_LOG'], 'a') as f:\n"
                    "    f.write(' '.join(sys.argv[1:]) + '\\n')\n"
                )
                logger.chmod(0o755)
                url = f'http://127.0.0.1:{server.server_port}/hook/secret-token-123'
                env = {
                    **os.environ,
                    'PATH': str(folder) + ':' + os.environ['PATH'],
                    'ALERT_WEBHOOK_URL': url,
                    'LOGGER_TEST_LOG': str(logger_log),
                }
                result = subprocess.run(
                    ['bash', str(NOTIFY), 'Backup failed', 'Nightly job exited 1'],
                    capture_output=True, text=True, env=env,
                )
                self.assertEqual(result.returncode, 0, result.stderr)
                payload = json.loads(received['body'].decode())
                self.assertIn('Backup failed', payload['text'])
                self.assertIn('Nightly job exited 1', payload['text'])
                self.assertIn('Backup failed', payload['content'])
                self.assertIn('Nightly job exited 1', payload['content'])
                self.assertNotIn('secret-token-123', result.stdout + result.stderr)
                if logger_log.exists():
                    self.assertNotIn('secret-token-123', logger_log.read_text())

                failing_env = {**env, 'ALERT_WEBHOOK_URL': 'http://127.0.0.1:1/hook/secret-token-123'}
                failed = subprocess.run(
                    ['bash', str(NOTIFY), 'Backup failed', 'Nightly job exited 1'],
                    capture_output=True, text=True, env=failing_env,
                )
                self.assertNotEqual(failed.returncode, 0)
                self.assertNotIn('secret-token-123', failed.stdout + failed.stderr)
                if logger_log.exists():
                    self.assertNotIn('secret-token-123', logger_log.read_text())

                no_url_env = {**env}
                no_url_env.pop('ALERT_WEBHOOK_URL')
                fallback = subprocess.run(
                    ['bash', str(NOTIFY), 'Backup failed', 'No webhook configured'],
                    capture_output=True, text=True, env=no_url_env,
                )
                self.assertEqual(fallback.returncode, 0, fallback.stderr)
                self.assertIn('Backup failed', logger_log.read_text())
                self.assertIn('No webhook configured', logger_log.read_text())
        finally:
            server.shutdown()
            server.server_close()
            thread.join(timeout=5)

    def test_alert_passes_webhook_url_only_through_curl_stdin_config(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            binaries = folder / 'bin'
            binaries.mkdir()
            args_log = folder / 'curl.args'
            stdin_log = folder / 'curl.stdin'
            logger_log = folder / 'logger.log'
            curl = binaries / 'curl'
            curl.write_text(
                '#!/usr/bin/env python3\n'
                'import os, sys\n'
                'from pathlib import Path\n'
                "Path(os.environ['CURL_ARGS_LOG']).write_text('\\n'.join(sys.argv[1:]))\n"
                "Path(os.environ['CURL_STDIN_LOG']).write_text(sys.stdin.read())\n"
                "sys.exit(22 if os.environ.get('CURL_TEST_FAIL') == '1' else 0)\n"
            )
            curl.chmod(0o755)
            logger = binaries / 'logger'
            logger.write_text(
                '#!/usr/bin/env python3\n'
                'import os, sys\n'
                "with open(os.environ['LOGGER_TEST_LOG'], 'a') as f:\n"
                "    f.write(' '.join(sys.argv[1:]) + '\\n')\n"
            )
            logger.chmod(0o755)
            url = 'https://hooks.example.invalid/services/SECRET-TOKEN-456'
            env = {
                **os.environ,
                'PATH': str(binaries) + ':' + os.environ['PATH'],
                'ALERT_WEBHOOK_URL': url,
                'CURL_ARGS_LOG': str(args_log),
                'CURL_STDIN_LOG': str(stdin_log),
                'LOGGER_TEST_LOG': str(logger_log),
            }
            result = subprocess.run(
                ['bash', str(NOTIFY), 'Backup failed', 'Nightly job exited 1'],
                capture_output=True, text=True, env=env,
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            args = args_log.read_text()
            config = stdin_log.read_text()
            self.assertIn('--config', args)
            self.assertNotIn(url, args)
            self.assertNotIn('SECRET-TOKEN-456', args)
            self.assertIn(f'url = "{url}"', config)

            failed = subprocess.run(
                ['bash', str(NOTIFY), 'Backup failed', 'Nightly job exited 1'],
                capture_output=True, text=True, env={**env, 'CURL_TEST_FAIL': '1'},
            )
            self.assertNotEqual(failed.returncode, 0)
            output = result.stdout + result.stderr + failed.stdout + failed.stderr
            if logger_log.exists():
                output += logger_log.read_text()
            self.assertNotIn('SECRET-TOKEN-456', output)

    def test_check_backup_age_succeeds_for_fresh_and_fails_for_stale_or_missing(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            dump = self.make_dump(folder)
            env = {**os.environ, 'LAPTOPGG_BACKUP_DIR': str(folder / 'backups')}
            fresh = subprocess.run(
                ['bash', str(CHECK_AGE)], capture_output=True, text=True, env=env,
            )
            self.assertEqual(fresh.returncode, 0, fresh.stderr)

            old_time = time.time() - 27 * 3600
            os.utime(dump, (old_time, old_time))
            stale = subprocess.run(
                ['bash', str(CHECK_AGE)], capture_output=True, text=True, env=env,
            )
            self.assertNotEqual(stale.returncode, 0)

            empty_dir = folder / 'empty'
            empty_dir.mkdir()
            missing = subprocess.run(
                ['bash', str(CHECK_AGE)], capture_output=True, text=True,
                env={**os.environ, 'LAPTOPGG_BACKUP_DIR': str(empty_dir)},
            )
            self.assertNotEqual(missing.returncode, 0)

    def test_restore_refuses_existing_target_database(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            archive = folder / 'laptopgg-test.dump'
            archive.write_bytes(b'PGDMP-test')
            binaries = folder / 'bin'
            binaries.mkdir()
            calls = folder / 'calls'
            fake = (
                '#!/usr/bin/env python3\n'
                'import os, sys\n'
                "name = os.path.basename(sys.argv[0])\n"
                "with open(os.environ['RESTORE_TEST_LOG'], 'a') as f:\n"
                "    f.write(name + ' ' + ' '.join(sys.argv[1:]) + '\\n')\n"
                "if name == 'psql':\n"
                "    print('1')\n"
                'if name == "createdb":\n'
                '    sys.exit(0)\n'
            )
            for name in ['psql', 'createdb', 'pg_restore', 'dropdb']:
                command = binaries / name
                command.write_text(fake)
                command.chmod(0o755)
            result = subprocess.run(
                ['bash', str(RESTORE), str(archive), 'laptopgg_existing'],
                capture_output=True, text=True,
                env={
                    **os.environ,
                    'PATH': str(binaries) + ':' + os.environ['PATH'],
                    'RESTORE_TEST_LOG': str(calls),
                },
            )
            self.assertNotEqual(result.returncode, 0)
            invoked = calls.read_text()
            self.assertIn('psql', invoked)
            self.assertNotIn('createdb', invoked)
            self.assertNotIn('pg_restore', invoked)


if __name__ == '__main__':
    unittest.main()
