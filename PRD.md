# PRD: Wireman Bend, a conduit bending calculator

**Version:** 0.6 draft, 25 December 2026
**Platform:** Android, Google Play
**Price:** version 1 is completely free: no payments, ads, accounts or locked features

## 1. Summary

Electricians bend metal pipe (conduit) so wires can run around corners and obstacles. They must mark the pipe in exactly the right place first. A wrong mark wastes pipe and time.

The app asks for a few measurements and answers two questions:

1. **Where do I put my marks?** In inches and sixteenths, measured from the end of the pipe.
2. **How do I place the bender?** Which symbol goes on which mark, and which way the hook faces.

**First users:** US apprentices and electricians using hand benders on 1/2" to 1-1/4" EMT or 1/2" to 1" rigid conduit.

## 2. Market check

Google Play listings and reviews, read on 25 December 2026.

**Signs of demand**

| App | Installs | Rating | In-app prices |
|---|---|---|---|
| [QuickBend](https://play.google.com/store/apps/details?id=hardman.bret.quickbend.pro) | 50K+ | 4.17 | $1.99 to $39.99 |
| [Electrician's Sidekick](https://play.google.com/store/apps/details?id=com.ideal.electriciansidekick) | 50K+ | 4.06 | $9.99 to $49.99 |
| [Conduit Bending](https://play.google.com/store/apps/details?id=com.mcanswer.quickbend) | 10K+ | 4.83 | $29.99 to $39.99 |
| [Conduit Bender Elite](https://play.google.com/store/apps/details?id=cyberprodigy.conduit.bender.elite) | 10K+ | 4.44 | $4.99 to $5.99 |

**Warning: the market is crowded.** Of 24 conduit apps found, 18 have fewer than 1,000 installs. Some already offer what we would: [Conduit Bending & Fill Calc](https://play.google.com/store/apps/details?id=com.robin421.conduitbendcalc) advertises offline use, no ads and bender calibration, and [Bendwise](https://play.google.com/store/apps/details?id=com.whitefalcon.bendwise) advertises 493 benders. Features alone will not make us win.

**Repeated complaints in reviews of the four larger apps**

| Complaint | Our answer |
|---|---|
| Marks were wrong, or not trusted | Show the formula and source behind every mark; test on real pipe |
| Cannot choose pipe size, type or bender | Choose these first; let users edit their bender's number |
| Paid app would not open without a connection | No internet needed, ever, for version 1 features |
| No explanation of where to put the bender | A picture for every mark: symbol, hook direction, angle |
| Sliders are hard to use | Large number pad with fraction buttons |
| Too much locked | Everything in version 1 is free permanently |

**What rivals already cover, and where they are weak**

Count of the 24 Android listings whose description mentions each feature. This is a keyword count, so treat it as approximate.

| Feature | Listings | Decision |
|---|---|---|
| Rolling offset | 23 | Must have |
| Kick | 21 | Must have |
| Four-point saddle | 20 | Must have |
| Segment or concentric bends | 15 | Later; mostly for large pipe and machine benders |
| Step-by-step help | 6 | Strength: every result has bender steps |
| Suggests an angle that fits | 3 | Strength: angle helper (F11) |
| Calibrates to the user's bender | 3 | Strength: one-stub calibration (F12), free |

iPhone users of [QuickBend](https://apps.apple.com/us/app/quickbend-conduit-bending/id1010311475) ask to see the formulas, how to place the pipe in the bender, and which bender mark to use. A [RIGID](https://apps.apple.com/us/app/rigid-conduit-bending-calculator/id788803577) user did not understand a negative mark.

**Our bet:** be the app a beginner can follow and an experienced electrician can verify. This is unproven until section 10's test passes.

## 3. Version 1 scope

**Included**

- **F1 Bender setup:** choose conduit type and size; the app fills in the take-up; the user can edit it and save named benders.
- **F2 90° stub-up**
- **F3 Back-to-back 90°**
- **F4 Offset** at 10°, 22.5°, 30°, 45° or 60°
- **F5 Three-point saddle** with a 45° or 60° center bend
- **F6 Result screen:** a drawing of the pipe with each mark, then numbered bending steps with bender pictures.
- **F7 "Show the maths":** formula, values used and their source.
- **F8 History:** the last 50 results, stored on the phone, with delete one and delete all.
- **F9 Rolling offset:** rises and moves sideways at the same time.
- **F10 Kick and four-point saddle**
- **F11 Angle helper:** enter the distance and depth; the app shows which angles fit and suggests the gentlest one. Gentler bends make wire easier to pull.
- **F12 Bender calibration:** bend one test stub, enter the mark and the finished height, and the app works out that bender's real take-up.
- **F13 Bend counter:** adds up the degrees in a pipe run and warns above 360° between pull points. It is a reminder, not a code check.
- **F14 Calculation choice:** exact values (default) or the standard field table (section 4.2).
- **F15 Usability:** dark mode, large buttons, readable at 200% text size, screen-reader labels, inches with fractions or decimals.
- **F16 Angle finder:** measures a real bend with the phone's tilt sensor, by how far the phone turns between the straight and bent parts. Needs no permission. It refuses to answer when the phone is held wrongly, and says to expect a degree or two of error. Its real accuracy must be measured on phones before launch.
- **F17 Conduit fill:** counts THHN/THWN-2 wires from #14 to 4/0 and shows how full EMT and rigid pipe from 1/2" to 2" would be (section 4.5).
- **F18 Parallel offsets:** marks for 2 to 6 stacked pipes, so the gap stays even through the slope (section 4.6).
- **F19 Job names:** a saved bend can be named. Named bends are not removed by the 50-item limit.
- **F20 Share marks:** opens Android's share menu with the marks, warnings and safety note as plain text. Nothing is sent until the user picks an app and sends it.
- **F21 Screen stays on** while marks or the angle finder are showing.

**Not included:** custom angles, segment bends, machine benders, metric, other wire types, and electrical-code advice. Machine-bender profiles, multi-bend layouts and PDF cut sheets are kept back as possible paid extras (section 7).

## 4. Calculation rules

### 4.1 Numbers

- **N1:** store and calculate lengths as exact fractions (whole-number numerator and denominator). No floating-point values. Decimal input allows up to 3 places.
- **N2:** calculate without rounding, then round each mark once, to the nearest 1/16". An exact half rounds up.
- **N3:** measure every mark from the same end of the pipe. Any displayed spacing is the difference between the rounded marks, so the numbers always agree on a tape measure.
- **N4:** accept lengths above 0 and up to 240 inches.
- **N5:** never show a mark at or below 0, or a partial result. Explain what to change instead. If two marks round to the same sixteenth, the bend is too shallow to make: reject it.

### 4.2 Values

Take-up, from Klein. The number stamped on the user's own bender always wins.

| Conduit | Take-up |
|---|---|
| 1/2" EMT | 5" |
| 3/4" EMT, 1/2" rigid | 6" |
| 1" EMT, 3/4" rigid | 8" |
| 1-1/4" EMT, 1" rigid | 11" |

Offsets, from Klein:

| Angle | Multiplier | Shrink per inch |
|---|---|---|
| 10° | 6.0 | 1/16" |
| 22.5° | 2.6 | 3/16" |
| 30° | 2.0 | 1/4" |
| 45° | 1.4 | 3/8" |
| 60° | 1.2 | 1/2" |

Three-point saddles, from Klein:

| Center / return bends | Center to each outer mark, per inch | Shrink per inch |
|---|---|---|
| 45° / 22.5° | 2-1/2" | 3/16" |
| 60° / 30° | 2" | 1/4" |

**Field values or exact values.** The offset and saddle tables above are standard field values, rounded for easy mental maths. The error can matter: for a 6" offset at 60°, the pipe finishes rising about 0.6" before the obstacle. At 10° it rises about 1/4" too high.

The app therefore offers both. **Exact** is the default; **Field table** matches the numbers printed on Klein benders. The result screen always names the one in use.

| Angle | Exact multiplier (1 ÷ sin angle) | Exact shrink per inch (tan of half the angle) |
|---|---|---|
| 10° | 5.7588 | 0.0875 |
| 22.5° | 2.6131 | 0.1989 |
| 30° | 2.0000 | 0.2679 |
| 45° | 1.4142 | 0.4142 |
| 60° | 1.1547 | 0.5774 |

Saddles use the row for their return-bend angle: 22.5° or 30°. "Exact" treats each bend as a sharp corner. Real bends are curved, so M3 must measure what difference that makes before we keep this default.

### 4.3 Formulas

- **Stub-up:** mark = wanted height − take-up.
- **Back-to-back:** mark = outside distance between the two bends, measured from the back of the first bend.
- **Back-to-back, tight space:** mark = that distance − take-up, using the other bender symbol and hook direction.
- **Offset:** far mark = distance to obstacle + (depth × shrink). Near mark = far mark − (depth × multiplier). Distance runs from the pipe end to where the pipe must be fully raised.
- **Saddle:** center mark = distance to the obstacle's center + (height × shrink). Outer marks = center mark ± (height × spacing).

- **Rolling offset:** true depth = √(rise² + roll²), rounded to the nearest 1/10,000 inch, exact half up. Then use the offset formulas.
- **Kick:** mark = depth × multiplier, measured from the back of the existing 90° bend.
- **Four-point saddle:** distance runs to the near edge of the obstacle. Marks 1 and 2 are an offset. Mark 3 = mark 2 + obstacle width. Mark 4 = mark 3 + (depth × multiplier).
- **Calibration:** take-up = finished stub height − distance from the pipe end to the mark. Reject a result at or below 0. If a take-up differs from Klein's value for that conduit by more than 2", ask the user to confirm it. This also applies to typed-in values.
- **Angle helper:** an angle fits when its offset is valid, has no tight-bend warning, and its first mark is no closer to the pipe end than the user allows. Suggest the smallest angle that fits.
- **Degrees:** stub-up and each back-to-back mark 90; kick = its angle; offset and rolling offset = 2 × angle; three-point saddle = 2 × center angle; four-point saddle = 4 × angle.

Kicks and four-point saddles are not in Klein's guide. Their marks come from geometry, so the app shows no hook direction for them until an electrician confirms one.

**Warnings.** Each one still shows the marks and says to check on scrap pipe first. These limits are cautious starting points; an electrician must confirm them.

- **Close to pipe end:** the first mark is less than 2" from the pipe end. Not used when marks are measured from an existing bend.
- **Longer than standard pipe:** the last mark is past 120" (a 10 ft length).
- **Marks too close:** any rule below applies.
  - An offset, rolling offset or four-point saddle has bend spacing (depth × multiplier) under 5".
  - A four-point saddle's obstacle width is under 5".
  - A three-point saddle's height is under 1", where Klein's table starts.
  - The tight-bend rule below applies.

**Tight-bend rule:** Klein's printed offset guide leaves some shallow offsets blank. Show "marks may be too close; check on scrap" for offsets under 2" at 22.5°, 3" at 30°, 5" at 45° or 6" at 60°. Rolling offsets use their true depth, and four-point saddles follow the same limits.

### 4.4 Worked examples

These become automated tests. They use field-table values unless marked "exact". "K" means the example, or its result, comes from Klein's guide.

| ID | Bend | Input | Marks from pipe end |
|---|---|---|---|
| S1 K | stub | height 8.5, take-up 6 | 2-1/2 |
| S2 | stub | height 12, take-up 5 | 7 |
| S3 | stub | height 18.125, take-up 11 | 7-1/8 |
| S4 | stub | height 8, take-up 8 | error |
| S5 | stub | height 9, take-up 8 | 1, warning |
| B1 | back | distance 40 | 40 |
| B2 | tight | distance 14, take-up 5 | 9 |
| O1 K | offset | distance 20, depth 6, angle 45 | 13-7/8, 22-1/4 |
| O2 | offset | distance 30, depth 4, angle 30 | 23, 31 |
| O3 | offset | distance 24, depth 3, angle 22.5 | 16-3/4, 24-9/16 |
| O4 | offset | distance 40, depth 2, angle 10 | 28-1/8, 40-1/8 |
| O5 | offset | distance 30, depth 3, angle 45 | 26-15/16, 31-1/8, warning |
| O6 | offset | distance 5, depth 6, angle 30 | error |
| O7 | offset | exact, distance 20, depth 6, angle 45 | 14, 22-1/2 |
| O8 | offset | exact, distance 20, depth 6, angle 60 | 16-9/16, 23-7/16 |
| O9 | offset | exact, distance 20, depth 0.015, angle 60 | error |
| R1 | rolling | exact, distance 20, rise 3, roll 4, angle 45 | 15, 22-1/16 |
| R2 | rolling | distance 30, rise 6, roll 6, angle 30 | 15-1/8, 32-1/8 |
| K1 | kick | exact, depth 3, angle 30 | 6 |
| K2 | kick | exact, depth 4, angle 45 | 5-11/16 |
| K3 | kick | exact, depth 36, angle 10 | 207-5/16, warning |
| Q1 | foursaddle | exact, distance 20, width 4, depth 2, angle 30 | 16-9/16, 20-9/16, 24-9/16, 28-9/16, warning |
| Q2 | foursaddle | distance 30, width 6, depth 4, angle 30 | 23, 31, 37, 45 |
| Q3 | foursaddle | distance 3, width 4, depth 6, angle 30 | error |
| Q4 | foursaddle | exact, distance 20, width 0.5, depth 6, angle 30 | 9-5/8, 21-5/8, 22-1/8, 34-1/8, warning |
| T1 K | saddle | distance 20, depth 2, angle 45 | 15-3/8, 20-3/8, 25-3/8 |
| T2 | saddle | distance 30, depth 3, angle 60 | 24-3/4, 30-3/4, 36-3/4 |
| T3 | saddle | distance 10, depth 5, angle 45 | error |
| T4 | saddle | exact, distance 20, depth 2, angle 45 | 15-3/16, 20-3/8, 25-5/8 |
| T5 | saddle | distance 20, depth 0.5, angle 45 | 18-7/8, 20-1/8, 21-3/8, warning |

Calibration: mark at 5", finished height 11-1/4", so take-up is 6-1/4".

Angle helper: distance 20", depth 6", first mark at least 6" from the end. 10° does not fit; 22.5° is too close to the end by about 1/2"; 30° fits and is suggested.

For B1, B2 and every kick, marks are measured from the back of the first bend, not the pipe end. For O1, Klein gives 22.25" and 8.4" of spacing; the near mark is calculated from those.

### 4.5 Conduit fill

- **Limit:** 53% full for 1 wire, 31% for 2, and 40% for 3 or more (NEC Chapter 9, Table 1). Every wire counts, including grounds.
- **Wire areas** (square inches, Table 5): #14 0.0097, #12 0.0133, #10 0.0211, #8 0.0366, #6 0.0507, #4 0.0824, #3 0.0973, #2 0.1158, #1 0.1562, 1/0 0.1855, 2/0 0.2223, 3/0 0.2679, 4/0 0.3237.
- **Inside areas** from 1/2" to 2" (square inches, Table 4): EMT 0.304, 0.533, 0.864, 1.496, 2.036, 3.356; rigid 0.314, 0.549, 0.887, 1.526, 2.071, 3.408.
- Use whole numbers only. The percentage shown rounds up. The code's rule that sometimes rounds the wire count up is not used, so the app can only be stricter.
- The numbers were read from secondary sources that agree with each other and with the listed diameters. **An electrician must compare them with the official code book before launch.**

### 4.6 Parallel offsets

With all pipe ends level, and pipe 1 on the side the pipes move away from (the bottom pipe when they rise), each next pipe's marks move back toward the pipe end by spacing × tan(half the bend angle). The distance between a pipe's two marks does not change. The shift always uses the exact value.

Example, exact: distance 20", depth 6", 45°, spacing 4". Pipe 1: 14, 22-1/2. Pipe 2: 12-5/16, 20-13/16. Pipe 3: 10-11/16, 19-3/16.

This is for pipes stacked in the direction of the bend. Pipes side by side that rise together all use the same marks.

## 5. Accuracy and safety

- **ACC-1:** follow the bender symbols and hook directions in Klein's guide. An experienced electrician must approve every bender picture. Two hook directions are our reading of Klein's text, not stated in it: the second offset mark and the first saddle return mark. Check these first.
- **ACC-2:** symbols differ between brands. Version 1 names the brand its pictures show and tells other users to check their bender's manual.
- **ACC-3:** before public release, an electrician makes at least three real bends of each type. Offsets and saddles are tested with exact values, and each bend must land within 1/8" of the target. If not, we find out why before release.
- **ACC-4:** show "Check your bender's take-up and test on scrap pipe first" during setup and beside results.
- **ACC-5:** the app never claims that a layout meets the electrical code.
- **ACC-6:** a "Report a wrong result" button opens an email the user can read before sending. A confirmed wrong mark is fixed before any new feature.

## 6. Security and privacy

The app stores only bender settings and bend history.

- **SEC-1:** no internet permission. The build fails if a library adds it.
- **SEC-2:** version 1 asks for no user-granted permissions.
- **SEC-3:** data stays in private app storage. Android cloud backup is off; direct phone-to-phone transfer stays on where Android supports separate control.
- **SEC-4:** no analytics, advertising or tracking libraries.
- **SEC-5:** few dependencies, each with a verified checksum; automatic dependency and secret scans.
- **SEC-6:** signing keys stay outside the repository; Play App Signing and two-step verification are on.
- **SEC-7:** export only the launcher screen to other apps, and check all input limits inside the calculator as well as on screen.
- **SEC-8:** a privacy policy and Data safety form are completed before release. They also cover emails users send and Google Play crash reports.

## 7. Future paid plan

Version 1 contains **no billing code**. If we add payments later:

- **PAY-1:** everything free in version 1 stays free, including every formula and safety warning. A test checks this list.
- **PAY-2:** ending a paid plan never hides or deletes saved data.
- **PAY-3:** Google Play handles card details. A small server verifies each purchase and returns a signed result; the app never trusts its own "paid" flag.
- **PAY-4:** the server receives purchase data only, never bends or bender settings.
- **PAY-5:** paid features keep working offline for a stated period, because losing access without signal is a known complaint about a rival.
- **PAY-6:** adding payments requires a new security review, privacy policy and Data safety form.
- **PAY-7:** free features never read or wait for payment status. The app must open and calculate normally when billing, the server or the purchase check is broken. An automated test proves it.
- **PAY-8:** payments need internet access, which SEC-1 forbids. That change is allowed only for the payment release: encrypted connections only, a fixed list of our own server addresses, and a notice to users first.

The detailed design in [FUTURE_BILLING.md](../shift-pay-app/FUTURE_BILLING.md) was written for the earlier app and must be adapted before use. Its BIL numbers belong to that document and do not match the PAY rules here. No one can stop a person modifying the app on their own phone; the design protects other users and our server.

**Possible paid extras:** machine-bender profiles, multi-bend pipe layouts and PDF cut sheets. Test a one-time price first, around $9.99 to $14.99.

## 8. Technical plan

| Part | Choice |
|---|---|
| App | Kotlin, Jetpack Compose, Material 3 |
| Storage | SQLite through Android's own `SQLiteOpenHelper` (no Room, so fewer libraries to trust) |
| Android | Minimum API 26, target API 36 or Google's requirement at release |
| Modules | `app` (screens and storage), `core:bend-engine` (pure Kotlin) |

**Tests:** every example in 4.4; random inputs compared with a separate calculator; limits and rounding; database upgrades; screen tests at 200% text size; a full run in airplane mode.

## 9. Milestones

| Stage | Result | Done when |
|---|---|---|
| M0 | Demand check | Section 10 gate passes |
| M1 | Bend engine | All tests pass and an electrician approves the examples |
| M2 | Working app | F1 to F21 work offline on a real phone |
| M3 | Real bends | ACC-1 and ACC-3 pass |
| M4 | Closed test | No open wrong-mark or data-loss bug |
| M5 | Launch | Google approves production access |

M1 can run alongside M0. Personal developer accounts created after 13 November 2023 also need 12 testers opted in for 14 continuous days during M4.

## 10. Go/no-go test

Talk to 5 electricians or apprentices who bend conduit by hand. Continue past M1 only if:

- at least 3 describe a real wasted bend or lookup problem from the last month;
- at least 3 say why their current app, chart or method is not enough;
- at least 3 agree to test the app; and
- at least 1 experienced electrician agrees to check pictures and make test bends.

If this fails, change the idea before building the screens.

## 11. Main risks

| Risk | Response |
|---|---|
| Too many similar apps | Pass section 10 first; win on trust and clear teaching |
| A wrong mark damages trust | Tests, visible sources, real bends, fast fixes |
| We are not electricians | A named expert reviewer is required before launch |
| Low income | Launch free; add payments only after people return to use it |
| Brand names and logos | Use names only to describe compatibility; no logos or copied diagrams |

## 12. Open decisions

1. App name: "Wireman Bend" is the working name, with the store title "Wireman Bend: Conduit Bending". No app with this name was found on Google Play or in a web search on 25 December 2026. A trademark search is still needed before launch
2. The expert electrician
3. Developer account type and creation date
4. A separate private repository for the code

## 13. Sources

- [Klein Tools conduit bender guide](https://inspectapedia.com/electric/Conduit-Bender-Guide-Klein-Tools.pdf): take-up, all four bend methods and the examples marked K
- [Klein Tools bender and Angle Setter guide, 2020](https://data.kleintools.com/sites/all/product_assets/documents/instructions/klein/ConduitBender_anglesetter_manualmkt200815_web.pdf): offset and saddle tables, and the blanks behind the tight-bend warning
- Conduit fill: [EMT and rigid areas, wire areas and the test table](https://conduit-fill-calc.pages.dev/wire/thhn-thwn-2) and [worked examples from EC&M](https://www.ecmweb.com/national-electrical-code/code-basics/article/20892946/fill-er-up)
- Parallel offsets: [ExpertCE conduit geometry](https://expertce.com/learn-articles/geometry-for-conduit-bending/), checked by drawing the pipes in a test
- App Store reviews for QuickBend and RIGID, read 25 December 2026
- [Google Play testing requirement](https://support.google.com/googleplay/android-developer/answer/14151465)
