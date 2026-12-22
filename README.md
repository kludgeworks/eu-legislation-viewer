<!-- SPDX-License-Identifier: MIT -->

# EU Legislation Viewer

Compare any two versions of an EU act, provision by provision, and see exactly what changed and when.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/hero-dark.webp">
  <img alt="Comparing two versions of Regulation (EU) 2015/1998: a timeline of its versions, the two compared, and the acts that changed it between them" src="docs/images/hero-light.webp">
</picture>

## Why

EUR-Lex publishes each consolidated version of an act, but not what changed between two of them. Finding out means
reading both side by side, then working back through the amending acts to learn which one made a change, and from when
it applies.

The viewer does that work: pick two dates, and it shows each difference in place, the act that made it, and when it
took effect, in any of the EU's official languages the act was published in.

## How it works

```mermaid
flowchart LR
  cellar[("Cellar<br/>EU Publications Office")] -- "Formex XML" --> convert["formex-converter<br/>(XSLT)"]
  convert -- "legal text" --> store[("Postgres<br/>texts as one shared tree")]
  store --> compare["comparison<br/>provision by provision"]
  compare --> pages["pages<br/>(htmx)"]
```

An act's text is fetched from Cellar the first time someone asks for it, converted from Formex, and stored as a tree that
every version shares, so an unchanged provision is stored once and two versions compare quickly.

### Act search

Every viewer builds the shared Postgres search index from Cellar, one at a time: a Postgres advisory lock lets one
instance build while the others skip. Each instance checks hourly, from an hour after it starts, for the first
successful build after 02:00 UTC. It issues 39 sequential Cellar queries per build. All instances search the previous
complete index during a refresh, and search Cellar until the first index is published. A CELEX number, an ELI or a citation such as 2015/1998 goes straight to its act.

Rebuild logs carry the MDC field `job=search-rebuild`. INFO records the start and the committed act count and duration.
WARN records a failure once, with its duration and stack trace. DEBUG shows skipped runs and row counts for each Cellar extract.
A failed build waits 24 hours before it tries again. To build again sooner, run
`update catalogue_search_rebuild set claimed_at = '-infinity';` in the catalogue's database.
The viewer's Micrometer registry records these observations:

| Observation | What it measures |
| --- | --- |
| `catalogue.search.rebuild` | Duration and outcome of each tick: published, skipped, or failed. |
| `catalogue.search.extract` | Duration and errors of each Cellar extract, by family. |
| `catalogue.search.identify` | Time spent looking up a citation or alias. |
| `catalogue.search.match` | Search duration by act kind, backend, and result. Postgres distinguishes lexical matches, typo matches, and empty pages. |

## Develop

Java 25, Spring Boot and Spring Modulith, Postgres, htmx; built with Bazel. Tools come from [mise](https://mise.jdx.dev).

```sh
mise install          # the tools, at the versions in mise.toml
mise run app:dev      # the viewer, with Postgres in Docker
mise run test         # every test
```

`mise tasks` lists the rest; each has `--help`. Without mise installed, `./bin/mise install` downloads the pinned mise and runs it.

Fixing Error Prone findings: the build reports them, and `mise run fix:errorprone [--check NAME]... [--refaster] [PATH]...` applies their fixes in the working tree and lists what is still open (`bazel run //tools/build:errorprone_fix`, with the errorprone aspect). `--list` lists the open findings and changes nothing, and `--format sarif` writes them as SARIF. The exit status is 0 when no finding is open, 1 when one is, and 2 for another failure: a compile error, or a finding of a check that is not selected.

IntelliJ inspections: `mise run lint:idea` runs the inspections of IntelliJ IDEA Ultimate without a window over the Bazel workspace, with the project profile of the IDE, `.idea/inspectionProfiles/Project_Default.xml`. It can run while your IDE is open, but not on the checkout that the IDE has open: run it in a worktree. All its IDE state (config, system, logs and plugins) is in `${XDG_CACHE_HOME:-~/.cache}/eu-law/idea`. The first run installs the Bazel and Python plugins there. The licence key is the IDE's own `idea.key`. `--license-file PATH` or `IDEA_LICENSE_FILE` gives a different key file. The run deletes its copy of the key when it ends. Each run syncs the Bazel workspace, which writes `.bazelbsp/lint-idea` and the Bazel outputs; git does not track them. The sync can also change the tracked `MODULE.bazel.lock`: the run then warns, also when it fails, and you commit the lock as Bazel wrote it. `--fail-on LEVEL` (`error`, `warning`, `weak` or `none`, default `weak`) sets the lowest severity that fails. The exit status is 0 when no finding is at or above that level, 1 when one is, 2 for a setup error, and 3 when the IDE, the sync or the inspection fails or times out. A run takes some minutes, so `mise run check` does not include it. It inspects only the files of a Bazel target: a script that is in no target is not inspected. mise lets one run go at a time; a direct run of the script skips that lock.

## Contributing

Bug reports and ideas are welcome as [issues](../../issues). Please open one before a large pull request.

## Licence and notice

The code is [MIT](LICENSE). The legal texts are © European Union, reused under the
[Commission's reuse policy](https://eur-lex.europa.eu/content/legal-notice/legal-notice.html). This isn't the official text,
nor legal advice: only the Official Journal of the European Union is authentic.
