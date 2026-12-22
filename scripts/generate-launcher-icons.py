#!/usr/bin/env python3
"""Regenerate Raya Bloom 2027 launcher vectors and catalog from one recipe.

Python standard library only. Geometry is preserved from the shipped Bloom master.
Reference grids supply color direction, never cropped production pixels.
"""
from argparse import ArgumentParser
from dataclasses import dataclass
from math import cos, radians, sin
from pathlib import Path
from xml.sax.saxutils import escape
import json

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
DOCS = ROOT / "docs/assets"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
KOTLIN = ROOT / "app/src/main/java/com/limaraya/raya/ui/components/RayaLauncherIcon.kt"

@dataclass(frozen=True)
class Variant:
    category: str
    label: str
    alias: str
    key: str
    background: tuple[str, str]
    petals: tuple[tuple[str, str], ...]
    background_key: str

    @property
    def name(self):
        return "ic_launcher" + ("_" + self.key if self.key else "")

    @property
    def bg(self):
        return "ic_launcher" + ("_" + self.background_key if self.background_key else "") + "_background"

# The supplied chromatic reference's nine families. Artistic Blue uses Kala's
# canonical #2948B8 / #111B42 and periwinkle steps. All other recipes are
# decorative launcher choices, not new semantic Kala/UI tokens.
FAMILIES = (
    ("Artistic Blue", "Blue", "", "MonoBlue", "mono_blue", ("2948B8", "111B42"), ("BAC7F4", "8195E7"), ("8195E7", "2948B8")),
    ("Lavender", "ChromaticLavender", "chromatic_lavender", "Spectrum", "spectrum", ("7B5CFF", "3A2BA7"), ("E3D9FF", "AB9AEE"), ("C9B7F8", "6741C9")),
    ("Sakura", "ChromaticSakura", "chromatic_sakura", "Nebula", "nebula", ("FF8FB3", "D94F8C"), ("FFE6F0", "FFB8D3"), ("FFC9DF", "D84989")),
    ("Ocean", "ChromaticOcean", "chromatic_ocean", "Aurora", "aurora", ("2EC4B6", "0F6B7F"), ("B9FBF5", "6FDDD9"), ("95F0E9", "069C9C")),
    ("Aomori", "ChromaticAomori", "chromatic_aomori", "MonoAomori", "mono_aomori", ("8EDC82", "2E7D32"), ("E7FFCA", "A5EF87"), ("BCF3AE", "299A3D")),
    ("Sunset", "ChromaticSunset", "chromatic_sunset", "Coral", "coral", ("FFB86B", "FF6A7A"), ("FFF2D8", "FFD0A6"), ("FFDBB7", "F25B77")),
    ("Ink", "ChromaticInk", "chromatic_ink", "Ink", "ink", ("2B2B2B", "000000"), ("F2F3F4", "AEB3BC"), ("CAD0D8", "404750")),
    ("Sky", "ChromaticSky", "chromatic_sky", "Eclipse", "eclipse", ("B6D7FF", "E8EDFC"), ("FFFFFF", "6C9DDF"), ("D2E5FF", "5496E9")),
    ("Ivory", "ChromaticIvory", "chromatic_ivory", "Gold", "gold", ("FFF7E6", "E8D7C6"), ("FFFCF4", "B5A08B"), ("F9F0E5", "C6AF97")),
)
# Petal order clockwise from top; nine reference arrangements, reused on
# midnight and white. Dark backing gets pastel highlight colors; white gets
# a slightly deeper tip for silhouette contrast.
MULTI = (
    (("C4E5FC","7FB8F8"),("FFC4DA","F996B9"),("BDA1FF","7954EC"),("A8B5FF","6176E7"),("E6C8F9","AC82EB")),
    (("FFF0A8","EAC34B"),("FFBAA4","F27972"),("D9B5FA","9873E3"),("B4DDFD","54A8E9"),("C5F9D4","6DD39B")),
    (("B8E9FE","61B9ED"),("C8FDD8","79DD8C"),("F5B5F3","CE68D9"),("D0BCFA","9970E7"),("B5F8FB","5AC9D9")),
    (("FFD1E1","EE799E"),("FFF2B0","F6C549"),("B3E7FC","5DABEB"),("A8F3D3","5ACEAA"),("FFDBB2","F59A64")),
    (("EAD5FC","AE8CE7"),("CAE7FD","6FB2E8"),("B9A6FC","7763DD"),("FFF6E8","D8C9B9"),("FFC8DE","F09AC1")),
    (("ABDDFE","357CEF"),("B0F9FB","27D1DE"),("FFF1A8","F0C94F"),("D7FDAF","70D74E"),("DBAEFA","9457E0")),
    (("EFF6FC","BDD3E7"),("D7D9F7","9AA7DE"),("F6D2E6","DA98C0"),("BBD7F4","779DD2"),("C5E4FB","83B4E9")),
    (("D8FDBB","79D744"),("FFF5D4","E6D5A9"),("FFD1E5","E989B7"),("FFC1AA","EC8575"),("BDE7FD","70B0EC")),
    (("FBC5F5","D66BE4"),("AAF7FF","26C9E0"),("FFC6AC","F28269"),("FFF1AD","F1C74D"),("E9BFFA","AA6BE4")),
)

WHITE = ("FFFFFF", "F7F8FC")
MIDNIGHT = ("2948B8", "101C43")
PETAL = [("M", [(0,-3.2)]), ("C", [(-2.0,-3.2),(-9.2,-12.3),(-9.2,-19.0)]),
         ("C", [(-9.2,-31.3),(9.2,-31.3),(9.2,-19.0)]),
         ("C", [(9.2,-12.3),(2.0,-3.2),(0,-3.2)]), ("Z", [])]

def mix(a, b, amount):
    return "".join(f"{round(int(a[i:i+2],16)*(1-amount)+int(b[i:i+2],16)*amount):02X}" for i in (0,2,4))

def uniform(pair):
    # Restrained shifts in the same hue keep the five petals visible without
    # turning a monochrome edition into a multicolor one.
    return tuple((mix(pair[0],pair[1],weight),mix(pair[1],pair[0],.08))
                 for weight in (0,.08,.30,.35,.12))

def catalog():
    rows = []
    for label,alias,key,_,_,bg,light,_ in FAMILIES:
        rows.append(Variant("Chromatic",label,alias,key,bg,uniform(light),key))
    for label,_,_,alias,key,_,_,mono in FAMILIES:
        rows.append(Variant("Monochrome",label,alias,key,WHITE,uniform(mono),"porcelain"))
    for i,pairs in enumerate(MULTI,1):
        alias = "Midnight" if i == 1 else "Color09" if i == 9 else f"NightColor{i:02}"
        key = "midnight" if i == 1 else "color09" if i == 9 else f"night_color{i:02}"
        rows.append(Variant("Midnight",f"{i:02}",alias,key,MIDNIGHT,pairs,"midnight"))
    for i,pairs in enumerate(MULTI,1):
        alias = f"Color{i:02}" if i < 9 else "WhiteColor09"
        key = f"color{i:02}" if i < 9 else "white_color09"
        deeper = tuple((a,mix(b,"111B42",.10)) for a,b in pairs)
        rows.append(Variant("Colorful",f"{i:02}",alias,key,WHITE,deeper,"porcelain"))
    return tuple(rows)

VARIANTS = catalog()
DEFAULT = VARIANTS[0]
CATEGORIES = ("Chromatic","Monochrome","Midnight","Colorful")

HEADER = '''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by scripts/generate-launcher-icons.py. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
'''
def f(n): return f"{n:.2f}"
def transform(x, y, i):
    a = radians(i * 72)
    return 54 + .91*(x*cos(a) - y*sin(a)), 55 + .91*(x*sin(a) + y*cos(a))
def path(i):
    return " ".join(cmd + " ".join(",".join(map(f, transform(x,y,i))) for x,y in points)
                    for cmd, points in PETAL)
def gradient(i):
    return (*transform(-3,-27,i), *transform(4,-4,i))

def fill(d, points, colors):
    x1,y1,x2,y2 = map(f, points)
    return f'''    <path android:pathData="{d}">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="{x1}" android:startY="{y1}"
                android:endX="{x2}" android:endY="{y2}"
                android:startColor="#{colors[0]}" android:endColor="#{colors[1]}" />
        </aapt:attr>
    </path>
'''
def adaptive(foreground, background):
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by scripts/generate-launcher-icons.py. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/{background}" />
    <foreground android:drawable="@drawable/{foreground}" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''

def replace_block(old, start, end, data):
    before, sep, tail = old.partition(start)
    if not sep or end not in tail:
        raise ValueError("Generated block markers missing")
    _, after = tail.split(end,1)
    return before+start+"\n"+data+"\n"+end+after

def alias_xml(v):
    return f'''        <activity-alias
            android:name=".RayaLauncher{v.alias}"
            android:enabled="{str(v == DEFAULT).lower()}"
            android:exported="true"
            android:icon="@mipmap/{v.name}"
            android:label="@string/app_name"
            android:targetActivity=".MainActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>'''

def kt_entry(v, idx):
    comma = ";" if idx==len(VARIANTS)-1 else ","
    return f'    {v.alias}("{v.alias}", R.drawable.{v.name}_foreground, R.drawable.{v.bg}, LauncherIconCategory.{v.category}, "{v.label}"){comma}'

def emit():
    files={}
    def put(path, data): files[path]=data
    for v in VARIANTS:
        put(RES/"drawable"/f"{v.bg}.xml", HEADER+fill("M0,0H108V108H0Z",(12,5,96,108),v.background)+"</vector>\n")
        fg=v.name+"_foreground"
        put(RES/"drawable"/f"{fg}.xml",HEADER+"".join(fill(path(i),gradient(i),pair) for i,pair in enumerate(v.petals))+"</vector>\n")
        put(RES/"mipmap-anydpi-v26"/f"{v.name}.xml",adaptive(fg,v.bg))
    put(RES/"mipmap-anydpi-v26/ic_launcher_round.xml",adaptive(DEFAULT.name+"_foreground",DEFAULT.bg))
    pattern = " ".join(map(path, range(5)))
    put(RES/"drawable/ic_launcher_monochrome.xml",HEADER+f'    <path android:fillColor="#FF000000" android:pathData="{pattern}" />\n</vector>\n')
    put(RES/"drawable/ic_splash.xml",HEADER+f'    <path android:fillColor="#BAC7F4" android:pathData="{pattern}" />\n</vector>\n')
    put(RES/"drawable/ic_raya_notification.xml",HEADER+f'    <path android:fillColor="#FFFFFFFF" android:pathData="{pattern}" />\n</vector>\n')
    put(MANIFEST,replace_block(MANIFEST.read_text(),"        <!-- BEGIN GENERATED LAUNCHERS -->","        <!-- END GENERATED LAUNCHERS -->","\n\n".join(map(alias_xml,VARIANTS))))
    put(KOTLIN,replace_block(KOTLIN.read_text(),"    // BEGIN GENERATED ICONS","    // END GENERATED ICONS","\n".join(kt_entry(v,i) for i,v in enumerate(VARIANTS))))
    rows=[dict(category=v.category,label=v.label,id=v.alias,resource=v.name,background=v.background,petals=v.petals,default=v==DEFAULT) for v in VARIANTS]
    put(DOCS/"raya-icon-catalog.json",json.dumps(dict(version=2027,default=DEFAULT.alias,variants=rows),indent=2)+"\n")
    put(DOCS/"raya-icon.svg",single_svg(DEFAULT))
    put(DOCS/"raya-icon-catalog.svg",preview_svg())
    put(DOCS/"raya-social.svg",social_svg())
    return files

def gradients(v,j):
    defs=[f'<linearGradient id="b{j}" gradientUnits="userSpaceOnUse" x1="12" y1="5" x2="96" y2="108"><stop stop-color="#{v.background[0]}"/><stop offset="1" stop-color="#{v.background[1]}"/></linearGradient>']
    paths=[]
    for i,(a,b) in enumerate(v.petals):
        x1,y1,x2,y2=map(f,gradient(i))
        defs.append(f'<linearGradient id="p{j}-{i}" gradientUnits="userSpaceOnUse" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}"><stop stop-color="#{a}"/><stop offset="1" stop-color="#{b}"/></linearGradient>')
        paths.append(f'<path d="{path(i)}" fill="url(#p{j}-{i})"/>')
    return "".join(defs),"".join(paths)

def single_svg(v):
    defs,paths=gradients(v,0)
    # Full-bleed square suitable for a store artwork master; the launcher
    # itself takes separate adaptive layers instead.
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="1024" height="1024" role="img" aria-label="Raya Gallery"><defs>{defs}</defs><rect x="18" y="18" width="72" height="72" fill="url(#b0)"/>{paths}</svg>\n'

def social_svg():
    defs,paths=gradients(DEFAULT,0)
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="1280" height="640" viewBox="0 0 1280 640" role="img" aria-label="Raya Gallery">
<defs>{defs}<linearGradient id="canvas" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#2948B8"/><stop offset="1" stop-color="#111B42"/></linearGradient></defs>
<rect width="1280" height="640" fill="url(#canvas)"/>
<g transform="translate(-27,20) scale(5.5)">{paths}</g>
<text x="560" y="270" fill="#FFFFFF" font-family="sans-serif" font-weight="700" font-size="70">Raya Gallery</text>
<text x="563" y="330" fill="#E8EDFC" font-family="sans-serif" font-size="31">Your photos stay with you.</text>
<text x="563" y="407" fill="#BAC7F4" font-family="sans-serif" font-size="26">Local gallery and photo editor</text>
<text x="563" y="446" fill="#BAC7F4" font-family="sans-serif" font-size="26">Android 11+ · Limaraya</text>
</svg>\n'''

def preview_svg():
    defs=[];tiles=[]
    for i,v in enumerate(VARIANTS):
        group=i//9;within=i%9;col=within%3;row=within//3
        x=26+(group%2)*660+col*205
        y=62+(group//2)*665+row*205
        d,p=gradients(v,i);defs.append(d)
        # Preview only: clipped tile, never included in actual drawable.
        defs.append(f'<clipPath id="tile{i}"><rect x="18" y="18" width="72" height="72" rx="15"/></clipPath>')
        tiles.append(f'<g transform="translate({x-43.75},{y-43.75}) scale(2.43055556)" clip-path="url(#tile{i})"><rect x="18" y="18" width="72" height="72" fill="url(#b{i})"/>{p}</g>')
        tiles.append(f'<text x="{x+87.5}" y="{y+192}" text-anchor="middle" fill="#111318" font-family="sans-serif" font-size="15">{escape(v.label)}{" • default" if v==DEFAULT else ""}</text>')
    for i,label in enumerate(("Chromatic background","White monochrome","Midnight multicolor","White multicolor")):
        tiles.append(f'<text x="{26+(i%2)*660}" y="{36+(i//2)*665}" fill="#111318" font-size="22" font-weight="600" font-family="sans-serif">{label}</text>')
    return '<svg xmlns="http://www.w3.org/2000/svg" width="1320" height="1330" viewBox="0 0 1320 1330"><defs>'+"".join(defs)+'</defs><rect width="1320" height="1330" fill="#F4F6FA"/>'+"".join(tiles)+'</svg>\n'

if __name__ == "__main__":
    p=ArgumentParser();p.add_argument("--check",action="store_true");p.add_argument("--preview",type=Path)
    args=p.parse_args(); files=emit()
    if args.check:
        different=[str(path.relative_to(ROOT)) for path,data in files.items() if not path.exists() or path.read_text()!=data]
        if different: raise SystemExit("Regenerate drifted icons: "+", ".join(different))
        print(f"PASS: {len(VARIANTS)} launcher variants; {len(files)} generated resources/docs match.")
    else:
        for path,data in files.items():
            path.parent.mkdir(parents=True,exist_ok=True);path.write_text(data)
    if args.preview:args.preview.write_text(preview_svg())
