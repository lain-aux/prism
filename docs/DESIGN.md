# Design notes

Prism is an Android app with an Apple-shaped interface. These are the decisions, and the guideline behind each one, in the order they were made.

## The glass

Liquid glass is not a translucent box. The screen behind an element is copied, blurred, refracted through the element's shape, and then tinted for legibility. Kyant Backdrop does that with a `RenderEffect` chain: `vibrancy()` to lift saturation, `blur(radius)`, then `lens(refractionHeight, refractionAmount)`, a runtime shader that bends the copy at the edges.

Two consequences shaped the app:

- **The layer only holds the background.** A glass surface records the backdrop into an offscreen layer and samples it. If the surface itself sits inside that layer, the layer depends on itself and hwui recurses until the stack overflows. That is a real crash, not a theory: it happened on the first build. So the recorded layer is the gradient and nothing else, and every glass element is a sibling of it.
- **Glass needs something to refract.** A flat colour behind glass looks like a grey rectangle. The background is therefore a dark gradient with three soft, differently coloured glows, one cool, one warm, one green, positioned so a card or the nav bar always has some falloff under it.

## What the guidelines actually changed

**Materials.** Depth carries the hierarchy. Cards are glass on the background, never outlined. Hairlines appear only between rows of the same surface, at 8% white.

**Tab bars.** A floating capsule, inset from the edges, above the content and inside the safe area, with the selected destination marked by a translucent pill that springs between positions. The bar is a sibling of the content, not a notch cut into it.

**Layout.** One column, 20 dp margins, cards at 26 to 28 dp radius. Nothing is centred that reads better left-aligned, and the large title owns the top of every screen.

**Typography.** One family. Tight negative tracking on the 32 to 42 pt titles, normal tracking in body text, small caps only for section labels. Sizes and weights follow the Material scale, retuned so the large sizes behave like a display face.

**Colour.** One accent (a cool blue), plus a warm and a cool tone used only for status. Colour marks state: selected, running, verified, dangerous. It is never decoration.

**Motion.** Only what explains something. The nav indicator moves, progress moves, the notice fades. No entrance animations.

## Choices that are Android, not Apple

- Root and partition tables are stated plainly rather than dressed up. A backup tool that hides what it is touching is worse than one that is blunt.
- Destructive actions (restore, delete) use the danger colour and a second confirmation, because Android users expect a dialog where iOS expects a sheet with a red row.
- The foreground notification is a first-class surface: progress, percentage and a cancel action, because a 60 GB `userdata` read outlives the screen.
