**15.12.2026 — v226: state by colour only. SteadyShot (SonyIcons.kt steadyShot) drops its small ON / OFF text: the hand and its shake marks are green #33D17A when on, white when off; STAB's label is always "STAB" (sub SteadyShot); LIVE and ASSIST show no "OFF" when off. Asked by Marko on 15.12.2026. SonyIcons.kt now differs from the copy in Streamer Companion (the ON / OFF text and the colour rule are removed here).**

**13.12.2026, 13:25 — v225 installed on the Pixel 7 (Latest), v224 before it: the Sony α7 V notation; 0.7x is the real ultra wide.**
v224: SonyIcons.kt copied UNCHANGED from Streamer Companion (f1f4c43; only the package line differs; mapping in that repo's
docs/SONY_ICONS.md). The centre of the status band is SonyParamsView: the focus badge AF-C / MF and the distance,
[1/50  F1.9] [±0.0] [ISO AUTO 744], AWB or the K box and Kelvin, SteadyShot ON/OFF, the lens (magnifier and 0.7x/1x/2x); a tap
on a value opens its quick control, on SteadyShot it switches it; the line shrinks (to 62 %) rather than being cut. Keys: AF-C/TRK/MF
over FOCUS MODE, P/M over EXPOSURE, ON/OFF over SteadyShot (their names for help, mcam and the monitor stay AF, EXP, STAB).
Faders: ISO "AUTO n", WB "AWB", focus "AF-C". The battery and the outputs stay as they were.
v225: on the Pixel, CONTROL_ZOOM_RATIO 0.67 on the logical camera was accepted and nothing got wider (HAL log: Cam:RearNormal,
"remove follower for power saving"); the ultra wide is now opened as its own physical camera "3" (a new session, a short freeze),
1x and 2x stay zoom ratios of camera 0 (2x is the crop, no new session). Fixed-focus lenses show the MF badge.
Builds (green): https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/49107577875 (v224),
https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/49108407427 (v225). Seen on the Pixel (screenshots
field-tests/2026-12-13-v224-pixel/): the drawer 0.7x ultra wide f/2.2 12MP · 1x main f/1.85 · 2x crop f/1.85 · front 24mm f/2.2;
0.7x wider (F2.2, MF ∞), 2x tighter, SteadyShot OFF/ON, front; left on 1x main, Manual Camera closed afterwards (camera free for
the Companion). Open: the left AF key still says AF-C on a fixed-focus lens; the lens word at the end of the Sony line is
clipped on the Pixel at 3840x2160 when the outputs text is long.

**13.12.2026, 12:57 — v223 released (Latest), tested on the emulator; NOT installed on the Pixel (Streamer Companion was live).**
Marko, about Streamer Companion's camera side: "you can also update my camera app to also have something like this because
there I think I have more than three lenses." The lens drawer now holds only the stops the phone really has, read from Camera2
(CameraCatalogue.plan: logical cameras, CONTROL_ZOOM_RATIO_RANGE, each physical camera's focal length over the main's, sensor
width; a physical camera with the main's own focal length on a smaller sensor is a CROP, not a tele). Pixel 7, from its own
`dumpsys media.camera` (13.12.2026): logical 0 = physical 2 (main 6.81 mm on 9.79 mm, 25 mm eq.), 3 (ultra wide 2.35 mm,
16.8 mm eq., fixed focus), 4 (6.81 mm on 4.90 mm = the main sensor's 2x centre crop); zoom 0.670-8; front logical 1 = 5 and 6,
one sensor. Keys: **0.7x ultra wide · 1x main · 2x crop · front** (before: five, with a "Tele 50mm" that was the crop and two
selfies). A back stop is CONTROL_ZOOM_RATIO on the open camera: no new session, the take/NDI/LIVE run on. The stop is remembered
by name (settings lensStop), the 1x main by default. Left rail: **AF, EXP (A/M: ISO and shutter together; M's AUTO/HM/FM cycle
is gone), CTRL** on top; no focus LOCK key (Marko: "When I'm on MF, the focus is locked automatically ... You need to destroy").
The LOCK in Help ("lock") is the v190 SCREEN lock for tripod takes, kept. **STAB** on the right rail under L: EIS + OIS on/off,
remembered (default on), its sub says what the lens has (EIS+OIS / EIS / NONE / OFF). SKELETON mode still forces both off.
Build (green): https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/49105444558. Unit test LensStopsTest
(the Pixel 7's numbers make exactly those four keys). Emulator (one camera): drawer "SONY USB" + "1x main f/2.8 3MP", EXP A→M,
STAB EIS→OFF, screenshots field-tests/2026-12-13-v223/. Also in v223: the unreleased 7.12.2026 work in progress (camera
parameters in the status line, tap = a quick control; SHTR before ISO). **Next:** install on the Pixel when the Companion is not
streaming and look at 0.7x/2x for real; the Sony α7 V icons (SonyIcons.kt from Streamer Companion, copied unchanged) once that
file is committed there.

**16.11.2026, 09:45 — v222 installed on the Pixel and the Nothing (Latest), v221 before it: SKELETON mode for Skeleton (Mantra).**
Marko: "if I connect via USB my Pixel phone, this app needs to understand how to adjust the phone and the camera to get the best
possible picture ... start the camera itself". `am start -n com.mantraproductions.manualcamera/com.mantraproductions.ndi.MainActivity
--es mode skeleton [--es lens back_main|back_wide|front|L2] [--ei width 1920] [--ei fps 30] [--ei mbps 40] [--es codec hevc|h264]
[--ei gop 1] [--es lock ae,awb] [--es flicker 50] [--es stab off] [--es orient 0|90|180|270] [--ez dim true]`; `--es mode off` ends it.
Nothing is saved into the settings (SkeletonMode.kt). GPU stage, 8-bit SDR, the stream encoder at the asked size/rate/bit rate,
keyframe every gop s, realtime priority; 50 Hz anti-banding, video and optical stabilisation off, AE/AWB locked 3 s after the lens
opens; screen dimmed and kept on; runs on in the background. The stream follows the phone's PHYSICAL orientation (accelerometer,
60° hysteresis; v222, Marko: "I am upside down in manual camera nothing over USB"), not the display. Transport: Mantra Link MODE 2
(port 48100) as before; a backlog over 8 frames is dropped and a keyframe asked. Status JSON: http://<phone or forward>:48102/status
(asked, stream size/fps/Mbit/s/dropped/device_deg, lens, ISO/exposure/focus, LENS_INTRINSIC_CALIBRATION, LENS_DISTORTION,
stream_intrinsics, clock_us for the Mac's clock mapping, battery). v221 also asks to update at the start (Updater.askAtStart,
never in SKELETON mode). Builds (green): https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/43827830430 (v221),
https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/43831173263 (v222). Measured: Nothing over USB 2.0
30 fps 40 Mbit/s ~95-130 ms; Pixel over its 2.4 GHz Wi-Fi 30 fps at 12 Mbit/s ~123 ms (40 Mbit/s fell to 18-22 fps, 0.5-0.9 s).
Pixel 7 main: fx=fy=2797.7 px on 4080x3072, distortion k1 .126 k2 -.174 k3 .098 (ISP corrects it). The Mac side: SKELETON
app/PhoneSource.swift.

**15.11.2026, 09:25 — v220 released (Latest), NOT yet installed on the Pixel (waiting for Marko to watch):** Settings and the
Sony Remote screen are always portrait (manifest; PairActivity and UsbAttachActivity are translucent trampolines and stay as
they are, since a fixed orientation on a translucent activity crashes Android 8.0). Every user-facing "band site" says "the
Santoshi band site" (OUTPUTS switch "SANTOSHI BAND SITE", STREAMING texts, messages, help; top line "SANTOSHI n"). LIVE colours:
red while NDI or the site really sends, amber while connecting or waiting, grey when off; a waiting NDI says why ("LIVE · NDI
waiting (USB CABLE)"). Build (green): https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/43693680664.
At 09:14 Marko's LIVE hung on "NDI…" because NDI NETWORK was USB CABLE (put back by my 08:40 test, LESSONS); the Mac
(192.168.1.100) and the Pixel (192.168.1.101) are now both on the TP-Link "mantra" Wi-Fi and ping each other. Next: install
v220, set NDI NETWORK to WI-FI in front of Marko, prove the picture in NDI Video Monitor (ndimon), then the HX preview stream
and the 40-min trial soak.

**15.11.2026, 08:50 — v219 installed (Latest):** from the NDI review (MANTRA_MANIFEST modules/ndi-best-practice.md): NDI source
names lose "(" ")" (sanitizeSourceName; a saved name with them is cleaned when sent), and the ndi-video thread asks the encoder
for a keyframe as soon as NDIlib_send_is_keyframe_required says a receiver waits (at most every 300 ms; "keyAsks" in the NDI LIVE
trace line). Build (green): https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/43690959742. On the Pixel:
LIVE lists "Pixel 7 Camera" over Tailscale. **Open, need a network where the Mac receives the phone's picture** (the hotspot
"Something" refuses Mac→phone on the LAN, the Mac being on the cable en17): the HX preview stream (~640 px, *_lowest_bandwidth,
a second encoder and its own parameter sets in ndi_bridge.cpp, which today keeps one g_video_extra), the 40-minute Advanced SDK
trial soak (docs: Android stops after 5 min without a License ID) and a make-before-break sender refresh if it drops, and the
proof in NDI Video Monitor (`ndimon select "Pixel 7 Camera"`, `ndimon shot`).

**15.11.2026, 08:40 — v218 installed on the Pixel 7 (Latest): RECORD records, LIVE streams.** Marko: "record records, and to
start streaming we go live, and that's it." The record key records the file only. The LIVE key starts every stream switched on
under LIVE in Settings, OUTPUTS (NDI, BAND SITE; YouTube and USB still dark) and a two-second hold stops them all. NDI no longer
starts when the camera opens. OUTPUTS is two groups, "RECORD (record key)" (FILE + folder) and "LIVE (live key)" (NDI with
HX/FULL, wire, sound, name; BAND SITE, new switch armSite, on by default; YOUTUBE; USB). The STREAMING tab keys only choose
the way (SANTOSHI RELAY / VDO NINJA), they no longer go live. Top line: "● LIVE · NDI · SITE n"; the LIVE key shows NDI or the
viewer count. Also in v218: NDI "SOUND IN THE STREAM" off by default and switched off once for everybody (the Mac adds the sound
through Sound Link), and the picture gets the sound's 1.5 Mbit/s. Build (green):
https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/43689821007. Tested on the Pixel with NDI on and the
band site off: REC → no NDI source on the Mac; LIVE → "Pixel 7 Camera" listed; LIVE stop → gone. The hotspot "Something" refuses
every Mac→phone TCP connection on 10.121.232.x (even adb), so discovery went over Tailscale (100.70.23.53), and no picture frames
arrived there (LESSONS). The band site was not touched (Marko: nothing on the internet until he is back).

**15.11.2026, overnight (cloud session) — GO LIVE, phase 2.** State now, newest first:

- **Released tonight on main, all built by GitHub Actions:** v200 (cloud: the native VDO.Ninja publisher, LIVE key,
  Settings LIVE pairing, TEST lens), v201–v203 (Mac session, the same night: the Sony becomes the lens by itself,
  SONY MODE, GO LIVE landscape for the Sony, the Sony bulk stream ended with CLEAR_FEATURE), v204 (cloud: STREAMING as
  the first settings tab, LIVE goes on with the app minimised, pairing by a link opened on the same phone, launch
  extras for unattended tests), v205 (cloud: a viewer that blinks to DISCONNECTED gets 15 s, these documents).
- **Proven:** (1) the password scheme: the unit test reproduces the worked example of docs/VDO_NINJA_SIGNALLING.md byte
  for byte; (2) in a software Android 11 emulator in the cloud, with a made-up id: the app seeded on wss.vdo.ninja, a
  real VDO.Ninja viewer page (headless Chromium) asked, our encrypted offer was accepted, its answer decrypted, ICE
  reached CONNECTED; (3) the site path: /api/live with a made-up token answers HTTP 401 {"error":"login"} and the
  app reads it as "pair again"; (4) on Marko's Pixel 7 with the Sony (Mac session, 22:50): a viewer received the
  stream (it was 1080x1920, turned; fixed in v202); (5) WebRTC's own microphone runs beside the take's (two active
  recording sessions, both stereo, on the emulator).
- **Not proven:** the picture moving in a viewer from a cloud machine (the emulator's software GPU draws nothing at all,
  even its own keys are black in a screenshot), latency, three viewers at once, Opus stereo at the viewer, H.264 vs VP8
  as negotiated, the QR pairing read from the picture, GO LIVE against the real site (needs Marko's Google pairing;
  never pressed by a cloud session), streaming while minimised on a real phone.
- **Marko's VM was not reachable:** the mailbox runner (vm-android-jobs, pixel7-jobs) did not pick up a job in 40 min
  (job 20261114-mmc-probe196 still waiting); the tailnet allows this cloud node only Tailscale SSH to chromium-vm, and
  SSH was refused by the session's permission policy. The emulator in the cloud container stood in.
- **Carried forward from v193–v196 (needs Marko and the real Sony):** motion, fps vs the Sony's modes, stereo sound from
  the Sony, whether the Sony's standby clears while streaming.
- **Next:** on the phone: GO LIVE against the site after pairing; a viewer count with 3 viewers; the LIVE picture
  through a lens change (the stage is rebuilt, the LIVE surface is attached again: watch for a freeze, LESSONS 30).


**7.11.2026, 23:10 — v188 released (Latest):** picture and sound of a take on one clock, both starting at 0 (the Santoshi take had its picture 4911 s after its sound: boot clock against the monotonic clock). Built on GitHub after two fixes: three ceres sources were kept out of git by the *token* rule; the local folder worked on branch claude/mantra-manual-camera-rename-mxa5ln while main stood at v182 (main fast-forwarded, 52 commits). Not yet tested with a recording. Stereo: off by default (Settings audioStereo); Marko asked why his take is mono (answer given, not changed).

**15.11.2026, 06:22 — v217 installed (Latest), v216 before it:** Sound Link's buffer learns the longest arrival gap and covers it,
trims after a dropout and at an oversized first start (LESSONS "Sound Link holes ... v216–v217"). Builds:
https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/43678213275 (v216, green),
https://github.com/markoboskoauroville/mantra-manual-camera/actions/runs/43679511267 (v217, green).
