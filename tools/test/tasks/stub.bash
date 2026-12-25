#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Every stub of a command (stub in test_helper.bash) is a link to this file. It records its
# arguments, one per line, in <name>.args, then runs its body, the file <name>.body beside the link.
# One file, because macOS checks each new executable when it first runs, which takes about 160 ms.
printf '%s\n' "$@" >"${0%/bin/*}/${0##*/}.args"
# shellcheck source=/dev/null # the body that the test wrote
source "$0.body"
