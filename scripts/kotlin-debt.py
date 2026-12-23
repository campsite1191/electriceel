#!/usr/bin/env python3
"""Fails when a tracked Kotlin idiom debt count rises above its ceiling in config/kotlin-debt.txt.

The counts are the legacy Java-to-Kotlin transliteration patterns the migration removes (see docs/spec.md,
Code): m/s prefixed fields, accessor-shaped get/set functions (getX(), setX(value)), !! assertions, lateinit,
anonymous Runnable literals, synchronized blocks, top-level object singletons, .instance() service-locator
calls, raw threads, executors and handlers, and android.util.Pair. Generated code under gen/ is skipped.

Usage:
  scripts/kotlin-debt.py            # check against the ceilings; exit 1 if any count rose
  scripts/kotlin-debt.py --update   # lower the ceilings to the current counts
"""
import argparse
import pathlib
import re
import sys

SOURCE = pathlib.Path('app/src/main/java')
CEILINGS = pathlib.Path('config/kotlin-debt.txt')

# Each pattern counts occurrences on code lines (full-line comments skipped).
PATTERNS = {
    'prefixed_fields': re.compile(r'\b(?:val|var)\s+[ms][A-Z]\w*'),
    'not_null_assertions': re.compile(r'!!'),
    'lateinit': re.compile(r'\blateinit\b'),
    'runnable_literals': re.compile(r'\bRunnable\s*\{'),
    'synchronized_blocks': re.compile(r'\bsynchronized\s*\('),
    'singleton_objects': re.compile(r'^object\s+[A-Z]\w*', re.M),
    'instance_calls': re.compile(r'\.instance\(\)'),
    'raw_threads': re.compile(r'\bThread\s*\('),
    'executors': re.compile(r'\bExecutors\.'),
    'handlers': re.compile(r'\bHandler\s*\('),
    'android_util_pair': re.compile(r'android\.util\.Pair'),
}

# Accessor-shaped functions that map to properties: getX() and setX(value). Those that do work (extra parameters)
# or override a Java or platform member keep the function shape.
ACCESSOR_GET = re.compile(r'\bfun\s+get[A-Z]\w*\s*\(\s*\)')
ACCESSOR_SET = re.compile(r'\bfun\s+set[A-Z]\w*\s*\(\s*[A-Za-z_]\w*\s*:\s*[^,)]*\)')
OVERRIDE = re.compile(r'\boverride\b')


def count(root: pathlib.Path) -> dict:
    counts = {name: 0 for name in PATTERNS}
    counts['accessor_functions'] = 0
    for path in sorted((root / SOURCE).rglob('*.kt')):
        if '/gen/' in path.as_posix():
            continue
        for line in path.read_text(encoding='utf-8').splitlines():
            stripped = line.strip()
            if stripped.startswith('//') or stripped.startswith('*') or stripped.startswith('/*'):
                continue
            for name, pattern in PATTERNS.items():
                counts[name] += len(pattern.findall(line))
            for pattern in (ACCESSOR_GET, ACCESSOR_SET):
                for match in pattern.finditer(line):
                    if not OVERRIDE.search(line[:match.start()]):
                        counts['accessor_functions'] += 1
    return counts


def read_ceilings(path: pathlib.Path) -> dict:
    ceilings = {}
    if not path.exists():
        return ceilings
    for line in path.read_text(encoding='utf-8').splitlines():
        line = line.split('#', 1)[0].strip()
        if not line:
            continue
        name, value = line.split()
        ceilings[name] = int(value)
    return ceilings


def write_ceilings(path: pathlib.Path, counts: dict) -> None:
    lines = ['# Kotlin idiom debt ceilings checked by scripts/kotlin-debt.py (see app/build.gradle).',
             '# Lower an entry as its patterns are removed; never raise one without a why-comment.']
    keys = list(PATTERNS)
    keys.insert(1, 'accessor_functions')
    lines += [f'{name} {counts[name]}' for name in keys]
    path.write_text('\n'.join(lines) + '\n', encoding='utf-8')


def main() -> int:
    parser = argparse.ArgumentParser(description='Check the Kotlin idiom debt counts against their ceilings.')
    parser.add_argument('--root', type=pathlib.Path, default=pathlib.Path(__file__).resolve().parent.parent)
    parser.add_argument('--update', action='store_true', help='write the current counts as the ceilings')
    args = parser.parse_args()
    root = args.root.resolve()
    counts = count(root)
    ceilings_path = root / CEILINGS

    if args.update:
        write_ceilings(ceilings_path, counts)
        return 0

    ceilings = read_ceilings(ceilings_path)
    rose = False
    for name, current in counts.items():
        ceiling = ceilings.get(name)
        if ceiling is None or current > ceiling:
            rose = True
        print(f'{name:20} {current:5}  ceiling {"-" if ceiling is None else ceiling}')
    if rose:
        print('\nKotlin idiom debt rose: remove the pattern or lower the expectation deliberately.')
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main())
