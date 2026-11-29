#!/usr/bin/env python3
"""Explicit paid Claude smoke test using the backend's actual YouTube and AI clients."""
import argparse
import os
from pathlib import Path
import re
import shlex
import subprocess


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--video', default='TPZAmCs3eFg', help='YouTube video ID (11 characters)')
    args = parser.parse_args()
    if not re.fullmatch(r'[A-Za-z0-9_-]{11}', args.video):
        parser.error('--video must be an 11-character video ID')
    root = Path(__file__).resolve().parent.parent
    env = os.environ.copy()
    allowed = {'ANTHROPIC_API_KEY', 'SUMMARY_MODEL', 'YOUTUBE_CLIENT_ID',
               'YOUTUBE_CLIENT_SECRET', 'YOUTUBE_REFRESH_TOKEN', 'YOUTUBE_CHANNEL_ID'}
    for name in ('.env.summary', '.env.youtube'):
        path = root / name
        if not path.exists():
            continue
        try:
            for line in path.read_text().splitlines():
                parts = shlex.split(line, comments=True)
                if parts[:1] == ['export']:
                    parts = parts[1:]
                if len(parts) == 1 and '=' in parts[0]:
                    key, value = parts[0].split('=', 1)
                    if key in allowed and value:
                        env[key] = value
        except ValueError:
            raise SystemExit(f'{name}: check quoting; file contents were not executed.') from None
    if not env.get('ANTHROPIC_API_KEY', '').strip():
        raise SystemExit('Set ANTHROPIC_API_KEY in api/.env.summary and save it first.')
    env['CLAUDE_SUMMARY_LIVE_TEST'] = 'true'
    env['SUMMARY_TEST_VIDEO_ID'] = args.video
    raise SystemExit(subprocess.run(['./mvnw', '-q', '-Dtest=LiveClaudeSummaryTest', 'test'],
                                   cwd=root, env=env).returncode)


if __name__ == '__main__':
    main()
