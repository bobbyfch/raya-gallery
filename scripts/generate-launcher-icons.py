#!/usr/bin/env python3
"""Regenerate Raya Bloom 2027 launcher vectors and catalog from one recipe.

Python standard library only. Geometry is preserved from the shipped Bloom master.
Reference grids supply color direction, never cropped production pixels.
"""
from argparse import ArgumentParser
from dataclasses import dataclass, replace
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
    ("Sky", "Blue", "", "MonoBlue", "mono_blue", ("2948B8", "111B42"), ("BAC7F4", "8195E7"), ("8195E7", "2948B8")),
    ("Lavender", "ChromaticLavender", "chromatic_lavender", "Spectrum", "spectrum", ("7B5CFF", "3A2BA7"), ("E3D9FF", "AB9AEE"), ("C9B7F8", "6741C9")),
    ("Sakura", "ChromaticSakura", "chromatic_sakura", "Nebula", "nebula", ("FF8FB3", "D94F8C"), ("FFE6F0", "FFB8D3"), ("FFC9DF", "D84989")),
    ("Ocean", "ChromaticOcean", "chromatic_ocean", "Aurora", "aurora", ("2EC4B6", "0F6B7F"), ("B9FBF5", "6FDDD9"), ("95F0E9", "069C9C")),
    ("Aomori", "ChromaticAomori", "chromatic_aomori", "MonoAomori", "mono_aomori", ("8EDC82", "2E7D32"), ("E7FFCA", "A5EF87"), ("BCF3AE", "299A3D")),
    ("Sunset", "ChromaticSunset", "chromatic_sunset", "Coral", "coral", ("FFB86B", "FF6A7A"), ("FFF2D8", "FFD0A6"), ("FFDBB7", "F25B77")),
    ("Ink", "ChromaticInk", "chromatic_ink", "Ink", "ink", ("2B2B2B", "000000"), ("F2F3F4", "AEB3BC"), ("CAD0D8", "404750")),
    ("Sky", "ChromaticSky", "chromatic_sky", "Eclipse", "eclipse", ("B6D7FF", "E8EDFC"), ("FFFFFF", "6C9DDF"), ("B2D4FB", "4B94E2")),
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
    # Keep the original default component ID; replace its paint, not its identity.
    # Default is the blue field in both appearances (Bobby, 25 Dec 2026);
    # the white paint stays selectable as MonoBlue below.
    rows[0] = replace(rows[0], category="Monochrome", background=FAMILIES[0][5], petals=uniform(FAMILIES[0][6]))
    # Picker icons never use a white/near-white field (Bobby, 25 Dec 2026):
    # former white-field editions take their family color field, multicolor
    # editions sit on midnight. Legacy hidden aliases keep their old paint.
    family_art = {mono: (bg, uniform(light)) for _l,_c,_k,mono,_mk,bg,light,_m in FAMILIES}
    for i, v in enumerate(rows):
        if v.alias in family_art and v.alias in LEGACY_CURATED and v.alias != "Eclipse":
            bg, petals = family_art[v.alias]
            rows[i] = replace(v, background=bg, petals=petals)
        elif v.alias == "Eclipse":
            rows[i] = replace(v, background=("6C9DDF", "345985"), petals=uniform(("D9EDFF", "79B4F0")))
        elif v.alias in LEGACY_CURATED and LEGACY_CURATED[v.alias][1] == "MaterialYou":
            number = int(LEGACY_CURATED[v.alias][0])
            rows[i] = replace(v, background=MIDNIGHT, petals=MULTI[number-1])
    # Five member editions join Bobby/Blue: flower in one color family over
    # the theme-color field (Kala seeds, 26 Dec 2026). Kirana's gold field
    # takes dark petals in light appearance for contrast.
    for alias, key, bg, petals in MEMBER_ICONS:
        rows.append(Variant("Monochrome", alias, alias, key, bg, uniform(petals), key))
    # Kencana amber kalav2: bidang amber, bunga navy (bukan ivory putih).
    for i, v in enumerate(rows):
        if v.alias == "Gold":
            rows[i] = replace(v, background=("FFB25E", "F59A3D"),
                              petals=uniform(("131A3A", "2948B8")), background_key="gold")
    # Each visible color owns its backing resource so it can have a night
    # variant without changing the appearance of any legacy hidden alias.
    return tuple(replace(v, background_key=v.key) if v.alias in APPEARANCE_ALIASES else v for v in rows)

# Member editions (alias, key, background, petals). Bobby reuses Blue above.
# Warna shapes v6 kalav2: Sarah biru rumah, Kirana merah, Aluna navy,
# Naya biru lembut, Keira coral. Bunga cream/putih di atasnya.
MEMBER_ICONS = (
    ("Sarah", "sarah", ("2948B8", "1E3796"), ("FFFFFF", "C7D2F5")),
    ("Kirana", "kirana", ("E63A2E", "C6281E"), ("FFF6E8", "FFD9D2")),
    ("Aluna", "aluna", ("131A3A", "0B1026"), ("F2F4FF", "A9BCFF")),
    ("Naya", "naya", ("8195E7", "5B7FE8"), ("FFFFFF", "E8EDFC")),
    ("Keira", "keira", ("FF7A66", "F05244"), ("FFF6E8", "FFE3DC")),
)
# Picker order is exactly six (Bobby + five members, 26 Dec 2026). The old
# thirteen stay registered with their shipped paint for users who already
# selected them; never force-disable an enabled legacy alias, and a legacy
# installed icon stays until its owner picks a member icon.
# Enam warna kalav2: lima shapes (Sarah = Blue/Biru Rumah) + amber.
# Alias Sarah lama tetap terdaftar, tidak ditawarkan lagi.
CURATED = {
    "Blue": ("Nila", "Samudra"),
    "Kirana": ("Saga", "BenangMerah"),
    "Aluna": ("Bulan", "Matahari"),
    "Naya": ("Pusaran", "Glasier"),
    "Keira": ("Tetes", "RuangHijau"),
    "Gold": ("Kencana", "CahayaPersik"),
}
LEGACY_CURATED = {
    "Blue": ("Nila", "Samudra"),
    "Spectrum": ("Anggrek", "Anggrek"),
    "Nebula": ("Sakura", "MerahMuda"),
    "Aurora": ("Toska", "Toska"),
    "MonoAomori": ("Rimba", "Rimba"),
    "Coral": ("Senja", "Senja"),
    "Ink": ("Ink", "Monokrom"),
    "Eclipse": ("Sky", "Langit"),
    "Color01": ("01", "MaterialYou"),
    "Color02": ("02", "MaterialYou"),
    "Color05": ("05", "MaterialYou"),
    "Color07": ("07", "MaterialYou"),
    "WhiteColor09": ("09", "MaterialYou"),
}
# Aliases that already shipped with fixed Light/Dark components stay
# registered (incl. the retired white MonoBlue) so an enabled launcher
# entry never vanishes; only CURATED is offered in the picker.
APPEARANCE_ALIASES = tuple(LEGACY_CURATED) + ("MonoBlue", "Gold") + tuple(a for a, *_ in MEMBER_ICONS)
VARIANTS = catalog()
DEFAULT = VARIANTS[0]
CATEGORIES = ("Chromatic","Monochrome","Midnight","Colorful")

def night_art(v):
    """The same alias uses system night-qualified resource paints."""
    if v.alias not in APPEARANCE_ALIASES:
        return None
    if v.alias == "MonoBlue":
        # Retired white edition: keep its shipped night paint for the
        # registered legacy alias; it is no longer offered in the picker.
        return replace(v, background=FAMILIES[0][5], petals=uniform(FAMILIES[0][6]))
    if v.alias in {a for a, *_ in MEMBER_ICONS} or v.alias == "Gold":
        deeper = tuple(mix(c, "000000", .28) for c in v.background)
        return replace(v, background=deeper)
    if LEGACY_CURATED[v.alias][1] == "MaterialYou":
        number = int(LEGACY_CURATED[v.alias][0])
        return replace(v, background=("1B2A6B", "050914"), petals=MULTI[number-1])
    if v.alias == "Blue":
        # Default stays blue at night, a step deeper than the day field.
        return replace(v, background=MIDNIGHT, petals=uniform(FAMILIES[0][6]))
    if v.alias == "Eclipse":
        # Sky has its own midnight blue field, not a second Artistic Blue.
        return replace(v, background=("345985", "142742"), petals=uniform(("D9EDFF", "79B4F0")))
    for _label, chromatic_id, _, mono_id, _, bg, light, _ in FAMILIES:
        if v.alias in (chromatic_id, mono_id):
            deeper = tuple(mix(c, "000000", .28) for c in bg)
            return replace(v, background=deeper, petals=uniform(light))
    raise ValueError("Missing paired artwork: " + v.alias)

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
# Notification small icon: same PETAL geometry, refit to the 24dp status-bar
# grid. The launcher transform leaves the flower ~11dp wide at 24dp, too
# small to read; here the flower bbox (54.686 x 52.953 unscaled, center
# (0, -1.748)) is scaled to 20dp wide and centered, 2dp padding per side.
NOTIFICATION_HEADER = '''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by scripts/generate-launcher-icons.py. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp"
    android:viewportWidth="24" android:viewportHeight="24">
'''
def notification_path(i):
    a = radians(i * 72)
    scale = 20 / 54.686
    def point(x, y):
        return (12 + scale*(x*cos(a) - y*sin(a)),
                12 + scale*(x*sin(a) + y*cos(a) + 1.748))
    return " ".join(cmd + " ".join(",".join(map(f, point(x,y))) for x,y in points)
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

def alias_xml(v, mode=""):
    suffix = v.alias + mode
    resource = v.name + ("_fixed_" + mode.lower() if mode else "")
    return f'''        <activity-alias
            android:name=".RayaLauncher{suffix}"
            android:enabled="{str(v == DEFAULT and not mode).lower()}"
            android:exported="true"
            android:icon="@mipmap/{resource}"
            android:label="@string/app_name"
            android:targetActivity=".MainActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>'''

def kt_entry(v, idx):
    comma = ";" if idx==len(VARIANTS)-1 else ","
    label, accent = CURATED.get(v.alias, (v.label, None))
    mode = f"AccentMode.{accent}" if accent else "null"
    rank = list(CURATED).index(v.alias) if accent else 999
    fixed = ""
    if v.alias in APPEARANCE_ALIASES:
        fixed = ", " + ", ".join(f"R.drawable.{v.name}_fixed_{mode}_{layer}" for mode in ("light", "dark") for layer in ("foreground", "background"))
    return f'    {v.alias}("{v.alias}", R.drawable.{v.name}_foreground, R.drawable.{v.bg}, LauncherIconCategory.{v.category}, "{label}", {mode}, {rank}{fixed}){comma}'

def emit():
    files={}
    def put(path, data): files[path]=data
    for v in VARIANTS:
        put(RES/"drawable"/f"{v.bg}.xml", HEADER+fill("M0,0H108V108H0Z",(12,5,96,108),v.background)+"</vector>\n")
        fg=v.name+"_foreground"
        put(RES/"drawable"/f"{fg}.xml",HEADER+"".join(fill(path(i),gradient(i),pair) for i,pair in enumerate(v.petals))+"</vector>\n")
        put(RES/"mipmap-anydpi-v26"/f"{v.name}.xml",adaptive(fg,v.bg))
        night = night_art(v)
        if night is not None:
            # Android resolves these variants by system configuration; no
            # night-mode receiver, alias change, activity restart or polling.
            put(RES/"drawable-night"/f"{v.bg}.xml", HEADER+fill("M0,0H108V108H0Z",(12,5,96,108),night.background)+"</vector>\n")
            put(RES/"drawable-night"/f"{fg}.xml", HEADER+"".join(fill(path(i),gradient(i),pair) for i,pair in enumerate(night.petals))+"</vector>\n")
            # Explicit variants are unqualified resources and separate aliases.
            # They remain fixed regardless of launcher resource configuration.
            for mode, art in (("light", v), ("dark", night)):
                name = v.name + "_fixed_" + mode
                bg_fixed, fg_fixed = name + "_background", name + "_foreground"
                put(RES/"drawable"/f"{bg_fixed}.xml", HEADER+fill("M0,0H108V108H0Z",(12,5,96,108),art.background)+"</vector>\n")
                put(RES/"drawable"/f"{fg_fixed}.xml", HEADER+"".join(fill(path(i),gradient(i),pair) for i,pair in enumerate(art.petals))+"</vector>\n")
                put(RES/"mipmap-anydpi-v26"/f"{name}.xml",adaptive(fg_fixed,bg_fixed))
    put(RES/"mipmap-anydpi-v26/ic_launcher_round.xml",adaptive(DEFAULT.name+"_foreground",DEFAULT.bg))
    pattern = " ".join(map(path, range(5)))
    put(RES/"drawable/ic_launcher_monochrome.xml",HEADER+f'    <path android:fillColor="#FF000000" android:pathData="{pattern}" />\n</vector>\n')
    put(RES/"drawable/ic_splash.xml",HEADER+f'    <path android:fillColor="#BAC7F4" android:pathData="{pattern}" />\n</vector>\n')
    notification = " ".join(map(notification_path, range(5)))
    put(RES/"drawable/ic_raya_notification.xml",NOTIFICATION_HEADER+f'    <path android:fillColor="#FFFFFFFF" android:pathData="{notification}" />\n</vector>\n')
    put(MANIFEST,replace_block(MANIFEST.read_text(),"        <!-- BEGIN GENERATED LAUNCHERS -->","        <!-- END GENERATED LAUNCHERS -->","\n\n".join([alias_xml(v) for v in VARIANTS] + [alias_xml(v, mode) for v in VARIANTS if v.alias in APPEARANCE_ALIASES for mode in ("Light", "Dark")])))
    put(KOTLIN,replace_block(KOTLIN.read_text(),"    // BEGIN GENERATED ICONS","    // END GENERATED ICONS","\n".join(kt_entry(v,i) for i,v in enumerate(VARIANTS))))
    rows=[]
    for v in VARIANTS:
        night = night_art(v)
        rows.append(dict(category=v.category,label=CURATED.get(v.alias,(v.label,None))[0],id=v.alias,resource=v.name,backgroundResource=v.bg,background=v.background,petals=v.petals,default=v==DEFAULT,selectable=v.alias in CURATED,accent=CURATED.get(v.alias,(v.label,None))[1],night=dict(background=night.background,petals=night.petals) if night else None))
    put(DOCS/"raya-icon-catalog.json",json.dumps(dict(version=2027,default=DEFAULT.alias,picker=list(CURATED),appearance="system",appearanceModes=["Auto","Light","Dark"],fallback="fixed light/dark aliases; launcher caching and themed icons may override",variants=rows),indent=2)+"\n")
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
<defs>{defs}</defs>
<rect width="1280" height="640" fill="url(#b0)"/>
<g transform="translate(-27,20) scale(5.5)">{paths}</g>
<text x="560" y="270" fill="#FFFFFF" font-family="sans-serif" font-weight="700" font-size="70">Raya Gallery</text>
<text x="563" y="330" fill="#BAC7F4" font-family="sans-serif" font-size="31">Your photos stay with you.</text>
<text x="563" y="407" fill="#D6DEFA" font-family="sans-serif" font-size="26">Local gallery and photo editor</text>
<text x="563" y="446" fill="#D6DEFA" font-family="sans-serif" font-size="26">Android 11+ · Limaraya</text>
</svg>\n'''

def preview_svg():
    defs=[];tiles=[]
    by_id = {v.alias: v for v in VARIANTS}
    for i,alias in enumerate(CURATED):
        v=by_id[alias];label,accent=CURATED[alias];night=night_art(v)
        col=i%4;row=i//4;x=30+col*340;y=108+row*230
        for mode,art,dx in (("Light",v,0),("Dark",night,150)):
            j=i*2+(mode=="Dark")
            d,p=gradients(art,j);defs.append(d)
            defs.append(f'<clipPath id="tile{j}"><rect x="18" y="18" width="72" height="72" rx="15"/></clipPath>')
            tiles.append(f'<g transform="translate({x+dx-35},{y-35}) scale(1.94444444)" clip-path="url(#tile{j})"><rect x="18" y="18" width="72" height="72" fill="url(#b{j})"/>{p}</g>')
            tiles.append(f'<text x="{x+dx+70}" y="{y+158}" text-anchor="middle" fill="#626B7D" font-family="sans-serif" font-size="13">{mode}</text>')
        caption = ("Color " if accent=="MaterialYou" else "")+label
        tiles.append(f'<text x="{x+145}" y="{y+185}" text-anchor="middle" fill="#111318" font-family="sans-serif" font-weight="600" font-size="17">{escape(caption)}{" • default" if v==DEFAULT else ""}</text>')
    height = 100 + ((len(CURATED)+3)//4)*230
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="1380" height="{height}" viewBox="0 0 1380 {height}"><defs>'+"".join(defs)+f'</defs><rect width="1380" height="{height}" fill="#F4F6FA"/><text x="30" y="43" fill="#111318" font-family="sans-serif" font-size="27" font-weight="600">Raya Bunga</text><text x="30" y="72" fill="#626B7D" font-family="sans-serif" font-size="16">{len(CURATED)} colors · one choice per pair · follows device appearance</text>'+"".join(tiles)+'</svg>\n'

if __name__ == "__main__":
    p=ArgumentParser();p.add_argument("--check",action="store_true");p.add_argument("--preview",type=Path)
    args=p.parse_args(); files=emit()
    if args.check:
        different=[str(path.relative_to(ROOT)) for path,data in files.items() if not path.exists() or path.read_text()!=data]
        if different: raise SystemExit("Regenerate drifted icons: "+", ".join(different))
        print(f"PASS: {len(CURATED)} selectable icons, {len(VARIANTS)+2*len(APPEARANCE_ALIASES)} compatible aliases; {len(files)} generated resources/docs match.")
    else:
        for path,data in files.items():
            path.parent.mkdir(parents=True,exist_ok=True);path.write_text(data)
    if args.preview:args.preview.write_text(preview_svg())
