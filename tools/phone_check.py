#!/usr/bin/env python3
"""가상 폰에서 앱을 실제로 열어 본다 (.github/workflows/android.yml의 phone 작업).
사용: python3 tools/phone_check.py <새 앱> <지금 배포된 앱> <읽는 규칙 jar> <화면 저장 폴더>
지금 배포된 앱 위에 업데이트해서 한 번, 새로 깔아서 한 번 연다. 꺼지거나 규칙이 다르게 나오면 실패."""
import os
import re
import subprocess
import sys
import time

P = "io.github.kimyh1981.newsclipping"
new, live, rules, shots = sys.argv[1:5]
os.makedirs(shots, exist_ok=True)
bad = []


def adb(*a, binary=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=120)
    return r.stdout if binary else (r.stdout + r.stderr).decode("utf-8", "replace")


def shot(name):
    with open(os.path.join(shots, name + ".png"), "wb") as f:
        f.write(adb("exec-out", "screencap", "-p", binary=True))


def nodes():
    """화면에 보이는 글자 → 가운데 좌표"""
    adb("shell", "uiautomator", "dump", "/sdcard/w.xml")
    out = {}
    for m in re.finditer(r"<node [^>]*>", adb("exec-out", "cat", "/sdcard/w.xml")):
        t = re.search(r' text="([^"]*)"', m[0])[1] or re.search(r'content-desc="([^"]*)"', m[0])[1]
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m[0])
        if t and b:
            x0, y0, x1, y1 = map(int, b.groups())
            out.setdefault(t, ((x0 + x1) // 2, (y0 + y1) // 2))
    return out


def alive(step):
    crash = adb("logcat", "-b", "crash", "-d")
    pid = adb("shell", "pidof", P).strip()
    ok = bool(pid) and P not in crash
    print(("OK   " if ok else "FAIL ") + step, flush=True)
    if not ok:
        bad.append(step)
        print("\n".join(l for l in crash.splitlines() if "Caused" in l or P in l)[:4000])
        adb("logcat", "-b", "crash", "-c")
    return ok


def start():
    adb("logcat", "-b", "crash", "-c")
    adb("shell", "am", "force-stop", P)
    adb("shell", "am", "start", "-W", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", f"{P}/.MainActivity")
    time.sleep(8)


def clear():
    """처음 여는 폰에 뜨는 알림창(사내 코드, 지난번 꺼짐)을 닫는다"""
    for _ in range(4):
        if "뉴스설정" in nodes():
            return
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(2)


def tap(text, step):
    at = nodes().get(text)
    if not at:
        bad.append(f"{step}: '{text}' 없음")
        print(f"FAIL {step}: '{text}'이(가) 화면에 없음", flush=True)
        return
    adb("shell", "input", "tap", *map(str, at))
    time.sleep(4)
    shot(step)
    alive(step)


def install(apk, *opt):
    out = adb("install", *opt, "-g", apk)
    print("install", os.path.basename(apk), out.strip().splitlines()[-1], flush=True)
    if "Success" not in out:
        bad.append("설치 " + apk)


adb("uninstall", P)
install(live)
start()
print("지금 배포된 앱:", "열림" if adb("shell", "pidof", P).strip() else "꺼짐", flush=True)
install(new, "-r")
start()
shot("1_업데이트")
if alive("업데이트한 뒤 열기"):
    clear()
    tap("뉴스설정", "2_뉴스설정")
    brief = "농업 뉴스는 하루 한 편 브리핑으로 (끄면 제목)"
    tap(brief, "3_브리핑_끄기")
    tap(brief, "4_브리핑_켜기")
    tap("설정", "5_설정")
    tap("제품공부", "6_제품공부")
    start()
    clear()
    tap("지금 듣기", "7_듣기")
    time.sleep(15)
    shot("8_듣는_중")
    alive("듣는 중")

# 업데이트하러 보안 설정에 갔을 때: '자동 차단' 값이 꺼지면 앱으로 저절로 돌아오는가 (갤럭시 값을 흉내 낸다)
KEY = "rampart_main_switch_enabled"


def top():
    m = re.search(r"(?:topResumedActivity|mResumedActivity|ResumedActivity)[^\n]*? ([\w.]+)/", adb("shell", "dumpsys", "activity", "activities"))
    return m[1] if m else ""


adb("root")
time.sleep(3)
adb("wait-for-device")
adb("shell", "appops", "set", P, "SYSTEM_ALERT_WINDOW", "allow")
adb("shell", "settings", "put", "secure", KEY, "1")
start()
clear()
print(adb("shell", "am", "startservice", "-n", f"{P}/.UpdateWait").strip())
adb("shell", "am", "start", "-a", "android.settings.SECURITY_SETTINGS")
time.sleep(20)  # 화면 뒤로 간 앱이 얼 만한 시간
away = top()
adb("shell", "settings", "put", "secure", KEY, "0")
time.sleep(5)
back = top()
shot("8b_저절로_돌아옴")
print(f"{'OK  ' if away != P and back == P else 'FAIL'} 자동 차단을 끄면 돌아오기: 켜짐일 때 {away} → 끈 뒤 {back}", flush=True)
if away == P or back != P:
    bad.append("자동 차단을 끄면 돌아오기")
alive("돌아온 뒤")
adb("shell", "settings", "delete", "secure", KEY)

adb("uninstall", P)
install(new)
start()
shot("9_새로_설치")
alive("새로 깔아 열기")

fx = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "tests", "fixtures")
for f in ("pron", "hangulize", "polite", "units"):
    adb("push", os.path.join(fx, f + ".json"), f"/data/local/tmp/{f}.json")
adb("push", rules, "/data/local/tmp/rules.jar")
apk = adb("shell", "pm", "path", P).strip().splitlines()[0].replace("package:", "")
out = adb("shell", f"CLASSPATH=/data/local/tmp/rules.jar:{apk} app_process / {P}.PhoneRules /data/local/tmp")
print(out[-6000:])
if not re.search(r"RULES \d+ bad 0", out):
    bad.append("읽는 규칙")
print("결과:", "모두 통과" if not bad else "실패: " + ", ".join(bad))
sys.exit(1 if bad else 0)
