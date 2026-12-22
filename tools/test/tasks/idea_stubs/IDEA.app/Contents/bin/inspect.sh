#!/bin/sh
# SPDX-License-Identifier: MIT
# As the real inspect.sh: the IDE launcher runs the inspection.
exec "${0%/*}/../MacOS/idea" inspect "$@"
