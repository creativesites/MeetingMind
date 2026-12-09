# Personal: the plan (round 2)

Written 2026-12-08. **Status: sections 1–3 built on branch `ccr-4eced482-bn5f1l` (2026-12-08), not on `main` yet; sections 4–6 not started.** Design canvas: "MeetingMind: The Journal, a book you open" (artifact `0b8f272d-9878-410b-a600-797003f85714`). Board numbers below refer to it. Sizes: S is a day or less, M a few days, L a week or more.

## Built, and where it differs from the canvas

- **Built:** the 3D book home (cover, opening, contents, calendar with photo corners, photos, riffle to a page); photos, video (a minute), voice notes, doodles, tickets, stickers, postmark, song on pages; the shelf (year spines, books for one thing, bind a book, the cover and its owner's name); shuffle a memory with the Sunday reminder; seal a page with a notification on its day; seeds with details, watering, grow / task / let go, and a check-on-it notification.
- **Differs:** the sheet opens the system photo picker instead of a strip of today's photos (no gallery permission); 8 drawn stickers, not a seasonal sheet; a ticket is a photo, not a scan; "On my birthday" is "In six months" (the app keeps no birthday); every page can come back as a memory unless you tap "Don't bring this one back"; seals live on the page, not in Keepsakes.
- **Built since (2026-12-09):** swiping one page at a time in the open book (contents, then each page, newest first; the leaf lifts on the spine and turns over; corner buttons do the same; Back turns to the contents); pressed flowers (a practice that bloomed offers its flower on that day's pages, the Add sheet has Flower, the flower shows on the page, in the open book and as a mark in the contents; a new page presses today's bloom first); a volume as a PDF (Save as a PDF on a year, a book, and All pages: contents, then each page on its own sheet with its photos, doodles, tickets, place, weather, song and flower; sealed pages left out).
- **Not built from 1–3:** seeds shared in from other apps. The PDF uses the app's PDF writer (A4, serif body), not a designed cover; voice notes and videos are listed, not printed. The `SkyHeader` empty slot in the seed jar is the To sort tab, which has no jar by design: not a bug.
- **Code:** `feature/personal/journal/` (`JournalHomeScreen`, `JournalTurningPages`, `JournalPageMedia`, `JournalMedia`, `JournalShelfScreens`, `JournalYearPdf`) and `feature/personal/seeds/` (`SeedDetails`, `SeedScreens`, `SeedHosts`, `SeedViewModel`).

## Order

1. The book and its pages (journal home in 3D, contents, calendar, page turns, photos, video and voice).
2. Seeds with room to grow (title and details, photo, link, voice, watering).
3. The fun (stickers and doodles, shuffle a memory, seal a page, the shelf).
4. One journal, kept safe (fold in the Living journal, lock, export a year).

## 1. The journal, a book you open (boards 1–8)

- **L · The book on your desk (board 1).** Home is the closed book in 3D: leather cover, gold emboss, ribbon, page edges. Tap: the cover swings open on its spine, the first page is the contents. Reuse the motion in `JournalBook.kt`. Reduced motion goes straight to the contents. Speak and Write stay one tap away, book open or closed.
- **M · Contents and calendar pages (boards 3, 4).** Contents with page numbers, dot leaders and media marks; the month in mood ink with photo corners; index tabs on the page edge (Contents, Calendar, Photos, Ask). "On this day" as a pressed flower.
- **M · Turn to any page.** Tapping a line riffles the pages to it; swiping turns one page at a time (the curl from the old pages view, `JournalPagesScreen`).
- **L · Photos, video and voice on a page (boards 5, 6).** Taped photos, a video polaroid (up to a minute), voice notes. Notes already have `IMAGE`, `VIDEO` and `AUDIO` blocks (`core/model/Notes.kt`) and an `attachments` table; Coil is already a dependency. Use the system Photo Picker (no gallery permission). Files go in the app's private folder and in backups. Nothing uploads unless the person syncs.
- **M · Stickers, doodles, place and weather, song, ticket (board 6).** A seasonal sticker sheet, a finger doodle, a postmark with place and weather, a song line, a scanned ticket.
- **M · Your shelf (board 2).** One book per year, spines striped with that year's moods; books for one thing (travel, gratitude, a child). Choose cover, paper and name. Every page still shows in the main calendar.

## 2. Fun in the journal (boards 7, 8)

No streaks, no pressure.

- **S · Shuffle a memory.** A page lifts out of the book: any day, a light day, with photos, or a hard day you got through. Optional on Sunday mornings, only pages marked okay to resurface.
- **M · Seal a page for later.** Fold a page into an envelope with a wax seal; open in a month, a year, on a birthday or a chosen date. Build on the Keepsakes time capsules.
- **S · Pressed flowers.** When a practice blooms, press its flower into that day's page.
- **M · A year as a printed book.** Export a volume as a PDF with its photos.

## 3. Seeds (boards 9, 10)

- **M · Plant with the details.** Name, details, kind (idea, something to try, a dream, a habit to grow), tags, photo, link or voice, and when to check on it. Today Personal's plant sheet (`PersonalSheets.kt`) takes only a name; the Sanctuary's spark dialog already keeps a title and a body.
- **M · Water a seed.** Add notes, photos and voice over time; a timeline shows how it grew.
- **S · Grow, task or let go** from the opened seed.
- **S · Seeds from anywhere.** Share a link or photo from another app into the seed jar.
- **S · Fix:** `SeedJarScreen.kt` passes an empty trailing slot to `SkyHeader`.

## 4. Garden and practices

- **M · Why and notes on a practice.** `PracticeEntity` has no notes column: needs a schema change and migration.
- **S · A practice's story.** One page: its weeks, days kept, notes, planting to bloom.
- **M · Seasons in the garden.** Frost in December, blossom in spring.

## 5. Sky, lantern and keepsakes

- **S · Lantern answers become pages** in the journal, written up like Speak a page.
- **S · Your sky on a page** as a sticker.
- **M · Open a keepsake on its day.** Locked keepsakes only show a banner today; add the unlock moment and a notification.

## 6. Underneath

- **M · One journal.** Fold the Living journal (`garden/journal`: volumes, quick write, letting go) into the book. Keep `GardenPlacesTest` honest: every Sanctuary capability must stay reachable.
- **M · Lock and reminder.** Fingerprint lock and a gentle daily reminder: the two journal helpers not built yet (`JournalHelpers.lock`, `remind`).
- **S · Backups include media**, restored with their pages.
- **S · Tests where there are none:** lantern rules, `PersonalRhythmScheduler`, the vault integrations.
- **S · Smooth on older phones.** The 3D book drops to a flat page turn when slow or when motion is reduced.
