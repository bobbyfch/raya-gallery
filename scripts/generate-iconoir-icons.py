#!/usr/bin/env python3
"""Deterministic conversion of the pinned, audited Iconoir subset. No network."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "docs/assets/iconoir"
UPSTREAM = SOURCE / "upstream"
DATA = SOURCE / "mapping.json"
OUT = ROOT / "app/src/main/res/drawable"
A = "http://schemas.android.com/apk/res/android"
S = "{http://www.w3.org/2000/svg}"
ET.register_namespace("android", A)


def android(**kwargs):
    return {"{" + A + "}" + k: str(v) for k,v in kwargs.items()}


def git_blob(raw):
    return hashlib.sha1(b"blob " + str(len(raw)).encode() + b"\0" + raw).hexdigest()


def paint(color, tint):
    if color == "none": return "#00000000"
    if color == "currentColor": return tint
    raise ValueError(f"Unsupported upstream color {color!r}")


def num(value):
    return str(float(value)).removesuffix(".0")


def circle_path(x, y, r):
    x,y,r=map(float,(x,y,r))
    return f"M{num(x+r)} {num(y)}A{num(r)} {num(r)} 0 1 0 {num(x-r)} {num(y)}A{num(r)} {num(r)} 0 1 0 {num(x+r)} {num(y)}Z"


def convert(root, source, tint, mode=None):
    svg=ET.parse(UPSTREAM/(source+".svg")).getroot()
    if svg.tag != S+"svg" or svg.get("viewBox")!="0 0 24 24":
        raise ValueError(f"Unexpected source viewport {source}")
    allowed={"width","height","stroke-width","viewBox","fill","stroke","stroke-linecap","stroke-linejoin","stroke-miterlimit","fill-rule"}
    if set(svg.attrib)-allowed:
        raise ValueError(f"Unsupported root attributes {source}: {set(svg.attrib)-allowed}")
    parent=root
    if mode=="mirror":
        parent=ET.SubElement(root,"group",android(pivotX=12,scaleX=-1))
    for i,node in enumerate(svg):
        attrib={**svg.attrib,**node.attrib}
        if node.tag==S+"path":
            path=node.attrib["d"]
            allowed_extra={"d","clip-rule"}
        elif node.tag==S+"circle":
            path=circle_path(node.get("cx"),node.get("cy"),node.get("r"))
            allowed_extra={"cx","cy","r"}
        else:
            raise ValueError(f"Unsupported SVG element {node.tag} in {source}")
        if set(node.attrib)-allowed-allowed_extra:
            raise ValueError(f"Unsupported element attributes {source}: {set(node.attrib)-allowed-allowed_extra}")
        fill=paint(attrib.get("fill","currentColor"),tint)
        stroke=paint(attrib.get("stroke","none"),tint)
        if mode=="fill" or (mode=="user-fill" and i<2):
            fill=tint # closed/equivalent selected-state silhouette; derived, not upstream official solid.
        kwargs={"pathData":path,"fillColor":fill}
        if attrib.get("fill-rule","nonzero")=="evenodd": kwargs["fillType"]="evenOdd"
        if stroke!="#00000000":
            # Raya stroke: upstream 1.5 terasa terlalu tipis di 22dp
            # (vonis Bobby 27 Des 2026); skala 4/3 -> 2.0 di viewport 24,
            # setara bobot ikon X/Material. Bentuk glyph tidak berubah.
            kwargs.update(strokeColor=stroke,strokeWidth=num(float(attrib.get("stroke-width","1"))*4/3),
                strokeLineCap=attrib.get("stroke-linecap","butt"),
                strokeLineJoin=attrib.get("stroke-linejoin","miter"),
                strokeMiterLimit=attrib.get("stroke-miterlimit","4"))
        ET.SubElement(parent,"path",android(**kwargs))


def stroke(root,path,tint,width="2"):
    ET.SubElement(root,"path",android(pathData=path,fillColor="#00000000",
        strokeColor=tint,strokeWidth=width,strokeLineCap="round",strokeLineJoin="round"))


def filled(root,path,tint):
    ET.SubElement(root,"path",android(pathData=path,fillColor=tint))


def custom(root,name,tint):
    # These are documented Raya-specific controls, not official Iconoir glyphs.
    # The upstream library has no exact 10-second / permanent delete / film grain
    # counterpart. Do not change a control's meaning to achieve blanket coverage.
    if name in ("trash-delete","restore-trash"):
        convert(root,"regular/trash",tint)
        stroke(root, "M9 11L15 17M15 11L9 17" if name=="trash-delete" else "M12 18V10M9 13L12 10L15 13",tint)
    elif name=="move":
        convert(root,"regular/folder",tint)
        stroke(root,"M7 15.5H17M14 12.5L17 15.5L14 18.5",tint)
    elif name=="pip":
        stroke(root,"M4 4H20Q21 4 21 5V19Q21 20 20 20H4Q3 20 3 19V5Q3 4 4 4ZM12 12H18V17H12Z",tint)
    elif name=="swap":
        stroke(root,"M3 8H21M17 4L21 8L17 12M21 16H3M7 12L3 16L7 20",tint)
    elif name=="grain":
        # Existing Raya grain pattern. Normalize its stroke, not its meaning.
        stroke(root,"M4,6H4.2M10,4H10.2M16,5H16.2M20,8H20.2M7,10H7.2M13,9H13.2M4,15H4.2M10,15H10.2M16,13H16.2M20,15H20.2M6,20H6.2M13,20H13.2M17,19H17.2",tint)
    elif name=="light-leak":
        stroke(root,"M3,18C4,16 4,13 6,12C8,11 9,12 11,11C13,10 13,7 15,6C17,5 20,6 21,7M4,21C6,19 7,17 9,17C12,17 13,16 15,14C17,12 18,12 21,12M5,7V3M3,5H7",tint)
    elif name=="cc":
        stroke(root,"M3,5H21V19H3Z M10.4,9.8C9,8.1 6.8,9.2 6.8,12C6.8,14.8 9,15.9 10.4,14.2 M17.2,9.8C15.8,8.1 13.6,9.2 13.6,12C13.6,14.8 15.8,15.9 17.2,14.2",tint)
    elif name in ("seek-back","seek-forward","seek-back-10","seek-forward-10"):
        # Dynamic player seek follows user settings; only legacy fixed-10 IDs get a numeral.
        stroke(root,"M9,4L5,7L9,10 M5,7H13C17,7 20,10 20,14C20,18 17,21 13,21C9,21 6,18 6,14" if name.startswith("seek-back")
            else "M15,4L19,7L15,10 M19,7H11C7,7 4,10 4,14C4,18 7,21 11,21C15,21 18,18 18,14",tint)
        if name.endswith("-10"):
            stroke(root,"M9 12L10 11.3V17M13.1 13.2V15.2C13.1 17.7 16.2 17.7 16.2 15.2V13.2C16.2 10.7 13.1 10.7 13.1 13.2Z",tint,"1.6")
    elif name=="sliders":
        stroke(root,"M3 6H8M12 6H21M3 12H14M18 12H21M3 18H6M10 18H21",tint)
        for x,y in ((10,6),(16,12),(8,18)): stroke(root,circle_path(x,y,2),tint)
    elif name=="eye":
        stroke(root,"M2.5 12C5 6.8 8.3 4.5 12 4.5C15.7 4.5 19 6.8 21.5 12C19 17.2 15.7 19.5 12 19.5C8.3 19.5 5 17.2 2.5 12Z",tint)
        stroke(root,circle_path(12,12,3),tint)
    elif name=="hourglass":
        stroke(root,"M6 3H18M6 21H18M7.5 3C7.5 7 10 8.5 12 12C14 8.5 16.5 7 16.5 3M7.5 21C7.5 17 10 15.5 12 12C14 15.5 16.5 17 16.5 21",tint)
    elif name=="grip":
        for x in (9,15):
            for y in (6,12,18): filled(root,circle_path(x,y,1.1),tint)
    else: raise ValueError(f"Unknown custom glyph {name}")


def render(name,source,tint,derived):
    root=ET.Element("vector",android(width="24dp",height="24dp",viewportWidth=24,viewportHeight=24))
    if source.startswith("custom:"):
        kind=source.split(":")[1]
        custom(root,kind,tint)
        note=f"Raya custom 24dp glyph ({kind}); see docs/assets/iconoir/mapping.json."
    elif source.startswith("derived:"):
        kind=source.split(":")[1]
        upstream=derived[kind]
        if kind=="lock-fill":
            # Filled lock body plus original Iconoir shackle geometry. Keeps
            # active lock distinct without filling the shackle's negative space.
            filled(root,"M6.6 12H17.4Q18 12 18 12.6V19.4Q18 20 17.4 20H6.6Q6 20 6 19.4V12.6Q6 12 6.6 12Z",tint)
            stroke(root,"M8 12V8C8 6.66667 8.8 4 12 4C15.2 4 16 6.66667 16 8V12",tint)
        else:
            convert(root,upstream,tint,"mirror" if kind=="mirror-refresh" else "user-fill" if kind=="user-fill" else "fill")
        note=f"Raya adaptation of Iconoir v7.12.1 {upstream} ({kind}); MIT; see bundled license."
    else:
        convert(root,source,tint)
        note=f"Iconoir v7.12.1 {source}; MIT; original SVG and SHA in docs/assets/iconoir."
    ET.indent(root,space="    ")
    return '<?xml version="1.0" encoding="utf-8"?>\n<!-- '+note+' -->\n'+ET.tostring(root,encoding="unicode")+"\n"


def verify_refs(base):
    drawable={p.stem for d in (base/"app/src/main/res").glob("drawable*") for p in d.iterdir() if p.is_file()}
    drawable.update(p.stem for p in OUT.glob("*.xml"))
    missing={}
    unmapped=set()
    referenced=set()
    mapping=json.loads(DATA.read_text())["mapping"]
    reserved={"ic_raya_flower_light","ic_splash","ic_raya_notification"}
    for p in (base/"app/src/main").rglob("*"):
        if p.suffix not in {".kt",".xml"}: continue
        for ref in re.findall(r"(?<!android\.)(?:R\.drawable\.|@drawable/)([a-zA-Z0-9_]+)", p.read_text()):
            referenced.add(ref)
            if ref not in drawable: missing.setdefault(ref,[]).append(str(p.relative_to(base)))
            if ref.startswith("ic_") and not ref.startswith(("ic_launcher_", "ic_about_")) and ref not in mapping and ref not in reserved:
                unmapped.add(ref)
    if missing: raise ValueError(f"Missing referenced drawable resources: {missing}")
    if unmapped: raise ValueError(f"Unmapped UI icons: {sorted(unmapped)}")
    unused = set(mapping) - referenced
    if unused: raise ValueError(f"Unused generated UI icons: {sorted(unused)}")
    # Android vectors encode shapes, not a universal UI color. Material slots
    # provide the enabled/disabled foreground; explicit artwork tints still win.
    components = base / "app/src/main/java/com/limaraya/raya/ui/components"
    common = (components / "Common.kt").read_text()
    icon = common.split("fun RayaIcon(", 1)[1].split("/**", 1)[0]
    if not re.search(r"tint:\s*Color\s*=\s*LocalContentColor\.current", icon) or not re.search(r"tint\s*=\s*tint", icon):
        raise ValueError("RayaIcon must inherit slot content color and preserve explicit tint")
    print("All static UI drawable references resolve and UI icons are mapped; RayaIcon follows native content color")


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check",action="store_true")
    parser.add_argument("--base",type=Path, help="Existing full Raya tree for reference validation")
    args=parser.parse_args()
    data=json.loads(DATA.read_text())
    assert data["commit"]=="d7dfa4d0341df0670bfed9fc24221c9d7ef2112e"
    for name,sha in data["sourceBlobs"].items():
        raw=(UPSTREAM/(name if name=="LICENSE" else name+".svg")).read_bytes()
        if git_blob(raw)!=sha: raise ValueError(f"Upstream hash mismatch: {name}")
    assert (ROOT/"app/src/main/assets/licenses/iconoir-mit.txt").read_bytes()==(UPSTREAM/"LICENSE").read_bytes()
    for name,source in data["mapping"].items():
        path=OUT/(name+".xml")
        expected=render(name,source,data["originalTints"][name],data["derived"])
        if args.check:
            if not path.is_file() or path.read_text()!=expected:
                raise ValueError(f"Generated icon drift: {name}")
        else: path.write_text(expected)
    if args.base: verify_refs(args.base)
    counts={"official":0,"derived":0,"custom":0}
    for source in data["mapping"].values():
        counts[source.split(":")[0] if ":" in source else "official"]+=1
    print(f"PASS {len(data['mapping'])} icons: {counts}; verified {len(data['sourceBlobs'])} upstream blob SHAs")

if __name__=="__main__": main()
