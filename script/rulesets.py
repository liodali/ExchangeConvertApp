#!/usr/bin/env python3
"""Manage this repository's GitHub rulesets from .github/rulesets/*.json.

Each file is the request body of one ruleset
(https://docs.github.com/en/rest/repos/rules), matched to GitHub by its "name" —
the same document the web UI accepts under "Import a ruleset".

    python3 script/rulesets.py            # plan: show drift, exit 1 if there is any
    python3 script/rulesets.py --apply    # make GitHub match the files
    python3 script/rulesets.py --export   # make the files match GitHub

Rulesets that exist on GitHub but have no file are listed and left alone.
Needs the GitHub CLI (https://cli.github.com) with admin access to the repo.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess
import sys

RULESETS_DIR = Path(__file__).resolve().parents[1] / '.github' / 'rulesets'
MANAGED_KEYS = ('name', 'target', 'enforcement', 'bypass_actors', 'conditions', 'rules')


def gh(arguments, stdin=None):
    result = subprocess.run(['gh', *arguments], input=stdin, capture_output=True, text=True)
    if result.returncode != 0:
        # gh prints the whole help text on usage errors; the first lines carry the reason.
        reason = '\n'.join(result.stderr.strip().splitlines()[:5])
        raise RuntimeError(reason or f'gh {" ".join(arguments)} failed')
    return result.stdout


def gh_api(endpoint, method='GET', body=None):
    command = ['api', '-X', method, endpoint, *(['--input', '-'] if body is not None else [])]
    stdout = gh(command, None if body is None else json.dumps(body))
    return json.loads(stdout) if stdout.strip() else None


def canonical(ruleset):
    """The managed fields only, in a stable order: what we compare, send and store."""
    managed = {key: ruleset.get(key) for key in MANAGED_KEYS}
    managed['bypass_actors'] = sorted(
        ({**actor, 'bypass_mode': actor.get('bypass_mode', 'always')} for actor in managed['bypass_actors'] or []),
        key=lambda actor: (actor['actor_type'], actor.get('actor_id') or 0))
    managed['rules'] = sorted(managed['rules'] or [], key=lambda rule: json.dumps(rule, sort_keys=True))
    return managed


def differing_keys(wanted, live):
    wanted, live = canonical(wanted), canonical(live)
    return [key for key in MANAGED_KEYS if wanted[key] != live[key]]


def plan_action(wanted, live):
    """'create' when GitHub lacks the ruleset, 'ok' when identical, else the drifted keys."""
    if live is None:
        return 'create'
    differing = differing_keys(wanted, live)
    return 'ok' if not differing else 'update: ' + ', '.join(differing)


def slug(name):
    return re.sub(r'[^A-Za-z0-9._-]+', '-', name).strip('-')


def load_definitions(directory):
    definitions = {}
    for path in sorted(directory.glob('*.json')):
        ruleset = json.loads(path.read_text())
        name = ruleset.get('name')
        if not name:
            raise ValueError(f'{path.name}: missing "name"')
        if name in definitions:
            raise ValueError(f'{path.name}: duplicate ruleset name {name!r}')
        definitions[name] = (path, ruleset)
    return definitions


def write_definition(path, ruleset):
    path.write_text(json.dumps(canonical(ruleset), indent=2, ensure_ascii=False) + '\n')


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--repo', help='OWNER/NAME (default: the origin remote of this checkout)')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--apply', action='store_true', help='create/update the GitHub rulesets to match the files')
    mode.add_argument('--export', action='store_true', help='rewrite the files from the GitHub rulesets')
    args = parser.parse_args()

    repo = args.repo or gh(['repo', 'view', '--json', 'nameWithOwner', '--jq', '.nameWithOwner']).strip()
    base = f'repos/{repo}/rulesets'
    try:
        definitions = load_definitions(RULESETS_DIR)
        live = {item['name']: item for item in gh_api(base + '?per_page=100')}

        if args.export:
            for name, summary in sorted(live.items()):
                path = definitions[name][0] if name in definitions else RULESETS_DIR / f'{slug(name)}.json'
                detail = gh_api(f'{base}/{summary["id"]}')
                if name not in definitions or differing_keys(definitions[name][1], detail):
                    write_definition(path, detail)
                    print(f'{"exported":10} {name} → {path.name}')
                else:
                    print(f'{"ok":10} {name}')
            for name in sorted(set(definitions) - set(live)):
                print(f'{"local only":10} {name} (kept, not on GitHub)')
            return 0

        drift = False
        for name, (_, wanted) in sorted(definitions.items()):
            summary = live.get(name)
            action = plan_action(wanted, gh_api(f'{base}/{summary["id"]}') if summary else None)
            if action != 'ok':
                drift = True
                if args.apply:
                    if summary is None:
                        gh_api(base, 'POST', canonical(wanted))
                        action = 'created'
                    else:
                        gh_api(f'{base}/{summary["id"]}', 'PUT', canonical(wanted))
                        action = 'updated: ' + action[len('update: '):]
            print(f'{action:34} {name}')
        unmanaged = sorted(set(live) - set(definitions))
        if unmanaged:
            print(f'not managed here: {", ".join(unmanaged)}')
        if drift and not args.apply:
            print(f'drift in {repo}: review, then rerun with --apply')
            return 1
        return 0
    except (RuntimeError, ValueError, json.JSONDecodeError) as error:
        print(f'error: {error}', file=sys.stderr)
        return 1


if __name__ == '__main__':
    sys.exit(main())
