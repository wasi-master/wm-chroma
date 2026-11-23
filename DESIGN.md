# WM Chroma design language

Chroma is a tool for judging colour, so the app has to stay out of the way of the colour being judged. Every screen is checked against the ban list in WM Pass's `android/DESIGN.md`: no purple or indigo gradients, no glassmorphism or glows, no cards inside cards, no strip of big numbers, no tinted icon square on every row outside settings, no sparkle or emoji icons, no ALL-CAPS eyebrows, no fade-up on every section, and no marketing voice. Swapping one default for another is its own tell, so a replacement has to come from the product.

## Identity from the product

- **The app wears the colour.** By default the bars and buttons take a Material scheme made from the colour being edited, and the scheme changes only when a drag ends. Pages stay neutral grey unless the person asks for "buttons and pages", because a tinted page shifts how the colour on it is seen. Graphite, wallpaper colours and a fixed accent are one setting away.
- **A neutral surround.** The plane, every large swatch and every comparison sit on a fixed grey that never follows the theme.
- **Equal lightness, not equal HSV.** The icon, the hue ring and every generated palette are built in OKLCH, so a yellow does not glare beside a blue of the same "brightness".
- **Values are text you can trust.** Numbers use tabular figures. A value that had to be squeezed into sRGB says so next to itself.

## Platform structure

Top app bar, navigation bar, list rows, outlined fields, dialogs. Settings pages are generated from one registry, as in WM Calendar, and each page keeps its own colour so the colour comes to mean the place. Strings live in resources.

## Motion

Motion answers something the person did, or shows something that is really happening. Every animation reads the springs in `ui/kit/Motion.kt` through `LocalMotion`: *snap* for things under a finger, *glide* for things changing place, *lively* for things arriving, *slow* for large quiet changes, *release* for a value let go. Nothing loops while idle, nothing staggers in, and "Animations" under Motion and touch shortens or stills all of it. The system's "Remove animations" stills it too.

| Moment | What moves | Spring | Vibration |
|---|---|---|---|
| Dragging a plane or slider | Thumb, preview and values follow the finger in the same frame | none | none |
| Crossing a hue detent | The thumb settles on the mark | snap | detent |
| Crossing the gamut edge | The edge line turns solid and an "Outside sRGB" chip appears | snap | fence (lower than a detent) |
| Releasing a thumb | Its ring returns to rest size | release | none |
| Tapping the plane | The thumb travels to the tap | glide | click |
| Active colour committed | The chrome moves to the new scheme | slow | none |
| Opening a swatch | The swatch flies to the sheet's header and the sheet rises | glide | click |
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
