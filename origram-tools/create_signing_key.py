#!/usr/bin/env python3
"""Create the permanent OriGram signing key locally, without replacing existing keys."""
import hashlib
import json
import os
from pathlib import Path
import secrets
import subprocess
import tempfile

os.umask(0o077)
base = Path.home() / ".origram"
base.mkdir(mode=0o700, exist_ok=True)
store = base / "signing-origram.p12"
config = base / "signing-origram.json"

if store.exists() or config.exists():
    if store.is_file() and config.is_file():
        print("OriGram signing files already exist; left unchanged.")
        raise SystemExit(0)
    raise SystemExit("Only one signing file exists. Restore its matching file; refusing to overwrite.")

password = secrets.token_urlsafe(36)
env = dict(os.environ, ORIGRAM_KEY_PASSWORD=password)
with tempfile.TemporaryDirectory(dir=base) as directory:
    temporary = Path(directory) / "signing.p12"
    common = ["-keystore", str(temporary), "-storetype", "PKCS12",
              "-storepass:env", "ORIGRAM_KEY_PASSWORD", "-alias", "origram"]
    subprocess.run(["keytool", "-genkeypair", *common,
                    "-keypass:env", "ORIGRAM_KEY_PASSWORD",
                    "-keyalg", "RSA", "-keysize", "3072",
                    "-validity", "10000", "-dname", "CN=OriGram", "-noprompt"],
                   env=env, check=True)
    certificate = subprocess.check_output(["keytool", "-exportcert", *common], env=env)
    digest = hashlib.sha256(certificate).hexdigest()
    metadata = Path(directory) / "signing.json"
    metadata.write_text(json.dumps({"password": password, "certificate_sha256": digest}) + "\n")
    temporary.chmod(0o600)
    metadata.chmod(0o600)
    # Exclusive publication: never replace an existing key or password file.
    os.link(temporary, store)
    try:
        os.link(metadata, config)
    except OSError:
        store.unlink()
        raise

print("Created OriGram signing key and locally pinned SHA-256 certificate.")
print("Keep both signing-origram files private and backed up.")
