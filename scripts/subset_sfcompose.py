#!/usr/bin/env python3
"""Regenerate the app's SF Symbols subset.

The published Glasmio icons AAR ships the whole public SF Symbols catalog as
about 72 MB of packed assets, because a Maven consumer cannot tell the kit
which names it uses. Prism uses a few dozen, so this script repacks the
catalog down to the names the app and the kit's components actually reference
and writes it to app/src/main/assets/glasmio/sfcompose.

Usage (needs python3, the internet and a clone of the kit):

    curl -sSLo /tmp/catalog.zip \
      https://repo1.maven.org/maven2/io/github/nevodev/sfcompose-catalog/0.1.2/sfcompose-catalog-0.1.2-build-data.zip
    git clone --depth 1 https://github.com/NEORUAA/Glasmio.git /tmp/glasmio
    python3 scripts/subset_sfcompose.py /tmp/catalog.zip /tmp/glasmio

Re-run it whenever a new SF symbol is referenced, or the icon renders blank.
"""
import pathlib
import re
import subprocess
import sys

catalog = sys.argv[1]
kit = pathlib.Path(sys.argv[2] or '/tmp/glasmio')
repo = pathlib.Path(__file__).resolve().parent.parent
work = pathlib.Path('/tmp/sfsubset')
work.mkdir(parents=True, exist_ok=True)

for name in ('package_sfcompose.py', 'generate_sf_symbol_catalog.py'):
    (work / name).write_bytes((kit / 'scripts' / name).read_bytes())

# Every SfSymbol enum constant, so a component can never reference a symbol
# that is missing from the pack.
enum_src = (kit / 'glasmio-icons/src/main/java/io/github/neoruaa/glasmio/icons/SfSymbol.kt').read_text()
names = re.findall(r'^\s{4}[A-Za-z0-9_]+\("([^"]+)"', enum_src, re.M)

sources = [repo / 'app/src/main'] + [
    kit / module / 'src/main'
    for module in ('glasmio-ui', 'glasmio-scaffold', 'glasmio-glass', 'glasmio-core')
]
args = [
    sys.executable, str(work / 'package_sfcompose.py'),
    '--catalog', catalog,
    '--font-catalog', str(kit / 'glasmio-icons/src/main/java/io/github/neoruaa/glasmio/icons/SfSymbolCatalog.kt'),
    '--output', str(work / 'out'),
]
for source in sources:
    args += ['--source', str(source)]
for name in names:
    args += ['--keep', name]

print(subprocess.run(args, check=True, capture_output=True, text=True).stdout.strip())
out = work / 'out' / 'glasmio'
dest = repo / 'app/src/main/assets/glasmio'
subprocess.run(['rm', '-rf', str(dest)], check=True)
subprocess.run(['cp', '-r', str(out), str(dest)], check=True)
print('wrote', dest)
