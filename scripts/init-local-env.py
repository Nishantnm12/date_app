#!/usr/bin/env python3
"""Create local-only credentials without overwriting an existing .env file."""
import os
from pathlib import Path
import secrets

output = Path(__file__).resolve().parents[1] / '.env'
values = '\n'.join(f'{key}={secrets.token_urlsafe(32)}' for key in (
    'DB_OWNER_PASSWORD', 'DB_APP_PASSWORD', 'DB_MIGRATION_PASSWORD', 'REDIS_PASSWORD'
)) + '\nLOCAL_POSTGRES_PORT=15432\nLOCAL_REDIS_PORT=16379\nLOCAL_APP_PORT=18080\n'
try:
    descriptor = os.open(output, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
except FileExistsError:
    raise SystemExit('An .env file already exists; it was not changed.')
with os.fdopen(descriptor, 'w') as stream:
    stream.write(values)
print('Created .env with unique local credentials and loopback ports 15432/16379/18080.')
