"""Run the v6 Plugin Hub packager against HEAD with a disposable local marker.

Run from a clean Git checkout. Requires JDK 11, python3, git, tar, zstd and curl.
Only official build inputs and Gradle dependencies are fetched. No publication step.
"""
from pathlib import Path
import hashlib
import os
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
HUB = '1f21c3691e4c30769d688794e6992e77d7fbc00d'
BUNDLE = 'https://github.com/runelite/plugin-hub-tooling/releases/download/v6/bundle.tar.zst'
PIN = '1.13.10'
PLUGIN = 'gamerstay-companion'


def run(*args, cwd=ROOT):
    subprocess.run(args, cwd=cwd, check=True)


def fetch(url, path, digest):
    path.parent.mkdir(parents=True, exist_ok=True)
    run('curl', '--proto', '=https', '--proto-redir', '=https', '--fail', '--location',
        '--silent', '--show-error', '--retry', '2', '--max-time', '180', '--output', path, url)
    with path.open('rb') as source:
        actual = hashlib.sha256()
        for block in iter(lambda: source.read(1024 * 1024), b''):
            actual.update(block)
    if digest != actual.hexdigest():
        raise SystemExit(f'Unexpected checksum for {path.name}. Review the official source before updating pins.')


def verify(work):
    if not (ROOT / '.git').exists():
        raise SystemExit('Use a Git checkout with a local commit. ZIP contents alone have no commit.')
    if subprocess.check_output(['git', 'status', '--porcelain'], cwd=ROOT):
        raise SystemExit('Commit or set aside local edits first. This check builds HEAD.')
    sha = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    output = ROOT / 'build/hub' / sha
    if output.exists():
        raise SystemExit(f'Output exists; move it aside before retrying: {output}')

    archive = work / 'bundle.tar.zst'
    fetch(BUNDLE, archive, '8ca79aa71611b85ea42ecd81d01e483027d84c158fc34d554521c4407fe76acd')
    run('tar', '--zstd', '-xf', archive, cwd=work)
    checkout = work / 'plugin-hub'
    for name, digest in {
        'runelite.version': '30f570ca73c18fff26ac498215d5e04ca773b4f2e6f181059f00b98c0bb1059e',
        'package/verification-template/gradle/verification-metadata.xml':
            'd0939deaafbfd7c9a339e10d466305b59ec22eade03342cade83be1d21377041',
    }.items():
        fetch(f'https://raw.githubusercontent.com/runelite/plugin-hub/{HUB}/{name}', checkout / name, digest)
    if (checkout / 'runelite.version').read_text().strip() != PIN:
        raise SystemExit('Review the RuneLite version pin.')

    # Plugin.build checks git history for the marker. Use a local-only fixture, never a real fork.
    marker = checkout / 'plugins' / PLUGIN
    marker.parent.mkdir()
    marker.write_text(f'repository=https://github.com/local-fixture/{PLUGIN}.git\ncommit={sha}\n')
    run('git', 'init', '-q', cwd=checkout)
    run('git', 'add', 'plugins/' + PLUGIN, cwd=checkout)
    run('git', '-c', 'user.name=Local checks', '-c', 'user.email=local@example.invalid',
        'commit', '--no-gpg-sign', '-q', '-m', 'Local test marker', cwd=checkout)
    run('./gradle/bin/gradle', '--no-daemon', '--max-workers=2', '--project-dir', './preparer', ':api', cwd=work)
    (work / 'classes').mkdir()
    run('javac', '-proc:none', '-cp', 'package.jar', '-d', 'classes', ROOT / 'tools/hub/LocalBuild.java', cwd=work)
    run('java', '-cp', os.pathsep.join(['classes', 'package.jar']),
        'net.runelite.pluginhub.packager.LocalBuild', ROOT, output, sha, cwd=work)
    candidate = output / (PLUGIN + '.jar')
    run('python3', 'tools/check-hub-readiness.py', '--hub-jar', candidate)
    run('./gradlew', '--no-daemon', '--max-workers=2', 'checkPackagedPlugin', 'checkCombatWindow',
        f'-PruneLiteVersion={PIN}', f'-PcandidateJar={candidate}')
    print(f'Local-only packager verification passed: {sha}')


if __name__ == '__main__':
    with tempfile.TemporaryDirectory(prefix='gamerstay-hub-') as temp:
        verify(Path(temp))
