# SPDX-License-Identifier: MIT
"""Toolchain rule for native PostgreSQL binaries."""

def _postgresql_toolchain_impl(ctx):
    return [
        platform_common.ToolchainInfo(
            initdb = ctx.file.initdb,
            pg_ctl = ctx.file.pg_ctl,
            files = ctx.attr.files[DefaultInfo].files,
        ),
    ]

postgresql_toolchain = rule(
    implementation = _postgresql_toolchain_impl,
    doc = "Provides native PostgreSQL binaries (initdb, pg_ctl) and their runtime files.",
    attrs = {
        "files": attr.label(
            mandatory = True,
            doc = "The PostgreSQL distribution files (bin, lib, share) required at runtime.",
        ),
        "initdb": attr.label(
            allow_single_file = True,
            mandatory = True,
            doc = "The initdb executable.",
        ),
        "pg_ctl": attr.label(
            allow_single_file = True,
            mandatory = True,
            doc = "The pg_ctl executable.",
        ),
    },
)
