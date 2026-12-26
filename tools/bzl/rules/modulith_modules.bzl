# SPDX-License-Identifier: MIT
"""The application modules of a Spring Modulith application, read from its source code.

modulith.app(...) in MODULE.bazel makes a repository with modulith_app.bzl. Its modulith_app is the
one of spring_modulith.bzl, with the base package and the modules of this application. A module is a
package directly below the base package. It depends on the modules whose full names are in its Java
and Kotlin code. A string, or a comment after code, that has such a name also counts. When the module
has @ApplicationModule(allowedDependencies), only these and the shared modules of @Modulithic count,
so the use of another module does not compile. Bazel reads the code again after each change.
"""

def _code(mctx, file):
    """The lines of a source file, without its package line and the lines that start as a comment."""
    lines = [line.strip() for line in mctx.read(file, watch = "yes").split("\n")]
    lines = [line.partition("*/")[2].strip() if line.startswith(("*", "/*")) else line for line in lines]
    return [line for line in lines if not line.startswith(("//", "package "))]

def _sources(folder):
    found, folders = [], [folder]
    for _ in range(10000):  # Starlark has no while.
        if not folders:
            break
        for path in folders.pop().readdir(watch = "yes"):
            if path.is_dir:
                folders.append(path)
            elif path.basename.endswith((".java", ".kt")):
                found.append(path)
    return found

def _names(mctx, file, annotation, attribute, modules):
    """The modules that an attribute of an annotation names, or None when it is not there."""
    words = [word for word in " ".join(_code(mctx, file)).split(" ") if word]
    code = " ".join(words).replace(annotation + " (", annotation + "(")
    if attribute not in code:
        return None
    value = code.partition(annotation + "(")[2].partition(attribute)[2].partition("=")[2].strip()
    if not value:
        fail("%s: cannot read %s. Write it as @%s(%s = ...)." % (file, attribute, annotation, attribute))
    if value.startswith(("{", "[")):
        value = value[1:].partition("}" if value.startswith("{") else "]")[0]
    else:
        value = value.partition(")")[0].partition(",")[0]
    names = []
    for item in [item.strip() for item in value.split(",") if item.strip()]:
        # "module :: interface" allows one named interface. Here it allows the module.
        name = item.strip('"').partition("::")[0].strip()
        if item != '"%s"' % item.strip('"') or name not in modules:
            fail("%s: %s of @%s has %s. Write the names of modules as text: %s." %
                 (file, attribute, annotation, item, ", ".join(sorted(modules))))
        names.append(name)
    return names

def _graph(mctx, app):
    main = mctx.path(app.build_file).dirname.get_child("src/main")
    folder = app.base_package.replace(".", "/")
    roots = [main.get_child(language, folder) for language in ["java", "kotlin"]]
    children = [child for root in roots if root.exists for child in root.readdir(watch = "yes")]
    modules = {}  # The source files by module. A folder without one, which git can leave, is no module.
    for child in children:
        files = _sources(child) if child.is_dir else []
        if files:
            modules[child.basename] = modules.get(child.basename, []) + files

    shared = []
    for child in children:
        if child.basename.endswith((".java", ".kt")):
            shared += _names(mctx, child, "Modulithic", "sharedModules", modules) or []

    graph = {}
    prefix = app.base_package + "."
    for module, files in sorted(modules.items()):
        used = {}
        for file in files:
            for line in _code(mctx, file):
                for rest in line.split(prefix)[1:]:
                    used[rest.partition(".")[0]] = True
        allowed = None
        for info in [file for file in files if str(file.dirname).endswith("/%s/%s" % (folder, module))]:
            names = _names(mctx, info, "ApplicationModule", "allowedDependencies", modules)
            allowed = allowed if names == None else names
            for name in sorted(used):
                if names != None and name in modules and name not in names + shared + [module]:
                    # The code then does not compile, and javac does not know this reason.
                    print("%s uses %s, which its allowedDependencies do not have: %s" % (module, name, info))  # buildifier: disable=print
        graph[module] = [
            name
            for name in sorted(used)
            if name in modules and name != module and (allowed == None or name in allowed + shared)
        ]
    return graph

def _modulith_app_impl(rctx):
    rctx.file("BUILD.bazel")
    rctx.file("modulith_app.bzl", """\
load("{rule}", _modulith_app = "modulith_app")

def modulith_app(name, **kwargs):
    _modulith_app(name = name, base_package = "{base_package}", modules = {modules}, **kwargs)
""".format(
        rule = Label(":spring_modulith.bzl"),
        base_package = rctx.attr.base_package,
        modules = rctx.attr.modules,
    ))

_modulith_app = repository_rule(
    implementation = _modulith_app_impl,
    attrs = {
        "base_package": attr.string(mandatory = True),
        "modules": attr.string_list_dict(mandatory = True),
    },
)

_app = tag_class(
    attrs = {
        "name": attr.string(mandatory = True, doc = "The name of the repository."),
        "base_package": attr.string(mandatory = True, doc = "The package of the application class."),
        "build_file": attr.label(mandatory = True, doc = "The build file beside src/main."),
    },
)

def _modulith_impl(mctx):
    # Bazel reads the code again after each edit. It loads the package of the application again only
    # when an attribute of its repository changes.
    for module in mctx.modules:
        for app in module.tags.app:
            _modulith_app(name = app.name, base_package = app.base_package, modules = _graph(mctx, app))
    return mctx.extension_metadata(reproducible = True)

modulith = module_extension(implementation = _modulith_impl, tag_classes = {"app": _app})
