#!/usr/bin/env bash
# Use only the public photo fixtures listed in EditorPhotoFixtureTest.
set -euo pipefail
directory="${1:?Pass a directory of public JPEG fixtures}"
for id in 1517841905240-472988babdf9 1500648767791-00dcc994a43e \
    1519608487953-e999c86e7455 1534528741775-53994a69daeb \
    1470770841072-f978cf4d019e 1487958449943-2429e8be8625 \
    1517248135467-4c7edcad34c4 1469474968028-56623f02e42e; do
    convert "$directory/$id.jpg" -colorspace sRGB -sample '64x64!' -depth 8 "rgb:$directory/$id.rgb"
done
