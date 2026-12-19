# SPDX-License-Identifier: MIT
"""Rules for database schema linting, documentation, and expand/contract checks."""

_PG_TOOLCHAIN = "//tools/bzl/toolchains:postgresql_toolchain_type"

def _shell_quote(value):
    return "'" + value.replace("'", "'\"'\"'") + "'"

def _migrations_root(files):
    if not files:
        fail("migrations must contain at least one SQL file")
    roots = {}
    for file in files:
        parts = file.short_path.rsplit("/", 2)
        if len(parts) != 3:
            fail("migration %s must sit under <root>/<module>/<file>.sql" % file.short_path)
        roots[parts[0]] = True
    if len(roots) != 1:
        fail("migrations must share one root directory, found: %s" % ", ".join(sorted(roots.keys())))
    return list(roots.keys())[0]

def _write_db_launcher(ctx, executable, args, extra_files = [], tbls = None):
    pg = ctx.toolchains[_PG_TOOLCHAIN]
    launcher = ctx.actions.declare_file(ctx.label.name + ".sh")
    quoted = " ".join([_shell_quote(arg) for arg in args])
    ctx.actions.write(
        launcher,
        """#!/usr/bin/env bash
set -euo pipefail
export POSTGRES_INITDB={initdb}
export POSTGRES_PG_CTL={pg_ctl}
exec {tool} {args} "$@"
""".format(
            initdb = _shell_quote(pg.initdb.short_path),
            pg_ctl = _shell_quote(pg.pg_ctl.short_path),
            tool = _shell_quote(executable.short_path),
            args = quoted,
        ),
        is_executable = True,
    )
    direct = list(ctx.files.migrations) + extra_files + ([tbls] if tbls else [])
    runfiles = (
        ctx.runfiles(files = direct)
            .merge(ctx.runfiles(transitive_files = pg.files))
            .merge(ctx.attr._tool[DefaultInfo].default_runfiles)
    )
    return [DefaultInfo(executable = launcher, runfiles = runfiles)]

def _schema_impl(ctx, subcommand_args):
    root = _migrations_root(ctx.files.migrations)
    tbls = ctx.executable._tbls
    args = [
        root,
        tbls.short_path,
    ] + subcommand_args + [
        "--config",
        ctx.file.config.short_path,
    ]
    return _write_db_launcher(
        ctx,
        ctx.executable._tool,
        args,
        extra_files = [ctx.file.config],
        tbls = tbls,
    )

def _schema_lint_test_impl(ctx):
    return _schema_impl(ctx, ["lint"])

def _schema_docs_impl(ctx):
    return _schema_impl(ctx, ["doc", "--rm-dist"])

def _expand_contract_test_impl(ctx):
    root = _migrations_root(ctx.files.migrations)
    return _write_db_launcher(ctx, ctx.executable._tool, [root])

_SCHEMA_ATTRS = {
    "config": attr.label(
        allow_single_file = True,
        mandatory = True,
        doc = "The tbls configuration file (viewer/src/test/db/tbls.yml).",
    ),
    "migrations": attr.label_list(
        allow_files = [".sql"],
        mandatory = True,
        doc = "All module SQL migration files under one shared root directory.",
    ),
    "_tbls": attr.label(
        default = "@multitool//tools/tbls",
        executable = True,
        cfg = "target",
    ),
    "_tool": attr.label(
        default = "//tools/build/src/main/java/dev/groknull/kludgeworks/build:schema_database",
        executable = True,
        cfg = "target",
    ),
}

schema_lint_test = rule(
    implementation = _schema_lint_test_impl,
    test = True,
    doc = "Lints the migrated PostgreSQL schema with tbls.",
    toolchains = [_PG_TOOLCHAIN],
    attrs = _SCHEMA_ATTRS,
)

schema_docs = rule(
    implementation = _schema_docs_impl,
    executable = True,
    doc = "Generates schema documentation and Mermaid diagrams with tbls into the workspace.",
    toolchains = [_PG_TOOLCHAIN],
    attrs = _SCHEMA_ATTRS,
)

expand_contract_test = rule(
    implementation = _expand_contract_test_impl,
    test = True,
    doc = "Verifies pending migrations preserve the released schema (expand/contract).",
    toolchains = [_PG_TOOLCHAIN],
    attrs = {
        "migrations": attr.label_list(
            allow_files = [".sql"],
            mandatory = True,
            doc = "All module SQL migration files under one shared root directory.",
        ),
        "_tool": attr.label(
            default = "//tools/build/src/main/java/dev/groknull/kludgeworks/build:expand_contract",
            executable = True,
            cfg = "target",
        ),
    },
)
