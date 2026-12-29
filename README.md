<!-- SPDX-License-Identifier: MIT -->

# EU Legislation Viewer

Read an EU act as each amending act left it, and see what that act changed and from when.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/hero-dark.webp">
  <img alt="Regulation (EU) 2015/1998 after Regulation (EU) 2026/449: the title, the line that says which text this is and how many changes it has, the outline with the changed provisions, the text, and the list of amending acts" src="docs/images/hero-light.webp">
</picture>

## Why

EUR-Lex publishes each consolidated version of an act, but not what each amending act changed in it. Finding out means
reading two versions side by side, then working back through the amending acts to learn which one made a change, and
from when it applies.

The viewer does that work. It has two places:

- **Find**: type the number of an act, a CELEX number, an ELI, an address of EUR-Lex or words of its title, and get the
  act after its last amending act.
- **The act**: the text after one amending act, with the changes of that act in their position, the day from which
  each applies, the outline with the changed provisions, the list of amending acts and the history of a provision. You
  can also compare the text with the text after a different amending act.

Each page is in any of the EU's official languages that the act was published in.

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
successful build after 02:00 UTC. An instance whose index has no act checks at once when it starts. It issues 39 sequential Cellar queries per build. All instances search the previous
complete index during a refresh, and search Cellar by title words until the first index is published. On Find, a
CELEX number, an ELI or a citation such as 2015/1998 goes straight to its act. A citation needs the search index:
until its first successful build, Find says that no act matches a citation.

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

IntelliJ inspections: `mise run lint:idea` runs the inspections of IntelliJ IDEA Ultimate without a window over the Bazel workspace, with the profile `.idea/inspectionProfiles/Project_Default.xml`, in a worktree and not in the checkout that your IDE has open; `mise run lint:idea --help` tells the rest.

## Contributing

Bug reports and ideas are welcome as [issues](../../issues). Please open one before a large pull request.

## Licence and notice

The code is [MIT](LICENSE). The legal texts are © European Union, reused under the
[Commission's reuse policy](https://eur-lex.europa.eu/content/legal-notice/legal-notice.html). This isn't the official text,
nor legal advice: only the Official Journal of the European Union is authentic.
