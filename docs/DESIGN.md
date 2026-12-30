# Sakhi design

The chosen look. Storefront is option C. Admin is option D, with the sales overview as its Reports page.

## Files

- `design/screens/`: a picture of each screen, desktop (1440 px) and phone (390 px). This is what to match.
- `packages/ui/src/assets/logo/`: `logo-word.webp` for headers, `logo-round.webp` for the storefront footer. Import them as `@sakhi/ui/assets/logo/logo-word.webp`.

Saree pictures, names, prices and sales figures in the mocks are samples. The pictures use computer-made silk. Never ship them.

`admin-reports` was drawn with a top menu. Build it inside the admin sidebar like the other admin screens.

If a mock and `SPEC.md` disagree, `SPEC.md` wins. Say so before building.

## Tokens

Put these in `packages/ui` as Tailwind v4 `@theme` tokens. No raw hex values in components.

| Token | Value | Use |
|---|---|---|
| wine | #7a1238 | Main button, price, selected state |
| wine-dark | #5e0c2a | Main button on hover |
| wine-deep | #5c0c2b | Storefront headings and footer |
| gold-line | #b0803a at 35% | Storefront hairlines |
| success | #1d6b4a | Available, switch on |
| warning | #8a4b00 | Reserved, draft |
| danger | #a3231a | Errors |
| store-bg | #fdf4f4 | Storefront page |
| store-panel | #f9e6e7 | Banner |
| store-surface | #fffafa | Storefront cards |
| store-text | #33131f | Storefront text |
| store-muted | #765561 | Storefront secondary text |
| admin-bg | #f4f4f5 | Admin page |
| admin-surface | #ffffff | Admin cards and sidebar |
| admin-text | #1b1719 | Admin text |
| admin-muted | #635c60 | Admin secondary text |
| admin-line | #1b1719 at 8% to 20% | Admin hairlines and quiet button borders |
| field-line | #8c7480 | Admin input borders |

## Type

One family, Anek Latin, weight axis only (no width axis). Self-hosted with the app, never loaded from Google at run time.

- Storefront: `next/font/google` with `Anek_Latin`, subset `latin`, `display: swap`, no `axes`.
- Admin: `@fontsource-variable/anek-latin`. The CSS family name is `Anek Latin Variable`.
- Body 16/24 regular (400). Names, labels and buttons medium (500).
- Storefront headings medium: 60/62 banner, 44/50 page, 34/40 section. Phone: 38/44 for the main heading.
- Admin headings medium: 28/36 page, 20/28 section.
- Letters sit slightly high in this font. Check that button and input text looks centred, and nudge it down 1 to 2 px if needed.
- Prices and counts use tabular figures.
- Hindi, Telugu, Kannada and Malayalam use Anek Devanagari, Anek Telugu, Anek Kannada and Anek Malayalam. Load each only for that language.

## Size and shape

- 4 px spacing grid. Every tap target is at least 44 px, main buttons 48 px.
- Radius: controls 8, cards 12 to 14, photo boxes 10.
- Content is at most 1360 px wide with 40 px side padding, 16 px on a phone.
- Use container or media queries at about 1000 px and 760 px. Nothing may scroll sideways at 360 px.

## Motion

- Feedback 160 ms, things that enter 240 to 700 ms, easing `cubic-bezier(.22, 1, .36, 1)`.
- Animate opacity and transform only. Turn motion off for `prefers-reduced-motion`.

## Behaviour to keep

- Every icon button has a label. Focus is always visible. Status messages use `role="status"`, errors `role="alert"`.
- Status is always written in words, never shown by colour alone.
- Actions that can be undone offer Undo. Destructive ones ask first.
- Admin on a phone uses the bottom bar in place of the sidebar.
- Copy is short and plain. No claims about delivery, returns or payment, because version 1 has none.
