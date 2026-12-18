# Minimum phone recording plan — operator instructions

Devraj can perform the entire exercise with his recorder; Ankit does not need to operate the phone personally. This plan minimizes work for a safe **descriptive Round 2 demo**. It does not replace the G2/G3 calibration and independent heldout evidence required to enable CHECKS_PASSED/POSSIBLE_RECAPTURE. No threshold is relaxed. Public datasets validate component mathematics, not the camera's randomized active challenge.

## Before recording

- One target Android phone with the offline AsliShot recorder, rear camera, charged battery and verified MagicTouch asset. One second display (laptop or spare phone), plain light background, room/window light, access to printer. Do not use personal images or dangerous/broken glass.
- Five objects: (A) lightly dented cardboard shipping box; (B) textured torn cardboard or paper packaging; (C) real flat printed cereal/carton face with a visible crease; (D) curved textured plastic bottle with a visible benign scuff; (E) glossy rigid plastic item with a safe visible mark. No need to damage items; existing marks or safe props suffice. Identify a nearby comparable clean patch of the same material. Photograph each physical item once using recorder's original; use that same image for screen and print presentations. Preserve all attempts and fixed object group IDs A–E.
- Use app-guided capture, not normal camera gallery videos. App must automatically save session.json, exact main JPEG, 8-bit Y frames, masks, actual torch and exposure metadata, gyro/accel, timestamps, native observations and config hash. Operator does not manually type timestamps or annotate every frame. Refer to `context/handoffs/DEVRAJ-INTEGRATION.md` for exact exporter.

## One capture, step by step

1. Set item on a stable table. Keep the rear camera approximately 25–40 cm away (adjust so item and marked region are clearly resolved). Face the marked surface, keep phone upright and avoid glare. Use ordinary room lighting. Do not crop away the disputed area.
2. Launch AsliShot capture. Tap on the object and confirm its outline. Draw the claim region around the mark/crease; mark a nearby clean patch on the same face/material, excluding the claim. Confirm the reference only if appropriate. Do not invent a clean reference if there is none.
3. Tap Start. Hold phone stationary during the main photo and app-controlled torch sequence. Do not touch exposure, zoom, lens or flash manually. Keep item still. Let recorder collect its six slots and real observed transitions; skip if user dislikes flash.
4. When the app displays LEFT or RIGHT, slide the whole phone about 5–10 cm in the indicated direction over roughly 1–2 seconds, keeping distance and orientation approximately constant. Do not pivot/wrist-turn, walk toward the subject, or move the object. Stop at the app prompt. Let the app finish and save the export. If tracking fails, retain failure; only one app-directed retry.
5. Record only object group, presentation, light/material and attempt ID; app/exporter provides the rest. Export native-run.json and raw folder privately. Keep original and output unchanged. Do not repeat until a preferred result appears.

For screen presentation: display the exact source photo from the corresponding real object full screen on second device, with the phone positioned at the same apparent subject size. Keep display fixed and do the same app challenge. Label PHONE_SCREEN or LAPTOP_SCREEN as observed. For print: print the same source photo large enough to resolve the selected claim and reference, lay flat, hold print still; perform identical steps. If you cannot print, mark print gate missing rather than substitute a screen.

## Minimal operator matrix

| Group | Real object | Screen of same photo | Print of same photo |
|---|---:|---:|---:|
| A cardboard dent | 1 | 1 | 1 |
| B torn cardboard | 1 | 1 | 1 |
| C genuine flat print/crease | 1 | 1 | 1 |
| D curved textured item | 1 | 1 | 1 |
| E glossy object | 1 | 1 | 1 |

15 G1 attempts (5 groups × 3), including commissioning real textured 3D, genuine flat, and screen case. Use different ambient lights for some of the groups, log exact setup. Add one deliberate cancel and one poor-light capture (G0b; do not force usable measurement). Run G0 device probe: 10 actual safe torch transitions per light condition, two conditions, automatically in the recorder while pointed at one matte textured object. Transitions are recorded inside the probe, not twenty separate photos. These are engineering checks, not accuracy samples. Reuse qualifying G1 exports for five preliminary/at least ten final independent real-session parity checks and an actual signed ZIP; do not count another recording just for parity. If valid independent session count is insufficient, capture only the missing types or fix recorder issues before retry. Devraj runs offline/cancel/background/30-run stability checks on actual app; stability runs can reuse props and are distinct from scientific accuracy sample counts.

## Stop and decision gates

- **Minimal demo:** 15 G1 sessions + probe and two adverse commissioning cases, if all core device checks and parity pass. This demonstrates actual acquisition and measurements. Policy remains v1 descriptive/INCONCLUSIVE. It cannot claim screen/print classification accuracy.
- **Validated decision policy:** G2 and G3 group-disjoint independent actual phone sessions, target 80 per split/minimum target 40 each usable claim measurements, still required before even considering calibrated physical decision criteria and separately validated presentation corroboration. Public images do not replace these. If time is limited, retain descriptive mode. Do not tune thresholds from G1 or public replay to force a positive outcome.
- If no recorder yet, all manual steps are pending with Devraj. Ankit can supply the props/print only if Devraj needs them. Ankit reviews results; no personal operation required from Ankit.
