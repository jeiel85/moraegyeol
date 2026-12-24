"""Plays the game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder>
The stroke is read back from the app's own save, so a drag that only looks right does not pass.
"""
import re, subprocess, sys, time
from pathlib import Path

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3])
PKG = "com.jeiel85.moraegyeol.debug"; D = 2.625
OUT.mkdir(parents=True, exist_ok=True)

def adb(*a, raw=False):
    r = subprocess.run(["adb", *a], capture_output=True, check=True).stdout
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true")
def path(): m = re.search(r'name="log">([^<]*)<', save()); return [int(x) for x in m[1].split(",")] if m and m[1] else []
def number(): m = re.search(r'name="garden" value="(\d+)"', save()); return int(m[1]) if m else 1
def screen(tries=3):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the game: it is told to wait, and the screen is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m or not tries: return xml
    x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1)
    return screen(tries - 1)
def drag(a, b, ms=260): sh(f"input swipe {int(a[0])} {int(a[1])} {int(b[0])} {int(b[1])} {ms}"); time.sleep(.5)
def tap(p): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(.7)
def check(ok, what):
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok: shot("failed"); raise SystemExit(what)
BULB = "두 칸 쓸어 주기"; W = 1080; bar, gap = 60 * D, 20 * D; top, low = 128, 63
def measure(xml):
    """Where things are is taken from the game's own screen: the bars of the emulator are not always there, and then everything lies a little lower."""
    global top, low, H, bulb, again
    b = re.search(rf'content-desc="{BULB}"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml); t = re.search(r'text="\d+번째 [^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if b and t and abs((int(b[1]) + int(b[3])) / 2 - (W - 40 * D)) < 4:
        low = round(2400 - 30 * D - (int(b[2]) + int(b[4])) / 2); top = round((int(t[2]) + int(t[4])) / 2 - 30 * D)
    H = 2400 - top - low; bulb = (W - 16 * D - 24 * D, 2400 - low - 30 * D); again = (bulb[0] - 48 * D, bulb[1])
    print("bars", top, low, flush=True)
def start(garden=None):
    sh(f"am force-stop {PKG}")
    if garden:
        xml = f'<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><int name="garden" value="{garden}" /></map>'
        subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/play.xml'"], input=xml.encode(), check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.moraegyeol.ui.MainActivity"); began = time.time()
    while "번째 정원" not in screen():
        if time.time() - began > 40: check(False, "the game came up")
    time.sleep(1); measure(screen())

adb("install", "-r", DEBUG)
sh("settings put global hide_error_dialogs 1")  # dialogs about other apps of the emulator would cover the game
sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3)
start()

def centre(i, w=4, h=4):
    """Where cell [i] is: the same arithmetic as the screen's."""
    x0, y0, x1, y1 = gap, bar + gap, 1080 - gap, H - 210 * D
    c = min((x1 - x0) / w, (y1 - y0) / h, 110 * D)
    return (x0 + x1) / 2 - w * c / 2 + (i % w + .5) * c, top + (y0 + y1) / 2 - h * c / 2 + (i // w + .5) * c

shot("1-start")
tap(bulb); p = path(); check(len(p) == 3, "help raked two cells")
tap(centre(p[0])); check(path() == p[:1], "a tap on the stroke took it back to there")
tap(bulb); tap(bulb); tap(again); check(path() == p[:1], "the stroke was cleared")
dragged = 0
for turn in range(30):
    p = path(); head = p[-1]
    for d in (1, -1, 4, -4):
        n = head + d
        if n < 0 or n > 15 or (abs(d) == 1 and n // 4 != head // 4) or n in p: continue
        drag(centre(head), centre(n))
        if path() == p + [n]:
            dragged += 1
            if dragged == 1:
                drag(centre(n), centre(head)); check(path() == p, "dragging back took the last step back")
                drag(centre(head), centre(n)); check(path() == p + [n], "and the same step can be raked again")
            if dragged == 2: shot("2-raking"); start(); check(path() == p + [n], "the stroke is still there after a restart")
            break
    tap(bulb)
    if "다음 정원으로" in screen(): break
check("다음 정원으로" in screen(), "the first garden was raked to the end"); check(dragged >= 3, f"{dragged} steps were raked by dragging")
time.sleep(4); shot("3-done")
tap((540, 2400 - low - 24 * D - 28 * D)); time.sleep(1.5); check(number() == 2, "the next garden came")

for n in (2, 7, 12, 16, 23):
    start(n)
    for _ in range(4): tap(bulb)
    shot(f"garden-{n:02d}")
while "다음 정원으로" not in screen(): tap(bulb)  # never a tap more: the button to the next garden comes up under the bulb
time.sleep(4); shot("garden-23-done")
start(14); tap((1080 - 8 * D - 24 * D, top + 30 * D)); time.sleep(6); shot("4-album")
for size in ("2400x1080", "1080x420", "420x1080"):  # a phone on its side, and a sliver of a split screen both ways
    sh(f"wm size {size}"); time.sleep(3); start(21); shot(f"size-{size}")
    w, h = map(int, size.split("x"))
    for x, y in ((.3, .6), (.7, .8), (.5, .5)): drag((x * w, y * h), (.3 * w, .4 * h))
sh("wm size reset"); time.sleep(3); start(23)
print(sh(f"monkey -p {PKG} -s 7 --throttle 15 --pct-touch 45 --pct-motion 45 --pct-rotation 5 --pct-syskeys 0 --pct-appswitch 5 --ignore-security-exceptions 3000 2>&1 | tail -3"))
# Other apps on the emulator crash too, so keep every trace but judge only by this game's.
crashes = adb("logcat", "-b", "crash", "-d"); (OUT / "crashes.txt").write_text(crashes, "utf-8")
check(f"Process: {PKG}" not in crashes and f">>> {PKG} <<<" not in crashes, "the game never crashed"); print(adb("logcat", "-d", "-s", "Moraegyeol:W")[-300:])
adb("install", "-r", RELEASE); sh("am start -W -n com.jeiel85.moraegyeol/.ui.MainActivity"); time.sleep(4)
check("com.jeiel85.moraegyeol/" in sh("dumpsys activity activities | grep topResumed"), "the shrunk release build runs"); shot("5-release")
