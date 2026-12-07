# Dawn Music image assets

Images in `app/src/main/res/drawable-nodpi/dawn_*` come from Pixabay under the
[Pixabay Content License](https://pixabay.com/service/license-summary/): free to use
in the app, no attribution required, not to be sold or redistributed on their own.

| File | Source |
|---|---|
| `dawn_sea_watercolor.webp` | https://pixabay.com/illustrations/beach-palm-trees-ocean-sea-sunset-8394483/ |
| `dawn_dolphin.webp` | https://pixabay.com/illustrations/dolphin-watercolor-splash-art-10352456/ |

All are resized and converted to WebP; the illustrations are trimmed.

## Holiday motifs

| File | Source |
|---|---|
| `dawn_event_halloween.webp` | https://pixabay.com/illustrations/pumpkin-halloween-watercolor-7480592/ |
| `dawn_event_christmas.webp` | https://pixabay.com/vectors/christmas-ornament-decorations-6803286/ |
| `dawn_event_easter.webp` | https://pixabay.com/illustrations/spring-happy-easter-easter-5026251/ |
| `dawn_event_newyear.webp` | https://pixabay.com/illustrations/new-year-champagne-clock-midnight-10385552/ (white background removed) |
| `dawn_event_valentine.webp` | https://pixabay.com/illustrations/valentines-day-the-14th-of-february-3146334/ |
| `dawn_event_carnival.webp` | https://pixabay.com/illustrations/mask-carnival-hat-beads-costume-7812827/ |

## Logo

The launcher icon (`drawable/ic_dawn_*.xml`) is a dolphin silhouette traced
from https://pixabay.com/vectors/dolphin-jump-silhouette-black-310084/ ,
mirrored, rotated and set in front of a sun circle and a cloud deck.

## Jahresrückblick (year in review)

Generated on our own server with [Ming-Image 0.2 Design](https://huggingface.co/inclusionAI/Ming-Image-0.2-Design)
(MIT licence), RGBA output; prompts, seeds and model of every try are in
[`dawn-ming-provenance.jsonl`](dawn-ming-provenance.jsonl). Trimmed to the opaque area and converted to WebP.

| File | Motif |
|---|---|
| `dawn_recap_cassette.webp` | watercolour cassette with a sunrise label |
| `dawn_recap_hourglass.webp` | hourglass filled with sea, a dolphin inside |
| `dawn_recap_vinyl.webp` | record in a sunrise-over-the-sea sleeve (white background removed by flood fill, the model gave none) |
| `dawn_recap_boombox.webp` | boombox and shell on the beach |

## Empty states

Same model and log. The white sticker border or plain white background the model
sometimes adds was removed by flood fill from the edge.

| File | Where | Motif |
|---|---|---|
| `dawn_empty_history.webp` | Bibliothek, no plays yet | conch with music notes |
| `dawn_empty_likes.webp` | Bibliothek, no likes | heart-shaped shell and starfish |
| `dawn_empty_playlists.webp` | Bibliothek, no playlists | message in a bottle with sheet music |
| `dawn_empty_playlist.webp` | empty playlist | open scallop shell |
| `dawn_empty_search.webp` | search without results | spyglass on the beach |

The display face of the review, `res/font/anton_regular.ttf`, is
[Anton](https://github.com/googlefonts/AntonFont) under the SIL Open Font License 1.1.
