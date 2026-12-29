"""Render GitHub Markdown from the changelog and the verified universal APK."""
import hashlib
import re
import sys
from pathlib import Path

tag, filename = sys.argv[1:]
apk = Path(filename)
version = "1.0" if tag == "v1.0.0" else tag.removeprefix("v")
if not re.fullmatch(r"v\d+\.\d+\.\d+", tag) or apk.name != f"RayaGallery-{version}.apk":
    sys.exit("APK and version tag do not match")
source = Path("docs/CHANGELOG.md").read_text(encoding="utf-8")
sections = [part for part in re.split(r"^## ", source, flags=re.M) if part.startswith(tag + " ")]
if len(sections) != 1 or not (notes := sections[0].partition("\n")[2].strip()):
    sys.exit("Expected one non-empty changelog entry")
repo = "bobbyfch/raya-gallery"
download = f"https://github.com/{repo}/releases/download/{tag}"
size = apk.stat().st_size / (1024 * 1024)
digest = hashlib.sha256(apk.read_bytes()).hexdigest()
print(f"""[![Download Raya Gallery {version}](https://img.shields.io/badge/Download_APK-{version}-2948B8?style=for-the-badge&logo=android&logoColor=white)]({download}/{apk.name})
![Universal APK size](https://img.shields.io/badge/Universal-{size:.2f}_MiB-111B42?style=for-the-badge)

**[Get {apk.name}]({download}/{apk.name})** · [Checksum]({download}/SHA256SUMS.txt) · [Privacy](https://github.com/{repo}/blob/{tag}/PRIVACY.md)

{notes}

<details>
<summary>Verify the APK</summary>

SHA-256 for `{apk.name}`

```text
{digest}
```

</details>

![Downloads of this APK](https://img.shields.io/github/downloads/{repo}/{tag}/{apk.name}?label=downloads&color=2948B8)

Crafted by [Limaraya](https://limaraya.com/).""")
