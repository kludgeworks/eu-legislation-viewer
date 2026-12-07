# SPDX-License-Identifier: MIT
"""Rule for precompiling JTE templates into a Java source JAR."""

def _jte_sources_impl(ctx):
    out = ctx.actions.declare_file(ctx.label.name + ".srcjar")
    root = ctx.label.package
    if ctx.attr.root != ".":
        root = root + "/" + ctx.attr.root if root else ctx.attr.root

    args = ctx.actions.args()
    args.add(root)
    args.add(out)
    if ctx.attr.models_exclude:
        args.add(ctx.attr.models_exclude)

    ctx.actions.run(
        executable = ctx.executable._tool,
        arguments = [args],
        inputs = ctx.files.srcs,
        outputs = [out],
        tools = [ctx.executable._tool],
        mnemonic = "JteGenerate",
        progress_message = "Generating JTE sources for %{label}",
    )
    return [DefaultInfo(files = depset([out]))]

jte_sources = rule(
    implementation = _jte_sources_impl,
    doc = "Generates a .srcjar of precompiled JTE templates and their typed jte-models facade.",
    attrs = {
        "models_exclude": attr.string(
            doc = "Regex of generated class names to omit from the typed facade.",
        ),
        "root": attr.string(
            default = ".",
            doc = "Template root directory relative to this package (defaults to the package directory).",
        ),
        "srcs": attr.label_list(
            allow_files = [".jte"],
            mandatory = True,
            doc = "The .jte template files under root.",
        ),
        "_tool": attr.label(
            default = "//tools/build/src/main/java/dev/groknull/kludgeworks/build:jte_generate",
            executable = True,
            cfg = "exec",
        ),
    },
)
