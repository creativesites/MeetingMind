# Still Waters v6: sermons, and the last design before the build

Open `index.html` in a browser. Plain scripts, no build step. Everything in v5 is still here. Circles is left out on purpose.

## New
- **Inside the church** (`church.js`, `glass.js`, `sermons.js`). Go in by the chapel door. Each sermon is a stained-glass window: the picture comes from its passage, and the band along the foot is the service, one pane per part. Banners gather sermons by church, gathering, preacher, series or Bible book. Search, and ask one sermon or all of them.
- **Recording.** Before: church, gathering and languages, filled in from last time. During: a timer, Highlight, Scripture, Note, Prayer point, "The sermon starts here", Undo, Dim, Pause, Finish, Discard. The app makes no sound. The round window fills as the service goes. After: you see each stage, then answer only the parts it wasn't sure of, then check the whole order.
- **Sermons laid out the way they were preached**: point by point, through a passage, as a story, as a discussion, or call and answer. The spoken language is kept, with English beside it. Every line has its moment in the recording.
- **How your church does it.** What the app has noticed about each church, and from what. Every item can be switched off, reordered or forgotten.
- **One Faith menu**, **landmarks at Faith home** and **Be still** (`menu.js`).

## What the app does today, and what has to change
| Today | Change |
|---|---|
| One language for a whole recording (`MeetingProcessingPipeline`) | Language per part, then per line. Keep the original and store English beside it. Leave English loanwords as spoken |
| Prayer and reading are spotted by English phrases only (`Scenes.kt`) | Let the scene model judge from the words in any language; use phrases, per language, only as hints |
| One fixed shape for every sermon (`SermonExtraction.kt`) | First decide the shape, then extract with that shape's schema. If unsure, use points |
| Long sermons are read in parts: the first part's title and key message win, and points stop at 8 | Extract each part, then one pass over all the parts for title, heart and order |
| The person's marks reach only the polish step | Pass marks into finding the parts and the message |
| A song in the middle can look like the end | Join message parts around a short song; ask if unsure |
| Interpreted preaching would be written twice | Pair the two speakers; count the point once |
| No church, gathering or series | Add them to the sermon and to search |

**Learning** is a small, readable profile for each church, not model training: usual order, languages, preachers, names to spell, what the person keeps, and their corrections. It goes into the prompts as hints. What is heard in the recording always wins over the profile. It never holds beliefs.

**Kept rules:** no lyrics, a song title only if someone said it, preaching reported as the preacher's, every line cited or dropped.

## Suggested build order
1. Sermon data: church, gathering, series, parts with languages, shape, profile.
2. Pipeline changes above, measured on `testdata/sermons` plus real recordings.
3. Recording and checking screens.
4. The church and the sermon pages.
5. Menu, landmarks, Be still, then the v5 worlds.

## Simulated
Recording, detection, playback, learning and "ask" (word matching over a few sample lines). A service runs in about a minute. Churches, people and sermons are invented. Bible text is the World English Bible.

## Before it ships
- Real church recordings, with permission, in the languages people use. There are no accuracy figures yet for language switching, interpreters or singing over speech.
- A Shona and a Nyanja speaker to check the sample lines.
- During recording, only singing, speaking and quiet are promised live. Languages and parts come afterwards.
- A real phone: frame rate, battery over a two-hour service, Dim in a dark room, TalkBack.
