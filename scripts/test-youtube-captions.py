#!/usr/bin/env python3
"""Read-only YouTube channel/caption smoke test after connect-youtube.py."""
import argparse
import json
import os
from pathlib import Path
import re
import shlex
import ssl
import sys
import urllib.error
import urllib.parse
import urllib.request


def google_ssl_context():
    context = ssl.create_default_context()
    # macOS framework Python may not have its own CA bundle installed.
    if sys.platform == 'darwin' and Path('/etc/ssl/cert.pem').is_file():
        context.load_verify_locations(cafile='/etc/ssl/cert.pem')
    return context


def request(url, token=None, data=None):
    headers = {'Authorization': 'Bearer ' + token} if token else {}
    if data is not None:
        headers['Content-Type'] = 'application/x-www-form-urlencoded'
        data = urllib.parse.urlencode(data).encode()
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=headers, data=data), timeout=30, context=google_ssl_context()) as response:
            body = response.read(2_000_001)
            if len(body) > 2_000_000:
                raise SystemExit('응답이 2MB 제한을 초과했습니다.')
            return body
    except urllib.error.HTTPError as error:
        try:
            payload = json.loads(error.read(20000))
            detail = payload.get('error', {})
            reason = detail if isinstance(detail, str) else ','.join(x.get('reason', '') for x in detail.get('errors', []))
        except Exception:
            reason = 'unknown'
        raise SystemExit(f'Google API HTTP {error.code}: {reason}') from None
    except urllib.error.URLError:
        raise SystemExit('Google API 네트워크 연결에 실패했습니다.') from None


def video_id(value):
    if re.fullmatch(r'[A-Za-z0-9_-]{11}', value):
        return value
    url = urllib.parse.urlparse(value)
    if url.scheme != 'https' or url.username or url.port:
        raise argparse.ArgumentTypeError('HTTPS YouTube 영상 주소가 필요합니다.')
    if url.hostname == 'youtu.be':
        result = url.path[1:]
    elif url.hostname in ('youtube.com', 'www.youtube.com', 'm.youtube.com'):
        parts = url.path.strip('/').split('/')
        result = urllib.parse.parse_qs(url.query).get('v', [''])[0] if url.path == '/watch' else parts[1] if len(parts) == 2 and parts[0] in ('live', 'shorts', 'embed') else ''
    else:
        result = ''
    if not re.fullmatch(r'[A-Za-z0-9_-]{11}', result):
        raise argparse.ArgumentTypeError('올바른 YouTube 영상 주소가 필요합니다.')
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--token-file', type=Path, default=Path('.env.youtube'))
    parser.add_argument('--video', type=video_id)
    args = parser.parse_args()
    config = {}
    for line in args.token_file.read_text().splitlines():
        parts = shlex.split(line, comments=True)
        if len(parts) == 2 and parts[0] == 'export' and '=' in parts[1]:
            key, value = parts[1].split('=', 1)
            config[key] = value
    token = json.loads(request('https://oauth2.googleapis.com/token', data={
        'grant_type': 'refresh_token', 'client_id': config['YOUTUBE_CLIENT_ID'],
        'client_secret': config['YOUTUBE_CLIENT_SECRET'], 'refresh_token': config['YOUTUBE_REFRESH_TOKEN']
    }))['access_token']
    api = 'https://www.googleapis.com/youtube/v3/'
    if not args.video:
        channels = json.loads(request(api + 'channels?part=snippet&mine=true', token))
        print(json.dumps({'channels': [{'id': c['id'], 'title': c['snippet']['title']} for c in channels.get('items', [])]}, ensure_ascii=False))
        return
    video = json.loads(request(api + 'videos?part=snippet&id=' + args.video, token)).get('items', [])
    if not video:
        raise SystemExit('접근 가능한 영상을 찾지 못했습니다.')
    snippet = video[0]['snippet']
    print(json.dumps({'videoId': args.video, 'title': snippet['title'], 'channelId': snippet['channelId']}, ensure_ascii=False))
    items = json.loads(request(api + 'captions?part=snippet&videoId=' + args.video, token)).get('items', [])
    print(json.dumps({'tracks': [{'language': t['snippet']['language'], 'kind': t['snippet'].get('trackKind'), 'status': t['snippet'].get('status')} for t in items]}, ensure_ascii=False))
    tracks = [t for t in items if re.fullmatch(r'ko(?:-.*)?', t['snippet']['language']) and t['snippet'].get('status') == 'serving' and not t['snippet'].get('isDraft')]
    tracks.sort(key=lambda t: t['snippet'].get('trackKind', '').upper() == 'ASR')
    if not tracks:
        raise SystemExit('다운로드 가능한 한국어 자막이 아직 없습니다.')
    track = tracks[0]
    body = request(api + 'captions/' + urllib.parse.quote(track['id'], safe='') + '?tfmt=srt', token)
    cues = len(re.findall(rb'\d{2}:\d{2}:\d{2}[,.]\d{3}\s+-->', body))
    if not cues:
        raise SystemExit('다운로드 응답에 유효한 SRT 시간이 없습니다.')
    folder = Path('.youtube-test')
    folder.mkdir(mode=0o700, exist_ok=True)
    target = folder / (args.video + '-' + str(__import__('time').time_ns()) + '.srt')
    fd = os.open(target, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, 'wb') as output:
        output.write(body)
    print(json.dumps({'downloaded': True, 'bytes': len(body), 'cueCount': cues, 'path': str(target)}, ensure_ascii=False))


if __name__ == '__main__':
    main()
