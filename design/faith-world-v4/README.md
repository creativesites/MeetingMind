# Still Waters v4: living screens, and the devotional as a walk

For the founder to review. **No Android code has changed.** Open `index.html`, or the private artifact.

## A living screen in every place
Like the journal in Personal: a large page standing in the world, with real content you can read from where you stand, swipe, tap, or enter. The card below shows the same page's actions.

| Place | The screen | On it |
|---|---|---|
| Faith | Vine-framed banner | Verse of the day (tap a gold word for the Greek), today's devotional, reading plan, people to pray for; at night, Before you sleep first |
| Bible | Standing book | Your chapter (tap a verse to highlight), memory verse (hidden words float on lily pads; tap them in order) |
| Devotional | Arbor picture | Today's devotional; tap to walk into it |
| Prayer | Sail over the lake | Each person, then requests |
| Plans | Banner at the trailhead | Today's reading, Mark read |
| Remembrance | Tall stone | Each story, Rejoice |
| Sermon | Stained-glass window | Each sermon's points |

## The devotional is a walk (`walk.js`)
Scrolling is walking. Same parts, same order as `DevotionalScreen.kt`: today, Scripture (lotuses open), Reflection (an avenue blooms), the question (your answer becomes a paper boat), Prayer (hold to light three candles), Live it today (plant it), then feedback and Talk it through by a fire. The light goes from first light to stars; the land follows the church season.

Reading comes first: text is real text on solid paper, five sizes, never over the scene. "Just the page" (Aa) removes the walk. Listen marks each word. Reduced motion is respected.

## New ideas, not in the app today
Greek word cards, lily-pad memory game, paper boat, candles, planting, seasonal land, ambient sound.

## Simulated
All content, saving, sharing, the recorder and the companion in Pray With Me. Listen uses the browser's voice when sound is on, otherwise it only marks the words. App screens are pictures from the current code. The Greek needs a proper source before it ships.

Circles is left out: it is being built separately.
