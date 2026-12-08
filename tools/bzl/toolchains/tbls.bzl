# SPDX-License-Identifier: MIT
"""Toolchain rule for tbls."""

def _tbls_toolchain_impl(ctx):
    return [
        platform_common.ToolchainInfo(
            tbls = ctx.file.tbls,
        ),
    ]

tbls_toolchain = rule(
    implementation = _tbls_toolchain_impl,
    doc = "Provides the tbls schema linting and documentation binary.",
    attrs = {
        "tbls": attr.label(
            allow_single_file = True,
            mandatory = True,
            doc = "The tbls executable.",
        ),
    },
)
