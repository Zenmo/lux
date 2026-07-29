# Analysis - shadows on the business park

*Written 29 Jul 2026, answering Auke's question: why are there shadows in the live simulation of the residential area but not on the business park? Everything below is **measured on the running app** (dev server, 29 Jul, this machine). This is an investigation: nothing in the app was changed, and nothing needs to be.*

## Short answer

The shadow machinery is on and correct on the business park — the halls throw exactly the shadows they should. Two things hide it. **At midday there is barely a cast shadow anywhere**, in either area: the sun stands 60° up and everything drops its shadow onto its own footprint. And **the business park has no pitched roofs**, so it misses the second cue entirely — the light-and-dark roof facets that make the residential area look sunlit even when nothing is being cast on the ground.

Move the clock to the evening and the business park does get its shadows: at 20:30 they cover **7.9%** of the picture against **10.9%** in the residential area, at the same darkness.

## What the evening looks like

Business park, 21 June **13:00**, sun 60.5° up — the state you were looking at. The roofs are one even tone and the ground is clean:

![[shadow-bedrijventerrein-1300.png]]

The same camera, same day, **20:30**, sun 11.4° up. Every hall now has a grey band running out to the lower right, longest at the big hall bottom-left and across the open ground in the middle:

![[shadow-bedrijventerrein-2030.png]]

The same frame again with the shadow forced to full strength — not how the app ships, only to prove where the shadows are. Every band lines up with a hall, so the geometry is right; the shipped version is the same picture at one tenth of the darkness:

![[shadow-bedrijventerrein-2030-turned-up.png]]

## Why the residential area reads differently

The residential area at **13:00**. There is next to no shadow on the ground here either — but look at the roofs: each one splits into a lighter and a darker slope, and the whole neighbourhood reads as "lit by a sun". That is the roof shading *itself*, not a cast shadow:

![[shadow-woonwijk-1300.png]]

The same at **20:30**, when the cast shadows do arrive — the fine stripes between the rows of houses:

![[shadow-woonwijk-2030.png]]

## The numbers

Method: park the camera, take one frame with the shadow at the strength the app ships and one with the shadow switched off, and subtract the two pixel by pixel. What is left *is* the shadow, in levels of brightness out of 255. Frame 1440 x 900; business park at 4.6350 / 51.7695, zoom 15.6, tilt 55°, north up; residential area at 4.7052 / 52.5144, zoom 15.9, same tilt. 3D+ view, sun switched on, no map layer active.

| area | moment | sun height | share of picture more than 2 levels darker | more than 8 levels darker | darkest pixel |
|---|---|---|---|---|---|
| business park | 21 Jun 13:00 | 60.5° | 10.7% | **0.07%** | 31 of 255 |
| business park | 21 Jun 20:30 | 11.4° | 8.4% | **7.9%** | 25 of 255 |
| residential | 21 Jun 13:00 | 59.8° | 5.6% | **0.12%** | 32 of 255 |
| residential | 21 Jun 20:30 | 11.7° | 11.6% | **10.9%** | 25 of 255 |

Read the bold column. At midday the shadow is technically present and never gets darker than a hair — 0.07% and 0.12% of the picture, i.e. nothing you can see, in **both** areas. In the evening it jumps to 7.9% and 10.9%, and a shadowed pixel is equally dark in both (25 of 255, about 10%). So the business park is not being treated differently; it gets 3/4 as much shadow as the houses do, at identical darkness.

Roof shape, measured from the two roof model files as a share of all surface:

| | sloping roof | flat roof | walls |
|---|---|---|---|
| residential | 20.3% | 23.7% | 56.1% |
| business park | **0.4%** | 68.7% | 30.9% |

That is the real difference. A pitched roof has one slope toward the sun and one away, so it carries contrast at every hour of the day, entirely without a cast shadow. A flat hall roof has one face; it can only get brighter or darker as a whole — which is exactly the "roof colours change with the sun" you noticed.

How much ground the shadows actually cover, computed straight from the roof models on a 1-metre grid, evening sun coming from the west-north-west:

| sun height | residential | business park |
|---|---|---|
| 60° (midday, midsummer) | 4.9% | 2.1% |
| 40° | 9.9% | 4.3% |
| 25° | 17.0% | 7.3% |
| 12° (evening) | 27.4% | 14.5% |

Half as much, spread over 133 ha with 150 buildings against 49 ha with 654. **Interpretation, not measurement:** a few big soft patches next to isolated halls are easier to overlook than the same amount of grey chopped into hundreds of repeating stripes between rows of houses.

## What is *not* going on

- The 3D+ roofs mount on the business park exactly as they do on the houses: 150 buildings, roof model present, shadow strength identical (0.26 at 20:30, 0.33 at midday).
- Switching areas keeps the view: 3D+ stays 3D+ and the roofs remount for the new area.
- No area-specific setting anywhere. Both get the same light, the same ramp, the same shadow.

One genuine gap, small: **12 of the 162 business-park buildings have no 3D roof** in the national roof service (new-build, scanned before it was there). Those are drawn as plain blocks by the map library, which has no shadows at all, so those twelve cast nothing. The residential area has the same gap for 4 of its 658.

## If you ever want them more visible

Nothing here was changed. Two knobs decide the whole thing, and they are the two numbers multiplied together in the measurements above: the **shadow strength** on the sun ramp (0.33 at full day, 0.26 at 20:30) and the **darkness of the shadow on the ground** (0.38). Their product is why a shadow never darkens the ground by more than about 10%. Raising either makes shadows read at midday too — at the cost of the deliberately soft look, and shadows over a data-coloured roof are exactly what the "map layer active = neutral light" rule exists to prevent.

Related: [[Research - sun rise and set in 3D-plus mode]] — how the sun, the ramp and the shadows came to be, and why 3D+ is the only view that can cast one at all.
