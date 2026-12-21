# Erzeugt res/raw/watchface.xml (Watch Face Format, Version 2) für das Horologium-Zifferblatt.
import math
W = 450; C = 225
# Große Farbauswahl wie bei den Pixel-Zifferblättern: je Farbton kräftig, hell und pastell
_HUES = [("orange","Orange","#FFFF8C32","#FFFFB070","#FFFFD3AE"), ("koralle","Koralle","#FFFF6B5B","#FFFF978A","#FFFFC6BE"),
         ("rot","Rot","#FFF2453D","#FFFF7A72","#FFFFB3AE"), ("himbeere","Himbeere","#FFE0356E","#FFF16A98","#FFF9AEC8"),
         ("rosa","Rosa","#FFFF6FA8","#FFFF9EC6","#FFFFCDE1"), ("magenta","Magenta","#FFD45AD8","#FFE38CE6","#FFF0C2F2"),
         ("lila","Lila","#FFB07CFF","#FFC9A3FF","#FFE2D0FF"), ("indigo","Indigo","#FF7A7CFF","#FFA0A2FF","#FFCACBFF"),
         ("blau","Blau","#FF5C9DFF","#FF8DBBFF","#FFC1DAFF"), ("himmel","Himmelblau","#FF3EC3F5","#FF7ED6F8","#FFBDE9FB"),
         ("tuerkis","Türkis","#FF2FD3C6","#FF6FE2D8","#FFB3F0EA"), ("mint","Mint","#FF3DDC97","#FF7BE7B8","#FFBDF3DA"),
         ("gruen","Grün","#FF5CD47A","#FF8EE2A1","#FFC6F0CF"), ("limette","Limette","#FFA6E34B","#FFC3EC82","#FFE1F6C0"),
         ("gelb","Gelb","#FFFFD23F","#FFFFE07A","#FFFFF0BC"), ("bernstein","Bernstein","#FFFFB020","#FFFFC860","#FFFFE3AE"),
         ("sand","Sand","#FFD9B98C","#FFE6CFAE","#FFF2E6D6"), ("braun","Braun","#FFB07A52","#FFC99C7A","#FFE3CDBC")]
ACC = []
for key, name, c1, c2, c3 in _HUES:
    ACC += [(key, name, c1), (key + "_hell", name + " hell", c2), (key + "_pastell", name + " pastell", c3)]
_GREYS = [("ladebild","Grau (wie Ladebildschirm)","#FFB6B5BD"), ("weiss","Weiß","#FFFFFFFF"), ("silber","Silber","#FFB4B6BE"),
          ("grau","Grau","#FF8A8C94"), ("creme","Creme","#FFF3EAD8")]
ACC = ACC + _GREYS[1:]
TIMEC = _GREYS + [c for c in ACC if c[0] not in ("weiss","silber","grau","creme")]
TXT = "#FFB6B5BD"   # Grau für alle Beschriftungen, passend zur Uhrzeit
BG = "#FF23262E"; MUT = "#FF8A90A0"; DIM = "#FF5A5A5A"; BLUE = "#FF4F8DFF"; AMB = "#FF9A9A9A"
PKG = "com.lutor.horologium"
FONT_L = "gs_time"; FONT_M = "gs_bold"
o = []
def a(s): o.append(s)
a('<?xml version="1.0" encoding="utf-8"?>')
a(f'<WatchFace width="{W}" height="{W}" clipShape="CIRCLE">')
a('  <Metadata key="CLOCK_TYPE" value="DIGITAL"/>')
a('  <Metadata key="PREVIEW_TIME" value="10:08:32"/>')
a('  <UserConfigurations>')
for cid, name, opts, dv in [("acc","Akzentfarbe",ACC,"orange"),("tc","Farbe der Uhrzeit",TIMEC,"ladebild")]:
    a(f'    <ColorConfiguration id="{cid}" displayName="{name}" defaultValue="{dv}">')
    for i, n, c in opts: a(f'      <ColorOption id="{i}" displayName="{n}" colors="{c}"/>')
    a('    </ColorConfiguration>')
a('  </UserConfigurations>')
a('  <Scene backgroundColor="#FF000000">')

# Komplikationstypen: Text-Arten bekommen Symbol + Wert, reine Bild-Arten nur das Bild mittig.
# So lassen sich auch Apps wie Tesla wählen, die nur ein Bild oder einen Fortschritt liefern.
TXT_TYPES = ("SHORT_TEXT", "RANGED_VALUE", "GOAL_PROGRESS", "LONG_TEXT")
IMG_TYPES = (("MONOCHROMATIC_IMAGE", "[COMPLICATION.MONOCHROMATIC_IMAGE]"), ("SMALL_IMAGE", "[COMPLICATION.SMALL_IMAGE]"))
def hide_ambient(ind): a(f'{ind}<Variant mode="AMBIENT" target="alpha" value="0"/>')

# Kein laufender Ring mehr – die Sekunde steht nur in der Nadel oben

# ---------- Vier Bögen am Rand (frei belegbar)
# Der Begrenzungsbogen schneidet alles ab, was außerhalb liegt. Das Band liegt INNERHALB des Ovals:
# Außenradius = width/2, Innenradius = width/2 - thickness → hier 152–224, also über Symbol und Text.
def arc_slot(sid, name, center_deg, top, default, span=None):
    span = span or (74 if top else 66)   # unten bis fast 3 bzw. 9 Uhr hochgezogen, unten Platz für die runde Kachel
    r_text = 190 if top else 208
    a(f'    <ComplicationSlot slotId="{sid}" displayName="{name}" supportedTypes="RANGED_VALUE GOAL_PROGRESS SHORT_TEXT LONG_TEXT MONOCHROMATIC_IMAGE SMALL_IMAGE" isCustomizable="TRUE" x="0" y="0" width="{W}" height="{W}">')
    hide_ambient('      ')
    a(f'      <DefaultProviderPolicy defaultSystemProvider="{default}" defaultSystemProviderType="SHORT_TEXT"/>')
    a(f'      <BoundingArc centerX="{C}" centerY="{C}" width="{2*224}" height="{2*224}" thickness="72" startAngle="{center_deg-span/2:.0f}" endAngle="{center_deg+span/2:.0f}" isRoundEdge="TRUE"/>')
    # Symbol + Wert sitzen am inneren Ende des Bogens (zur Mitte oben bzw. unten hin),
    # der Fortschrittsbalken läuft nach außen Richtung 3 bzw. 9 Uhr.
    #   rechte Bögen: Symbol + Wert links (Leseanfang), Balken dahinter
    #   linke Bögen:  Balken zuerst, Symbol + Wert rechts (Leseende)
    right_side = 0 < (center_deg % 360) < 180
    rb = 201 if top else 197
    sgn = 1 if top else -1
    half = span / 2
    d = "CLOCKWISE" if top else "COUNTER_CLOCKWISE"
    deg = lambda px: math.degrees(px / rb)
    isz = 26; charw = 21
    S = center_deg - sgn * (half - 3)          # Anfang in Leserichtung (links)
    E = center_deg + sgn * (half - 3)          # Ende in Leserichtung (rechts)
    L = f"({deg(charw):.3f} * textLength([COMPLICATION.TEXT]))"   # geschätzte Textbreite in Grad
    def arc_seg(lo, hi, color):
        # zeichnet einen Bogen zwischen zwei Winkeln (Zahl oder Ausdruck); lo < hi im Uhrzeigersinn
        lo_s = isinstance(lo, str); hi_s = isinstance(hi, str)
        st = f"{E-1 if top else E:.0f}"; en = f"{E if top else E+1:.0f}"
        tr = ''
        if lo_s: tr += f'<Transform target="startAngle" value="{lo}"/>'
        else: st = f"{lo:.2f}"
        if hi_s: tr += f'<Transform target="endAngle" value="{hi}"/>'
        else: en = f"{hi:.2f}"
        if lo_s and not hi_s: st = f"{hi-1:.2f}"
        if hi_s and not lo_s: en = f"{lo+1:.2f}"
        a(f'          <Arc centerX="{C}" centerY="{C}" width="{2*rb}" height="{2*rb}" startAngle="{st}" endAngle="{en}">{tr}<Stroke color="{color}" thickness="8" cap="ROUND"/></Arc>')
    def icon_at(ang_expr, ang_static):
        ia = math.radians(ang_static)
        a(f'        <PartImage x="{C + rb*math.sin(ia) - isz/2:.0f}" y="{C - rb*math.cos(ia) - isz/2:.0f}" width="{isz}" height="{isz}" tintColor="{TXT}">')
        if ang_expr:
            a(f'          <Transform target="x" value="{C} + {rb} * sin(rad({ang_expr})) - {isz/2:.0f}"/>')
            a(f'          <Transform target="y" value="{C} - {rb} * cos(rad({ang_expr})) - {isz/2:.0f}"/>')
        a('          <Image resource="[COMPLICATION.MONOCHROMATIC_IMAGE]"/>')
        a('        </PartImage>')
    def text_arc(lo, hi, align):
        a(f'        <PartText x="0" y="0" width="{W}" height="{W}">')
        a(f'          <TextCircular centerX="{C}" centerY="{C}" width="{2*rb}" height="{2*rb}" startAngle="{lo % 360:.0f}" endAngle="{hi % 360:.0f}" direction="{d}" align="{align}" ellipsis="TRUE">')
        a(f'            <Font family="{FONT_M}" size="34" color="{TXT}"><Template>%s<Parameter expression="[COMPLICATION.TEXT]"/></Template></Font>')
        a('          </TextCircular>')
        a('        </PartText>')
    inner = 1 if right_side else -1          # +1: Mitte liegt am Leseanfang (rechte Bögen), -1: am Leseende (linke Bögen)
    for t in TXT_TYPES:
        a(f'      <Complication type="{t}">')
        frac = {"RANGED_VALUE": "([COMPLICATION.RANGED_VALUE_VALUE] - [COMPLICATION.RANGED_VALUE_MIN]) / ([COMPLICATION.RANGED_VALUE_MAX] - [COMPLICATION.RANGED_VALUE_MIN])",
                "GOAL_PROGRESS": "[COMPLICATION.GOAL_PROGRESS_VALUE] / [COMPLICATION.GOAL_PROGRESS_TARGET_VALUE]"}.get(t)
        if not frac:
            # ohne Balken: Symbol + Wert zusammen mittig im Bogen, Symbol auf der Seite zur Mitte des Zifferblatts hin
            shift = deg(isz + 6) / 2
            tc = center_deg + sgn * inner * shift              # Textmitte etwas von der Symbolseite weg
            off = deg(6) + deg(isz / 2)
            ang = f"({tc:.2f}) - ({sgn * inner}) * ({L} / 2 + {off:.2f})"
            icon_at(ang, tc - sgn * inner * (deg(charw) + off))
            text_arc(tc - sgn * (half - 9), tc + sgn * (half - 9), "CENTER")
        elif right_side:
            # rechte Bögen: von innen (links) Symbol → Wert → Balken, Balken füllt sich vom Wert weg
            icon_at(None, S + sgn * deg(isz / 2))
            T0 = S + sgn * deg(isz + 6)
            text_arc(T0, E, "START")
            F = f"clamp({frac}, 0.02, 1)"
            B = f"({T0:.2f} + ({sgn}) * ({L} + {deg(12):.2f}))"
            P = f"({B} + ({E:.2f} - {B}) * {F})"
            a(f'        <PartDraw x="0" y="0" width="{W}" height="{W}">')
            if top: arc_seg(B, E, "#FF3A3E48"); arc_seg(B, P, "[CONFIGURATION.acc.0]")
            else:   arc_seg(E, B, "#FF3A3E48"); arc_seg(P, B, "[CONFIGURATION.acc.0]")
            a('        </PartDraw>')
        else:
            # linke Bögen gespiegelt: von innen (rechts) Symbol → Wert → Balken nach links, Füllung startet am Wert
            icon_at(None, E - sgn * deg(isz / 2))
            T1 = E - sgn * deg(isz + 6)
            text_arc(S, T1, "END")
            F = f"clamp({frac}, 0.02, 1)"
            B = f"({T1:.2f} - ({sgn}) * ({L} + {deg(12):.2f}))"
            P = f"({B} - ({B} - {S:.2f}) * {F})"
            a(f'        <PartDraw x="0" y="0" width="{W}" height="{W}">')
            if top: arc_seg(S, B, "#FF3A3E48"); arc_seg(P, B, "[CONFIGURATION.acc.0]")
            else:   arc_seg(B, S, "#FF3A3E48"); arc_seg(B, P, "[CONFIGURATION.acc.0]")
            a('        </PartDraw>')
        a('      </Complication>')
    for t, res in IMG_TYPES:
        a(f'      <Complication type="{t}">')
        ia = math.radians(center_deg); isz = 32
        a(f'        <PartImage x="{C + rb*math.sin(ia) - isz/2:.0f}" y="{C - rb*math.cos(ia) - isz/2:.0f}" width="{isz}" height="{isz}"><Image resource="{res}"/></PartImage>')
        a('      </Complication>')
    a('    </ComplicationSlot>')
arc_slot(0, "Bogen oben links", -46, True, "HEART_RATE", 80)   # oben nur kleine Lücke für das Akku-Symbol der Uhr
arc_slot(1, "Bogen oben rechts", 41, True, "SUNRISE_SUNSET", 70)   # kürzer: rechts bei 3 Uhr stehen die Sekunden
arc_slot(2, "Bogen unten links", 229, False, "UNREAD_NOTIFICATION_COUNT", 78)   # unten bis fast 6 Uhr, unter der runden Kachel
arc_slot(3, "Bogen unten rechts", 137, False, "STEP_COUNT", 66)

# ---------- Feld über der Uhrzeit (Standard: Tag + Datum, gestapelt)
a(f'    <ComplicationSlot slotId="4" displayName="Über der Uhrzeit" supportedTypes="SHORT_TEXT RANGED_VALUE GOAL_PROGRESS LONG_TEXT MONOCHROMATIC_IMAGE SMALL_IMAGE" isCustomizable="TRUE" x="95" y="100" width="260" height="56">')
hide_ambient('      ')
a('      <DefaultProviderPolicy defaultSystemProvider="DAY_AND_DATE" defaultSystemProviderType="SHORT_TEXT"/>')
a('      <BoundingRoundBox x="0" y="0" width="260" height="56" cornerRadius="22"/>')
for t in TXT_TYPES:
    a(f'      <Complication type="{t}">')
    a(f'        <PartText x="0" y="0" width="260" height="56"><Text align="CENTER" ellipsis="TRUE"><Font family="{FONT_M}" size="40" color="{TXT}"><Template>%s %s<Parameter expression="[COMPLICATION.TITLE]"/><Parameter expression="[COMPLICATION.TEXT]"/></Template></Font></Text></PartText>')
    a('      </Complication>')
for t, res in IMG_TYPES:
    a(f'      <Complication type="{t}">')
    a(f'        <PartImage x="110" y="8" width="40" height="40"><Image resource="{res}"/></PartImage>')
    a('      </Complication>')
a('    </ComplicationSlot>')

# ---------- Runde Kachel unter der Uhrzeit (wie beim Pixel-Zifferblatt „Gewölbe“):
# Ring füllt sich nach dem Wert (Akku, Schritte …), Zahl in der Mitte, Symbol unten in der Ringlücke.
KX, KY, KD = 170, 285, 110          # Lage und Durchmesser der Kachel
KC = KD / 2; KR = 47                 # Mitte und Ringradius
RING0, RINGW = 215, 290              # Ring beginnt links unten, 290° bis rechts unten
def tile_bg():
    a(f'        <PartDraw x="0" y="0" width="{KD}" height="{KD}">')
    a(f'          <Arc centerX="{KC}" centerY="{KC}" width="{2*KR}" height="{2*KR}" startAngle="{RING0}" endAngle="{RING0+RINGW}"><Stroke color="#FF3A3E48" thickness="7" cap="ROUND"/></Arc>')
    a('        </PartDraw>')
def tile_ring(frac):
    a(f'        <PartDraw x="0" y="0" width="{KD}" height="{KD}">')
    a(f'          <Arc centerX="{KC}" centerY="{KC}" width="{2*KR}" height="{2*KR}" startAngle="{RING0}" endAngle="{RING0+1}">')
    a(f'            <Transform target="endAngle" value="{RING0} + {RINGW} * clamp({frac}, 0.005, 1)"/>')
    a('            <Stroke color="[CONFIGURATION.acc.0]" thickness="7" cap="ROUND"/>')
    a('          </Arc>')
    a('        </PartDraw>')
def tile_value(size=34):
    a(f'        <PartText x="8" y="{KC-26:.0f}" width="{KD-16}" height="48"><Text align="CENTER" ellipsis="TRUE"><Font family="{FONT_M}" size="{size}" color="{TXT}"><Template>%s<Parameter expression="[COMPLICATION.TEXT]"/></Template></Font></Text></PartText>')
def tile_icon():
    a(f'        <PartImage x="{KC-12:.0f}" y="{KD-30}" width="24" height="24" tintColor="{TXT}"><Image resource="[COMPLICATION.MONOCHROMATIC_IMAGE]"/></PartImage>')
a(f'    <ComplicationSlot slotId="5" displayName="Kachel unter der Uhrzeit" supportedTypes="RANGED_VALUE GOAL_PROGRESS SHORT_TEXT LONG_TEXT MONOCHROMATIC_IMAGE SMALL_IMAGE" isCustomizable="TRUE" x="{KX}" y="{KY}" width="{KD}" height="{KD}">')
hide_ambient('      ')
a('      <DefaultProviderPolicy defaultSystemProvider="WATCH_BATTERY" defaultSystemProviderType="RANGED_VALUE"/>')
a(f'      <BoundingOval x="0" y="0" width="{KD}" height="{KD}"/>')
a('      <Complication type="RANGED_VALUE">')
tile_bg(); tile_ring("([COMPLICATION.RANGED_VALUE_VALUE] - [COMPLICATION.RANGED_VALUE_MIN]) / ([COMPLICATION.RANGED_VALUE_MAX] - [COMPLICATION.RANGED_VALUE_MIN])"); tile_value(); tile_icon()
a('      </Complication>')
a('      <Complication type="GOAL_PROGRESS">')
tile_bg(); tile_ring("[COMPLICATION.GOAL_PROGRESS_VALUE] / [COMPLICATION.GOAL_PROGRESS_TARGET_VALUE]"); tile_value(); tile_icon()
a('      </Complication>')
for t, sz in (("SHORT_TEXT", 34), ("LONG_TEXT", 22)):
    a(f'      <Complication type="{t}">')
    tile_bg(); tile_value(sz); tile_icon()
    a('      </Complication>')
for t, res in IMG_TYPES:
    a(f'      <Complication type="{t}">')
    tile_bg()
    a(f'        <PartImage x="{KC-20:.0f}" y="{KC-20:.0f}" width="40" height="40"><Image resource="{res}"/></PartImage>')
    a('      </Complication>')
a('    </ComplicationSlot>')

# ---------- Uhrzeit: Stunden und Minuten (Farbe wählbar), Doppelpunkt in der Akzentfarbe
TY, TH, FS = 108, 220, 124   # Schrift wie der Pixel-Ladebildschirm: Google Sans Flex normal breit, halbfett   # etwas kleiner und höher: unten sitzt die runde Kachel
TAPY, TAPH = 166, 100   # Tippflächen nur über den Ziffern, damit Datum und Wecker antippbar bleiben
def time_block(color, colon, name, ambient):
    alpha = 0 if ambient else 255
    a(f'    <Group name="{name}" x="0" y="{TY}" width="{W}" height="{TH}" alpha="{alpha}">')
    a(f'      <Variant mode="AMBIENT" target="alpha" value="{255 if ambient else 0}"/>')
    a(f'      <DigitalClock x="8" y="0" width="185" height="{TH}">')
    a(f'        <TimeText x="0" y="0" width="185" height="{TH}" format="hh" hourFormat="SYNC_TO_DEVICE" align="END"><Font family="{FONT_L}" size="{FS}" color="{color}"/></TimeText>')
    a('      </DigitalClock>')
    beat = ''   # Doppelpunkt ruhig (Strom sparen); den Takt zeigen jetzt die Sekunden
    a(f'      <PartText x="193" y="0" width="40" height="{TH-14}">{beat}<Text align="CENTER"><Font family="{FONT_L}" size="{FS}" color="{colon}">:</Font></Text></PartText>')
    a(f'      <DigitalClock x="233" y="0" width="185" height="{TH}">')
    a(f'        <TimeText x="0" y="0" width="185" height="{TH}" format="mm" align="START"><Font family="{FONT_L}" size="{FS}" color="{color}"/></TimeText>')
    a('      </DigitalClock>')
    a('    </Group>')
time_block("[CONFIGURATION.tc.0]", "[CONFIGURATION.acc.0]", "zeit", False)
time_block(AMB, "[CONFIGURATION.acc.0]", "zeit_standby", True)

# ---------- Antippen: Stunden = Uhrzeit ansagen, Minuten = der Gag
a(f'    <Group name="tipp_stunden" x="18" y="{TAPY}" width="170" height="{TAPH}">')
hide_ambient('      ')
a(f'      <Launch target="{PKG}/{PKG}.wear.SpeakTimeActivity"/>')
a(f'      <PartDraw x="0" y="0" width="170" height="{TAPH}"><Rectangle x="0" y="0" width="170" height="{TAPH}"><Fill color="#00000000"/></Rectangle></PartDraw>')
a('    </Group>')
a(f'    <Group name="tipp_minuten" x="238" y="{TAPY}" width="140" height="{TAPH}">')
hide_ambient('      ')
a(f'      <Launch target="{PKG}/{PKG}.wear.SpeakGagActivity"/>')
a(f'      <PartDraw x="0" y="0" width="170" height="{TAPH}"><Rectangle x="0" y="0" width="170" height="{TAPH}"><Fill color="#00000000"/></Rectangle></PartDraw>')
a('    </Group>')

# ---------- Sekunden groß und ohne Rahmen rechts auf 3 Uhr – oben bleibt frei für die Systemanzeige der Uhr (Laden / Akku schwach).
SY, SH = 186, 64   # rechts auf 3 Uhr, auf Höhe der Uhrzeit
a(f'    <Group name="sekunden" x="0" y="0" width="{W}" height="{W}">')
hide_ambient('      ')
# Takt: Sekunden jede Sekunde abwechselnd hell/gedimmt – nur 1x pro Sekunde neu zeichnen (sparsam)
a(f'      <Group name="sek_takt" x="0" y="0" width="{W}" height="{W}">')
a('        <Transform target="alpha" value="255 - ([SECOND] % 2) * 110"/>')
a(f'      <DigitalClock x="386" y="{SY}" width="60" height="{SH}">')
a(f'        <TimeText x="0" y="0" width="60" height="{SH}" format="ss" align="CENTER"><Font family="{FONT_L}" size="46" color="[CONFIGURATION.tc.0]"/></TimeText>')
a('      </DigitalClock>')
a('      </Group>')
a('    </Group>')

a('  </Scene>')
a('</WatchFace>')
import re
txt = '\n'.join(o) + '\n'
# Positionen und Größen müssen ganze Zahlen sein
txt = re.sub(r'\b(x|y|width|height)="(-?[0-9]+\.[0-9]+)"', lambda m: f'{m.group(1)}="{round(float(m.group(2)))}"', txt)
open('src/main/res/raw/watchface.xml', 'w').write(txt)
print(len(o), "Zeilen")
