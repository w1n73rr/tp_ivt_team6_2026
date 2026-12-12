#!/usr/bin/env python3
"""Create the first local .env without overwriting existing credentials."""
import argparse
import os
from pathlib import Path
import re
import secrets
import sys

REQUIRED = ("POSTGRES_PASSWORD", "JWT_SECRET", "S3_ACCESS_KEY", "S3_SECRET_KEY")


def create_env(example: Path, destination: Path) -> None:
    text = example.read_text(encoding="utf-8")
    for name in REQUIRED:
        pattern = rf"^{name}=.*$"
        if len(re.findall(pattern, text, flags=re.MULTILINE)) != 1:
            raise ValueError(f"Expected exactly one {name} assignment in template")
        text = re.sub(pattern, f"{name}={secrets.token_hex(32)}", text,
                      flags=re.MULTILINE)
    # O_EXCL prevents both accidental overwrites and races with another invocation.
    descriptor = os.open(destination, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(descriptor, "w", encoding="utf-8", newline="\n") as stream:
        stream.write(text)


def main() -> int:
    root = Path(__file__).resolve().parents[2]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=root / ".env")
    args = parser.parse_args()
    try:
        create_env(root / ".env.example", args.output)
    except FileExistsError:
        print("File already exists; credentials were not changed.", file=sys.stderr)
        return 1
    except (OSError, ValueError) as error:
        print(f"Cannot create local environment: {error}", file=sys.stderr)
        return 1
    print("Local environment created. Credentials are stored in the file, not printed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
