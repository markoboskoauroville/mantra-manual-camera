# LESSONS: what this camera taught, so nobody learns it twice

Newest first. Each lesson is one fault that shipped or nearly did, what it looked like from outside,
and the rule that prevents it.


## 13.12.2026: a "lens" in Camera2 is not a lens (v223)

The Pixel 7 lists two cameras and hides five behind them. CameraCatalogue v130 opened every physical camera as a lens and named
it by its 35 mm equivalent, so the main sensor's centre crop (physical 4: the same 6.81 mm glass on half the sensor width) came
out as "Back Tele 50mm", and the front's two crops of one sensor as two selfie lenses: five keys on a phone with three lenses.
Rule: a physical camera with the main's own focal length is a crop of the main and is called "crop"; a front camera is one key;
on Android 11+ the back stops are zoom ratios of the logical camera (the HAL picks the sensor, and the ultra wide's ratio is
exactly CONTROL_ZOOM_RATIO_RANGE's lower end, 0.670). Read the real phone with `adb shell dumpsys media.camera` (it does not
open the camera, so it is safe while another app streams). v225 correction, measured on the Pixel: a zoom ratio under 1 on the
logical camera is accepted and silently stays on the main sensor in this app's session (4K, HLG asked, the GPU stage's surfaces),
so a lens with its own glass is opened as its physical camera; only a crop of the main is a zoom ratio. A screenshot of the
framing is the proof, never the trace's "applied". Also: Skeleton's intrinsics at 0.7x/2x are still the logical
camera's (the HAL switches sensors underneath); for calibration use 1x.

## 15.11.2026 (v200–v205, GO LIVE, overnight cloud session)

- **Two sessions on main in one night take the same number.** The cloud pushed v197 while the Mac had released v197 to
  v199 an hour earlier; the rebase conflict was in gradle.properties only. Rule: `git pull --rebase` right before the
  version bump, and if the push is refused, take the next free number (never a published one) and say so in the commit.
  And never `git commit --amend` in the middle of a rebase: it rewrote the other session's commit (caught, reset).
- **A software emulator cannot run this camera.** Without KVM the main thread misses Android's 10 s broadcast deadline
  and the app is killed ("can't deliver broadcast"); swiftshader draws nothing, so even screenshots are black. What it
  can prove: the network half (websocket, encryption, ICE). Start it with launch extras (--es lens test640 --es live
  "test <id> <pw> 360"), never with broadcasts.
- **The emulator's -http-proxy wraps every TCP connection in a CONNECT to an IP address,** which the agent proxy
  refuses (403). Leave it off; set Android's own proxy (settings put global http_proxy 10.0.2.2:<port>) and lay the
  proxy CA over /system/etc/security/cacerts on a tmpfs.
- **DISCONNECTED is not the end of a viewer.** WebRTC passes through it on a short network blink; v200 dropped such a
  viewer at once. Give it 15 s; only FAILED/CLOSED or ten missed pongs end it.
- **WebRTC's microphone and the take's can run together** (two active recording sessions, both stereo, measured on the
  emulator), so GO LIVE needs no change to the take's sound path.

## 1. The sound's clock is the encoder's clock, not the sensor's (v83 → v84, 26.9.2026)

**What he saw:** sound and picture out of sync. **In the file:** the sound started 7664 s after the
picture.

v83 read `SENSOR_INFO_TIMESTAMP_SOURCE`, found REALTIME on the Pixel, and stamped the sound with
`elapsedRealtimeNanos`. But the camera framework converts frames going into a **video encoder**
surface to the **monotonic** clock, whatever the sensor's own source. The gap between the two clocks
is the time the phone has slept, hours on a phone that has been in a pocket.

**Rule:** the sound of a take is stamped on `System.nanoTime`, counted from the sample total.
**And the emulator cannot catch this:** its camera already uses the monotonic clock, so both clocks
agree there. A sync test on the emulator proves the counting, never the clock. Only a real phone
that has slept since boot proves the clock.

## 2. An AAC slot is smaller than a microphone read (v82 → v83)

**What he heard:** crackle, and on the Nothing a sped-up voice. **In the file:** 386 AAC frames, each
40 ms after the last, each holding 21.3 ms; 8.2 s of sound in a 15.4 s take.

The meter reads 40 ms at a time; one encoder input slot holds 1024 samples. `put(... coerceAtMost
(capacity))` silently kept the first half, and each piece was stamped on arrival. **Rule:** feed
every byte across as many slots as it takes, wait for a slot rather than skipping, stamp from the
sample count. **Check with ffprobe**: AAC packets exactly 1024/48000 s apart, and as many seconds of
sound as of picture.

## 3. A camera may accept what it cannot run, and just stop (v83)

**What he saw:** the picture froze when LOG changed curve on the Nothing Phone (2a). No exception,
no failed capture. **Rule:** after a request that may be unsupported (a tone curve), count frames;
none within a second means refused: put the last working request back and say so on the screen.

## 4. Every uniform shader in AGSL must be bound (v81 → v82)

**What he saw:** "This phone will not run the preview shader" on a Pixel 7 and a Nothing Phone.
Peaking alone was refused on every phone, because the LUT input (`uniform shader curve`) was only
bound when a LUT was loaded. **Rule:** bind every `uniform shader`, with a 1x1 bitmap when it will
not be read.

## 5. The screen is not the sensor (v81 → v82)

The focus region was a fixed 16% patch, taken as if screen and sensor were the same way up and the
same shape. **Rule:** a region goes screen → sensor through the rotation (plus the front camera's
mirror) and through the stream's crop of the active array (16:9 out of 4:3). Pure functions in
`Mechanism`, with a test for each quarter turn.

## 6. `fullSensor` ignores the rotation lock (v84)

`android:screenOrientation="fullSensor"` turns the screen even with auto-rotate off. `fullUser`
follows the phone's own setting, which is what an operator expects.

## 7. A unit test cannot see onCreate's order (v88)

**What happened:** v88 passed 249 unit tests and CI, then crashed on the first launch: a new call in
`onCreate` (`showTimecode(false)`) read `pipeline.fps` two lines before `pipeline` was made, a
`lateinit` not yet initialised. **Rule:** anything added to `onCreate` reads only what is already
built above it, or guards with `::x.isInitialized`; and the CI APK is launched on the emulator
before anything else is said about a release. A released number is never reused: the fix is the
next version (v89).

## 8. A physical lens has its own colour keys (v96)

**What he saw:** on the Pixel 7 the white balance fader moved the number and not the picture, while
on the Nothing Phone (2a) it worked. The Pixel's lenses are physical sub-cameras of a logical camera;
the stream went to the lens but the colour keys were set on the logical request, and the readback was
read from the logical result. **Rule:** when a stream names a physical lens, build the request with
`createCaptureRequest(template, setOf(physicalId))`, set per-lens keys with `setPhysicalCameraKey`, and
read that lens's answer from `physicalCameraTotalResults[physicalId]`. Then check that what was sent is
what was used; a control that is silently ignored must say so and fall back.
**v98 widened it:** not only colour — every control (ISO, shutter, frame duration, focus, AE/AF modes,
tone curve) must reach a physical lens. The general rule: copy each key from
`CameraCharacteristics.getAvailablePhysicalCameraRequestKeys()` onto the lens at every request, and read
the lens's own result back.

## 9. Read what the GPU wrote before trusting it (v99)

**What happened:** the tracker said LOST on a clearly textured window. Every score read back was exactly
0: the pattern, copied out of the luma framebuffer with `glCopyTexSubImage2D`, arrived flat on the
emulator's GPU, with no GL error. **Rule:** when a GPU stage misbehaves, read back a row of each
intermediate (`glReadPixels`) into the trace before theorising; and prefer drawing into a texture over
copying between them. The pattern now lives in a kept reference frame drawn by the same shader.


## 10. White balance on a spot: the pixels must not change, and the picture is not linear (v100 → v102)

**What he saw:** v100's spot swung r/g 1.54 → 0.16 → 3.19 → 0.18 and never settled; v101 said "nothing lit"
over a lit keyboard. **Causes:** (1) the population of "lit, unclipped" pixels changed every round as gains
pushed red keys over the clipping line; (2) on the 10-bit HLG path the picture answers a gain change far more
than linearly (≈ gain³); (3) `getBitmap(192, 108)` of a PORTRAIT view squashed ~17 screen rows into one, so
thin lit legends averaged into black. **Rule:** choose the pixels once and keep them; learn the response
exponent from each pair of rounds and step by it, capped ×1.25; read the texture in its own shape. Measured:
locked in 3–6 steps on his Pixel, and the colours through the camera then matched his eye.

## 11. "Converged" can be the state left from before (v103)

The exposure circle locked "after 1 frame": AE_STATE was still CONVERGED from the old region. **Rule:** after
a new metering region or trigger, ignore the state for a few frames (6) before believing it.

## 12. A test is only as good as the scene under it (2.10.2026)

The first white-balance proof ran on his ORANGE keyboard bank (he had switched banks), so the camera made
orange white and everything leaned blue. **Rule:** before a colour test, confirm the reference really is the
reference (here: set the keys white and read the bank back).

## 13. A camera driver can crash and close the camera; the app must open it again (v115/v116)

**Measured on the Nothing Phone 2a:** a log curve stops the picture, then "Camera error 4" closes the device; the app
went on sending to a closed camera — the freeze he saw. **Rule:** after a fatal camera error, take back the risky step
that preceded it (refused for good, kept across starts), say so, and reopen the camera with growing waits — the camera
service needs seconds to come back ("Could not read lens 0" on an immediate retry).

## 14. Never share a lock between the video and anything that can wait on the network (v123)

v117 polled and sent the remote control's metadata under the native lock the video frames use. A metadata send that
waited on the network held the video behind it: 10–19 fps for five seconds, then nothing. **Rule:** metadata on its own
lock; creating or destroying the sender takes both.

## 15. A live bit-rate drop can silence an encoder without an error (v124)

The Pixel's HEVC encoder (VBR) gave no more frames after setParameters from 50 to 16 Mbit/s. **Rule:** request a
keyframe after a rate change, and watch the encoder's output while streaming: no frame for two seconds → restart.

## 16. Measure the air before blaming the app (2.10.2026)

Dropouts of 2–7 s were the PIXEL not sending (/proc/net/dev), with both phones on 2.4 GHz channel 2 and the Pixel at
−68 dBm (86 Mbit/s link): a stream through the router crosses the air twice. **Rule:** read both phones' link (dumpsys
wifi: frequency, RSSI, link speed) and the sender's own byte counter before changing code; on 2.4 GHz keep HX at
12–16 Mbit/s, or use 5 GHz / the camera phone's hotspot. Also: adb `input tap` twice cannot make a double tap; a real
double click on the scrcpy window can.

## 17. A published colour calibration can be flat; measure the lens's own presets (v126–v128)

On white paper the v126 fader turned the picture yellow-olive from 6500K down to 3600K and back below it. The Pixel 7's
SENSOR_COLOR_TRANSFORM1/2 give almost the same gains at tungsten and daylight (B/G 0.91 at 3200K, 1.00 at 6500K), so a
fader built on them goes nowhere and the wrong way. Its own presets do not lie: incandescent R 1.33 B 2.88, daylight
R 2.15 B 1.77. **Rule:** hold each preset (incandescent, daylight, cloudy, shade) a few frames once per lens, keep the
gains as the curve, carry the camera's answer along it, red and blue only; refuse a calibration whose tungsten does not
want at least 1.3× more blue than daylight.

## 18. Judge colour on the recorded file, not on the HDR screen (2.10.2026)

At 2800K the phone's screen showed the paper cyan (screen red near zero) while the recorded HLG file, decoded to linear,
had it plainly blue (r/g 0.41, b/g 1.75, as the physics predicts). The HDR preview and screencap exaggerate strong
shifts. **Rule:** for colour, record a few seconds and decode the file (`ffmpeg ... format=rgb48le`, inverse HLG OETF)
before calling the picture right or wrong. Ramps (time, smoothness) can be judged from `adb screenrecord`.

## Mantra Link (v131, 3.10.2026)

19. **A remote that mirrors the camera's own window needs no second interface.** PixelCopy of the window in front
    (it includes the TextureView's picture) into a Surface encoder, touches played back with
    `Activity.dispatchTouchEvent` (an app may inject into itself without any permission): the settings, the drawer,
    every key work on the monitor because they are the camera's own. Proven with the emulator as the monitor.
20. **A key the monitor presses must ask whose finger it was**: FULL from the link toggles the MONITOR's clean view
    (`LinkServer.fromMonitorJustNow()`), not the camera's screen.
21. **Zero frames = a read timeout** (soTimeout 2.5 s) that drops and reopens the socket; the camera answers a new
    monitor with a fresh encoder (a keyframe first).
22. **Ask EGL for 10-bit without the recordable flag too** (v148, 26.10.2026): the Pixel 7 on Android 17 has no
    RGBA1010102 config with EGL_RECORDABLE_ANDROID, so the 10-bit GPU stage fell back to the direct path on every open
    for days, unseen. Without the flag the encoders take its surfaces fine (HEVC Main 10 HLG, 30 fps). Ask a list of
    configs and trace the one taken; say a fallback on the screen.
23. **The lens's dioptres are its real distance here** (calibration APPROXIMATE on the Pixel 7 main lens): the motor's
    finest step is 0.034 dpt, about 280 positions from ∞ to 10.5 cm; L1 and the front lenses are fixed focus.
24. **scrcpy 4.1's wire is not 2.x's** (v150, measured by dumping the first bytes from the Mac): codec id is 4 bytes,
    the size comes in a SESSION packet (top bit set, then width and height) sent first and on every size change, and
    the frame flags moved down a bit (62 config, 61 key frame). In a forward tunnel the device name and codec come only
    after the control socket is open too. `cleanup=true` deletes the pushed jar: push it every start.
25. **ADB pairing from an app needs the app's own Conscrypt** (org.conscrypt): the system's hides exportKeyingMaterial.

## 26. A test on an empty battery tests the battery (26.10.2026)

The Pixel switched itself off in the middle of an NDI test (`getprop sys.boot.reason` = `shutdown,battery`), at
0 % while "AC powered" on a 5 V charger: the camera, the torch at 100 %, 10-bit HEVC, NDI and two remotes over ADB
drew more than that charger gives. Its last minutes looked exactly like the bug being hunted (picture stall, sound
on, then nothing). Before any long or NDI test: `adb shell dumpsys battery` (level, Max charging voltage); under
50 % or a 5 V charger, the result is not evidence. The torch off unless the test needs it.

## 27. A webcam receiver may not take what the monitor takes (27.10.2026)

NDI Virtual Input (the Mac's NDI webcam) decodes no HEVC Main10. A 10-bit HX stream did not fail: it FROZE on the
last 8-bit frame, which looks like a live picture in a still room. Every test of a picture path checks that it moves
(frame-to-frame difference over seconds, or Marko waving), never only that it is not black. A webcam is 8-bit SDR:
the stream to it is drawn 8-bit, the take stays 10-bit.

## 28. getBitmap() is the texture, not the screen (27.10.2026)

TextureView.getBitmap ignores setTransform. Once the GPU stage made the texture the sensor's raw orientation, every
reader of the preview (the still, the WB and exposure circles, the remote's picture) got it turned and squeezed, and
the circles measured another place than where they are drawn. Read the preview through its transform (asShown).

## 29. A handler tick outlives its activity (27.10.2026)

A Runnable re-posted in onPause to keep a stream alive behind other apps is still running after onDestroy unless
onDestroy removes it. The dead activity's tick then fought the live one (its service stopped every second), and
behind other apps Android cut the camera. Ticks are removed in onDestroy and act only in a live activity.

## 30. A receiver may not follow a source that is closed and opened again (27.10.2026)

v158's first cure for "NDI source could not be opened" closed the old sender and made a new one of the same name. The
error went, and NDI Virtual Input froze on its last frame after every lens change: it does not reconnect. A sender
asked for again with the same name on the same wire is now KEPT. Every change to a picture path is tested with the
receiver still attached, through the change, with the frozen check.

## 31. A measuring tool can freeze too (27.10.2026)

ffmpeg reading avfoundation into a raw pipe handed the same frame over and over (the screen capture and, once, the
NDI camera), and a focus sweep "measured" a constant. Every measuring script checks first that its own feed moves
when the lens moves, and stops with FROZEN FEED rather than produce numbers.

## 32. One phone, two networks, one name (27.10.2026)

An Android phone is "Android.local" on every network it is on. With the USB tether AND Wi-Fi up, a Mac resolves the
name to either address. A sender pinned to the cable's address then gives the receivers that chose the other one
sound and no picture: it looks like a decoder freeze, comes and goes with reconnects, and an app restart "cures" it
by chance. Look at `netstat` (which address), the bytes per interface, and `dns-sd -G v4 Android.local` first.

## 33. A value nobody sets (27.10.2026)

FocusDirector.currentSharpness was documented as "set by the screen" and set nowhere, so the AF watch (the hold that
refocuses when the subject moves) never fired, for a whole version history. A watch is tested by moving the subject
and seeing it act, never by reading the code that says it would.

## 34. Prove a borrowed engine on the Mac first (27.10.2026)

libmv was built as a 60-line Mac program and run on the live NDI picture against the ball's real position before a
line of Android code: it showed LOC holds and AFFINE diverges on a small subject, and gave the numbers to beat on the
phone. On the phone two costs then stood out: reading the whole luma copy back (read only the search area) and a
debug build of Ceres (native code is now always built optimised; 6–17 ms became 2.4–7.7 ms).

## 35. A server with one client must let only the current one clean up (27.10.2026)

LinkServer closes the old client when a new one connects; the old reader's `finally` then ran after the new client had
switched the stream on and switched it off again. Cleanup that touches shared state checks it is still the current
client (`if (out === o)`). And a test that opens its own connection (nc, a probe) to a one-client server kicks the
real client off: probe with the app's own status, not with a second connection.

## 29.10.2026: the Pixel not found over wireless debugging

- adb's own discovery (openscreen, `adb mdns services`) listens only on the networks that existed when the adb server
  started. After the Mac's restart (04:44) the cable, the tunnel and the Wi-Fi changed later, so it heard nothing for
  hours while the Pixel announced itself the whole time: macOS's `dns-sd -B _adb-tls-connect._tcp` saw it at once. A
  restarted adb server hears it again. mcam now falls back to dns-sd itself (browse, resolve, connect by address).
- The first `adb connect` to a dozing phone often answers "No route to host"; the next one a second later works.
  mcam tries four times.

## 30.10.2026 (v184, v185)

- **A dark rail key takes no press, so its state must follow its cause the moment that changes.** The ruler's ▶ is DEAD
  without key points; adding the first one through the KEYFRAME dialog saved it but did not call refreshKeys(), so ▶
  stayed dark and ignored every press until something else redrew the rail. Every place that changes the key points
  now redraws the rail (onKeysChanged, adb meter add / clear).
- **Upside down is the other landscape, not a portrait.** Locked to SCREEN_ORIENTATION_LANDSCAPE, a phone turned over
  showed the picture on its head while only the words turned. sensorLandscape lets the screen take either landscape;
  the layout is the same, portrait stays forbidden (v163). The preview transform and the stream already follow the
  display's rotation; the words' turn must count it too: turn = (360 − display − held) mod 360.
- **Testing focus with a ruler.** A ruler running away from the lens gives every distance its own height in the
  picture. For each lens setting take the sharpness of the mm ticks along the scale (the vertical gradient energy in a
  strip); then for each height take the lens setting where it peaks. Comparing each place only with itself beats
  taking each frame's sharpest place, which a printed logo wins every time.
- **Real touches through adb need the screen's own coordinates of the moment** (they flip with the half turn), and a
  mark only takes a tap while its key is green (one green at a time; E needs two presses from grey).

## 31.10.2026 (v187: the Sony remote inside, time code in every take)

- **MediaMuxer cannot write a time code; add it after the muxer closes, without moving a byte.** Append a 12-byte
  `mdat` holding the sample (frame number since midnight) and a new `moov` (mvhd's next_track_ID, the picture's trak with
  `tref/tmcd`, a `tmcd` trak shaped like ffmpeg's `-timecode`), then rename the old `moov` to `free`. Every chunk offset
  stays valid whether the muxer put `moov` first or last. Proven by ffprobe on the Mac (Mp4TimecodeTest) and on two
  Pixel takes; ffprobe 8 repeats a stream under STREAM_GROUP, so count distinct lines.
- **The first frame's wall time comes from its own timestamp**, not from when it reached the muxer (the encoder holds
  frames back): wall = now − (nanoTime − pts), with the arrival time as the fallback when the pts is on another clock.
- **A screen copied from a landscape app must be looked at upright.** TC Jam's flag row held the camera displays side by
  side; upright they were squeezed to zero width, their text stacked a letter per line and the row swelled over half
  the screen, and six keys in one row broke words. Upright: displays under the flag, keys two rows of three.
- **An eighth settings tab pushed OUTPUTS onto two lines.** Tabs now take a width by the length of their word.
- **A pop-up that closes itself must be tested inside its time**: the first START SONY tap came after the 8 s pop-up had
  closed (reading the screenshot took longer) and landed on the picture as a focus tap. Tap right after the screenshot.
- **The Pixel is not in `adb devices` until something connects it**: `scripts/mcam state` finds it over mDNS and
  connects; then use that serial (ANDROID_SERIAL), not a quoted "adb -s …" in one zsh variable (zsh does not split it).

## Sound Link: the Mac's sound in the take and the stream (v206–v210, 14.11.2026)

- **The phone's audio clock is the master.** The Mac's packets fill a ring indexed by the Mac's own frame count; the
  microphone's reader (meter, take, NDI) and the GO LIVE recorder each read it through their own tap, at their own pace,
  resampling by at most ±0.4 % steered by how full the ring is. Neither clock can drift away from the other.
- **Lip-sync, how it is aligned today.** Both taps aim at the same buffer target, and both stand in place of the
  microphone inside the readers that already feed the take and the stream. So the file and the stream get the same delay:
  the Mac's sound is late against the picture by the link's delay, the buffer (150 ms on the Wi-Fi, 400 ms over
  Tailscale, plus what it grew after dropouts) plus about half the round trip (5–50 ms).
  v214 (with Mac v6): the take's sound is stamped earlier by exactly that delay. AacEncoder moves its first timestamp
  back by MacLink.delayUs(): the Mac's input buffer and packet (~9 ms, sent in the hello), half the round trip the Mac
  measured (sent in the hello), and the tap's smoothed buffer, less the length of the first buffer, which the stamp
  already counts. The offset is taken once at the start of a take; a link that starts in the middle of a take is not
  shifted. Computed on 15.11.2026: about 9 + 4 + 160 = 173 ms on the Wi-Fi, about 9 + 57 + 560 = 626 ms over Tailscale.
  The stream: the wrapper moves the capture time it hands WebRTC (getTimestamp) back by the same delay; whether the
  receiver's A/V sync uses it is NOT proven yet. A clap test (a click sent from the Mac plus a flash the Sony sees, in one
  take) is the proof still to do.
- **stream-webrtc-android 1.3.10 has no buffer hook.** `setAudioRecordDataCallback` is accepted and never called (its
  WebRtcAudioRecord loop has no call). v209 wraps the recorder's own AudioRecord field (MacAudioRecord): the wrapper
  reads the real microphone (WebRTC keeps its pace) and overwrites the buffer while the Mac sends, so the stream
  switches under a running GO LIVE without stopping.
- **2.4 GHz Wi-Fi loses small packets.** 200 packets a second at −54 to −69 dBm lost 4.3 % (1943 of 45551, 37 dropouts
  in 228 s). v210 sends the block from two packets back again in μ-law inside each packet (1468 bytes, one Wi-Fi frame),
  conceals what is still missing by repeating the block before at half level, and fades instead of clicking.
- **Installing a new APK restarts the app**, so a running GO LIVE drops for the restart and comes back.
- **Making a second AudioRecord stops the first one.** Constructing the wrapper (a released dummy AudioRecord for the
  superclass) left WebRTC's real recorder STOPPED (state 1). Its reads then gave 0 in a busy loop, 725 000 times in
  seconds, and the stream went silent without the Mac. v215 starts the real recorder again right after the wrap, and
  paces silence on the clock while it restarts.
- **One MainActivity:** launchMode singleTask plus onNewIntent. Two activities published over each other on the relay.

## 15.11.2026: the Studio route uses the camera's NDI HX as Picture Link
The Mac takes the camera's NDI (already in the app, proven since v136) as its picture and encodes the master itself (SOUND_LINK/studio).
No phone change was needed for it. For the concert: NDI on, the phone on the same Wi-Fi as the Mac (or `--extra-ips <phone>` over
Tailscale), GO LIVE on the phone OFF (two publishers otherwise: the phone's relay and the Mac's studio).

## 15.11.2026: Sound Link holes in the live stream, measured at three points (v216–v217)
- **How it was measured.** Test signal (1 kHz −12 dBFS 60 s, L440/R880, clicks 1/s, sweep, pink noise) played by sox straight into
  BlackHole 2ch (the default output untouched); three points: Sound Link stats + phone trace (Mac→phone), MediaMTX's own
  1-minute recordings on the VM decoded with ffmpeg (phone→relay), an audio-only WHEP client in a Firefox tab with WebAudio capture
  + getStats (viewer). Analysis: 5 ms RMS blocks (drop = below half the median) and the sine residual x[n+1]+x[n−1]−2cos(w)x[n]
  (glitch = splice). Tools in the session scratchpad: analyze.py, probe.js, run.sh, vmgrab.sh.
- **Found:** holes of 240–740 ms every 2–4 minutes on the Mac→phone leg, with no packet lost (late, then all at once) while a 50 ms
  ping to the phone stayed under 70 ms; after each, the tap played +0.36–0.40 % fast for one to two minutes (1004 Hz for 1000 Hz).
  The phone→relay leg itself was clean (click arrival std 0.4 ms, MediaMTX lost 318 RTP packets in 50 min, video included).
- **Fixed:** v216 LinkJitter remembers the longest arrival gap (stallMs, −1 ms per 5 s) and the target covers it (+60 ms, cap
  1200 ms); after a dropout the excess is trimmed inside the fade-in instead of being played fast; gaps >150 ms are traced
  ("nothing came for N ms"). v217 trims an oversized first start too (camera opened while the Mac was sending: 394 vs 155 ms).
  Sound Link v7 (Mac) runs its pump under a latency-critical activity with App Nap off. After both: 0 underruns and no gap over
  141 ms in 22 min; 716 s of sine on the relay recording with 0 drops and 0 glitches.
- MediaMTX recording pieces start their audio 0.14–0.24 s in: that is alignment to the first video frame, not a hole (each piece's
  end meets the next one's first sample). A concat of pieces shows ~0.4 s pts jumps at each minute: ignore them.
- adb: a long-running adb server without macOS Local Network permission gets "No route to host" for 192.168.x while nc works; run
  your own server (ADB_SERVER_SOCKET=tcp:localhost:5038) rather than killing the shared one.
- The phone's DNS can die inside Tailscale (100.100.100.100, "Unable to resolve host" on GO LIVE) while IP works: force-stop
  com.tailscale.ipn, go live, then `am broadcast -a com.tailscale.ipn.CONNECT_VPN -n com.tailscale.ipn/.IPNReceiver`.

## 15.11.2026: record and LIVE separated (v218)

- One key, one job. v91 started every armed output from REC, v130 made NDI start when the camera opened; both confused Marko
  ("Even I'm confused when I'm using my app"). Now REC = file, LIVE = every stream switched on under LIVE. Keep it that way:
  never tie a stream to REC again, and never start a stream just because the camera opened.
- A LIVE with nothing left to carry (site refused or ended, NDI off) ends itself in refreshLive, so the key never hangs on "…".
- Testing NDI from the Mac on the hotspot "Something": the Mac (en17, 10.121.232.41) gets "Connection refused" on every phone
  port (adb 5555 too) and ping fails, so Bonjour and --extra-ips 10.121.232.96 see nothing, which looks like "NDI is off".
  A negative test there proves nothing: check discovery over Tailscale (extra-ips 100.70.23.53) first. Over Tailscale the source
  is listed but the picture did not arrive (0 frames in 25 s): the sender is pinned to the wlan0 address.
- A test leaves the settings as the user last set them in this session, not an older saved value. After the 08:40 test
  NDI NETWORK went back to USB CABLE (his morning value) while he had moved to Wi-Fi; his LIVE then hung on "NDI…" with no
  cable. v220 says why on the top line ("LIVE · NDI waiting (USB CABLE)", amber) and turns red only when frames go out.
- A stream turned by the DISPLAY's rotation is wrong on a tripod: auto-rotate off (or the activity's own orientation) leaves
  the display upright while the phone lies on its side, and the picture goes out sideways or upside down (the Nothing,
  16.11.2026). For a camera that feeds a machine, follow the accelerometer (OrientationEventListener), quantised with hysteresis.
- The Pixel's Wi-Fi on the "mantra" router is 2.4 GHz 802.11n at ~52 Mbit/s: 40 Mbit/s of video falls to 18-22 fps with half a
  second of delay; 12 Mbit/s holds 30 fps at ~120 ms. A USB 2.0 cable (the Nothing, 480 Mb/s) carries 40 Mbit/s easily.
- The workflow refuses a second push at the same appVersion ("The number must rise"): a fix after a release is the next number.
