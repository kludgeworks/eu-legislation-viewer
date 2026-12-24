# SPDX-License-Identifier: MIT
"""The start command of the engine of Semgrep (semgrep-core), for subprocess.run.

On Linux the files of the engine include the pinned loader of musl. The loader then starts the
engine with the libraries of the wheel, so the engine uses only the kernel of the machine.
"""

import os

LOADER_PREFIX = "ld-musl-"


def command(core, files, argv0, arguments):
    """Return (executable, argv) that start the engine `core` with `arguments`.

    `files` are the files that the engine needs. A file whose name starts with `ld-musl-` is the
    loader, and the loader then starts the engine. `argv0` is the name that the engine gets; None
    gives the path of the engine. This function starts no process.
    """
    core = os.path.abspath(core)
    name = argv0 if argv0 is not None else core
    loaders = [
        os.path.abspath(path) for path in files if os.path.basename(path).startswith(LOADER_PREFIX)
    ]
    if len(loaders) > 1:
        raise ValueError(f"more than one loader of musl in the files of the engine: {loaders}")
    if not loaders:
        return core, [name, *arguments]
    loader = loaders[0]
    libs = os.path.join(os.path.dirname(core), "libs")
    return loader, [loader, "--library-path", libs, "--argv0", name, core, *arguments]
