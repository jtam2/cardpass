#!/usr/bin/env python3
import os
from pathlib import Path
import shlex
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parent
SDK = Path(os.environ.get('ANDROID_SDK_ROOT', '/Users/jacobtam/Library/Android/sdk'))
JAVA = Path(os.environ.get('JAVA_HOME', '/Users/jacobtam/Library/Java/JavaVirtualMachines/iloris-temurin-17.jdk/Contents/Home'))
TOOLS = SDK / 'build-tools' / '36.0.0'
ANDROID = SDK / 'platforms' / 'android-36' / 'android.jar'
OUT = ROOT / 'build'
SIGNING = Path(os.environ.get('CARDPASS_SIGNING_DIR', str(ROOT.parent / 'delivery' / 'signing')))
KEY = SIGNING / 'cardpass-debug.p12'


def run(*args):
    command = list(map(str, args))
    print(shlex.join(command), flush=True)
    subprocess.run(command, cwd=ROOT, check=True, env={**os.environ, 'JAVA_HOME': str(JAVA)})


def build():
    classes = OUT / 'classes'
    classes.mkdir(parents=True, exist_ok=True)
    unsigned = OUT / 'unsigned.apk'
    aligned = OUT / 'aligned.apk'
    apk = OUT / 'CardPass.apk'
    jar = OUT / 'classes.jar'
    resources = []
    if (ROOT / 'res').is_dir():
        run(TOOLS / 'aapt2', 'compile', '--dir', ROOT / 'res', '-o', OUT / 'resources.zip')
        resources = [OUT / 'resources.zip']
    run(TOOLS / 'aapt2', 'link', '-o', unsigned, '-I', ANDROID, '--manifest', 'AndroidManifest.xml',
        '--min-sdk-version', '26', '--target-sdk-version', '35', '--version-code', '4',
        '--version-name', '1.2.1', '-A', 'assets', *resources)
    run(JAVA / 'bin' / 'javac', '--release', '8', '-classpath', ANDROID, '-d', classes,
        *sorted((ROOT / 'src').rglob('*.java')))
    run(JAVA / 'bin' / 'jar', 'cf', jar, '-C', classes, '.')
    run(TOOLS / 'd8', '--lib', ANDROID, '--min-api', '26', '--output', OUT, jar)
    with zipfile.ZipFile(unsigned, 'a', compression=zipfile.ZIP_DEFLATED) as archive:
        archive.write(OUT / 'classes.dex', 'classes.dex')
    run(TOOLS / 'zipalign', '-f', '4', unsigned, aligned)
    SIGNING.mkdir(parents=True, exist_ok=True)
    if not KEY.exists():
        run(JAVA / 'bin' / 'keytool', '-genkeypair', '-keystore', KEY, '-storetype', 'PKCS12',
            '-alias', 'cardpass', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000',
            '-dname', 'CN=CardPass Personal Debug', '-storepass', 'android')
        KEY.chmod(0o600)
    run(TOOLS / 'apksigner', 'sign', '--ks', KEY, '--ks-key-alias', 'cardpass', '--ks-pass',
        'pass:android', '--out', apk, aligned)
    run(TOOLS / 'apksigner', 'verify', '--verbose', apk)
    print(apk)


if __name__ == '__main__':
    build()
