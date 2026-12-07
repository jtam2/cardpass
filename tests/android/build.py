#!/usr/bin/env python3
"""Build the signed instrumentation APK using the app's existing SDK and signing key."""
from pathlib import Path
import importlib.util
root = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('cardpass_build', root / 'build.py')
builder = importlib.util.module_from_spec(spec)
spec.loader.exec_module(builder)
builder.ROOT = Path(__file__).resolve().parent
builder.OUT = builder.ROOT / 'build'
builder.build()
(builder.OUT / 'CardPass.apk').rename(builder.OUT / 'CardPass-tests.apk')
print(builder.OUT / 'CardPass-tests.apk')
