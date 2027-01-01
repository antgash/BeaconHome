#!/bin/bash
# drives beacon on the emulator and takes pictures
O=emu/out; P=$1; mkdir -p $O; rm -f $O/*.png
adb root; sleep 3; adb wait-for-device
adb install -r -g emu/fake.apk; adb install -r -g emu/beacon.apk
adb shell cmd notification allow_listener com.beacon.home/com.beacon.home.MediaListener
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.7; done; }
s(){ adb exec-out screencap -p > $O/$1.png; }
UP=19;DN=20;LF=21;RT=22;OK=23;BK=4
prefs(){ # surface wallpaper glow
 adb shell am force-stop com.beacon.home
 cat > /tmp/home.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><boolean name="svc_art" value="false" /><boolean name="setup_done" value="true" /><int name="whats_new_seen" value="99" /><int name="surface" value="$1" /><int name="ambient_min" value="0" /><boolean name="focus_glow" value="$3" /><string name="last_wall_art">content://com.nuvio.tv.beacon.launcher/img/$2.jpg</string><string name="theme_mode">nuvio</string><int name="last_nuvio_accent" value="-1291084" /></map>
X
 adb push /tmp/home.xml /data/local/tmp/home.xml; adb shell chmod 644 /data/local/tmp/home.xml
 adb shell "run-as com.beacon.home sh -c 'mkdir -p shared_prefs; rm -f shared_prefs/home_profile*; cat /data/local/tmp/home.xml > shared_prefs/home.xml; ls -la shared_prefs'"
}
home(){ adb shell am start -n com.beacon.home/.HomeActivity; sleep ${1:-9}; }
play(){ adb shell "am start -f 0x10008000 -n com.nuvio.tv.beacon/f.A --es title '$1'"; sleep 2; }
adb logcat -c
f(){ echo "$1: $(adb shell dumpsys window | grep -m1 mCurrentFocus)" >> $O/focus-$P.txt; s $P-$1; }
if [ "$P" = dark ]; then prefs 2 dark true; else prefs 1 white false; fi
home 14; k $UP; f 1-pill
adb shell input keyevent $LF; sleep 0.1; s $P-2-opening; sleep 1; f 3-list
k $BK; f 4-back; k $OK; sleep 1; f 5-control-center; k $OK; f 5b-list-from-panel; k $BK $BK; sleep 1
k $LF $DN $OK; sleep 3; f 6-switched
if [ "$P" = dark ]; then
play "Last Christmas"; home 7; k $UP; sleep 1; k $RT; sleep 1; f 7-on-music; adb shell input keyevent --longpress $LF; sleep 1; f 8-held-left
k $LF; f 9-fresh-left; k $BK
fi
adb logcat -d | grep -A30 "FATAL EX" | head -200 > $O/crash-$P.txt
adb logcat -d | grep -i "beacon" | tail -150 > $O/log-$P.txt
cd $O; for f in *.png; do python3 - "$f" <<'P'
import sys
from PIL import Image
f=sys.argv[1]; Image.open(f).convert('RGB').save(f[:-3]+'jpg',quality=88)
P
done; rm -f *.png; exit 0
