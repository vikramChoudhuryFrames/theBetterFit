# Spec 02: Exercise Catalog

## Problem
Plans, logs and substitutes need one consistent list of exercises.
Free-text names cannot be compared or swapped reliably.

## Functional requirements
- A logged-in user can list exercises and view one.
- Filter by primary muscle, movement pattern and available equipment.
- The catalog is shared and read-only.

## Contracts
| Request | Input | Result |
|---|---|---|
| GET /exercises | optional muscle, movement, equipment (repeatable), bodyweightOnly | 200 list |
| GET /exercises/{id} | UUID | 200 detail; unknown 404 |

- Invalid filter value or malformed ID: 400. Anonymous: 302 /login.
- Equipment means "what I have": show exercises whose required equipment is
  all in that set. Bodyweight exercises (no equipment) always qualify.
- No equipment and bodyweightOnly=false: no equipment filtering.
- bodyweightOnly=true: only exercises needing no equipment.

## Constraints
Minimal Bootstrap pages that work on a phone. No new dependencies.
No web scraping, images, editing or custom exercises.

## Edge cases
- No matches: friendly empty state.
- Dumbbell bench press needs DUMBBELL and BENCH, not just one of them.

## Acceptance criteria
- [ ] About 40 reviewed exercises are seeded.
- [ ] Filters work alone and combined.
- [ ] 400, 404 and login redirect behave as above.
- [ ] All tests pass.