---
name: release-and-media
description: "Cut automated SemVer releases via release-please (bot CI approval, --merge preservation), publish zero-bloat demo media to GitHub Releases, and verify GitHub Pages."
disable-model-invocation: true
---

# Release Management & Zero-Bloat Media Runbook

Standardized release procedure for repos using Conventional Commits + `release-please` + optional GitHub Release media / GitHub Pages docs.

## 1. Pre-Release Check

1. Verify `README.md`, `docs/`, and any generated living-doc / Step-Trace assets are fresh (`verifyDocsFreshness` green in CI).
2. **Never hand-edit `CHANGELOG.md`** (owned exclusively by `release-please`).
3. Confirm all merged PRs since the last tag used valid Conventional Commit titles.

## 2. Approve & Merge the `release-please` PR

1. Locate the pending release PR:
   ```bash
   gh pr list --head release-please--branches--main
   ```
2. If CI on the bot PR is waiting (`action_required`), approve the workflow run:
   ```bash
   gh run list --branch release-please--branches--main --limit 1
   gh api --method POST repos/<owner>/<repo>/actions/runs/<run_id>/approve
   gh run watch <run_id>
   ```
3. **Merge with `--merge` (NEVER `--squash`):** Squashing breaks `release-please` manifest commit SHAs and tag resolution.
   ```bash
   gh pr merge <pr_number> --merge
   ```
4. Verify the automated tag and GitHub Release were created:
   ```bash
   git fetch --tags
   gh release list --limit 1
   ```

## 3. Zero-Bloat Media & GitHub Pages (When Applicable)

- **Never commit `.webm`, `.mp4`, or heavy binary recordings into git history or JAR classpaths.**
- If user-visible flows changed and a static release video is desired, confirm with the user, run the local scenario recorder against selected `@showcase` scenarios (Frame-0 start, zero burned-in title cards), and upload directly to the GitHub Release:
  ```bash
  gh release upload <tag> <path/to/demo.webm> --clobber
  ```
- Trigger or verify the GitHub Pages deployment workflow (`pages.yml`) if docs or static Step-Trace demo assets changed.
