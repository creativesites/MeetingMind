#!/bin/bash
# Checks the recorder in a running iPhone simulator, given its id:
#   1. a recording carries on while another app is on screen
#   2. a recording whose app is killed keeps its sound, and comes back when the app is opened again
# A simulator can't lock its screen or take a phone call, so those still need a real iPhone.
set -euo pipefail
phone=$1
app=com.craftflowtechnologies.meetingmind.trial
data=$(xcrun simctl get_app_container "$phone" $app data)
store="$data/Library/Application Support"
ask() { sqlite3 "$store/meetmind.db" "$1"; }
seconds() { afinfo "$1" | sed -n 's/^estimated duration: \([0-9]*\).*/\1/p'; }
open_app() { SIMCTL_CHILD_TRIAL_RECORD_SECONDS=${1:-0} xcrun simctl launch --terminate-running-process "$phone" $app; }

echo "1. Record for 25 seconds, with Settings opened on top after 8"
open_app 25
sleep 8
xcrun simctl io "$phone" screenshot build/screenshots/4-recording.png
xcrun simctl launch "$phone" com.apple.Preferences
sleep 25
ask "select id, status, durationMs from meetings where audioFilePath is not null"
file=$(ask "select audioFilePath from meetings where status='SAVED' and audioFilePath is not null order by createdAt desc limit 1")
length=$(seconds "$store/recordings/$file")
echo "The file holds $length seconds of sound"
[ "$length" -ge 22 ] || { echo "Too short: recording stopped in the background"; exit 1; }

echo "2. Start a long recording and kill the app after 20 seconds"
open_app 600
sleep 20
xcrun simctl terminate "$phone" $app
[ "$(ask "select count(*) from meetings where status='RECORDING'")" = 1 ]
open_app
sleep 6
xcrun simctl io "$phone" screenshot build/screenshots/5-recovered.png
ask "select title, status, durationMs from meetings where title like '%(recovered)'"
saved=$(ask "select durationMs from meetings where status='SAVED' and title like '%(recovered)'")
[ "$saved" -ge 12000 ] || { echo "Only $saved ms survived the kill"; exit 1; }
echo "$saved ms survived the kill"
