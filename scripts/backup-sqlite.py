#!/usr/bin/env python3
"""Create a consistent SQLite snapshot, including committed WAL data, without changing the source."""
import argparse
import os
from pathlib import Path
import sqlite3
from urllib.parse import quote

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('source', type=Path)
parser.add_argument('destination', type=Path)
args = parser.parse_args()
source = args.source.resolve(strict=True)
destination = args.destination.resolve()
fd = os.open(destination, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
os.close(fd)
with sqlite3.connect('file:' + quote(str(source)) + '?mode=ro', uri=True) as original:
    with sqlite3.connect(destination) as snapshot:
        original.backup(snapshot)
        if snapshot.execute('PRAGMA integrity_check').fetchone()[0] != 'ok':
            raise RuntimeError('Snapshot integrity check failed')
print('Consistent SQLite snapshot created:', destination)
