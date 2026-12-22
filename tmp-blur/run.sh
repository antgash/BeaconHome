#!/bin/bash
# runs on the emulator: same steps for the build without and with the blur
mkdir -p out; adb root; sleep 4; adb wait-for-device
adb shell wm size 1920x1080; adb shell wm density 320; adb shell settings put system screen_off_timeout 1800000
adb shell settings put global hidden_api_policy 1
P=com.beacon.home; D=/data/data/$P/shared_prefs
prefs() { # surface app_style
cat > home.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><int name="whats_new_seen" value="999" /><boolean name="setup_done" value="true" /><int name="surface" value="$1" /><int name="app_style" value="$2" /><int name="cw_style" value="$3" />
<string name="last_wall_key">x</string><string name="last_wall_art">asset:live-backdrop-v9.jpg</string><int name="ambient_min" value="0" /></map>
X
adb shell am force-stop $P; adb shell mkdir -p $D; adb push home.xml $D/home.xml >/dev/null
o=$(adb shell stat -c %u /data/data/$P | tr -d '\r'); adb shell chown -R $o:$o $D; adb shell chmod 771 $D; adb shell restorecon -R /data/data/$P
adb shell am start -W -n $P/.HomeActivity >/dev/null; sleep 9; }
shot() { adb exec-out screencap -p > /tmp/s.png; convert /tmp/s.png -quality 88 out/$1.jpg; }
cpu() { adb shell "cat /proc/\$(pidof $P)/stat" | awk '{print $14+$15}'; }
home() { adb shell input keyevent 19; sleep 1; adb shell input keyevent 19; sleep 1; adb shell input keyevent 20; sleep 1; adb shell input keyevent 21 21 21; sleep 4; }
for b in before after before2 after2; do
  adb install -r -g ${b%2}.apk; prefs 0 1 1; home; shot $b-start
  adb shell input keyevent 22; sleep 3.5; shot $b-moved; home
  adb shell "input keyevent 22; sleep 0.75; screencap -p /data/local/tmp/f.png"; adb pull /data/local/tmp/f.png /tmp/f.png; convert /tmp/f.png -quality 88 out/$b-fading.jpg; sleep 3
  home
  for r in 1 2 3; do
    adb shell dumpsys gfxinfo $P reset >/dev/null; c0=$(cpu)
    for i in 1 2 3; do adb shell input keyevent 22; sleep 0.4; done; sleep 2.5
    for i in 1 2 3; do adb shell input keyevent 21; sleep 0.4; done; sleep 2.5
    c1=$(cpu); echo "== $b keys round $r cpu ticks $((c1-c0))"; adb shell dumpsys gfxinfo $P | grep -E "Total frames|percentile"
  done; shot $b-end
done > out/perf.txt 2>&1
adb logcat -d -b crash > out/crash.txt
true
