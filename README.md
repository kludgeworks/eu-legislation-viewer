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

BUILD files: [Gazelle](https://github.com/bazel-contrib/bazel-gazelle) writes the `srcs` and `deps` of the Java targets from their imports, so do not edit them by hand. After you add a Java file or an import, run `mise run build-files`. `mise run lint:build-files`, which CI runs, fails when a BUILD file differs from what Gazelle writes. The first run builds Gazelle (about five minutes and about 550 MB in Bazel's output base); later runs take seconds. Gazelle does not write these places, so keep them by hand: the targets of the Kotlin views (`viewer/src/main/kotlin`), the `:rows` library in `viewer/src/main/java/dev/groknull/kludgeworks/eu/legislation/viewer/legaltext`, the build tools in `tools/build/src/main/java/dev/groknull/kludgeworks/build` (`gazelle:ignore`: add a Java file there by hand), and the `java_binary` targets.

Fixing Error Prone findings: the build reports them, and `mise run fix:errorprone [--check NAME]... [--refaster] [PATH]...` applies their fixes in the working tree and lists what is still open (`bazel run //tools/build/src/main/java/dev/groknull/kludgeworks/build/errorprone:fix`, with the errorprone aspect). `--list` lists the open findings and changes nothing, and `--format sarif` writes them as SARIF. The exit status is 0 when no finding is open, 1 when one is, and 2 for another failure: a compile error, or a finding of a check that is not selected.

## Contributing

Bug reports and ideas are welcome as [issues](../../issues). Please open one before a large pull request.

## Licence and notice

The code is [MIT](LICENSE). The legal texts are © European Union, reused under the
[Commission's reuse policy](https://eur-lex.europa.eu/content/legal-notice/legal-notice.html). This isn't the official text,
nor legal advice: only the Official Journal of the European Union is authentic.
