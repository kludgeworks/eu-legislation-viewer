# SPDX-License-Identifier: MIT
"""Rule for generating jOOQ source JARs from Flyway migrations."""

_PG_TOOLCHAIN = "//tools/bzl/toolchains:postgresql_toolchain_type"

def _jooq_sources_impl(ctx):
    out = ctx.actions.declare_file(ctx.label.name + ".srcjar")
    directories = []
    seen = {}
    inputs = []
    for target in ctx.attr.migrations:
        target_files = target[DefaultInfo].files
        inputs.append(target_files)
        for file in target_files.to_list():
            if file.dirname not in seen:
                seen[file.dirname] = True
                directories.append(file.dirname)
    if not directories:
        fail("migrations must contain at least one SQL file")

    args = ctx.actions.args()
    args.add("--package", ctx.attr.package)
    args.add("--output", out)
    if ctx.file.config:
        args.add("--config", ctx.file.config)
    for directory in directories:
        args.add("--migrations", directory)

    direct_inputs = [ctx.file.config] if ctx.file.config else []
    pg = ctx.toolchains[_PG_TOOLCHAIN]
    ctx.actions.run(
        executable = ctx.executable._tool,
        arguments = [args],
        inputs = depset(direct = direct_inputs, transitive = inputs),
        outputs = [out],
        tools = depset(direct = [ctx.executable._tool], transitive = [pg.files]),
        env = {
            "POSTGRES_INITDB": pg.initdb.path,
            "POSTGRES_PG_CTL": pg.pg_ctl.path,
        },
        mnemonic = "JooqCodegen",
        progress_message = "Generating jOOQ sources for %{label}",
        toolchain = _PG_TOOLCHAIN,
    )
    return [DefaultInfo(files = depset([out]))]

jooq_sources = rule(
    implementation = _jooq_sources_impl,
    doc = "Generates a jOOQ .srcjar by running Flyway migrations on ephemeral Postgres.",
    toolchains = [_PG_TOOLCHAIN],
    attrs = {
        "config": attr.label(
            allow_single_file = [".xml"],
            doc = "Optional module-specific jOOQ XML configuration (for forced types).",
        ),
        "migrations": attr.label_list(
            allow_files = [".sql"],
            mandatory = True,
            doc = "Ordered migration targets or SQL files; distinct directories run in order.",
        ),
        "package": attr.string(
            mandatory = True,
            doc = "Target Java package for the generated jOOQ classes.",
        ),
        "_tool": attr.label(
            default = "//tools/build:jooq_codegen",
            executable = True,
            cfg = "exec",
        ),
    },
)

def jooq_tables(name, java, migrations):
    """The tables of each module that has infra/<name>.xml, as jOOQ classes in its package infra.<name>.

    Args:
      name: the name of the configuration of jOOQ, and of the package.
      java: the folder of the modules, src/main/java/<base package>/.
      migrations: the folder that has a folder of migrations for each module.

    Returns:
      The generated sources. Each is in the folder of its module.
    """
    tables = []
    for config in native.glob(["%s*/infra/%s.xml" % (java, name)]):
        target = config.removesuffix(".xml")
        module = config.removeprefix(java).partition("/")[0]
        jooq_sources(
            name = target,
            config = config,
            migrations = native.glob(["%s/%s/*.sql" % (migrations, module)]),
            package = target.removeprefix("src/main/java/").replace("/", "."),
        )
        tables.append(target)
    return tables
