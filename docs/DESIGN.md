# Sakhi design

The chosen look. Storefront is option C. Admin is option D, with the sales overview as its Reports page.

## Files

- `design/screens/`: a picture of each screen, desktop (1440 px) and phone (390 px). This is what to match.
- `packages/ui/src/assets/logo/`: `logo-word.webp` for headers, `logo-round.webp` for the storefront footer. Import them as `@sakhi/ui/assets/logo/logo-word.webp`.

Saree pictures, names, prices and sales figures in the mocks are samples. The pictures use computer-made silk. Never ship them.

If a mock and `SPEC.md` disagree, `SPEC.md` wins. Say so before building. The known cases are in "Differences from the screens" below.

## Tokens

Put these in `packages/config/tailwind/tokens.css` as Tailwind v4 `@theme` tokens, in place of the ones there now. No raw hex values in components.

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

## Differences from the screens

Where the pictures and `SPEC.md` differ, build what is written here. Wording, such as "Requests", "Waiting" and "In the shop", follows the pictures.

**All storefront screens**

- The header has no "Festive" link. Collections are only on the home page.
- The language switcher is in the header on every page, also on a phone. Some pictures leave it out, or leave out search.
- The bottom bar is on every page on a phone, also on the saree page.
- Reservations, Contact and Privacy need links in the header or footer on a desktop. The pictures have none.
- "48 hours" is the shop's hold time, `holdHours` from `GET /store`, not a fixed number. The confirm button in `admin-requests` uses it too.

**`store-home`**

- The banner photos are featured sarees.
- New arrivals shows one colour per saree, not every colour.
- Cards have no "Reserve" or "On hold, ask us" button. They are the same cards as in the list.

**`store-list`**

- Below the colour title, the card shows the saree name, not the fabric.
- The card has a badge for "Reserved", "Sold out" or a sale label. It does not say "Available".
- Only one price range can be chosen, so these are radio buttons, not checkboxes.
- There are also filters for category, body colour and border colour.

**`store-saree`**

- The version picker uses the colour title, "Magenta with coffee brown border", not "Magenta, coffee brown".
- "Close to this one" uses the full card, with the saree name, badge and heart.

**All admin screens**

- The sidebar also leads to the dashboard, the lists (`/taxonomy`) and, for an owner, users. The dashboard, lists, users, settings, login and manual reservation pages have no picture. Build them in the same style.
- Codes hold every colour: `SR-0138-RED-BOTTLE-GREEN`, not `SR-0138-RED`.

**`admin-sarees`**

- There are also filters for archived sarees, availability and category.

**`admin-add-saree`**

- Category is a field, and is needed to publish.
- The picture leaves out: description, internal notes, featured, alt text, the "Same price for all colours" switch, sale label and sale dates, and later the translations.
- A saree can have several occasions, not one.
- Length, "has a blouse piece" and blouse length are separate fields, not one list.
- A colour version has 1 to 5 colours. Body and border are optional, and a colour can have neither.
- "Ready to publish" lists what `SPEC.md` §5.1 needs: name, category, at least one colour, and for each colour a price and a photo with alt text. Fabric, body and border are not needed.
- The code appears after the first save, not before.
- "Pieces" can be typed only for a new colour. After that, stock changes need a reason.
- Staff do not need to turn off location in the camera. The browser removes it from the photo.

**`admin-collections`**

- `STAFF` can add a collection and choose its colours. Only an owner sees the order, switch, cover, name and delete controls.
- A collection can also be turned off completely, which is separate from the "show on home" switch in the picture.
- Delete asks for confirmation.

**`admin-requests`**

- The quantity is shown too, because a manual reservation can be for several pieces.

**`admin-shop`**

- Only colours with a free piece are shown, so there is no "None free" card.
- A recent sale can be undone.
- "Hold" asks for the customer's name and phone.

**`admin-reports`**

- It was drawn with a top menu. Build it inside the admin sidebar like the other admin screens.
- Sales are the prices really paid, not "at shop price".
- Sales are also split by phone and other channels.
- "Not moving" lists only colours with pieces on hand.
- There are also views, a table of sarees and an inventory report, for a chosen period.
