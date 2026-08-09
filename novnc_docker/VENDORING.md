# Vendoring notes

This directory is a **trimmed copy of noVNC 1.6.0** (`@novnc/novnc`, MPL-2.0 — see `LICENSE.txt`),
plus two files of our own:

- `Dockerfile` — builds an image that serves this client via `websockify`
- `launch.sh` — entrypoint; proxies `LISTEN_PORT` to `VNC_SERVER`

## What was removed from upstream, and why

The `Dockerfile` does `COPY ./ /opt/novnc/`, so everything here ends up in the image. Upstream ships
its own development tooling, none of which is needed to *serve* the client:

| Removed | Reason |
|---|---|
| `tests/` | Karma unit tests for the noVNC library |
| `docs/` | upstream man pages and API docs — **except the four `docs/LICENSE.*` texts, which are kept**: `LICENSE.txt` names them as the license texts accompanying the redistributed code (MPL-2.0 core, OFL-1.1 for the bundled Orbitron font, BSD-2/3-Clause for HTML/CSS and `core/des.js`) |
| `po/` | gettext sources; the compiled translations in `app/locale/*.json` are kept |
| `snap/` | Snapcraft packaging |
| `utils/` | upstream CLI helpers (`novnc_proxy`, codegen); we use `websockify` from apt instead |
| `.github/` | upstream CI workflows — never ran here, since GitHub only executes workflows at repo root |
| `karma.conf.js`, `eslint.config.mjs` | test/lint config for the removed `tests/` |
| `.gitignore`, `.gitmodules` | only referenced the removed directories; `.gitmodules` was empty |

This keeps the image small and stops our own Semgrep/Trivy CI jobs from scanning ~1.3 MB of
third-party code (including noVNC's crypto implementations) that we do not ship as an attack surface.

`package.json` is kept as the version/license record. Its `lint`/`test`/`prepublish` scripts point at
the removed directories and are not runnable — nothing in this project invokes them.

## Re-syncing with upstream

Fetch the desired release from <https://github.com/novnc/noVNC>, copy over `app/`, `core/`,
`vendor/`, `vnc.html`, `vnc_lite.html`, `index.html`, `defaults.json`, `mandatory.json`,
`package.json`, `AUTHORS`, `LICENSE.txt`, `docs/LICENSE.*`, then re-apply the removals above and
update the version at the top of this file.

When trimming, re-read `LICENSE.txt` first — it lists the license texts that must ship alongside the
code, and those paths have to survive any deletion.
