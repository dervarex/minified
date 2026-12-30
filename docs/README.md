# Documentation

Quick note for transparency: this documentation generator was entirely built with Claude Code.
I don't have the time to keep the docs updated by hand every release, 
nor to deal with all the versioning, so I asked Claude Opus 5.5 to set this up for me
Just wanted to be upfront about that :)

The documentation site is generated from the library sources and the guides in this directory.
API reference, event and exception pages, their lists and the installation snippets come from the code, so they
can't go out of date.

```sh
./gradlew :docs:docs        # writes the site to docs/build/site
./gradlew :docs:docsServe   # builds it and serves it on http://localhost:8000
```

Add `-PdocsStrict=true` to fail on warnings, which is what the `Docs` workflow does before publishing.

## What lives where

| Path                                 | Content                                                                                                  |
|--------------------------------------|----------------------------------------------------------------------------------------------------------|
| `content/index.md`                   | Home page                                                                                                |
| `content/guides/**.md`               | Guides, the file path is the url (`guides/minified-launch/basics.md` → `guides/minified-launch/basics/`) |
| `content/events/introduction.md`     | Events overview, `{{events}}` inserts the generated list of all events                                   |
| `content/events/<Event>.md`          | Optional prose for an event page, e.g. "When it fires". Fields come from the event's javadoc             |
| `content/exceptions/introduction.md` | Exceptions overview, `{{exceptions}}` inserts the generated list of all exceptions                       |
| `content/exceptions/<Exception>.md`  | Optional prose for an exception page. Fields, hierarchy and "Thrown by" come from the code               |
| `content/modules/<module>.md`        | Optional introduction for a module page in the API reference                                             |
| `content/sidebar.txt`                | Left navigation, see the comment at the top of the file                                                  |
| `engine/`                            | Stylesheets, script and favicon, copied to the site as they are                                          |
| `src/`                               | The generator, a javadoc doclet                                                                          |

## Writing guides

Guides are Markdown with front matter (`title`, `description`, optionally `tableOfContents: false` and
`stylesheet: <file in engine/>`). On top of regular Markdown they support what the old Starlight site had:

- raw HTML, including the `field-card`/`fields-grid`/`type-definition` components from `engine/components.css`
- asides: `:::note`, `:::tip`, `:::caution`, `:::danger`, optionally with a title like `:::note[Title]`, closed by `:::`
- `<Tabs>` with `<TabItem label="Java">`, tabs with the same label switch together across the page
- `{{version}}` is replaced with the library version everywhere, also inside code blocks

Inline code that names a documented type or member, like `` `LaunchConfiguration.Builder` `` or
`` `Launcher.launchMinecraft(...)` ``, links to the API reference automatically. When the member doesn't exist
(anymore) the build prints a warning, as it does for broken links, so stale guides show up.

Event descriptions, event fields and enum constants are documented in the javadoc of the event classes. Write
them there instead of in the Markdown so the javadoc jar has them too.

## Versions

The `Docs` workflow publishes every version to its own directory on the `gh-pages` branch (`/3.1.0/`, ...),
keeps `versions.json` for the version picker in the header and redirects the site root to the latest version.
The branch stores the pages, the workflow deploys it to https://minified.dervarex.com using Cloudflare Workers.
`/latest/<page>` links resolve to the latest version as well. A push to `master` rebuilds `/<version>-SNAPSHOT/` for the
version currently set in the root `build.gradle`

The content of a released version is locked. The engine (everything in `engine/`) isn't part of a version, it's
published once to `/assets/` (favicon to `/favicon.svg`) and every version and commit build links to it, so a push to
`master` updates the look of every page. `publish-engine.sh` does that, and moves older builds that still carry their
own copy over to the shared one. Pages built before a change to the engine get the new one too, so `site.js` has to keep
working with the HTML of older builds. A local build keeps its own copy in `assets/`.

Single commits get their own build in `/commit-<sha>/`, listed in `commits.json` under the "Commits" tab of the version
picker. "Request a commit build" in that tab opens the "Documentation build" issue form, the `Commit docs` workflow
builds that commit, answers with the link and closes the issue. A released commit gets the link to its release instead.
Maintainers can also run the workflow by hand. With a `PROJECT_TOKEN` secret (a token with the `project` scope) the
workflow also moves the issue to In Progress and Done on the project.
Only commits on a branch or tag of this repository are built, the oldest builds are removed after 25.
