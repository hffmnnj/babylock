---
version: alpha
name: BabyLock
description: A calm, high-contrast phone lock a parent can trust with a child.
colors:
  primary: "#2F6F63"
  on-primary: "#FFFFFF"
  secondary: "#24574E"
  neutral: "#F5F3EE"
  surface: "#FFFFFF"
  on-surface: "#1B1F24"
  muted: "#5A6169"
  error: "#B3261E"
  lock-bg: "#12161B"
  lock-surface: "#252C35"
  lock-text: "#F2F4F6"
  lock-muted: "#9DA7B2"
typography:
  display:
    fontFamily: Roboto
    fontSize: 28px
    fontWeight: 700
    lineHeight: 1.2
  headline:
    fontFamily: Roboto
    fontSize: 20px
    fontWeight: 700
    lineHeight: 1.25
  body:
    fontFamily: Roboto
    fontSize: 16px
    fontWeight: 400
    lineHeight: 1.5
  body-sm:
    fontFamily: Roboto
    fontSize: 14px
    fontWeight: 400
    lineHeight: 1.45
  label:
    fontFamily: Roboto
    fontSize: 14px
    fontWeight: 500
    lineHeight: 1.2
  key:
    fontFamily: Roboto
    fontSize: 26px
    fontWeight: 400
    lineHeight: 1.2
rounded:
  sm: 6px
  md: 12px
  lg: 16px
  full: 9999px
spacing:
  xs: 4px
  sm: 8px
  md: 16px
  lg: 24px
  xl: 32px
  gutter: 24px
  margin: 24px
  key-size: 68px
components:
  page:
    backgroundColor: "{colors.neutral}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body}"
  caption:
    textColor: "{colors.muted}"
    typography: "{typography.body-sm}"
  field:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body}"
    rounded: "{rounded.md}"
    height: 56px
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.headline}"
    rounded: "{rounded.md}"
    height: 64px
  button-primary-pressed:
    backgroundColor: "{colors.secondary}"
    textColor: "{colors.on-primary}"
  button-secondary:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.primary}"
    typography: "{typography.body}"
    rounded: "{rounded.md}"
    height: 56px
  banner-error:
    textColor: "{colors.error}"
    typography: "{typography.body-sm}"
  lock-page:
    backgroundColor: "{colors.lock-bg}"
    textColor: "{colors.lock-text}"
    typography: "{typography.body}"
  lock-caption:
    textColor: "{colors.lock-muted}"
    typography: "{typography.body}"
  keypad-key:
    backgroundColor: "{colors.lock-surface}"
    textColor: "{colors.lock-text}"
    typography: "{typography.key}"
    rounded: "{rounded.full}"
    height: "{spacing.key-size}"
---

# BabyLock

<!-- Agents read this before any UI work. Keep decisions and reasons short.
     Token numbers are CSS px equivalents; the Android resources use the same
     numbers in dp/sp in res/values/dimens.xml and colors.xml. -->

## Overview

- **What it is, in one line:** A full-screen phone lock a parent opens with a PIN before handing the device to a child.
- **Who uses it, where, how often:** A parent, on one Android phone, twice a day for a few seconds at a time.
- **The one job of the main screen:** Hand the phone over with one tap, without exposing anything else.
- **Voice:** plain, calm, specific; never cute.
- **Signature element (the one memorable thing):** A dark screen with nothing but a message, a row of dots, and a large numeric keypad.
- **Things true of this product and no competitor (8-12):** Installed from a signed APK the parent verifies; one permission (vibration); no network calls; salted PBKDF2 PIN hash; lock is Android lock task mode rather than a drawn overlay; five wrong PINs trigger a cooldown; parent screen unreachable without the PIN; device ownership optional and removable; lock screen has no decoration; keys are 68dp; no backups, analytics, or ads; active lock mode shown on the parent screen.
- **Platforms and stack:** Android 5.0+ (API 21+), framework Views in Java, no AndroidX or third-party libraries, system Roboto type, no motion library.
- **Token source of truth:** This file mirrors `app/src/main/res/values/colors.xml` and `dimens.xml`; edit both together.
- **Reference images:** None. The visual language comes from the product's own restraint, not a moodboard.

## Colors

Warm paper for the parent surfaces, deep green for the single action, and a near-black field for the lock screen. Green appears only on the primary action and small status accents; gray carries all secondary text. Error red is reserved for validation and wrong PINs. There is no separate dark theme for the parent screen: the lock screen is its own dark surface. Inputs and secondary buttons use a 1.5dp `line` border.

- **Primary:** Deep green, the one action color.
- **Neutral and surface:** Warm paper ground and one white step above it for fields and secondary buttons.
- **On-surface and muted:** Near-black ink and mid-gray secondary text, both above 4.5:1 on paper and white.
- **Status colors:** Error red for validation and wrong PINs only.
- **Dark mode:** None for parent screens. The lock screen always uses the dark palette.

## Typography

System Roboto only, five sizes plus the keypad numerals. Display and headline are bold and used once per screen. Body and label carry all reading. No display face is used for data. Token values are CSS px equivalents; Android uses the same numbers as sp.

## Layout

Fluid, full-width content with a 24dp gutter and vertical centering. A single column; no cards, no grids of cards. The keypad is a fixed 3 by 4 grid of 68dp keys with equal weights. Parent screens are scrollable so they stay usable at large font scales and short heights.

## Elevation & Depth

No shadows and no layered materials. Hierarchy comes from the paper-to-white tone step and a 1.5dp border on inputs and secondary buttons. The lock screen is flat.

## Shapes

12dp corners on fields and rectangular buttons; fully round keypad keys and PIN dots. Nothing else is rounded, and nothing is nested inside a rounded container.

## Components

- **Button:** Primary for the one main action per screen (`Save PIN`, `Lock phone`); secondary for `Change PIN` and device-owner removal. Never two primaries side by side.
- **Field:** Numeric password inputs for the PIN and its confirmation, 56dp tall.
- **Caption:** Status and helper text under the heading; muted, not decorative.
- **Banner error:** Inline validation text with reserved height so the layout does not shift.
- **Lock page:** Message, dots, and keypad only; no icon, no branding, no motion.
- **Keypad key:** 68dp round touch target with a pressed tone change.

## Do's and Don'ts

- Do reserve space for error and cooldown text, because a wrong PIN must not move the keypad.
- Don't add ornament, gradients, badges, or icons to the lock screen, because they give a child something to tap and read.
- Do keep every touch target at least 56dp, above the 48dp accessibility minimum.
- Don't animate the lock screen; frequent actions get no motion here.
- Do keep the parent screen reachable only after the PIN succeeds.

## Behaviors

- **Loading:** None; all data is local and available immediately.
- **Empty, error, offline, permission-denied, first run:** First run shows PIN setup; mismatched or short PINs show inline error text; a failed unlock shows a message and vibration; offline is the normal state.
- **Panels and overlays:** Android's own pinning explanation dialog may appear once; after dismissal the lock screen is unchanged.
- **Hover, focus, selection:** No hover on touch. Focus is cleared when leaving PIN setup so the keyboard does not cover the parent screen.
- **Inert touch mode:** On by default. While locked, every touch is consumed and only the static title remains. Five Volume Up presses within three seconds reveal the PIN pad; it hides again after 20 seconds without input.
- **Five-second handoff:** `Lock another app` (or Volume Down then Volume Up) steps BabyLock aside for five seconds so the parent can open the child's app, then a transparent overlay blocks touch everywhere. The notification's Unlock action releases it.
- **Motion:** None beyond the system's 120ms pressed-state color change; no reduced-motion work is needed because there is no animation.

## Surfaces

### Parent screen

- **Job:** Show lock status and offer one primary action.
- **Deviations:** Paper ground; dark status bar icons; no device-owner button unless ownership is active.

### Lock screen

- **Job:** Accept the PIN and give nothing else to interact with.
- **Deviations:** Near-black ground, light status bar icons, `FLAG_SECURE`, appears above the keyguard, back press ignored. In inert mode the keypad, dots, and cooldown text are absent and touches have no effect.

### Cross-app touch blocker

- **Job:** Keep a child inside an app the parent chose, without drawing anything over it.
- **Deviations:** No BabyLock surfaces are visible. A persistent low-priority notification is the only sign it is active; the overlay is fully transparent and consumes touch.

## Decisions

| Date | Decision | Why |
| --- | --- | --- |
| 2026-11-29 | Framework Views in Java, no AndroidX or Kotlin | Smallest auditable APK and dependency surface. |
| 2026-11-29 | Lock task mode instead of a custom overlay | Android blocks home and recents; an overlay cannot. |
| 2026-11-29 | No animation on the lock screen | The screen's only job is entering a PIN; motion is noise. |
| 2026-11-29 | Inert touch mode with a volume-key reveal | A child can tap without any effect, while the parent still needs the PIN to unlock. |
| 2026-11-29 | Transparent overlay for cross-app blocking | Android cannot block touches globally with normal app permissions; the overlay is the only non-root approach and requires an explicit permission grant. |
