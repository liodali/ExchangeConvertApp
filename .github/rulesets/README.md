# Branch & tag rulesets

The repository's GitHub rulesets, as code. Each `*.json` here is one ruleset — the
document GitHub's REST API takes (`repos/{owner}/{repo}/rulesets`) and the one
**Settings → Rules → Rulesets → New ruleset → Import a ruleset** accepts.

Merging a change here does **not** change GitHub: rulesets are repository settings.
Apply them with the script (see below) or import the files in the UI.

## The rulesets

| Ruleset | Applies to | Rules | Who can bypass |
|---|---|---|---|
| `signed-commits-all` | every branch | signed commits | nobody |
| `main-integrity` | default branch (`main`) | no deletion · no force-push · linear history · signed commits | **nobody — not even admins** |
| `require-pr-on-default` | default branch (`main`) | changes go through a pull request (0 approvals) | repository admins |
| `release-tags` | `v*`, `app-v*`, `ios-v*` tags | signed, cannot be moved or re-pointed | nobody |

### Why two rulesets on `main`

A bypass in GitHub is all-or-nothing *per ruleset*, so `main` is split in two:

- `require-pr-on-default` — the "use a pull request" rule. Repository admins bypass
  it, and that is exactly what lets them push to `main` directly.
- `main-integrity` — the rules nobody should get around (signed commits, no
  force-push, no deletion, linear history). It has no bypass list, so it binds
  admins too.

Rules from every matching ruleset add up (the strictest wins), which gives:

| On `main` | Repository admin | Everyone else |
|---|---|---|
| Push directly | yes — signed, fast-forward, no merge commits | no — pull request required |
| Merge a pull request | yes | with write access (0 approvals) |
| Force-push, delete, push unsigned commits | no | no |

## Signed commits (GPG / SSH)

`required_signatures` demands a signature GitHub can **verify**: OpenPGP (GPG), SSH
or SAML. The signing key must be on the committer's GitHub account, and the commit
email must be a verified address of that account.

GitHub does not let a ruleset go further than that:

- It cannot restrict the signature *format* (e.g. GPG-only or SSH-only).
- It cannot restrict the *transport* (SSH vs HTTPS) a push uses.

So "commits must be signed" is enforced; "GPG only" or "push over SSH only" is not
something a ruleset can express.

Local setup that keeps pushes green:

```bash
git config --global commit.gpgsign true   # sign every commit (gpg.format openpgp or ssh)
git config --global tag.gpgsign true      # annotated + signed release tags
git config --global pull.ff only          # a merge commit from `git pull` is rejected on main
```

## Applying and updating

```bash
python3 script/rulesets.py            # plan: what would change, exit 1 on drift
python3 script/rulesets.py --apply    # create/update on GitHub
python3 script/rulesets.py --export   # copy GitHub's current rulesets back into these files
```

- Changing the policy: edit the JSON, open a PR, run `--apply` once it is reviewed.
- Changed something in the web UI: run `--export` so these files stay the source of truth.
- Rulesets that exist on GitHub without a file here are listed, never deleted.
- `--apply` needs `gh` logged in as a repository admin.

Tests: `python3 -m unittest script/test_rulesets.py -v`
