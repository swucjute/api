#!/usr/bin/env python3
"""One-time local YouTube OAuth bootstrap. Uses a Google Desktop OAuth client."""
import argparse
import base64
import hashlib
import http.server
import json
import os
from pathlib import Path
import secrets
import shlex
import ssl
import sys
import time
import urllib.parse
import urllib.request
import urllib.error
import webbrowser


def google_ssl_context():
    context = ssl.create_default_context()
    # macOS framework Python may not have its own CA bundle installed.
    if sys.platform == 'darwin' and Path('/etc/ssl/cert.pem').is_file():
        context.load_verify_locations(cafile='/etc/ssl/cert.pem')
    return context


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--client-secrets', type=Path, help='Google Desktop OAuth client JSON')
    args = parser.parse_args()
    if args.client_secrets:
        config = json.loads(args.client_secrets.read_text()).get('installed')
        if not config or not config.get('client_id') or not config.get('client_secret'):
            raise SystemExit('Desktop app OAuth 클라이언트 JSON이 필요합니다.')
        client_id = config['client_id']
        client_secret = config['client_secret']
    else:
        client_id = os.environ['YOUTUBE_CLIENT_ID']
        client_secret = os.environ['YOUTUBE_CLIENT_SECRET']
    output = Path(os.environ.get('YOUTUBE_TOKEN_FILE', '.env.youtube'))
    if output.exists():
        raise SystemExit('Token file already exists; choose a new YOUTUBE_TOKEN_FILE to reconnect.')
    state = secrets.token_urlsafe(32)
    verifier = secrets.token_urlsafe(64)
    challenge = base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).decode().rstrip('=')
    result = {}

    class Callback(http.server.BaseHTTPRequestHandler):
        def do_GET(self):
            parsed = urllib.parse.urlparse(self.path)
            query = urllib.parse.parse_qs(parsed.query)
            valid = parsed.path == '/callback' and secrets.compare_digest(query.get('state', [''])[0], state)
            if valid:
                result.update(query)
            self.send_response(200 if valid else 400)
            self.send_header('Content-Type', 'text/plain; charset=utf-8')
            self.end_headers()
            self.wfile.write(('인증 응답을 받았습니다. 터미널을 확인하세요.' if valid else '잘못된 인증 응답입니다.').encode())
        def log_message(self, *args):
            pass  # Never log authorization codes or callback URLs.

    with http.server.HTTPServer(('127.0.0.1', 0), Callback) as server:
        server.timeout = 1
        redirect_uri = f'http://127.0.0.1:{server.server_port}/callback'
        params = dict(client_id=client_id, redirect_uri=redirect_uri, response_type='code',
                      scope='https://www.googleapis.com/auth/youtube.force-ssl',
                      access_type='offline', prompt='consent', state=state,
                      code_challenge=challenge, code_challenge_method='S256')
        url = 'https://accounts.google.com/o/oauth2/v2/auth?' + urllib.parse.urlencode(params)
        print('채널 편집 권한이 있는 Google 계정으로 동의하세요. 브라우저가 열리지 않으면 아래 주소를 사용하세요.\n' + url)
        webbrowser.open(url)
        deadline = time.monotonic() + 300
        while not result and time.monotonic() < deadline:
            server.handle_request()
        if 'code' not in result:
            raise SystemExit('동의가 취소되었거나 5분 내 완료되지 않았습니다.')
        data = urllib.parse.urlencode(dict(client_id=client_id, client_secret=client_secret,
                    code=result['code'][0], code_verifier=verifier, redirect_uri=redirect_uri,
                    grant_type='authorization_code')).encode()
        request = urllib.request.Request('https://oauth2.googleapis.com/token', data=data,
                                         headers={'Content-Type': 'application/x-www-form-urlencoded'})
        try:
            with urllib.request.urlopen(request, timeout=30, context=google_ssl_context()) as response:
                token = json.load(response)
        except urllib.error.HTTPError as error:
            try:
                reason = json.loads(error.read(20000)).get('error', 'unknown')
                if not isinstance(reason, str):
                    reason = 'unknown'
            except Exception:
                reason = 'unknown'
            raise SystemExit(f'토큰 교환 실패: HTTP {error.code}, {reason}') from None
        except urllib.error.URLError as error:
            raise SystemExit(f'토큰 교환 네트워크 오류: {type(error.reason).__name__}') from None
        refresh_token = token.get('refresh_token')
        if not refresh_token:
            raise SystemExit('refresh token이 없습니다. 기존 동의를 확인하고 다시 연결하세요.')
        access_token = token.get('access_token')
        if not access_token:
            raise SystemExit('Google 응답에 access token이 없습니다.')
        channel_request = urllib.request.Request(
            'https://www.googleapis.com/youtube/v3/channels?part=id&mine=true',
            headers={'Authorization': 'Bearer ' + access_token})
        try:
            with urllib.request.urlopen(
                    channel_request, timeout=30, context=google_ssl_context()) as response:
                channels = json.load(response).get('items', [])
        except (urllib.error.HTTPError, urllib.error.URLError):
            raise SystemExit('인증된 YouTube 채널 확인에 실패했습니다.') from None
        if len(channels) != 1 or not channels[0].get('id'):
            raise SystemExit('인증 계정에서 YouTube 채널 하나를 확인할 수 없습니다.')
        channel_id = channels[0]['id']
        # O_EXCL avoids overwriting secrets; mode 0600 restricts access to the owner.
        fd = os.open(output, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
        with os.fdopen(fd, 'w') as stream:
            for name, value in [
                    ('YOUTUBE_CLIENT_ID', client_id),
                    ('YOUTUBE_CLIENT_SECRET', client_secret),
                    ('YOUTUBE_REFRESH_TOKEN', refresh_token),
                    ('YOUTUBE_CHANNEL_ID', channel_id)]:
                stream.write('export ' + name + '=' + shlex.quote(value) + '\n')
        print(f'연결 완료. 토큰은 {output}에 저장했습니다. 서버 환경변수로 설정하세요.')


if __name__ == '__main__':
    main()
