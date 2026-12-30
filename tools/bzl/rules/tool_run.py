# SPDX-License-Identifier: MIT
"""Starts a tool for a test, with only the environment that the test gives."""

import subprocess


def run_tool(argv, env, *, executable=None, cwd=None):
    """Run `argv` with no shell and only `env`. Return the finished process, with its output as text."""
    # Each caller is a test that takes the paths of its tool and files from Bazel and not from a user.
    return subprocess.run(
        # nosemgrep: python.lang.security.audit.dangerous-subprocess-use-tainted-env-args.dangerous-subprocess-use-tainted-env-args
        argv,
        executable=executable,
        env=env,
        cwd=cwd,
        capture_output=True,
        text=True,
        check=False,
    )
