# WM Chroma design language

Chroma is a tool for judging colour, so the app has to stay out of the way of the colour being judged. Every screen is checked against the ban list in WM Pass's `android/DESIGN.md`: no purple or indigo gradients, no glassmorphism or glows, no cards inside cards, no strip of big numbers, no tinted icon square on every row outside settings, no sparkle or emoji icons, no ALL-CAPS eyebrows, no fade-up on every section, and no marketing voice. Swapping one default for another is its own tell, so a replacement has to come from the product.

## Identity from the product

- **The app wears the colour.** By default the bars and buttons take a Material scheme made from the colour being edited, and the scheme changes only when a drag ends. Pages stay neutral grey unless the person asks for "buttons and pages", because a tinted page shifts how the colour on it is seen. Graphite, wallpaper colours and a fixed accent are one setting away.
- **A neutral surround.** The plane, every large swatch and every comparison sit on a fixed grey that never follows the theme.
- **Equal lightness, not equal HSV.** The icon, the hue ring and every generated palette are built in OKLCH, so a yellow does not glare beside a blue of the same "brightness".
- **Values are text you can trust.** Numbers use tabular figures. A value that had to be squeezed into sRGB says so next to itself.

## Platform structure

Top app bar, navigation bar, list rows, outlined fields, dialogs. Settings pages are generated from one registry, as in WM Calendar, and each page keeps its own colour so the colour comes to mean the place. Strings live in resources.

## Tool screens

A Lab tool should be clear before anything on it is read. The Generator, Harmonies and Compare are the models. Larger tools use the parts in `ui/lab/ToolParts.kt`.

- **The result comes first and stays.** It takes the top of the screen, or one side when there is room, while the controls scroll (`ToolStage`). It shows the thing being made, with no card or caption around it unless one is needed to read it.
- **Or it shrinks and stays.** A tool in one column with a tall result and controls that change it uses `PinnedResult`. The result holds to the top, shrinks as the controls scroll up, and grows again on the way back. A picture is scaled whole. A result with words on it keeps its text size and loses only height. A tool needs neither this nor `ToolStage` when each control is in view beside what it changes.
- **One main choice.** The choice that changes the result most sits right under it, as tabs or a row of chips. Every mode opens with sensible settings, so there is something to see at once.
- **The rest are rows.** Each shows its name and what it is set to (`OptionRow`) and opens a sheet (`OptionSheet`). A control used all the time, such as a count or an amount, stays on the screen (`CountRow`, `SliderRow`). About four of these rows and controls show at once, and nothing is more than one sheet away.
- **Few words.** A screen shows one hint at most. How a tool works goes in the guide behind the ? button. Labels say what a control does, so it needs no sentence. A warning shows only while it applies, next to what it is about, and offers the fix when there is one.
- **Actions along the foot.** One filled button for the usual next step, one or two others beside it, and the rest in the bar's menu.
- **Big screens show more.** Beside the result, controls grow to 440dp wide at most, and the result takes the rest. A sheet opens over the controls and dims nothing. When a tool's options fit beside its result, they stay open there. A grid fills the width it is given. Decide sizes from that width, because on a tablet a sheet or a side pane is much narrower than the window.
- **Clear of the fold.** When a hinge or a half-open fold parts the screen (`Room.fold`), no pane crosses it. Held like a book, the two panes meet at the fold (`SidePanes`). Stood like a laptop, the result is above it and the controls are below (`FoldPanes`). A fold opened flat changes nothing.
- **Nothing is lost.** Moving a control to a sheet or a menu keeps what it does, its saved state, and its name for a screen reader.

## Motion

Motion answers something the person did, or shows something that is really happening. Every animation reads the springs in `ui/kit/Motion.kt` through `LocalMotion`: *snap* for things under a finger, *glide* for things changing place, *lively* for things arriving, *slow* for large quiet changes, *release* for a value let go. Nothing loops while idle, nothing staggers in, and "Animations" under Motion and touch shortens or stills all of it. The system's "Remove animations" stills it too.

| Moment | What moves | Spring | Vibration |
|---|---|---|---|
| Dragging a plane or slider | Thumb, preview and values follow the finger in the same frame | none | none |
| Scrolling a tool with a pinned result | The result shrinks or grows with the scroll, in the same frame | none | none |
| Crossing a hue detent | The thumb settles on the mark | snap | detent |
| Crossing the gamut edge | The edge line turns solid and an "Outside sRGB" chip appears | snap | fence (lower than a detent) |
| Releasing a thumb | Its ring returns to rest size | release | none |
| Tapping the plane | The thumb travels to the tap | glide | click |
| Active colour committed | The chrome moves to the new scheme | slow | none |
| Opening a swatch | The swatch flies to the sheet's header with its hex and name, and the sheet rises. Text flies only when the header says the same, and a name only when it is on one line at both ends | glide | click |
| Copying | The glyph turns to a tick and the row says "Copied" | fade | confirm |
| Lifting, hovering, dropping a swatch | Grows slightly; the target opens a gap; the swatch travels into the slot | lively, snap, glide | lift, tick, click |
| Generating | Unlocked swatches change colour in place; locked ones do not move | glide | click |
| Deleting | The row closes and Undo is offered | glide | confirm |
| Contrast fix | The swatch and its ratio move to the fixed value | glide | confirm |
| Camera lock | The reticle closes when the camera reports locked | snap | click |
| Camera reading | A ring fills as readings steady | none (data) | none |
| Photo palette found | The pins appear at their places together | lively | confirm |

## Colour rules

- Every colour is kept in the space it was made in, with doubles, and converted with CSS Color 4's matrices. Hex is an output, not the truth.
- Anything that has to fit a screen or an 8-bit format is mapped by CSS Color 4's chroma reduction, which holds hue and lightness, not by clipping.
- On a wide-colour screen the editor shows Display P3 and draws the sRGB edge on top. On an sRGB screen it shows sRGB only.
- CMYK is labelled approximate everywhere: without a printer's profile there is no single CMYK for a colour.
- Pantone and RAL are not shipped. Their data is licensed; people can import their own libraries.
